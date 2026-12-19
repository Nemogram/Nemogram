package org.telegram.messenger;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.view.View;

import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.RequestDelegate;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_feed;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.BubbleActivity;
import org.telegram.ui.Components.ForegroundDetector;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.PhotoViewer;

import java.util.HashMap;

/** Screen activity stays in memory. Only deliberate feedback goes to the server. */
public final class FeedReports {

    /** The screen's own activity (the app, or a bubble) is in the foreground, and nothing is over the screen. */
    public static boolean isVisible(BaseFragment screen) {
        Activity activity = screen == null ? null : screen.getParentActivity();
        return !(activity instanceof BubbleActivity ? ApplicationLoader.externalInterfacePaused : ApplicationLoader.mainInterfacePaused) && !isCovered(screen);
    }

    /**
     * Something is over `screen`: a screen pushed in its own layout (in split mode the chat's is the right pane), a layer
     * or a sheet-layout screen over everything, a sheet (the in-app browser, Instant View, stories), a dialog or a share
     * sheet it shows, the media viewer, the passcode lock (reads.md §3). A context menu (a popup) is not.
     */
    public static boolean isCovered(BaseFragment screen) {
        INavigationLayout layout = screen == null ? null : screen.getParentLayout();
        LaunchActivity app = screen != null && screen.getParentActivity() instanceof LaunchActivity ? (LaunchActivity) screen.getParentActivity() : null;
        INavigationLayout layers = app != null ? app.getLayersActionBarLayout() : null;
        INavigationLayout sheet = app == null || app.sheetFragmentsStack.isEmpty() ? null : app.sheetFragmentsStack.get(app.sheetFragmentsStack.size() - 1);
        return layout == null || layout.getSafeLastFragment() != screen || BaseFragment.hasSheets(screen) || hasDialog(screen) || SharedConfig.isWaitingForPasscodeEnter
            || layers != null && layers != layout && layers.getLastFragment() != null || sheet != null && sheet != layout
            || PhotoViewer.hasInstance() && PhotoViewer.getInstance().isVisible();
    }

    /** Server time now, s: the device clock plus the MTProto session's offset (events.md D14); every event_time and the outbox's age. */
    public static int now(int account) {
        return ConnectionsManager.getInstance(account).getCurrentTime();
    }

    /** The app's top screen over `screen` now (a sheet's, a layer's or its layout's last), compared by identity. */
    public static Object top(BaseFragment screen) {
        LaunchActivity app = screen != null && screen.getParentActivity() instanceof LaunchActivity ? (LaunchActivity) screen.getParentActivity() : null;
        if (app != null && !app.sheetFragmentsStack.isEmpty()) return app.sheetFragmentsStack.get(app.sheetFragmentsStack.size() - 1).getLastFragment();
        INavigationLayout layers = app != null ? app.getLayersActionBarLayout() : null;
        if (layers != null && layers.getLastFragment() != null) return layers.getLastFragment();
        return screen != null && screen.getParentLayout() != null ? screen.getParentLayout().getSafeLastFragment() : null;
    }

    /** A dialog or a share sheet `screen` shows (BaseFragment.showDialog). */
    public static boolean hasDialog(BaseFragment screen) {
        return screen.getVisibleDialog() != null && screen.getVisibleDialog().isShowing();
    }

    /** At least half of `view` is in its window horizontally (a pager's or the main tabs' slide), shown and not faded out. */
    public static boolean isHalfOnScreen(View view) {
        if (view == null || !view.isShown() || view.getWidth() <= 0) return false;
        float alpha = 1;
        for (View v = view; v != null; v = v.getParent() instanceof View ? (View) v.getParent() : null) alpha *= v.getAlpha();
        int[] at = new int[2];
        view.getLocationInWindow(at);
        return alpha >= .5f && Math.min(at[0] + view.getWidth(), view.getRootView().getWidth()) - Math.max(at[0], 0) >= view.getWidth() / 2f;
    }

    // A feed visit: its screen's while that is the latest chat screen of its account, ended by a return from more than
    // 5 minutes in the background (the app's own stop and start).
    private static final FeedTelemetry.Screens screens = new FeedTelemetry.Screens();
    private static long backgroundSince, longAwayEnded;

    static {
        if (ForegroundDetector.getInstance() != null) ForegroundDetector.getInstance().addListener(new ForegroundDetector.Listener() {
            @Override public void onBecameBackground() { backgroundSince = SystemClock.elapsedRealtime(); }
            @Override public void onBecameForeground() {
                long now = SystemClock.elapsedRealtime();
                if (backgroundSince != 0 && now - backgroundSince > 5 * 60 * 1000) longAwayEnded = now;
                backgroundSince = 0;
            }
        });
    }

    public static FeedTelemetry.Visit newVisit(FeedTelemetry.Attribution rec, int[] ids, long groupId) {
        return new FeedTelemetry.Visit(rec, ids, groupId, SystemClock.elapsedRealtime());
    }

    /** A chat screen was created (not a thread's): any earlier one loses its visit. */
    public static void openChat(int account, Object screen) {
        screens.open(account, screen);
    }

    public static void closeChat(int account, Object screen) {
        screens.close(account, screen);
    }

    public static boolean isVisitOn(int account, Object screen, FeedTelemetry.Visit visit) {
        return screens.isLatest(account, screen) && longAwayEnded <= visit.since;
    }

    /** Local chat debug overlay only. News sync uses feed.readFeed separately. */
    public static final class Reads {
        public final FeedTelemetry.Reads tracker;

        public Reads(String surface) {
            tracker = new FeedTelemetry.Reads(SystemClock::uptimeMillis, surface, metric -> {});
        }

        public void finish() {
            tracker.setActive(false);
        }
    }

    private static final DispatchQueue queue = new DispatchQueue("feedEvents");
    // Per user and backend, not per account slot: a user's queued events never go out under the next one in the slot.
    private static final HashMap<String, FeedTelemetry.Outbox> outboxes = new HashMap<>();

    /** The only network actions are taps on Interesting and Not interested. */
    public static void event(int account, FeedTelemetry.Event event) {
        if (!event.isFeedback()) return;
        String owner = owner(account);
        if (owner != null) queue.postRunnable(() -> outbox(owner).enqueue(event));
    }

    /** open_media's kind; null for a sticker. */
    public static String mediaKind(MessageObject item) {
        return item.isSticker() || item.isAnimatedSticker() ? null : item.isRoundVideo() ? "round" : item.isGif() ? "gif" : item.isVideo() ? "video"
            : item.isVoice() ? "voice" : item.getDocument() != null ? "document" : "photo";
    }

    /** A chat's external link until Browser.openUrl opens it, a forward header's open_channel until its ChatActivity opens (UI thread). */
    public static final FeedTelemetry.PendingLink pendingLink = new FeedTelemetry.PendingLink();

    // An open_iv under way and its link, until Browser's first Instant View answer for it (UI thread).
    private static FeedTelemetry.Event ivEvent;
    private static String ivUrl;

    /** Keep action timing local so link handling and double-tap detection still work. */
    public static FeedTelemetry.Timed timed() {
        return new FeedTelemetry.Timed(SystemClock::uptimeMillis, (event, duration) -> {
            if (event == ivEvent) {
                ivEvent = null;
                ivUrl = null;
            }
        });
    }

    public static void hold(FeedTelemetry.Event event, String url) {
        ivEvent = url != null ? event : null;
        ivUrl = url;
    }

    /** Browser.openUrl's Instant View answer for `url`: if it fell back to the browser, the open_iv of that link is an external link. */
    public static void instantViewAnswered(String url, boolean shown) {
        if (ivEvent == null || !url.equals(ivUrl)) return;
        ivUrl = null; // its first answer only: not a later link inside the article
        if (shown) return;
        ivEvent.action = "open_link";
        ivEvent.kind = "external";
    }

    // Our requests in flight (UI thread). tgnet's cleanUp at a logout drops queued and running requests but keeps one
    // parked while signed out (waitingLoginRequests: a 401 zeroes tgnet's user before Java's logout) and would send it
    // under the next user of the slot; the logout cancels them.
    private static final FeedTelemetry.InFlight inFlight = new FeedTelemetry.InFlight();

    /** On the UI thread, where every logout runs: sends `req` if `owner` is still signed in to `account`; its token, or 0. */
    private static int sendAs(String owner, int account, TLObject req, RequestDelegate done) {
        if (owner == null || !owner.equals(owner(account))) return 0;
        int[] token = {0};
        token[0] = ConnectionsManager.getInstance(account).sendRequestSync(req, (response, error) -> {
            AndroidUtilities.runOnUIThread(() -> inFlight.answered(account, token[0]));
            done.run(response, error);
        }, null, null, ConnectionsManager.RequestFlagFailOnServerErrors, ConnectionsManager.DEFAULT_DATACENTER_ID, ConnectionsManager.ConnectionTypeGeneric, true);
        inFlight.add(account, token[0]);
        return token[0];
    }

    private static void cancelSent(int account, int token) {
        for (int[] r : inFlight.take(account, token)) ConnectionsManager.getInstance(account).cancelRequest(r[1], false);
    }

    /** MessagesController.performLogout (UI thread): our requests still queued go nowhere. The user's outbox stays on
     *  disk, sent at that user's next login (up to the hour). */
    public static void loggedOut(int account) {
        cancelSent(account, 0);
    }

    /** The account started: send what an earlier run left in its user's outbox. */
    public static void resume(int account) {
        String owner = owner(account);
        if (owner != null) queue.postRunnable(() -> outbox(owner).resume());
    }

    private static String owner(int account) {
        UserConfig config = UserConfig.getInstance(account);
        return config.isClientActivated() ? config.getClientUserId() + (ConnectionsManager.getInstance(account).isTestBackend() ? "t" : "") : null;
    }

    /**
     * A post's channel: its access hash from the action, or the one in memory now; a forward's source not known with its
     * hash goes as the message it was seen in, `via`:`viaMsg` (inputPeerChannelFromMessage); null if none of these (not
     * sent). No storage lookup: it runs on the UI thread.
     */
    private static TLRPC.InputPeer peer(int account, long dialogId, long accessHash, long via, int viaMsg) {
        TLRPC.Chat chat = accessHash != 0 ? null : MessagesController.getInstance(account).getChat(-dialogId);
        if (chat != null && !chat.min && chat.access_hash != 0) accessHash = chat.access_hash;
        if (accessHash != 0) {
            TLRPC.TL_inputPeerChannel peer = new TLRPC.TL_inputPeerChannel();
            peer.channel_id = -dialogId;
            peer.access_hash = accessHash;
            return peer;
        }
        TLRPC.InputPeer in = via != 0 ? MessagesController.getInstance(account).getInputPeer(via) : null;
        if (in != null && !(in instanceof TLRPC.TL_inputPeerEmpty)) {
            TLRPC.TL_inputPeerChannelFromMessage peer = new TLRPC.TL_inputPeerChannelFromMessage();
            peer.peer = in;
            peer.msg_id = viaMsg;
            peer.channel_id = -dialogId;
            return peer;
        }
        return null;
    }

    private static FeedTelemetry.Outbox outbox(String owner) {
        if (outboxes.get(owner) == null) outboxes.put(owner, new FeedTelemetry.Outbox(new Env(owner), 1000, 2000));
        return outboxes.get(owner);
    }

    private static final class Env implements FeedTelemetry.Outbox.Env {
        private final String owner;

        Env(String owner) { this.owner = owner; }

        private static SharedPreferences prefs() { return ApplicationLoader.applicationContext.getSharedPreferences("feed_events", Context.MODE_PRIVATE); }

        @Override public void post(Runnable r, long delayMs) { queue.postRunnable(r, delayMs); }
        @Override public void cancel(Runnable r) { queue.cancelRunnable(r); }
        @Override public int wallSeconds() { // the age on the events' own clock: the user's slot's, else the selected one's
            int account = UserConfig.selectedAccount;
            for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) if (owner.equals(owner(a))) account = a;
            return now(account);
        }
        @Override public String load() { return prefs().getString("outbox" + owner, ""); }
        @Override public void save(String data) { prefs().edit().putString("outbox" + owner, data).apply(); }

        @Override public Runnable send(FeedTelemetry.Event feedback, FeedTelemetry.Outbox.Done done) {
            int account = -1; // the slot the user is signed in to now (none: kept, up to the hour)
            for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) if (owner.equals(owner(a))) account = a;
            if (account < 0) {
                queue.postRunnable(() -> done.done(FeedTelemetry.Outbox.RETRY), 0);
                return null;
            }
            TLRPC.InputPeer peer = peer(account, feedback.dialogId, feedback.accessHash, feedback.via, feedback.viaMsg);
            if (peer == null || !feedback.isFeedback()) {
                queue.postRunnable(() -> done.done(FeedTelemetry.Outbox.REFUSED), 0);
                return null;
            }
            final TLObject request;
            if (FeedTelemetry.Event.LIKE.equals(feedback.action)) {
                TL_feed.TL_feed_likePost like = new TL_feed.TL_feed_likePost();
                like.peer = peer;
                like.msg_id = feedback.msgId;
                request = like;
            } else {
                TL_feed.TL_feed_dislikePost dislike = new TL_feed.TL_feed_dislikePost();
                dislike.peer = peer;
                dislike.msg_id = feedback.msgId;
                request = dislike;
            }
            // The user check and the send on the UI thread, where logouts run; the outbox's timeout cancels it.
            int slot = account;
            int[] token = {0};
            AndroidUtilities.runOnUIThread(() -> {
                token[0] = sendAs(owner, slot, request, (response, error) -> {
                    int result = FeedTelemetry.Outbox.classify(error != null ? error.text : null, error != null ? error.code : 0, response instanceof TLRPC.TL_boolTrue);
                    queue.postRunnable(() -> done.done(result), 0);
                });
                if (token[0] == 0) queue.postRunnable(() -> done.done(FeedTelemetry.Outbox.RETRY), 0); // signed out meanwhile
            });
            return () -> AndroidUtilities.runOnUIThread(() -> {
                if (token[0] != 0) cancelSent(slot, token[0]);
            });
        }
    }
}

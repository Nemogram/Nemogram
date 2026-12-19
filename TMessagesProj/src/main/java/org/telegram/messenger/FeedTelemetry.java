package org.telegram.messenger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Random;

/**
 * Local view state and delivery of explicit News feedback.
 */
public final class FeedTelemetry {

    public interface Clock { long now(); }

    /** A feed slate: the answer's id (null if it had none), the item's 1-based rank in it, the post's role. */
    public static final class Attribution {
        public final Long id;
        public final int rank;
        public final String role;

        public Attribution(Long id, int rank, String role) {
            this.id = id;
            this.rank = rank;
            this.role = role;
        }

        public Attribution with(String role) { return new Attribution(id, rank, role); }
        @Override public String toString() { return (id == null ? "-" : id.toString()) + "#" + rank + " " + (role == null ? "-" : role); }
        @Override public boolean equals(Object o) { return o instanceof Attribution && o.toString().equals(toString()); }
        @Override public int hashCode() { return toString().hashCode(); }
    }

    /**
     * A recommended post's channel opened from the feed, at `since`: the post (its ids, or its album by grouped id) is
     * `opened`, the rest `neighbour`.
     */
    public static final class Visit {
        public final Attribution rec;
        public final long groupId, since;
        private final int[] ids;

        public Visit(Attribution rec, int[] ids, long groupId, long since) {
            this.rec = rec;
            this.ids = ids;
            this.groupId = groupId;
            this.since = since;
        }

        public Attribution of(int msgId, long groupId) {
            boolean opened = groupId != 0 && groupId == this.groupId;
            for (int id : ids) opened |= id == msgId;
            return rec.with(opened ? "opened" : "neighbour");
        }
    }

    /**
     * The latest chat screen per account (a thread's is not one): a feed visit goes on only while its screen is the latest,
     * so another chat opened from it ends the visit and Back does not resume it (reads.md §2).
     */
    public static final class Screens {
        private final HashMap<Integer, Object> latest = new HashMap<>();

        public void open(int account, Object screen) { latest.put(account, screen); }
        public void close(int account, Object screen) { if (latest.get(account) == screen) latest.remove(account); }
        public boolean isLatest(int account, Object screen) { return latest.get(account) == screen; }
    }

    /**
     * A tapped link's action: "iv" (open_iv) for a page Browser.openUrl tries as Instant View (Telegraph, telegram.org's
     * FAQ, privacy and blog); else open_link's kind, in_app for a mention or a Telegram link (`telegram`), external for
     * another web page; null if it opens no page.
     */
    public static String linkKind(String url, boolean telegram) {
        if (url == null) return null;
        String scheme = url.indexOf(':') > 0 ? url.substring(0, url.indexOf(':')).toLowerCase() : "", lower = url.toLowerCase();
        if (url.startsWith("@") || scheme.equals("tg")) return "in_app";
        if (!scheme.equals("http") && !scheme.equals("https") && !scheme.equals("tonsite")) return null;
        String host = lower.substring(scheme.length() + 1).replaceFirst("^//", "").split("[/?#:]", 2)[0];
        if (host.equals("telegra.ph") || host.equals("te.legra.ph") || host.equals("graph.org") || host.equals("telegram.org") && lower.matches(".*telegram\\.org/(faq|privacy|blog).*")) return "iv";
        return telegram ? "in_app" : "external";
    }

    /** reads.md §2, an album is one post under its lowest id: `ids[key]` becomes the lowest of the ids seen, in any order. */
    public static void keepLowest(HashMap<String, Integer> ids, String key, int id) {
        Integer known = ids.get(key);
        if (known == null || id < known) ids.put(key, id);
    }

    /**
     * An album's extent from its cells laid out (a row past the list's edge is not): they span top..bottom, their photos
     * photoTop..photoBottom over the layout's rows first..last (`rows`: the row heights in any unit). The rows not laid
     * out extend the photos in proportion; a cell's extra (its paddings, the caption under the last row) counts once,
     * where that cell is laid out.
     */
    public static float[] albumBounds(float top, float bottom, float photoTop, float photoBottom, float[] rows, int first, int last) {
        float above = 0, shown = 0, below = 0;
        for (int y = 0; y < rows.length; y++) {
            if (y < first) above += rows[y];
            else if (y > last) below += rows[y];
            else shown += rows[y];
        }
        float scale = shown > 0 ? (photoBottom - photoTop) / shown : 0;
        return new float[] {Math.min(top, photoTop - above * scale), Math.max(bottom, photoBottom + below * scale)};
    }

    /**
     * reads.md §6, one rule outside channels: the surface a chat's reads and actions go with; `saved` carries actions only
     * (Saved has no reads).
     */
    public static String place(long dialogId, boolean broadcast, boolean comments, boolean bot, boolean saved) {
        if (saved) return "saved";
        if (dialogId > 0) return bot ? "bot" : "chat";
        return broadcast ? "channel" : comments ? "discussion" : "group";
    }

    /**
     * The channel post a message stands for, {channel's dialog id, post}: in a channel the post itself (a forward posted
     * there too); elsewhere only a forwarded channel post, its source (`fwdChannel`, `fwdPost`); null for a chat's own
     * message or a hidden source.
     */
    public static long[] source(boolean channel, long dialogId, int msgId, long fwdChannel, int fwdPost) {
        if (channel) return new long[] {dialogId, msgId};
        return fwdChannel != 0 && fwdPost != 0 ? new long[] {-fwdChannel, fwdPost} : null;
    }

    /**
     * A tap on a forward's header (its source channel's name), reads.md §5: open_channel of the source channel
     * (`fwdChannel`, its id), its post when known (else 0), the place's surface, no slate; as the message it was seen in
     * (`via`) when the source is not in memory. None in Saved.
     */
    public static Event forwardHeader(String surface, long dialogId, int msgId, long fwdChannel, int fwdPost, int now, long randomId) {
        if (surface.equals("saved")) return null;
        Event event = new Event(-fwdChannel, 0, fwdPost, "open_channel", null, surface, null, now, randomId);
        event.via = dialogId;
        event.viaMsg = msgId;
        return event;
    }

    /** No slate and no role, as toString prints them. */
    static final String NO_SLATE = "-#0 -";

    /**
     * A post in view: its part in the viewport from its top, its height as laid out now (a card, a cut text or the whole
     * post), the viewport's. A forward's `via`, `viaMsg` (its chat and its id there) name it when the source's access hash
     * is unknown (`inputPeerChannelFromMessage`).
     */
    public static final class Entry {
        public long via;
        public int viaMsg;
        final long dialogId, groupId;
        final int msgId;
        final float top, bottom, height, viewport;
        final Attribution attr;

        Entry(long dialogId, int msgId, long groupId, float top, float bottom, float height, float viewport, Attribution attr) {
            this.dialogId = dialogId;
            this.msgId = msgId;
            this.groupId = groupId;
            this.top = top;
            this.bottom = bottom;
            this.height = height;
            this.viewport = viewport;
            this.attr = attr;
        }

        // An album is one post whatever of it is loaded: its grouped id.
        String key() { return dialogId + ":" + (groupId != 0 ? "g" + groupId : msgId); }
    }

    /** The post's entry while half of it shows in the viewport, or half of the viewport for a post taller than it; else null. */
    public static Entry inView(long dialogId, int msgId, long groupId, float top, float bottom, float viewTop, float viewBottom, Attribution attr) {
        float viewport = viewBottom - viewTop, from = Math.max(top, viewTop), to = Math.min(bottom, viewBottom);
        if (viewport <= 0 || from >= to || to - from < Math.min(bottom - top, viewport) / 2) return null;
        return new Entry(dialogId, msgId, groupId, from - top, to - top, bottom - top, viewport, attr);
    }

    /** One read: times in ms, ratios in ‰; `via`, `viaMsg` as its entry's. */
    public static final class Metric {
        public long via;
        public int viaMsg;
        public final long dialogId, viewId;
        public final int msgId, inView, active, height, seen;
        public final Attribution attr;
        public final String surface;
        public int eventTime;

        Metric(long dialogId, int msgId, long viewId, int inView, int active, int height, int seen, Attribution attr, String surface) {
            this.dialogId = dialogId;
            this.msgId = msgId;
            this.viewId = viewId;
            this.inView = inView;
            this.active = active;
            this.height = height;
            this.seen = seen;
            this.attr = attr;
            this.surface = surface;
        }

        @Override public String toString() {
            return msgId + " " + inView + "/" + active + "ms " + height + "/" + seen + "\u2030 " + surface + " " + (attr != null ? attr : NO_SLATE);
        }
    }

    /**
     * One read (a phase) per post in view. It ends 300 ms out of view (back within them it goes on, the gap uncounted),
     * at the 5-minute cap (a post still in view starts its next one at once; with the user idle then, no input for 15 s,
     * it is parked instead: nothing more until the user's next input with the post in view, P8) or when the screen
     * stops being active (`setActive(false)`: the app left, the screen is covered, hidden or gone); a change of its
     * attribution (a visit's end, a new slate, News's layout as the role: P1) ends it and starts the next at once; active again, the
     * posts of the last update start new ones; nothing counts before the first `setActive(true)`. Under 300 ms in view is never sent,
     * over 5 minutes is sent as 5. Active time is the part with the user's own touch within 15 s; the screen becoming
     * active (opened, or back to it: `setActive(true)`) counts as one (reads.md §4). `tick()` every ~100 ms
     * ends the reads due.
     */
    public static final class Reads {
        public interface Sink { void add(Metric metric); }

        static final long GRACE = 300, MIN = 300, ACTIVE = 15_000, CAP = 300_000;
        private static final Random random = new Random();
        private final Clock clock;
        private final String surface;
        private final Sink sink;
        private final HashMap<String, Phase> phases = new HashMap<>();
        private List<Entry> visible = new ArrayList<>();
        private boolean active; // until the screen's first tick says so: its first frames may not be its settled layout
        private long lastActivity;

        public Reads(Clock clock, String surface, Sink sink) {
            this.clock = clock;
            this.surface = surface;
            this.sink = sink;
            lastActivity = clock.now();
        }

        private final class Phase {
            final Entry first;
            final long viewId = random.nextLong(), start;
            long total, activeTime, lastTick, graceStart; // lastTick < 0 in the grace
            boolean parked; // at the cap with the user idle (P8): sent, kept only to know its post is still in view
            final ArrayList<float[]> seenParts = new ArrayList<>(); // the parts kept, {top, bottom}: `seen` is their union
            float height, viewport;
            // The part shown since the last jump, from when, and the last frame's part.
            float partTop = Float.MAX_VALUE, partBottom, lastTop, lastBottom;
            long partStart;

            Phase(Entry entry, long now) {
                first = entry;
                start = lastTick = partStart = now;
                see(entry, now);
            }

            // A jump (a part not touching the last frame's: a layout moved the post, no scroll does) drops the part shown
            // before it if that showed under 300 ms.
            void see(Entry e, long now) {
                if (partBottom > 0 && (e.top > lastBottom || e.bottom < lastTop)) {
                    if (now - partStart >= MIN) seenParts.add(new float[] {partTop, partBottom});
                    partTop = Float.MAX_VALUE;
                    partBottom = 0;
                    partStart = now;
                }
                partTop = Math.min(partTop, lastTop = e.top);
                partBottom = Math.max(partBottom, lastBottom = e.bottom);
                height = e.height;
                viewport = e.viewport;
            }

            // lastActivity <= lastTick: userActivity() accrues before it moves.
            void accrue(long now) {
                if (lastTick < 0 || parked) return;
                total += now - lastTick;
                activeTime += Math.max(0, Math.min(now, lastActivity + ACTIVE) - lastTick);
                lastTick = now;
            }

            Metric metric() {
                if (total < MIN) return null;
                ArrayList<float[]> parts = new ArrayList<>(seenParts);
                parts.add(new float[] {partTop, partBottom});
                int seen = Math.round(union(parts, height) / height * 1000);
                Metric m = new Metric(first.dialogId, first.msgId, viewId, (int) Math.min(total, CAP), (int) Math.min(activeTime, CAP),
                    Math.round(height / viewport * 1000), seen, first.attr, surface);
                m.via = first.via;
                m.viaMsg = first.viaMsg;
                return m;
            }
        }

        /** The length of the union of `parts` within 0..height. */
        static float union(List<float[]> parts, float height) {
            java.util.Collections.sort(parts, (a, b) -> Float.compare(a[0], b[0]));
            float total = 0, end = 0;
            for (float[] p : parts) {
                float top = Math.max(p[0], end), bottom = Math.min(p[1], height);
                if (bottom > top) total += bottom - top;
                end = Math.max(end, bottom);
            }
            return total;
        }

        /** No read open: nothing for `tick` to end. */
        public boolean idle() { return phases.isEmpty(); }

        public void update(List<Entry> entries) {
            visible = entries;
            if (!active) return;
            long now = clock.now();
            HashSet<String> keys = new HashSet<>();
            for (Entry e : entries) keys.add(e.key());
            for (Phase p : phases.values()) {
                if (p.lastTick >= 0 && !keys.contains(p.first.key())) {
                    p.accrue(now);
                    p.lastTick = -1;
                    p.graceStart = now;
                }
            }
            for (Entry e : entries) {
                Phase p = phases.get(e.key());
                if (p != null && !java.util.Objects.equals(p.first.attr, e.attr)) {
                    end(p, now);
                    p = null;
                }
                if (p == null) {
                    phases.put(e.key(), new Phase(e, now));
                } else {
                    if (p.lastTick < 0) p.lastTick = now;
                    p.see(e, now);
                }
            }
        }

        public void userActivity() {
            long now = clock.now();
            for (Phase p : phases.values()) p.accrue(now);
            lastActivity = now;
            // A parked read resumes, as a new read, at the user's input while its post is in view.
            if (active) for (Entry e : visible) if (phases.get(e.key()) != null && phases.get(e.key()).parked) phases.put(e.key(), new Phase(e, now));
        }

        public void setActive(boolean value) {
            if (active == value) return;
            active = value;
            if (!value) {
                endAll();
                return;
            }
            lastActivity = clock.now(); // no read is open: nothing accrues before it moves
            update(visible);
        }

        public void tick() {
            long now = clock.now();
            for (Phase p : new ArrayList<>(phases.values())) {
                boolean capped = !p.parked && p.lastTick >= 0 && now - p.start >= CAP;
                if (capped || p.lastTick < 0 && now - p.graceStart >= GRACE) end(p, now);
                if (!capped) continue;
                // At the cap, with the user idle (no input in the last 15 s) the read is parked (P8); else the next goes on.
                for (Entry e : visible) {
                    if (!e.key().equals(p.first.key())) continue;
                    p.parked = now - lastActivity > ACTIVE;
                    p.lastTick = now;
                    phases.put(e.key(), p.parked ? p : new Phase(e, now));
                }
            }
        }

        public void endAll() {
            long now = clock.now();
            for (Phase p : new ArrayList<>(phases.values())) end(p, now);
        }

        private void end(Phase p, long now) {
            p.accrue(now);
            p.lastTick = -1;
            phases.remove(p.first.key());
            Metric m = p.parked ? null : p.metric(); // a parked read was sent at its cap
            if (m != null) sink.add(m);
        }
    }

    /** A double tap is one event: the same link again within a second of its first tap (News's rule, NewsActivity.onLink). */
    public static final class SameLink {
        private String url;
        private long at;

        public boolean repeat(String url, long now) {
            if (url != null && url.equals(this.url) && now - at < 1000) return true;
            this.url = url;
            at = now;
            return false;
        }
    }

    /**
     * A tap's action waits for what it opens, so a cancelled or refused open sends nothing: a chat's external link for the
     * browser's open of that URL, a forward's header for the screen opened with that very Bundle (`equals`: a URL by
     * value, a Bundle by identity, so another open of the channel is not it). One at a time: the next tap replaces it.
     */
    public static final class PendingLink {
        private Object key;
        private Runnable action;

        public void hold(Object key, Runnable action) {
            this.key = key;
            this.action = action;
        }

        public void opened(Object key) {
            Runnable action = this.action;
            if (action == null || !key.equals(this.key)) return;
            this.action = null;
            action.run();
        }

        /** The chat is left: a link cancelled at its "Open" dialog is not a later open of that URL elsewhere. A forward header's screen opens first and keeps its hold. */
        public void left() {
            if (key instanceof String) action = null;
        }
    }

    /**
     * An action timed until the user is back (reads.md §5: a link until back, the viewer until closed), on News or in a
     * visit's chat. Once its screen was covered or the app away, `tick` ends it with the time since the tap: at the screen
     * active again, or a media action's viewer closed. Never covered, it ends untimed: a touch on the screen 1 s or more
     * after the tap (not the tap, a double tap, a touch before a resolving link's spinner), the next action, the close.
     * An hour after the tap it ends with that hour (the outbox's age).
     */
    public static final class Timed {
        public interface Sink { void end(Event event, Integer duration); }
        static final long HOLD = 3_600_000;

        private final Clock clock;
        private final Sink sink;
        public Event event;
        public long start;
        private boolean media, seen, wasActive;
        private Object cover; // the top screen when the screen of the tap went away

        public Timed(Clock clock, Sink sink) {
            this.clock = clock;
            this.sink = sink;
        }

        /** `viewer`: the media viewer shows already. */
        public void begin(Event event, boolean media, boolean viewer) {
            end();
            this.event = event;
            start = clock.now();
            this.media = media;
            seen = media && viewer;
            cover = null;
            wasActive = true; // begun by a tap on the screen, so it is active now: a stale tick does not end it
        }

        /**
         * Every tick: `visible` nothing over the screen and the app in front; `active` visible and shown (News: its tab
         * selected); `viewer` the media viewer shows or the play goes on; `top` the app's top screen (by identity). Not
         * media, it ends at the screen back or at another screen replacing the one that covered it.
         */
        public void tick(boolean visible, boolean active, boolean viewer, Object top) {
            boolean due = event != null && clock.now() - start >= HOLD;
            if (event != null && (!visible || due)) seen = true;
            if (event != null && !visible && cover == null) cover = top;
            boolean moved = cover != null && top != cover;
            if (event != null && seen && (due || (media ? !viewer : active && !wasActive || moved))) end();
            wasActive = active;
        }

        /** The user's touch on the screen, down at `downTime`: ends an action never covered (not a play going on). */
        public void touch(long downTime) {
            if (event != null && !(media && seen) && downTime >= start + 1000) end();
        }

        public void end() {
            if (event == null) return;
            Event e = event;
            event = null;
            sink.end(e, seen ? (int) (clock.now() - start) : null);
        }

        /** The screen is gone: the user is not back, it ends untimed; media (a play) with its time so far. */
        public void close() {
            seen &= media;
            end();
        }
    }

    /** A local action or a post rating. Only ratings may leave the device. */
    public static final class Event {
        /** Only explicit feedback has its own request and can enter the persistent outbox. */
        public static final String LIKE = "feed.likePost", DISLIKE = "feed.dislikePost";
        public final long dialogId, accessHash, randomId;
        public final int msgId;
        public final String surface;
        public final Attribution attr;
        public String action, kind; // an Instant View that falls back to the browser becomes open_link(external)
        public Integer duration;
        public int eventTime;
        public long via; // a forward's chat and its id there, as an Entry's
        public int viaMsg;

        public Event(long dialogId, long accessHash, int msgId, String action, String kind, String surface, Attribution attr, int eventTime, long randomId) {
            this.dialogId = dialogId;
            this.accessHash = accessHash;
            this.msgId = msgId;
            this.action = action;
            this.kind = kind;
            this.surface = surface;
            this.attr = attr;
            this.eventTime = eventTime;
            this.randomId = randomId;
        }

        public boolean isFeedback() { return LIKE.equals(action) || DISLIKE.equals(action); }

        @Override public String toString() {
            return action + (kind != null ? "(" + kind + ")" : "") + " " + -dialogId + ":" + msgId + " " + surface
                + " " + (attr != null ? attr : NO_SLATE) + (duration != null ? " " + duration + "ms" : "");
        }

        String encode() {
            return dialogId + "\t" + accessHash + "\t" + msgId + "\t" + action + "\t" + kind + "\t" + surface + "\t" + (attr == null ? "null\t0\tnull" : attr.id + "\t" + attr.rank + "\t" + attr.role)
                + "\t" + duration + "\t" + eventTime + "\t" + randomId + "\t" + via + "\t" + viaMsg;
        }

        static Event decode(String line) {
            String[] f = line.split("\t");
            Long id = f[6].equals("null") ? null : Long.valueOf(f[6]);
            Event e = new Event(Long.parseLong(f[0]), Long.parseLong(f[1]), Integer.parseInt(f[2]), f[3], nul(f[4]), f[5],
                id == null && f[8].equals("null") ? null : new Attribution(id, Integer.parseInt(f[7]), nul(f[8])), Integer.parseInt(f[10]), Long.parseLong(f[11]));
            e.duration = f[9].equals("null") ? null : Integer.valueOf(f[9]);
            e.via = Long.parseLong(f[12]);
            e.viaMsg = Integer.parseInt(f[13]);
            return e;
        }

        private static String nul(String s) { return s.equals("null") ? null : s; }
    }

    /** Per-user retry queue for explicit feedback. Each rating is a separate request. */
    public static final class Outbox {
        /** A request's result; a value >= 0 is FLOOD_WAIT_X's X. NO_ANSWER: none within ANSWER_TIMEOUT. */
        public static final int ACCEPTED = -1, DENIED = -2, REFUSED = -3, RETRY = -4, NO_ANSWER = -5;
        static final int MAX_AGE = 3600;
        static final long ANSWER_TIMEOUT = 60_000;

        public interface Done { void done(int result); }

        /** The outbox's queue, clock, network and storage; every call and `done` on the queue. */
        public interface Env {
            void post(Runnable r, long delayMs);
            void cancel(Runnable r);
            int wallSeconds();
            /** Sends; returns what cancels the request (or null), run if no answer comes in time. */
            Runnable send(Event feedback, Done done);
            String load();
            void save(String data);
        }

        private final Env env;
        private final long sendDelay, retryDelay;
        private final ArrayList<Event> events = new ArrayList<>();
        private final HashMap<Long, Integer> refusals = new HashMap<>(); // per event refused alone
        private final Runnable flush = this::flush;
        private boolean loaded, sending, timer, cuttable; // cuttable: the timer is the backoff of events refused alone
        private int failures, generation;

        public Outbox(Env env, long sendDelay, long retryDelay) {
            this.env = env;
            this.sendDelay = sendDelay;
            this.retryDelay = retryDelay;
        }

        /** The answer to a request: `error` is null for a response, `accepted` its value. */
        public static int classify(String error, int code, boolean accepted) {
            if (error == null) return accepted ? ACCEPTED : REFUSED;
            if (error.equals("ACCESS_DENIED")) return DENIED;
            if (code == 420) {
                try {
                    return Math.max(0, Integer.parseInt(error.substring(error.lastIndexOf('_') + 1)));
                } catch (NumberFormatException ignore) {}
            }
            if (code < 0 || code >= 500 || error.contains("TIMEOUT") || error.equals("ENGINE_SWITCHED") || error.equals("TL_VERIFICATION_ERROR")) return RETRY;
            return REFUSED;
        }

        public void enqueue(Event event) {
            if (!event.isFeedback()) return;
            load();
            events.add(event);
            save();
            // Behind events refused alone the new one goes now, not after their backoff (but a flood wait).
            if (cuttable) {
                env.cancel(flush);
                timer = false;
                cuttable = false;
            }
            schedule(sendDelay);
        }

        public void resume() { schedule(0); }

        public int size() { return events.size(); }

        private void load() {
            if (loaded) return;
            loaded = true;
            boolean changed = false;
            for (String raw : env.load().split("\n")) {
                String line = raw.trim(); // the prefs XML keeps the indent after the last newline; no field is empty
                if (line.isEmpty()) continue;
                try {
                    // Older builds stored both completed events and in-progress actions prefixed with '~'.
                    if (line.startsWith("~")) {
                        changed = true;
                        continue;
                    }
                    Event e = Event.decode(line);
                    if (!e.isFeedback()) {
                        changed = true;
                        continue;
                    }
                    events.add(e);
                } catch (RuntimeException ignored) {
                    changed = true;
                }
            }
            if (changed) save();
        }

        private void save() {
            StringBuilder data = new StringBuilder();
            for (Event e : events) data.append(e.encode()).append('\n');
            env.save(data.toString());
        }

        private void schedule(long delay) {
            if (timer || sending) return;
            timer = true;
            env.post(flush, delay);
        }

        private void flush() {
            timer = cuttable = false;
            if (sending) return;
            load();
            int now = env.wallSeconds(), size = events.size();
            for (java.util.Iterator<Event> it = events.iterator(); it.hasNext(); ) {
                Event e = it.next();
                if (now - e.eventTime < MAX_AGE) continue;
                it.remove();
                refusals.remove(e.randomId);
            }
            if (events.size() < size) save();
            if (events.isEmpty()) return;
            // Prioritize new feedback over previously refused requests.
            Event next = events.get(0);
            for (Event event : events) {
                if (!refusals.containsKey(event.randomId)) {
                    next = event;
                    break;
                }
            }
            final Event feedback = next;
            sending = true;
            int sent = ++generation;
            Runnable cancel = env.send(feedback, result -> done(sent, feedback, result));
            env.post(() -> {
                if (sent == generation && sending && cancel != null) cancel.run();
                done(sent, feedback, NO_ANSWER);
            }, ANSWER_TIMEOUT);
        }

        private void done(int sent, Event feedback, int result) {
            if (sent != generation || !sending) return;
            sending = false;
            if (result == ACCEPTED || result == DENIED) {
                events.remove(feedback);
                refusals.remove(feedback.randomId);
                save();
                failures = 0;
                if (!events.isEmpty()) schedule(0);
                return;
            }
            if (result >= 0) {
                schedule(Math.max(result * 1000L, retryDelay));
                return;
            }
            if (result == REFUSED) {
                events.remove(feedback);
                Integer before = refusals.remove(feedback.randomId);
                int refused = before == null ? 1 : before + 1;
                if (refused < 3) {
                    events.add(feedback);
                    refusals.put(feedback.randomId, refused);
                }
                save();
                if (events.isEmpty()) return;
                for (Event other : events) {
                    if (!refusals.containsKey(other.randomId)) {
                        schedule(0); // the others go now
                        return;
                    }
                }
            }
            // A timeout is no answer, not a failure: an outage's timeouts do not grow the backoff past its end.
            if (result != NO_ANSWER) failures = Math.min(failures + 1, 8);
            cuttable = result == REFUSED;
            schedule(result == NO_ANSWER ? retryDelay : retryDelay << (failures - 1));
        }
    }

    /** Feedback requests to cancel on timeout or logout. */
    public static final class InFlight {
        private final ArrayList<int[]> requests = new ArrayList<>();

        public void add(int account, int token) { requests.add(new int[] {account, token}); }
        public void answered(int account, int token) { take(account, token); }

        /** A zero token selects every pending request for the account. */
        public List<int[]> take(int account, int token) {
            ArrayList<int[]> taken = new ArrayList<>();
            for (java.util.Iterator<int[]> it = requests.iterator(); it.hasNext(); ) {
                int[] request = it.next();
                if (request[0] != account || token != 0 && request[1] != token) continue;
                taken.add(request);
                it.remove();
            }
            return taken;
        }
    }
}

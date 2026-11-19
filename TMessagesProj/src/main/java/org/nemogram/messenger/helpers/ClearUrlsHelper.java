package org.nemogram.messenger.helpers;

import android.app.Activity;
import android.content.SharedPreferences;
import android.net.Uri;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;
import org.nemogram.messenger.NemoConfig;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLRPC;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ClearUrlsHelper {

    // merged ClearURLs + Brave + Firefox + AdGuard catalog
    public static final String RULES_URL = "https://raw.githubusercontent.com/antonio-orionus/url-sanitize/main/catalog/all-sources.json";

    private static final String RULES_FILE = "clear_urls_rules.json";
    private static final String PREFS_NAME = "clearurls";
    private static final String PREF_RULES_UPDATED = "rulesUpdated";
    private static final int MAX_RULES_SIZE = 10 * 1024 * 1024;
    private static final int MAX_REDIRECT_DEPTH = 4;
    private static final long AUTO_UPDATE_RETRY_DELAY = 60L * 60L * 1000L;

    private static final Object rulesetLock = new Object();
    private static Ruleset ruleset;
    private static long loadedFileStamp = -1;

    private static volatile boolean updating;
    private static long lastAutoUpdateAttempt;

    private static final Pattern URL_REGEX = Pattern.compile("(?i)(?:https?://|www\\.)[^\\s<>\"'`]+");

    // parameters missing from the upstream catalogs
    private static final String[] SUPPLEMENTAL_GLOBAL_RULES = {
            "(?:%3F)?sci",
    };

    public interface UpdateCallback {
        void onFinished(boolean success, int ruleCount, String error);
    }

    private ClearUrlsHelper() {
    }

    public static String clean(String url) {
        if (!NemoConfig.clearUrls) {
            return url;
        }
        return cleanInternal(url, 0);
    }

    public static void preload() {
        if (!NemoConfig.clearUrls) {
            return;
        }
        Utilities.globalQueue.postRunnable(ClearUrlsHelper::getRuleset);
    }

    public static Uri cleanUri(Uri uri) {
        if (uri == null) {
            return null;
        }
        String original = uri.toString();
        String cleaned = clean(original);
        if (TextUtils.equals(original, cleaned)) {
            return uri;
        }
        try {
            return Uri.parse(cleaned);
        } catch (Throwable t) {
            FileLog.e(t);
            return uri;
        }
    }

    public static CleanedText cleanText(String text) {
        if (text == null || text.isEmpty() || !NemoConfig.clearUrls) {
            return null;
        }
        Matcher matcher = URL_REGEX.matcher(text);
        StringBuilder out = null;
        ArrayList<Edit> edits = new ArrayList<>();
        int lastEnd = 0;
        while (matcher.find()) {
            int start = matcher.start();
            int end = matcher.end();
            int trailing = 0;
            while (end - trailing > start) {
                char c = text.charAt(end - trailing - 1);
                if (c == '.' || c == ',' || c == ';' || c == ':' || c == '!' || c == '?'
                        || c == ')' || c == ']' || c == '}' || c == '>' || c == '*' || c == '~') {
                    trailing++;
                } else {
                    break;
                }
            }
            String url = text.substring(start, end - trailing);
            String cleaned = cleanInternal(url, 0);
            if (!TextUtils.equals(url, cleaned)) {
                if (out == null) {
                    out = new StringBuilder(text.length() + 32);
                }
                out.append(text, lastEnd, start);
                out.append(cleaned);
                out.append(text, end - trailing, end);
                edits.add(new Edit(start, url.length(), cleaned.length()));
                lastEnd = end;
            }
        }
        if (edits.isEmpty()) {
            return null;
        }
        if (out == null) {
            return null;
        }
        out.append(text, lastEnd, text.length());
        return new CleanedText(out.toString(), edits);
    }

    // keep message entities aligned after url edits
    public static ArrayList<TLRPC.MessageEntity> adjustEntities(ArrayList<TLRPC.MessageEntity> entities, List<Edit> edits) {
        if (entities == null || entities.isEmpty() || edits == null || edits.isEmpty()) {
            return entities;
        }
        ArrayList<Edit> sorted = new ArrayList<>(edits);
        Collections.sort(sorted, (a, b) -> Integer.compare(a.start, b.start));
        ArrayList<TLRPC.MessageEntity> result = new ArrayList<>(entities.size());
        for (TLRPC.MessageEntity entity : entities) {
            if (entity == null) {
                continue;
            }
            final int oldStart = entity.offset;
            final int oldEnd = entity.offset + entity.length;
            final int newStart = mapOffset(sorted, oldStart);
            final int newEnd = mapOffset(sorted, oldEnd);
            entity.offset = newStart;
            entity.length = Math.max(0, newEnd - newStart);
            if (!TextUtils.isEmpty(entity.url)) {
                entity.url = cleanInternal(entity.url, 0);
            }
            if (entity.length > 0) {
                result.add(entity);
            }
        }
        return result;
    }

    private static int mapOffset(List<Edit> edits, int position) {
        int delta = 0;
        for (Edit edit : edits) {
            int editEnd = edit.start + edit.oldLength;
            if (position <= edit.start) {
                break;
            }
            if (position <= editEnd) {
                return edit.start + delta + Math.min(position - edit.start, edit.newLength);
            }
            delta += edit.newLength - edit.oldLength;
        }
        return position + delta;
    }

    private static String cleanInternal(String url, int depth) {
        if (url == null || depth > MAX_REDIRECT_DEPTH) {
            return url;
        }
        String value = url.trim();
        if (!isHttpUrl(value)) {
            return url;
        }
        String lower = value.toLowerCase(Locale.US);
        if (lower.startsWith("www.")) {
            String cleaned = cleanInternal("http://" + value, depth);
            return cleaned.startsWith("http://") ? cleaned.substring(7) : cleaned;
        }
        String host = extractHost(value);
        if (host != null && isExcludedDomain(host)) {
            return url;
        }
        String matchValue = value;
        int schemeEnd = value.indexOf("://");
        if (schemeEnd > 0) {
            matchValue = value.substring(0, schemeEnd).toLowerCase(Locale.US) + value.substring(schemeEnd);
        }

        Ruleset current = getRuleset();
        if (matchesAny(current.keepPatterns, matchValue)) {
            return url;
        }
        List<Provider> matching = new ArrayList<>();
        for (Provider provider : current.providers) {
            if (provider.urlPattern.matcher(matchValue).find() && !matchesAny(provider.exceptions, matchValue)) {
                matching.add(provider);
            }
        }
        if (matching.isEmpty()) {
            return url;
        }

        if (NemoConfig.clearUrlsUnwrapRedirects) {
            for (Provider provider : matching) {
                for (Pattern redirection : provider.redirections) {
                    Matcher matcher = redirection.matcher(matchValue);
                    if (!matcher.find() || matcher.groupCount() < 1) {
                        continue;
                    }
                    String inner = matcher.group(1);
                    if (TextUtils.isEmpty(inner)) {
                        continue;
                    }
                    inner = Uri.decode(inner);
                    if (!isHttpUrl(inner)) {
                        continue;
                    }
                    return cleanInternal(inner, depth + 1);
                }
            }
        }

        boolean stripAll = false;
        List<ParamRule> parameterRules = new ArrayList<>();
        List<Pattern> rawRules = new ArrayList<>();
        for (Provider provider : matching) {
            if (provider.completeProvider) {
                stripAll = true;
                continue;
            }
            parameterRules.addAll(provider.rules);
            rawRules.addAll(provider.rawRules);
        }

        String result = stripQueryParameters(value, stripAll, parameterRules);
        for (Pattern rawRule : rawRules) {
            try {
                result = rawRule.matcher(result).replaceAll("");
            } catch (Throwable t) {
                FileLog.e(t);
            }
        }
        return tidy(result);
    }

    private static String stripQueryParameters(String url, boolean stripAll, List<ParamRule> rules) {
        int hash = url.indexOf('#');
        String fragment = hash >= 0 ? url.substring(hash) : "";
        String withoutFragment = hash >= 0 ? url.substring(0, hash) : url;
        int question = withoutFragment.indexOf('?');
        if (question < 0) {
            return url;
        }
        String base = withoutFragment.substring(0, question);
        String query = withoutFragment.substring(question + 1);
        if (query.isEmpty()) {
            return url;
        }
        StringBuilder kept = new StringBuilder(query.length());
        for (String part : query.split("&", -1)) {
            if (part.isEmpty()) {
                continue;
            }
            int equals = part.indexOf('=');
            String rawName = equals >= 0 ? part.substring(0, equals) : part;
            String name;
            try {
                name = Uri.decode(rawName);
            } catch (Throwable t) {
                name = rawName;
            }
            if (stripAll || isTrackingParameter(rawName, name, rules)) {
                continue;
            }
            if (kept.length() > 0) {
                kept.append('&');
            }
            kept.append(part);
        }
        return base + (kept.length() > 0 ? "?" + kept : "") + fragment;
    }

    private static boolean isTrackingParameter(String rawName, String name, List<ParamRule> rules) {
        for (ParamRule rule : rules) {
            if (matchesParameter(rule, "&" + name) || matchesParameter(rule, "?" + name)) {
                return true;
            }
            if (!rawName.equals(name)
                    && (matchesParameter(rule, "&" + rawName) || matchesParameter(rule, "?" + rawName))) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesParameter(ParamRule rule, String probe) {
        Matcher matcher = rule.pattern.matcher(probe);
        return matcher.find() && matcher.start() <= 1 && (rule.prefix || matcher.end() == probe.length());
    }

    private static String tidy(String url) {
        String result = url;
        while (true) {
            String next = result.replace("?&", "?").replace("&&", "&");
            if (next.endsWith("?") || next.endsWith("&")) {
                next = next.substring(0, next.length() - 1);
            }
            if (next.equals(result)) {
                return result;
            }
            result = next;
        }
    }

    private static boolean isHttpUrl(String url) {
        if (TextUtils.isEmpty(url)) {
            return false;
        }
        String lower = url.toLowerCase(Locale.US);
        return lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("www.");
    }

    private static String extractHost(String url) {
        try {
            String value = url;
            if (value.toLowerCase(Locale.US).startsWith("www.")) {
                value = "http://" + value;
            }
            Uri uri = Uri.parse(value);
            String host = uri.getHost();
            if (host == null) {
                host = Uri.parse("http://" + value).getHost();
            }
            return host != null ? host.toLowerCase(Locale.US) : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static boolean isExcludedDomain(String host) {
        for (String domain : NemoConfig.getClearUrlsExcludedDomainsSet()) {
            String normalized = domain.toLowerCase(Locale.US);
            if (host.equals(normalized) || host.endsWith("." + normalized)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesAny(List<Pattern> patterns, String value) {
        for (Pattern pattern : patterns) {
            if (pattern.matcher(value).find()) {
                return true;
            }
        }
        return false;
    }

    private static Ruleset getRuleset() {
        synchronized (rulesetLock) {
            File file = rulesFile();
            long stamp = file.exists() ? file.lastModified() : -1;
            if (ruleset != null && stamp == loadedFileStamp) {
                return ruleset;
            }
            Ruleset parsed = file.exists() ? parseRules(file) : null;
            if (parsed == null) {
                parsed = createEmptyRuleset();
            }
            ruleset = parsed;
            loadedFileStamp = stamp;
            return ruleset;
        }
    }

    private static Ruleset createEmptyRuleset() {
        ArrayList<Provider> providers = new ArrayList<>();
        providers.add(createSupplementalProvider(new PatternCache()));
        return new Ruleset(providers, Collections.emptyList());
    }

    private static Provider createSupplementalProvider(PatternCache cache) {
        Provider provider = new Provider();
        provider.urlPattern = cache.compile(".*", 0);
        for (String rule : SUPPLEMENTAL_GLOBAL_RULES) {
            ParamRule parameter = compileParameterRule(rule, cache);
            if (parameter != null) {
                provider.rules.add(parameter);
            }
        }
        return provider;
    }

    private static Ruleset parseRules(File file) {
        FileInputStream input = null;
        try {
            input = new FileInputStream(file);
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int read;
            while ((read = input.read(chunk)) != -1) {
                buffer.write(chunk, 0, read);
                if (buffer.size() > MAX_RULES_SIZE) {
                    return null;
                }
            }
            JSONObject root = new JSONObject(new String(buffer.toByteArray(), StandardCharsets.UTF_8));
            JSONArray rulesJson = root.optJSONArray("rules");
            return rulesJson != null ? parseCatalogRules(rulesJson) : null;
        } catch (Throwable t) {
            FileLog.e(t);
            return null;
        } finally {
            try {
                if (input != null) {
                    input.close();
                }
            } catch (Throwable ignore) {
            }
        }
    }

    private static Ruleset parseCatalogRules(JSONArray rulesJson) {
        PatternCache cache = new PatternCache();
        Map<String, Provider> providersByPattern = new HashMap<>();
        ArrayList<Pattern> keepPatterns = new ArrayList<>();
        for (int i = 0; i < rulesJson.length(); i++) {
            JSONObject json = rulesJson.optJSONObject(i);
            if (json == null) {
                continue;
            }
            String kind = json.optString("kind", "");
            String urlPatternSource = json.optString("urlPattern", "");
            if (TextUtils.isEmpty(urlPatternSource)) {
                urlPatternSource = ".*";
            }
            JSONArray exceptionsJson = json.optJSONArray("exceptions");
            if ("keep-param".equals(kind)) {
                Pattern keep = cache.compile(urlPatternSource, Pattern.CASE_INSENSITIVE);
                if (keep != null) {
                    keepPatterns.add(keep);
                }
                continue;
            }
            Provider provider = getOrCreateProvider(providersByPattern, urlPatternSource, exceptionsJson, cache);
            if (provider == null) {
                continue;
            }
            switch (kind) {
                case "strip-param": {
                    ParamRule parameter = compileParameterRule(json.optString("paramPattern", ""), cache);
                    if (parameter != null) {
                        provider.rules.add(parameter);
                    }
                    break;
                }
                case "raw-replace": {
                    Pattern raw = cache.compile(json.optString("pattern", ""), 0);
                    if (raw != null) {
                        provider.rawRules.add(raw);
                    }
                    break;
                }
                case "unwrap-redirect": {
                    Pattern redirect = cache.compile(json.optString("pattern", ""), Pattern.CASE_INSENSITIVE);
                    if (redirect != null) {
                        provider.redirections.add(redirect);
                    }
                    break;
                }
                case "block-domain": {
                    provider.completeProvider = true;
                    break;
                }
                default:
                    break;
            }
        }
        ArrayList<Provider> providers = new ArrayList<>(providersByPattern.values());
        providers.add(createSupplementalProvider(cache));
        return new Ruleset(providers, keepPatterns);
    }

    private static Provider getOrCreateProvider(Map<String, Provider> providers, String urlPatternSource, JSONArray exceptionsJson, PatternCache cache) {
        String key = urlPatternSource + "\u0000" + (exceptionsJson == null ? "" : exceptionsJson.toString());
        Provider provider = providers.get(key);
        if (provider != null) {
            return provider;
        }
        provider = new Provider();
        provider.urlPattern = cache.compile(urlPatternSource, Pattern.CASE_INSENSITIVE);
        if (provider.urlPattern == null) {
            return null;
        }
        addPatterns(exceptionsJson, provider.exceptions, cache);
        providers.put(key, provider);
        return provider;
    }

    private static void addPatterns(JSONArray array, List<Pattern> target, PatternCache cache) {
        if (array == null) {
            return;
        }
        for (int i = 0; i < array.length(); i++) {
            Pattern pattern = cache.compile(array.optString(i, ""), Pattern.CASE_INSENSITIVE);
            if (pattern != null) {
                target.add(pattern);
            }
        }
    }

    private static ParamRule compileParameterRule(String source, PatternCache cache) {
        if (TextUtils.isEmpty(source)) {
            return null;
        }
        String pattern = source;
        boolean prefix = false;
        if (pattern.startsWith("^")) {
            prefix = true;
            pattern = pattern.substring(1);
        }
        if (pattern.endsWith("$") && !pattern.endsWith("\\$")) {
            prefix = false;
            pattern = pattern.substring(0, pattern.length() - 1);
        }
        Pattern compiled = cache.compile(pattern, Pattern.CASE_INSENSITIVE);
        return compiled != null ? new ParamRule(compiled, prefix) : null;
    }

    private static File rulesFile() {
        return new File(ApplicationLoader.getFilesDirFixed(), RULES_FILE);
    }

    public static long getRulesUpdatedAt() {
        return prefs().getLong(PREF_RULES_UPDATED, 0);
    }

    public static boolean hasDownloadedRules() {
        return rulesFile().exists() && rulesFile().length() > 0;
    }

    public static boolean shouldAutoUpdate() {
        if (!NemoConfig.clearUrls) {
            return false;
        }
        long now = System.currentTimeMillis();
        if (now - lastAutoUpdateAttempt < AUTO_UPDATE_RETRY_DELAY) {
            return false;
        }
        long updatedAt = getRulesUpdatedAt();
        if (updatedAt <= 0) {
            return true;
        }
        int intervalHours = NemoConfig.clearUrlsUpdateIntervalHours;
        return intervalHours > 0 && now - updatedAt > intervalHours * 60L * 60L * 1000L;
    }

    public static void updateRules(UpdateCallback callback) {
        if (updating) {
            if (callback != null) {
                AndroidUtilities.runOnUIThread(() -> callback.onFinished(false, 0, "already updating"));
            }
            return;
        }
        updating = true;
        lastAutoUpdateAttempt = System.currentTimeMillis();
        Utilities.globalQueue.postRunnable(() -> {
            boolean success = false;
            int ruleCount = 0;
            String error = null;
            try {
                String json = downloadRules();
                JSONObject root = new JSONObject(json);
                JSONArray rulesJson = root.optJSONArray("rules");
                if (rulesJson == null || rulesJson.length() == 0) {
                    throw new IllegalStateException("no rules in catalog");
                }
                ruleCount = rulesJson.length();
                File target = rulesFile();
                File temp = new File(target.getAbsolutePath() + ".tmp");
                try (FileOutputStream output = new FileOutputStream(temp)) {
                    output.write(json.getBytes(StandardCharsets.UTF_8));
                    output.flush();
                }
                if (!temp.renameTo(target)) {
                    if (target.exists() && !target.delete()) {
                        throw new IllegalStateException("could not replace rules file");
                    }
                    if (!temp.renameTo(target)) {
                        throw new IllegalStateException("could not write rules file");
                    }
                }
                prefs().edit().putLong(PREF_RULES_UPDATED, System.currentTimeMillis()).apply();
                synchronized (rulesetLock) {
                    ruleset = null;
                    loadedFileStamp = -1;
                }
                success = true;
            } catch (Throwable t) {
                error = t.getMessage();
                FileLog.e(t);
            } finally {
                updating = false;
            }
            final boolean finalSuccess = success;
            final int finalRuleCount = ruleCount;
            final String finalError = error;
            AndroidUtilities.runOnUIThread(() -> {
                if (callback != null) {
                    callback.onFinished(finalSuccess, finalRuleCount, finalError);
                }
            });
        });
    }

    private static String downloadRules() throws Exception {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(RULES_URL);
            connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(30000);
            connection.setRequestMethod("GET");
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("User-Agent", "Nemogram-ClearURLs");
            int code = connection.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                throw new IllegalStateException("HTTP " + code);
            }
            try (InputStream input = connection.getInputStream()) {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                byte[] chunk = new byte[8192];
                int read;
                while ((read = input.read(chunk)) != -1) {
                    buffer.write(chunk, 0, read);
                    if (buffer.size() > MAX_RULES_SIZE) {
                        throw new IllegalStateException("rules are too large");
                    }
                }
                return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
            }
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS_NAME, Activity.MODE_PRIVATE);
    }

    private static final class PatternCache {
        private final HashMap<String, Pattern> cache = new HashMap<>();

        Pattern compile(String source, int flags) {
            if (TextUtils.isEmpty(source)) {
                return null;
            }
            String key = flags + "\u0000" + source;
            if (cache.containsKey(key)) {
                return cache.get(key);
            }
            Pattern pattern;
            try {
                pattern = Pattern.compile(source, flags);
            } catch (Throwable t) {
                pattern = null;
            }
            cache.put(key, pattern);
            return pattern;
        }
    }

    private static final class ParamRule {
        final Pattern pattern;
        final boolean prefix;

        ParamRule(Pattern pattern, boolean prefix) {
            this.pattern = pattern;
            this.prefix = prefix;
        }
    }

    private static final class Provider {
        Pattern urlPattern;
        boolean completeProvider;
        final List<ParamRule> rules = new ArrayList<>();
        final List<Pattern> rawRules = new ArrayList<>();
        final List<Pattern> exceptions = new ArrayList<>();
        final List<Pattern> redirections = new ArrayList<>();
    }

    private static final class Ruleset {
        final List<Provider> providers;
        final List<Pattern> keepPatterns;

        Ruleset(List<Provider> providers, List<Pattern> keepPatterns) {
            this.providers = providers;
            this.keepPatterns = keepPatterns;
        }
    }

    public static final class Edit {
        public final int start;
        public final int oldLength;
        public final int newLength;

        public Edit(int start, int oldLength, int newLength) {
            this.start = start;
            this.oldLength = oldLength;
            this.newLength = newLength;
        }
    }

    public static final class CleanedText {
        public final String text;
        public final ArrayList<Edit> edits;

        public CleanedText(String text, ArrayList<Edit> edits) {
            this.text = text;
            this.edits = edits;
        }
    }
}

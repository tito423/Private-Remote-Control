package app.privateserver.mobile;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.LocaleList;
import app.privateserver.mobile.StreamStats.Corner;
import app.privateserver.mobile.StreamStats.Item;
import app.privateserver.mobile.StreamStats.Mode;
import app.privateserver.mobile.StreamStats.Options;
import app.privateserver.mobile.StreamStats.Size;
import app.privateserver.mobile.StreamStats.Style;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/** Phone-side preferences for language, theme and connection behaviour. */
final class AppSettings {
    static final String DARK = "dark", LIGHT = "light", SYSTEM = "system";
    static final String ARABIC = "ar", ENGLISH = "en";
    static final String LANGUAGE = "language";
    private static final Locale ARABIC_LOCALE = Locale.forLanguageTag("ar-u-nu-latn");
    private static final String PREFS = "app-settings";
    private static Context app;

    private AppSettings() {}

    static void init(Context context) { if (app == null && context != null) app = context.getApplicationContext(); }

    static SharedPreferences prefs() { return app.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    static final class Laptop {
        final String name, address;

        Laptop(String name, String address) {
            this.name = name;
            this.address = address;
        }
    }

    static String laptopAddress(String value) {
        try {
            URI uri = new URI(value.trim());
            int port = uri.getPort();
            String path = uri.getRawPath();
            if ("https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null &&
                uri.getUserInfo() == null && uri.getRawQuery() == null && uri.getRawFragment() == null &&
                (path == null || path.isEmpty() || path.equals("/")) &&
                (port == -1 || port > 0 && port <= 65535) && !uri.getRawAuthority().endsWith(":")) {
                String address = "https://" + uri.getHost().toLowerCase(Locale.ROOT) + ":" + (port == -1 ? 10000 : port);
                return new Remote(address).base;
            }
        } catch (Exception invalid) { }
        throw new AppError.InvalidInput(R.string.invalid_tailscale_address);
    }

    static synchronized void migrateLaptops(String legacyAddress) {
        if (prefs().contains("laptops")) return;
        List<Laptop> entries = new ArrayList<>();
        String address = "";
        if (!legacyAddress.isEmpty()) {
            try {
                address = laptopAddress(legacyAddress);
                entries.add(new Laptop("لابي", address));
            } catch (AppError.InvalidInput invalid) { }
        }
        saveLaptops(entries, address);
    }

    static synchronized List<Laptop> laptops() {
        List<Laptop> entries = new ArrayList<>();
        try {
            JSONArray list = new JSONArray(prefs().getString("laptops", "[]"));
            for (int i = 0; i < list.length(); i++) {
                JSONObject item = list.getJSONObject(i);
                entries.add(new Laptop(item.getString("name"), item.getString("address")));
            }
        } catch (Exception invalid) { }
        return entries;
    }

    static String currentLaptop() { return prefs().getString("current-laptop", ""); }

    static Laptop laptop(String address) {
        for (Laptop entry : laptops()) if (entry.address.equals(address)) return entry;
        return null;
    }

    static synchronized void selectLaptop(String address) {
        if (laptop(address) != null) prefs().edit().putString("current-laptop", address).apply();
    }

    static synchronized void saveLaptop(String previous, String name, String address, boolean select) {
        List<Laptop> entries = laptops();
        int index = -1;
        for (int i = 0; i < entries.size(); i++) {
            String saved = entries.get(i).address;
            if (saved.equals(previous)) index = i;
            else if (saved.equals(address)) throw new AppError.InvalidInput(R.string.laptop_duplicate_address);
        }
        Laptop entry = new Laptop(name, address);
        if (index < 0) entries.add(entry);
        else entries.set(index, entry);
        String current = currentLaptop();
        saveLaptops(entries, select || current.equals(previous) ? address : current);
    }

    static synchronized void removeLaptop(String address) {
        List<Laptop> entries = laptops();
        entries.removeIf(entry -> entry.address.equals(address));
        String current = currentLaptop();
        if (current.equals(address)) current = entries.isEmpty() ? "" : entries.get(0).address;
        saveLaptops(entries, current);
    }

    private static void saveLaptops(List<Laptop> entries, String current) {
        JSONArray list = new JSONArray();
        for (Laptop entry : entries) list.put(Remote.object("name", entry.name, "address", entry.address));
        prefs().edit().putString("laptops", list.toString()).putString("current-laptop", current).apply();
    }

    static String language() { return app == null ? SYSTEM : prefs().getString(LANGUAGE, SYSTEM); }
    static void language(String value) { prefs().edit().putString(LANGUAGE, value).apply(); }

    static Locale appLocale() {
        String selected = language();
        if (ARABIC.equals(selected)) return ARABIC_LOCALE;
        if (ENGLISH.equals(selected)) return Locale.ENGLISH;
        LocaleList system = Resources.getSystem().getConfiguration().getLocales();
        for (int index = 0; index < system.size(); index++) {
            String supported = system.get(index).getLanguage();
            if (ARABIC.equals(supported)) return ARABIC_LOCALE;
            if (ENGLISH.equals(supported)) return Locale.ENGLISH;
        }
        return ARABIC_LOCALE;
    }

    static Context localizedContext(Context base) {
        init(base);
        return withLocale(base, appLocale());
    }

    static Context withLocale(Context base, String language) {
        return withLocale(base, ENGLISH.equals(language) ? Locale.ENGLISH : ARABIC_LOCALE);
    }

    private static Context withLocale(Context base, Locale locale) {
        Configuration override = new Configuration();
        override.setLocale(locale);
        return base.createConfigurationContext(override);
    }

    static String theme() { return app == null ? DARK : prefs().getString("theme", DARK); }
    static void theme(String value) { prefs().edit().putString("theme", value).apply(); }

    static String laptopTheme(String address) {
        if (app == null || address == null || address.isEmpty()) return "";
        return prefs().getString("laptop-theme:" + address, "");
    }

    static void laptopTheme(String address, String mode) {
        if (app == null || address == null || address.isEmpty()) return;
        String clean = "dark".equals(mode) || "light".equals(mode) ? mode : "";
        prefs().edit().putString("laptop-theme:" + address, clean).apply();
    }

    /** Reconnect by itself when the network comes back or the app returns to the front. */
    static boolean autoReconnect() { return app == null || prefs().getBoolean("autoReconnect", true); }
    static void autoReconnect(boolean value) { prefs().edit().putBoolean("autoReconnect", value).apply(); }

    /** Longer timeouts for weak mobile data. */
    // Owner 2026-11-30: a video keeps playing (as audio) when the app goes to the background.
    static boolean videoInBackground() { return app == null || prefs().getBoolean("videoInBackground", true); }
    static void videoInBackground(boolean value) { prefs().edit().putBoolean("videoInBackground", value).apply(); }

    static boolean slowNetwork() { return app != null && prefs().getBoolean("slowNetwork", false); }
    static void slowNetwork(boolean value) { prefs().edit().putBoolean("slowNetwork", value).apply(); }

    static Options streamStats() {
        SharedPreferences settings = prefs();
        Corner defaultCorner = appLocale().getLanguage().equals(ARABIC) ? Corner.TOP_LEFT : Corner.TOP_RIGHT;
        return new Options(
            statsChoice(settings, "stats-mode", Mode.ALWAYS),
            statsChoice(settings, "stats-corner", defaultCorner),
            statsChoice(settings, "stats-style", Style.COMPACT),
            statsChoice(settings, "stats-size", Size.NORMAL),
            settings.getInt("stats-opacity", StreamStats.DEFAULT_OPACITY),
            settings.getInt("stats-items", StreamStats.DEFAULT_ITEMS));
    }

    private static <T extends Enum<T>> T statsChoice(SharedPreferences settings, String key, T fallback) {
        try { return Enum.valueOf(fallback.getDeclaringClass(), settings.getString(key, fallback.name())); }
        catch (IllegalArgumentException ignored) { return fallback; }
    }

    static void statsMode(Mode mode) { prefs().edit().putString("stats-mode", mode.name()).apply(); }
    static void statsCorner(Corner corner) { prefs().edit().putString("stats-corner", corner.name()).apply(); }
    static void statsStyle(Style style) { prefs().edit().putString("stats-style", style.name()).apply(); }
    static void statsSize(Size size) { prefs().edit().putString("stats-size", size.name()).apply(); }
    static void statsOpacity(int value) {
        prefs().edit().putInt("stats-opacity", Math.max(StreamStats.MIN_OPACITY, Math.min(StreamStats.MAX_OPACITY, value))).apply();
    }
    static void statsItem(Item item, boolean enabled) {
        SharedPreferences settings = prefs();
        int items = settings.getInt("stats-items", StreamStats.DEFAULT_ITEMS);
        settings.edit().putInt("stats-items", enabled ? items | item.bit : items & ~item.bit).apply();
    }

    static int timeout(int normalMs) { return slowNetwork() ? normalMs * 2 : normalMs; }

    static boolean light(Context context) {
        String mode = theme();
        if (LIGHT.equals(mode)) return true;
        Object[] named = Design.namedTheme(mode);
        if (named != null) return (boolean) named[4];
        if (SYSTEM.equals(mode)) {
            int night = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            return night != Configuration.UI_MODE_NIGHT_YES;
        }
        return false;
    }
}

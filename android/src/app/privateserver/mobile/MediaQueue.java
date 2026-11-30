package app.privateserver.mobile;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * The neighbours of the opened photo or video, kept in memory (not in the Intent:
 * a 12k-file folder would overflow the Binder limit), so a swipe can move to the
 * next or previous item of the same kind.
 */
final class MediaQueue {
    static List<JSONObject> items;
    static int index;

    private MediaQueue() {}

    /** Items of the same kind as {@code current}, in on-screen order. */
    static List<JSONObject> sameKind(List<JSONObject> all, JSONObject current) {
        String kind = current.optString("kind");
        List<JSONObject> out = new ArrayList<>();
        for (JSONObject entry : all) if (kind.equals(entry.optString("kind"))) out.add(entry);
        return out;
    }

    static int indexOf(List<JSONObject> list, JSONObject current) {
        String key = key(current);
        for (int i = 0; i < list.size(); i++) if (key.equals(key(list.get(i)))) return i;
        return -1;
    }

    static String key(JSONObject item) { return item.optString("root") + "\0" + item.optString("path"); }

    static void set(List<JSONObject> all, JSONObject current) {
        List<JSONObject> list = sameKind(all, current);
        int at = indexOf(list, current);
        items = at < 0 ? null : list;
        index = Math.max(0, at);
    }

    /** Drops the queue if it does not describe {@code current} (opened from somewhere else). */
    static void validate(JSONObject current) {
        if (items == null || index < 0 || index >= items.size() || !key(items.get(index)).equals(key(current))) items = null;
    }
}

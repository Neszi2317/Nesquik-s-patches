package local.reddit.filter;

import android.os.Bundle;

import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A local ActionSheet row and a reactive projection of Reddit's already-loaded feed rows. */
public final class PermanentHideUi {
    private static final int ACTION = 0x4e5a5033;
    private static final String POST_ID = "local.reddit.filter.permanent_hide_id";
    private static final Map<String, String> RENDERED = new LinkedHashMap<String, String>(256, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, String> entry) {
            return size() > 8192;
        }
    };
    private static final Object REVISION = newRevision();
    private static Set<String> previousIds;
    private static WeakReference<List<?>> previousInput = new WeakReference<>(null);
    private static WeakReference<List<?>> previousOutput = new WeakReference<>(null);

    private PermanentHideUi() {}

    private static final class NativeItem {
        static final Constructor<?> constructor;
        static final Field action;
        static final Field extras;
        static final Object hideIcon;

        static {
            try {
                Class<?> item = Class.forName("com.reddit.sharing.actions.ActionItem");
                Class<?> icon = Class.forName("com.reddit.ui.compose.icons.IconEnum");
                constructor = item.getConstructor(int.class, int.class, String.class, String.class,
                    Integer.class, icon, boolean.class, boolean.class, boolean.class, boolean.class,
                    List.class, int.class, Bundle.class, boolean.class, boolean.class, String.class, String.class);
                action = item.getField("a");
                extras = item.getField("B");
                hideIcon = icon.getMethod("valueOf", String.class).invoke(null, "HideFilled");
            } catch (ReflectiveOperationException error) {
                throw new ExceptionInInitializerError(error);
            }
        }
    }

    public static List<?> addMenuItem(Object link, List<?> items) {
        return append(RedditContentFilter.canonicalFeedPostId(link), items);
    }

    public static List<?> addMenuItemForFullname(String fullname, List<?> items) {
        if (fullname == null || !fullname.startsWith("t3_")) return items;
        return append(HiddenPostIds.canonical(fullname), items);
    }

    private static List<?> append(String id, List<?> items) {
        if (id == null || HiddenPosts.matches(id)) return items;
        try {
            Bundle extras = new Bundle();
            extras.putString(POST_ID, id);
            String title = HiddenPosts.french() ? "Masquer définitivement" : "Permanently hide";
            Object item = NativeItem.constructor.newInstance(ACTION, 0, title, null, null,
                NativeItem.hideIcon, false, false, true, false, null, Integer.MAX_VALUE,
                extras, false, false, null, null);
            List<Object> result = new ArrayList<>(items);
            result.add(item);
            return result;
        } catch (ReflectiveOperationException | LinkageError error) {
            return items;
        }
    }

    public static boolean handleMenuItem(Object item) {
        try {
            if (NativeItem.action.getInt(item) != ACTION) return false;
            Bundle extras = (Bundle) NativeItem.extras.get(item);
            if (extras == null) return false;
            String id = HiddenPostIds.canonical(extras.getString(POST_ID));
            if (id == null) return false;
            HiddenPosts.hide(id);
            return true;
        } catch (ReflectiveOperationException | LinkageError error) {
            return false;
        }
    }

    /** The converter supplies the same stable render key used by Reddit's lazy views. */
    public static void registerRow(Object model, Object row) {
        if (row == null) return;
        String id = RedditContentFilter.canonicalFeedPostId(model);
        if (id == null) return;
        String key = renderKey(row);
        if (key == null || key.isEmpty()) return;
        synchronized (RENDERED) {
            String existing = RENDERED.get(key);
            if (existing == null) RENDERED.put(key, id);
            else if (!existing.equals(id)) RENDERED.put(key, "");
        }
    }

    public static boolean hideRow(Object row) {
        readRevision(REVISION);
        Set<String> ids = HiddenPosts.snapshot();
        if (ids.isEmpty() || row == null) return false;
        synchronized (RENDERED) {
            return ids.contains(RENDERED.get(renderKey(row)));
        }
    }

    public static List<?> projectRows(List<?> rows) {
        readRevision(REVISION);
        Set<String> ids = HiddenPosts.snapshot();
        if (ids.isEmpty() || rows.isEmpty()) return rows;
        synchronized (RENDERED) {
            if (previousIds == ids && previousInput.get() == rows) {
                List<?> cached = previousOutput.get();
                if (cached != null) return cached;
            }
            ArrayList<Object> visible = null;
            int size = rows.size();
            for (int i = 0; i < size; i++) {
                Object row = rows.get(i);
                if (row != null && ids.contains(RENDERED.get(renderKey(row)))) {
                    if (visible == null) visible = new ArrayList<>(rows.subList(0, i));
                } else if (visible != null) {
                    visible.add(row);
                }
            }
            List<?> result = visible == null ? rows : persistentList(visible);
            previousIds = ids;
            previousInput = new WeakReference<>(rows);
            previousOutput = new WeakReference<>(result);
            return result;
        }
    }

    static void invalidate() {
        writeRevision(REVISION, HiddenPosts.snapshot());
    }

    // The bytecode patch links these five bridges to validated native methods.
    private static Object newRevision() { return null; }
    private static void readRevision(Object state) {}
    private static void writeRevision(Object state, Object value) {}
    private static String renderKey(Object row) { return null; }
    private static List<?> persistentList(List<?> list) { return list; }
}

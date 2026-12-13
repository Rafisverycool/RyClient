package com.ryclient.gui;

import com.ryclient.core.data.Sheet;
import java.util.HashMap;
import java.util.Map;

/** Setting titles and descriptions, from data/ui_text.csv (id, title, description). */
public final class UiText {
    private static Map<String, String[]> rows;

    private UiText() {
    }

    private static String[] row(String id) {
        if (rows == null) {
            Map<String, String[]> m = new HashMap<>();
            for (String[] r : Sheet.rows("ui_text")) {
                m.put(r[0], r);
            }
            rows = m;
        }
        return rows.get(id);
    }

    public static String title(String id) {
        String[] r = row(id);
        return r != null && r.length > 1 ? r[1] : id;
    }

    public static String desc(String id) {
        String[] r = row(id);
        return r != null && r.length > 2 ? r[2] : "";
    }
}

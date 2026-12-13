package com.ryclient.core.data;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Data tables as spreadsheets (CSV). Each table ships in assets/ryclient/data/NAME.csv; put a file with the same
 * name in .minecraft/ryclient/data/ to override it (open it in Excel / Google Sheets). Row 1 is the header.
 * Tables are read once and cached.
 */
public final class Sheet {
    private static final Map<String, List<String[]>> CACHE = new ConcurrentHashMap<>();

    private Sheet() {
    }

    /** All rows except the header. */
    public static List<String[]> rows(String name) {
        return CACHE.computeIfAbsent(name, Sheet::read);
    }

    /** First column -> second column. */
    public static Map<String, String> map(String name) {
        Map<String, String> m = new LinkedHashMap<>();
        for (String[] r : rows(name)) {
            if (r.length >= 2) {
                m.put(r[0], r[1]);
            }
        }
        return Collections.unmodifiableMap(m);
    }

    /** One column as an array. */
    public static String[] column(String name, int col) {
        return rows(name).stream().map(r -> col < r.length ? r[col] : "").toArray(String[]::new);
    }

    /** Column 'col' split on ';' for every row. */
    public static String[][] lists(String name, int col) {
        return rows(name).stream().map(r -> col < r.length && !r[col].isBlank() ? r[col].split("\\s*;\\s*") : new String[0]).toArray(String[][]::new);
    }

    /** Columns from..end parsed as floats, one array per row. */
    public static float[][] floats(String name, int from) {
        return rows(name).stream().map(r -> {
            float[] f = new float[Math.max(0, r.length - from)];
            for (int i = 0; i < f.length; i++) {
                f[i] = Float.parseFloat(r[from + i].trim());
            }
            return f;
        }).toArray(float[][]::new);
    }

    /** Forget cached tables (after editing an override file). */
    public static void reload() {
        CACHE.clear();
    }

    private static List<String[]> read(String name) {
        Path override = FabricLoader.getInstance().getGameDir().resolve("ryclient").resolve("data").resolve(name + ".csv");
        try (InputStream in = Files.isRegularFile(override) ? Files.newInputStream(override)
            : Sheet.class.getResourceAsStream("/assets/ryclient/data/" + name + ".csv")) {
            if (in == null) {
                System.err.println("[RyClient] missing data table " + name);
                return List.of();
            }
            BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            List<String[]> out = new ArrayList<>();
            String line;
            boolean header = true;
            while ((line = br.readLine()) != null) {
                if (header) {
                    header = false;
                    continue;
                }
                if (!line.isBlank() && !line.startsWith("#")) {
                    out.add(parse(line));
                }
            }
            return Collections.unmodifiableList(out);
        } catch (IOException | RuntimeException e) {
            System.err.println("[RyClient] couldn't read data table " + name + ": " + e);
            return List.of();
        }
    }

    /** One CSV line: commas split, "quoted, values" allowed, "" is a quote. */
    static String[] parse(String line) {
        List<String> cells = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean q = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (q) {
                if (c == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    cur.append('"');
                    i++;
                } else if (c == '"') {
                    q = false;
                } else {
                    cur.append(c);
                }
            } else if (c == '"') {
                q = true;
            } else if (c == ',') {
                cells.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        cells.add(cur.toString());
        return cells.toArray(String[]::new);
    }
}

package com.chazweimer.spacexworks.falcon;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.Reader;
import java.util.ArrayList;
import java.util.List;

/**
 * Graphics Lead's models/rocket/rocket_layout.json, parsed. Every offset, rotation and pivot comes from the file;
 * unknown fields are ignored and missing optional ones fall back to neutral defaults (Graphics Lead only adds fields).
 * Units are authored model units (1 unit = 1 block of the 1-wide rocket); the renderer scales by {@link #scale()}.
 */
public record RocketLayout(double scale, double width, double height, double finalHeightBlocks, List<Part> parts,
                           Animated gridFin, Animated landingLeg) {

    /** A static part drawn once per {@code ys} entry and per {@code rotationsY} copy. */
    public record Part(String model, List<Double> ys, double yScale, List<Double> rotationsY,
                       boolean hiddenUnderFairing, double[] size) {
        /** Units spanned by one copy (placeholder box height). */
        public double unitHeight() {
            return size[1];
        }
    }

    /** A hinged part (grid fin, landing leg): angle = from + (to - from) * progress about {@code axis} at {@code pivot}. */
    public record Animated(String model, double yOffset, double[] pivot, char axis, double from, double to,
                           List<Double> rotationsY, double[] size, int count) {
        /** Hinge height in model units: the pivot is relative to {@code y_offset}. */
        public double hingeY() {
            return yOffset + pivot[1];
        }

        public double angle(double progress) {
            double p = Math.max(0.0, Math.min(1.0, progress));
            return from + (to - from) * p;
        }
    }

    public static RocketLayout parse(Reader reader) {
        return parse(JsonParser.parseReader(reader).getAsJsonObject());
    }

    public static RocketLayout parse(String json) {
        return parse(JsonParser.parseString(json).getAsJsonObject());
    }

    public static RocketLayout parse(JsonObject root) {
        double width = num(root, "width", 1.0);
        double scale = num(root, "scale", width);
        double height = num(root, "height", 0.0);
        double finalHeight = num(root, "final_height_blocks", height);
        List<Part> parts = new ArrayList<>();
        if (root.has("parts") && root.get("parts").isJsonArray()) {
            for (JsonElement e : root.getAsJsonArray("parts")) {
                if (e.isJsonObject()) {
                    Part p = part(e.getAsJsonObject());
                    if (p != null) {
                        parts.add(p);
                    }
                }
            }
        }
        Animated fin = animated(root, "grid_fin", "folded", "open");
        Animated leg = animated(root, "landing_leg", "stowed", "deployed");
        return new RocketLayout(scale, width, height, finalHeight, List.copyOf(parts), fin, leg);
    }

    private static Part part(JsonObject o) {
        String model = str(o, "model");
        if (model == null) {
            return null;
        }
        List<Double> ys = new ArrayList<>();
        double yScale = num(o, "y_scale", 1.0);
        if (o.has("y")) {
            ys.add(num(o, "y", 0.0));
        } else if (o.has("y_from")) {
            double from = num(o, "y_from", 0.0);
            double to = num(o, "y_to", from + 1.0);
            if (bool(o, "repeat")) {
                for (double y = from; y < to - 1e-6; y += 1.0) {
                    ys.add(y);
                }
            } else {
                ys.add(from);
            }
        } else {
            ys.add(0.0);
        }
        double[] size = triple(o, "size", new double[] {1.0, yScale, 1.0});
        return new Part(model, List.copyOf(ys), yScale, rotations(o), bool(o, "hidden_under_fairing"), size);
    }

    private static Animated animated(JsonObject root, String key, String fromKey, String toKey) {
        if (!root.has(key) || !root.get(key).isJsonObject()) {
            return null;
        }
        JsonObject o = root.getAsJsonObject(key);
        String model = str(o, "model");
        if (model == null) {
            return null;
        }
        String axis = str(o, "axis");
        char a = axis == null || axis.isEmpty() ? 'x' : Character.toLowerCase(axis.charAt(0));
        double[] size = triple(o, "size", new double[] {0.125, 1.0, 0.125});
        return new Animated(model, num(o, "y_offset", 0.0), triple(o, "pivot", new double[3]), a,
                num(o, fromKey, 0.0), num(o, toKey, 0.0), rotations(o), size,
                (int) num(o, "count", rotations(o).size()));
    }

    private static List<Double> rotations(JsonObject o) {
        List<Double> out = new ArrayList<>();
        if (o.has("rotations_y") && o.get("rotations_y").isJsonArray()) {
            for (JsonElement e : o.getAsJsonArray("rotations_y")) {
                if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) {
                    out.add(e.getAsDouble());
                }
            }
        }
        if (out.isEmpty()) {
            out.add(0.0);
        }
        return List.copyOf(out);
    }

    private static double[] triple(JsonObject o, String key, double[] fallback) {
        if (!o.has(key) || !o.get(key).isJsonArray()) {
            return fallback.clone();
        }
        JsonArray a = o.getAsJsonArray(key);
        double[] out = fallback.clone();
        for (int i = 0; i < 3 && i < a.size(); i++) {
            if (a.get(i).isJsonPrimitive() && a.get(i).getAsJsonPrimitive().isNumber()) {
                out[i] = a.get(i).getAsDouble();
            }
        }
        return out;
    }

    private static double num(JsonObject o, String key, double fallback) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber() ? e.getAsDouble() : fallback;
    }

    private static boolean bool(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean() && e.getAsBoolean();
    }

    private static String str(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() ? e.getAsString() : null;
    }

    /** Top of the stack in model units (highest part base + its span); for culling boxes. */
    public double topUnits() {
        double top = finalHeightBlocks > 0 ? finalHeightBlocks / scale : 0.0;
        for (Part p : parts) {
            for (double y : p.ys()) {
                top = Math.max(top, y + p.unitHeight());
            }
        }
        return top;
    }
}

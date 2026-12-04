package com.sqc.nuclearsq.accelerator;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import javax.annotation.Nullable;

public final class AcceleratorMesh {
    public static final int SEGMENTS = 16;
    public static final double STEP = Math.PI * 2 / SEGMENTS;
    private static final String PATH = "/assets/nuclearsq/models/accelerator/ring.obj";

    public record Face(float[] xyz, float[] normal, boolean leg) {}

    public record Leg(double x0, double z0, double x1, double z1, double top) {}

    @Nullable
    private static AcceleratorMesh instance;

    public final double radius, half, halfY, centerY, outer;
    public final List<Leg> legs = new ArrayList<>();
    private final List<List<Face>> parts = new ArrayList<>();

    public static AcceleratorMesh get() {
        if (instance == null) instance = new AcceleratorMesh();
        return instance;
    }

    public List<Face> part(int seg) {
        return parts.get(seg);
    }

    public static int segment(double dx, double dz) {
        double a = Math.atan2(dz, dx) + STEP / 2;
        while (a < 0) a += Math.PI * 2;
        while (a >= Math.PI * 2) a -= Math.PI * 2;
        return Math.min(SEGMENTS - 1, (int) (a / STEP));
    }

    private AcceleratorMesh() {
        List<double[]> v = new ArrayList<>(), vn = new ArrayList<>();
        List<int[][]> faces = new ArrayList<>();
        List<String> owner = new ArrayList<>();
        String object = "";
        try (InputStream in = AcceleratorMesh.class.getResourceAsStream(PATH)) {
            if (in == null) throw new IllegalStateException(PATH);
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line; (line = r.readLine()) != null;) {
                String[] p = line.trim().split("\\s+");
                switch (p[0]) {
                    case "o" -> object = p.length > 1 ? p[1] : "";
                    case "v" -> v.add(new double[] { Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]) });
                    case "vn" -> vn.add(new double[] { Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]) });
                    case "f" -> {
                        int[][] f = new int[p.length - 1][2];
                        for (int i = 1; i < p.length; i++) {
                            String[] s = p[i].split("/");
                            f[i - 1][0] = index(s[0], v.size());
                            f[i - 1][1] = s.length > 2 && !s[2].isEmpty() ? index(s[2], vn.size()) : -1;
                        }
                        faces.add(f);
                        owner.add(object);
                    }
                    default -> {}
                }
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException(PATH, e);
        }
        double rMin = Double.MAX_VALUE, rMax = 0, yMax = 0, yMin = Double.MAX_VALUE;
        TreeSet<Long> angles = new TreeSet<>();
        boolean[] tube = new boolean[v.size()];
        for (int i = 0; i < faces.size(); i++) {
            if (owner.get(i).startsWith("Cube")) continue;
            for (int[] c : faces.get(i)) tube[c[0]] = true;
        }
        for (int i = 0; i < v.size(); i++) {
            double[] p = v.get(i);
            yMin = Math.min(yMin, p[1]);
            if (!tube[i]) continue;
            double rr = Math.hypot(p[0], p[2]);
            rMin = Math.min(rMin, rr);
            rMax = Math.max(rMax, rr);
            yMax = Math.max(yMax, Math.abs(p[1]));
            double a = Math.atan2(p[2], p[0]);
            if (a < 0) a += Math.PI * 2;
            angles.add(Math.round(Math.toDegrees(a) * 100));
        }
        double segStep = Math.PI * 2 / Math.max(1, angles.size());
        double phase = angles.isEmpty() ? 0 : Math.toRadians(angles.first() / 100.0) % segStep;
        double turn = ((STEP / 2 - phase) % segStep + segStep) % segStep;
        radius = (rMin + rMax) / 2;
        half = (rMax - rMin) / 2;
        halfY = yMax;
        centerY = -yMin;
        outer = rMax * 2;
        double cos = Math.cos(turn), sin = Math.sin(turn);
        double[][] w = new double[v.size()][];
        for (int i = 0; i < v.size(); i++) {
            double[] p = v.get(i);
            w[i] = new double[] { p[0] * cos - p[2] * sin, p[1] - yMin, p[0] * sin + p[2] * cos };
        }
        for (int k = 0; k < SEGMENTS; k++) parts.add(new ArrayList<>());
        Map<Integer, Integer> root = new HashMap<>();
        for (int i = 0; i < faces.size(); i++) {
            int[][] f = faces.get(i);
            boolean leg = owner.get(i).startsWith("Cube");
            float[] xyz = new float[12];
            double cx = 0, cz = 0;
            for (int j = 0; j < 4; j++) {
                double[] p = w[f[Math.min(j, f.length - 1)][0]];
                xyz[j * 3] = (float) p[0];
                xyz[j * 3 + 1] = (float) p[1];
                xyz[j * 3 + 2] = (float) p[2];
            }
            for (int[] c : f) {
                cx += w[c[0]][0];
                cz += w[c[0]][2];
            }
            float[] n = new float[3];
            if (f[0][1] >= 0) {
                double[] q = vn.get(f[0][1]);
                n[0] = (float) (q[0] * cos - q[2] * sin);
                n[1] = (float) q[1];
                n[2] = (float) (q[0] * sin + q[2] * cos);
            }
            parts.get(segment(cx, cz)).add(new Face(xyz, n, leg));
            if (leg) {
                for (int[] c : f) root.putIfAbsent(c[0], c[0]);
                for (int[] c : f) union(root, f[0][0], c[0]);
            }
        }
        Map<Integer, double[]> boxes = new HashMap<>();
        for (int i : root.keySet()) {
            double[] p = w[i];
            double[] b = boxes.computeIfAbsent(find(root, i), x -> new double[] { Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE, 0 });
            b[0] = Math.min(b[0], p[0]);
            b[1] = Math.min(b[1], p[2]);
            b[2] = Math.max(b[2], p[0]);
            b[3] = Math.max(b[3], p[2]);
            b[4] = Math.max(b[4], p[1]);
        }
        for (double[] b : boxes.values()) legs.add(new Leg(b[0], b[1], b[2], b[3], b[4]));
    }

    private static int index(String s, int size) {
        int i = Integer.parseInt(s);
        return i < 0 ? size + i : i - 1;
    }

    private static int find(Map<Integer, Integer> root, int i) {
        while (root.get(i) != i) i = root.get(i);
        return i;
    }

    private static void union(Map<Integer, Integer> root, int a, int b) {
        int ra = find(root, a), rb = find(root, b);
        if (ra != rb) root.put(rb, ra);
    }
}

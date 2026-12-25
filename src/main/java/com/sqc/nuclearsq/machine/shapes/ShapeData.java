package com.sqc.nuclearsq.machine.shapes;

public final class ShapeData {
    private ShapeData() {}

    public static double[][][] boxes(String s) {
        String[] forms = s.split("\\|");
        double[][][] out = new double[forms.length][][];
        for (int i = 0; i < forms.length; i++) {
            String[] bs = forms[i].isEmpty() ? new String[0] : forms[i].split(";");
            out[i] = new double[bs.length][];
            for (int j = 0; j < bs.length; j++) {
                String[] v = bs[j].split(",");
                out[i][j] = new double[v.length];
                for (int k = 0; k < v.length; k++) out[i][j][k] = Double.parseDouble(v[k]);
            }
        }
        return out;
    }

    public static boolean[] ladder(String s) {
        boolean[] out = new boolean[s.length()];
        for (int i = 0; i < out.length; i++) out[i] = s.charAt(i) == '1';
        return out;
    }

    public static int[][] cells(String s) {
        String[] rs = s.split(";");
        int[][] out = new int[rs.length][];
        for (int i = 0; i < rs.length; i++) {
            String[] v = rs[i].split(",");
            out[i] = new int[v.length];
            for (int k = 0; k < v.length; k++) out[i][k] = Integer.parseInt(v[k]);
        }
        return out;
    }

    @SafeVarargs
    public static <T> T[] join(T[]... parts) {
        int n = 0;
        for (T[] p : parts) n += p.length;
        T[] out = java.util.Arrays.copyOf(parts[0], n);
        int i = parts[0].length;
        for (int k = 1; k < parts.length; k++) {
            System.arraycopy(parts[k], 0, out, i, parts[k].length);
            i += parts[k].length;
        }
        return out;
    }
}

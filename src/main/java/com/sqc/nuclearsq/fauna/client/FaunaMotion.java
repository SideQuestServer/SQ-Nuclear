package com.sqc.nuclearsq.fauna.client;

import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class FaunaMotion {
    static final int TRS = 10;
    private static final float[] UNIT = {1f / 50, 1f / 4095, 1f / 512};

    static final class Clip {
        final String name;
        final float length, distance;
        final boolean loop;
        final int frames;
        private final short[][] tracks;

        private Clip(String name, float length, float distance, boolean loop, int frames, short[][] tracks) {
            this.name = name;
            this.length = length;
            this.distance = distance;
            this.loop = loop;
            this.frames = frames;
            this.tracks = tracks;
        }

        void sample(float time, float[] out) {
            float f = time / length * (loop ? frames : frames - 1);
            int a = (int) Math.floor(f), b;
            f -= a;
            if (loop) {
                a = Math.floorMod(a, frames);
                b = (a + 1) % frames;
            } else {
                if (a < 0) f = 0;
                a = Math.max(0, Math.min(frames - 1, a));
                b = Math.min(frames - 1, a + 1);
            }
            for (int i = 0; i < tracks.length; i++) {
                short[] t = tracks[i];
                int part = i % 3, len = part == 1 ? 4 : 3, o = i / 3 * TRS + (part == 0 ? 0 : part == 1 ? 3 : 7);
                if (t == null) {
                    for (int c = 0; c < len; c++) out[o + c] = part == 2 || part == 1 && c == 3 ? 1 : 0;
                    continue;
                }
                float k = UNIT[part], l = 0;
                boolean still = t.length == len;
                for (int c = 0; c < len; c++) {
                    float v = still ? t[c] * k : (t[a * len + c] * (1 - f) + t[b * len + c] * f) * k;
                    out[o + c] = v;
                    l += v * v;
                }
                if (part != 1) continue;
                l = 1f / (float) Math.sqrt(l);
                for (int c = 0; c < 4; c++) out[o + c] *= l;
            }
        }
    }

    private record Raw(String name, float length, float distance, boolean loop, int frames, List<Map<String, short[][]>> looks) {}

    private final List<Raw> clips = new ArrayList<>();

    FaunaMotion(DataInputStream in) throws IOException {
        String[] bones = new String[in.readUnsignedByte()];
        for (int i = 0; i < bones.length; i++) bones[i] = word(in);
        for (int c = in.readUnsignedByte(); c > 0; c--) {
            String name = word(in);
            float length = in.readFloat(), distance = in.readFloat();
            boolean loop = in.readUnsignedByte() != 0;
            int frames = in.readUnsignedShort();
            List<Map<String, short[][]>> looks = new ArrayList<>();
            for (int v = in.readUnsignedByte(); v > 0; v--) {
                Map<String, short[][]> set = new HashMap<>();
                for (int k = in.readUnsignedByte(); k > 0; k--) {
                    String bone = bones[in.readUnsignedByte()];
                    int kinds = in.readUnsignedByte();
                    short[][] t = new short[3][];
                    for (int p = 0; p < 3; p++) {
                        int kind = kinds >> 2 * p & 3, len = p == 1 ? 4 : 3;
                        if (kind != 0) t[p] = track(in, len, kind == 1 ? 1 : frames);
                    }
                    set.put(bone, t);
                }
                looks.add(set);
            }
            clips.add(new Raw(name, length, distance, loop, frames, looks));
        }
    }

    Map<String, Clip> bind(FaunaMesh mesh, int look) {
        Map<String, Clip> out = new HashMap<>();
        for (Raw r : clips) {
            Map<String, short[][]> own = look < r.looks.size() ? r.looks.get(look) : Map.of();
            short[][] tracks = new short[mesh.names.length * 3][];
            for (int i = 0; i < mesh.names.length; i++) for (int p = 0; p < 3; p++) {
                short[] t = part(own, mesh.names[i], p);
                for (int l = 0; t == null && l < Math.min(look, r.looks.size()); l++) t = part(r.looks.get(l), mesh.names[i], p);
                tracks[i * 3 + p] = t;
            }
            out.put(r.name, new Clip(r.name, r.length, r.distance, r.loop, r.frames, tracks));
        }
        return out;
    }

    private static short[] part(Map<String, short[][]> set, String bone, int p) {
        short[][] t = set.get(bone);
        return t == null ? null : t[p];
    }

    static String word(DataInputStream in) throws IOException {
        return new String(in.readNBytes(in.readUnsignedByte()), StandardCharsets.UTF_8);
    }

    private static int number(DataInputStream in) throws IOException {
        int v = 0;
        for (int shift = 0;; shift += 7) {
            int b = in.readUnsignedByte();
            v |= (b & 127) << shift;
            if (b < 128) return v >>> 1 ^ -(v & 1);
        }
    }

    private static short[] track(DataInputStream in, int len, int frames) throws IOException {
        short[] out = new short[len * frames];
        for (int c = 0; c < len; c++) {
            int last = 0, step = 0;
            for (int i = 0; i < frames; i++) {
                step += number(in);
                last += step;
                out[i * len + c] = (short) last;
            }
        }
        return out;
    }
}

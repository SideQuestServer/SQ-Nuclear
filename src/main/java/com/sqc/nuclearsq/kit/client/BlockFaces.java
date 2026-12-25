package com.sqc.nuclearsq.kit.client;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.VertexConsumer;

public final class BlockFaces {
    private BlockFaces() {}

    public static void face(VertexConsumer vc, Matrix4f m, int x, int y, int z, int d, int r, int g, int b, int alpha) {
        float e = 0.02f, x0 = x + e, y0 = y + e, z0 = z + e, x1 = x + 1 - e, y1 = y + 1 - e, z1 = z + 1 - e;
        switch (d) {
            case 0 -> quad(vc, m, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, alpha);
            case 1 -> quad(vc, m, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, r, g, b, alpha);
            case 2 -> quad(vc, m, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, r, g, b, alpha);
            case 3 -> quad(vc, m, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, alpha);
            case 4 -> quad(vc, m, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, alpha);
            default -> quad(vc, m, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, r, g, b, alpha);
        }
    }

    private static void quad(VertexConsumer vc, Matrix4f m, float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz, int r, int g, int b, int alpha) {
        vc.addVertex(m, ax, ay, az).setColor(r, g, b, alpha);
        vc.addVertex(m, bx, by, bz).setColor(r, g, b, alpha);
        vc.addVertex(m, cx, cy, cz).setColor(r, g, b, alpha);
        vc.addVertex(m, dx, dy, dz).setColor(r, g, b, alpha);
    }
}

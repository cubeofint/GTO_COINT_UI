package com.coint.ui.client.menu;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;

import static com.coint.ui.client.menu.ReactorBlueprint.*;

/** Translucent drafting layer behind the installed blocks. The complete outline is immutable per hull. */
final class ReactorWireframe implements AutoCloseable {
    private VertexBuffer mesh;
    private ReactorBlueprint cached;

    VertexBuffer mesh(ReactorBlueprint model) {
        if (cached == model) return mesh;
        char[] cells = model.preview();
        BufferBuilder out = Tesselator.getInstance().getBuilder();
        out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        // The camera is in the positive octant. Draw nearest faces first with depth writes
        // so overlapping translucent walls do not add up to an opaque mass.
        for (int y = model.height - 1; y >= 0; y--) {
            for (int z = model.radius; z >= -model.radius; z--) {
                for (int x = model.radius; x >= -model.radius; x--) {
                    int i = index(x, y, z);
                    char block = cells[i];
                    if (block == 0) continue;
                    boolean light = block == 'L' || block == 'G' || block == 'H';
                    int tint = light ? (x > 0 ? 0xFFD49A : 0x93FFFF) : 0x62CDFF;
                    float h = y - model.coreY;
                    if (cells[i + Z] == 0) face(out, cells, i, Z, 1, Y, x, h, z + .5F, tint, light ? 85 : 26);
                    if (cells[i + 1] == 0) face(out, cells, i, 1, -Z, Y, x + .5F, h, z, tint, light ? 60 : 13);
                    if (cells[i + Y] == 0) face(out, cells, i, Y, 1, -Z, x, h + .5F, z, tint, light ? 110 : 48);
                }
            }
        }
        if (mesh == null) mesh = new VertexBuffer(VertexBuffer.Usage.STATIC);
        mesh.bind();
        try {
            mesh.upload(out.end());
            cached = model;
        } finally {
            VertexBuffer.unbind();
        }
        return mesh;
    }

    private static void face(BufferBuilder out, char[] cells, int i, int normal, int u, int v,
                             float x, float y, float z, int tint, int fill) {
        // Lay the strokes down first, just in front of the wash. Quads give consistent
        // thickness at different GUI scales without driver-dependent GL line widths.
        for (int side = 0; side < 4; side++) {
            int sideAxis = switch (side) { case 0 -> -u; case 1 -> u; case 2 -> -v; default -> v; };
            char adjacent = cells[i + sideAxis];
            boolean rim = adjacent == 0;
            if (!rim && (sideAxis < 0 || adjacent == cells[i] || cells[i + sideAxis + normal] != 0)) continue;
            boolean silhouette = rim && sideAxis < 0;
            int opacity = silhouette ? 206 : rim ? 112 : 78;
            float width = silhouette ? .16F : rim ? .095F : .075F;
            // Foreshortened sides need a little more line weight.
            if (Math.abs(sideAxis) == Z) width *= 1.65F;
            float low = .5F - width;
            quad(out, normal, x, y, z, side == 1 ? low : -.5F, side == 3 ? low : -.5F,
                    side == 0 ? -low : .5F, side == 2 ? -low : .5F, .002F, tint, opacity);
        }
        quad(out, normal, x, y, z, -.5F, -.5F, .5F, .5F, 0, tint, fill);
    }

    private static void quad(BufferBuilder out, int normal, float x, float y, float z,
                             float u0, float v0, float u1, float v1, float lift, int tint, int opacity) {
        point(out, normal, x, y, z, u0, v0, lift, tint, opacity);
        point(out, normal, x, y, z, u1, v0, lift, tint, opacity);
        point(out, normal, x, y, z, u1, v1, lift, tint, opacity);
        point(out, normal, x, y, z, u0, v1, lift, tint, opacity);
    }

    private static void point(BufferBuilder out, int normal, float x, float y, float z, float u, float v,
                              float lift, int tint, int opacity) {
        if (normal == Z) out.vertex(x + u, y + v, z + lift);
        else if (normal == 1) out.vertex(x + lift, y + v, z - u);
        else out.vertex(x + u, y + lift, z - v);
        out.color(tint >> 16, tint >> 8 & 255, tint & 255, opacity).endVertex();
    }

    @Override public void close() {
        if (mesh != null) mesh.close();
        cached = null;
        mesh = null;
    }
}

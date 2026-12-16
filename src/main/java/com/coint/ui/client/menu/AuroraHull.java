package com.coint.ui.client.menu;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;

import java.util.Objects;

import static com.coint.ui.client.menu.ReactorBlueprint.*;

/** Mesh only installed cells. Hidden cells must not cast shadows or occlude exposed faces. */
final class AuroraHull implements AutoCloseable {
    private VertexBuffer mesh;
    private int litRows = -1;
    private Build cached;
    private char[] blocks;
    private int coreY;

    private static int color(char block, int x, boolean lit) {
        return switch (block) {
            case 'D' -> 0x484A55;  // graphite
            case 'T' -> 0x30313B;
            case 'V' -> 0x242530;
            case 'B' -> 0x12141D;
            case 'S' -> 0xA6ACB2;
            case 'W' -> 0xF5F4EB;
            case 'C' -> 0xD17A40;
            case 'P' -> x < 0 ? 0x199DAD : 0xF07C22;
            case 'G' -> x == 0 ? 0xC5DEDF : x < 0 ? (lit ? 0x48F5FA : 0x36A9B2) : (lit ? 0xFFBC54 : 0xDE883A);
            case 'H' -> lit ? 0xFFFCDF : 0xB2B4AD;
            case 'L' -> x < 0 ? (lit ? 0x87FFFF : 0x308D94) : (lit ? 0xFFE99C : 0xD27830);
            default -> throw new IllegalArgumentException("Unknown Aurora material " + block);
        };
    }

    // Identical pings reuse the GPU buffer. Equal counts can still contain different cells.
    VertexBuffer mesh(Build build, float progress, boolean paused) {
        ReactorBlueprint model = build == null ? AURORA : build.model();
        int rows = paused ? 0 : build == null ? (int) (progress * model.height) : model.height;
        if (mesh != null && rows == litRows && Objects.equals(build, cached)) return mesh;
        if (build != null && build.rows() == 0) {
            close();
            return null;
        }
        coreY = model.coreY;
        blocks = build == null ? model.preview() : build.blocks();
        BufferBuilder out = Tesselator.getInstance().getBuilder();
        out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int y = 0; y < HEIGHT; y++) {
            for (int z = -R; z <= R; z++) {
                for (int x = -R; x <= R; x++) {
                    int i = index(x, y, z);
                    char block = blocks[i];
                    if (block == 0) continue;
                    boolean lit = y < rows && (block == 'L' || block == 'H' || block == 'G');
                    int rgb = color(block, x, lit);
                    float h = y - coreY;
                    if (blocks[i + Z] == 0) face(out, i + Z, 1, Y, x, h, z + .5F, rgb, lit, 1F);
                    if (blocks[i + 1] == 0) face(out, i + 1, -Z, Y, x + .5F, h, z, rgb, lit, .74F);
                    if (blocks[i + Y] == 0) face(out, i + Y, 1, -Z, x, h + .5F, z, rgb, lit, 1.21F);
                }
            }
        }
        if (mesh == null) mesh = new VertexBuffer(VertexBuffer.Usage.STATIC);
        mesh.bind();
        try {
            mesh.upload(out.end());
            litRows = rows;
            cached = build;
        } finally {
            VertexBuffer.unbind();
        }
        return mesh;
    }

    private void face(BufferBuilder out, int air, int u, int v, float x, float y, float z,
                             int color, boolean lit, float light) {
        // A short shadow ray towards the key light separates the layered coils and arches.
        if (!lit) {
            for (int step = 1; step <= 12; step++) {
                int sx = Math.round(x - step * .46F);
                int sy = Math.round(y + coreY + step);
                int sz = Math.round(z + step * .62F);
                if (sx < -R || sy >= HEIGHT || sz > R) break;
                char hit = blocks[index(sx, sy, sz)];
                if (hit != 0 && hit != 'G') {
                    light *= .69F + .025F * step;
                    break;
                }
            }
        }
        float low = lit ? 1F : light * .925F;
        float high = lit ? 1.15F : light * 1.065F;
        corner(out, x, y, z, -u, -v, color, low, air, lit);
        corner(out, x, y, z,  u, -v, color, low, air, lit);
        corner(out, x, y, z,  u,  v, color, high, air, lit);
        corner(out, x, y, z, -u,  v, color, high, air, lit);
    }

    private void corner(BufferBuilder out, float x, float y, float z, int u, int v, int rgb,
                               float light, int air, boolean lit) {
        if (!lit) {
            if (blocks[air + u] != 0) light *= .76F;
            if (blocks[air + v] != 0) light *= .76F;
            if (blocks[air + u + v] != 0) light *= .88F;
        }
        if (Math.abs(u) == 1) x += u * .5F;
        else z += Math.signum(u) * .5F;
        if (Math.abs(v) == Y) y += Math.signum(v) * .5F;
        else z += Math.signum(v) * .5F;
        out.vertex(x, y, z).color(channel(rgb >> 16, light), channel(rgb >> 8, light), channel(rgb, light), 255).endVertex();
    }

    private static int channel(int c, float light) {
        return Math.min(255, (int) ((c & 255) * light));
    }

    @Override public void close() {
        blocks = null;
        cached = null;
        if (mesh != null) {
            mesh.close();
            mesh = null;
        }
    }
}

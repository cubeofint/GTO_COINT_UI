package com.coint.ui.client.menu;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.BitSet;
import java.util.Objects;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/** The menu needs no world, Core classes or block registries. All saved shells fit in this padded grid. */
final class ReactorBlueprint {
    static final int R = 24, HEIGHT = 60, Z = 2 * R + 3, Y = Z * Z;
    static final ReactorBlueprint AURORA = new ReactorBlueprint("aurora", 24, 60);
    private static final ReactorBlueprint[] MODELS = {
            AURORA, new ReactorBlueprint("ceramic", 15, 40), new ReactorBlueprint("classic", 15, 40)
    };

    final int height, radius, coreY;
    final String geometry;
    private final char[] full = new char[Y * (HEIGHT + 2)];
    private final int[] cells;

    static int index(int x, int y, int z) {
        return (y + 1) * Y + (z + R + 1) * Z + x + R + 1;
    }

    // One folded quadrant per layer. Enumerate non-air positions in the hub's public Y/Z/X order.
    private ReactorBlueprint(String name, int radius, int height) {
        this.radius = radius;
        this.height = height;
        this.coreY = height / 2 - 1;
        var file = ReactorBlueprint.class.getResourceAsStream("/assets/coint_ui/models/menu/" + name + ".txt");
        int hash = 1;
        var positions = new BitSet();
        try (var in = new BufferedReader(new InputStreamReader(Objects.requireNonNull(file), StandardCharsets.US_ASCII))) {
            for (int y = 0; y < height; y++) {
                String[] rows = in.readLine().split("/", -1);
                for (int z = -radius; z <= radius; z++) {
                    String row = rows[Math.abs(z)];
                    for (int x = 1 - row.length(); x < row.length(); x++) {
                        char c = row.charAt(Math.abs(x));
                        if (c == '.') continue;
                        int i = index(x, y, z);
                        full[i] = c;
                        positions.set(i);
                        hash = 31 * hash + (y * 64 + z + 32) * 64 + x + 32;
                    }
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load title model " + name, e);
        }
        cells = positions.stream().toArray();
        geometry = Integer.toHexString(hash);
    }

    record Build(ReactorBlueprint model, BitSet owned) {
        Build { owned = (BitSet) owned.clone(); }
        @Override public BitSet owned() { return (BitSet) owned.clone(); }
        int basisPoints() { return owned.cardinality() * 10000 / model.cells.length; }
        int rows() { return owned.isEmpty() ? 0 : model.cells[owned.length() - 1] / Y; }
        char[] blocks() {
            char[] blocks = new char[model.full.length];
            for (int i = owned.nextSetBit(0); i >= 0; i = owned.nextSetBit(i + 1)) {
                int pos = model.cells[i];
                blocks[pos] = model.full[pos];
            }
            return blocks;
        }
    }

    char[] preview() { return full; }

    static Build decode(String geometry, String encoded) {
        for (var model : MODELS) {
            if (!geometry.equals(model.geometry)) continue;
            // A ping is untrusted. Bound both compressed input and expanded output to one known model.
            var zip = new Inflater();
            try {
                zip.setInput(Base64.getUrlDecoder().decode(encoded));
                byte[] raw = new byte[(model.cells.length + 7) / 8 + 1];
                int length = zip.inflate(raw);
                if (!zip.finished() || zip.getRemaining() != 0 || length == raw.length) return null;
                BitSet mask = BitSet.valueOf(raw);
                return mask.length() > model.cells.length ? null : new Build(model, mask);
            } catch (IllegalArgumentException | DataFormatException invalid) {
                return null;
            } finally {
                zip.end();
            }
        }
        return null;
    }
}

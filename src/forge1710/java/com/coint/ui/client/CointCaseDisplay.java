package com.coint.ui.client;

import static com.coint.ui.client.ClientProxy.msg;
import static com.coint.ui.client.ClientProxy.view;
import static com.coint.ui.client.CointDashboard.CYAN;
import static com.coint.ui.client.CointDashboard.DARK;
import static com.coint.ui.client.CointDashboard.EDGE;
import static com.coint.ui.client.CointDashboard.GOLD;
import static com.coint.ui.client.CointDashboard.GREEN;
import static com.coint.ui.client.CointDashboard.MUTED;
import static com.coint.ui.client.CointDashboard.WHITE;
import static com.coint.ui.client.CointDashboard.clamp;
import static com.coint.ui.client.CointDashboard.send;
import static com.coint.ui.client.CointDashboard.sound;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import com.coint.ui.cases.CaseCatalog;
import com.coint.ui.cases.CaseService;
import com.coint.ui.forge.LegacyItems;

final class CointCaseDisplay {

    static final int WIDTH = 1100;
    static final int HEIGHT = 620;
    private static final int REEL_X = 150;
    private static final int REEL_W = 800;
    private static final int REEL_Y = 316;
    private static final float STEP = 90F;
    private static final int GOLD_RARITY = 0xFFFFD166;

    private record ReelItem(ItemStack stack, int color) {}

    private String caseId = "";
    private String name = "";
    private String art = "";
    private boolean preview;
    private int page;
    private final int[] rewardScroll = new int[3];
    private long requested;
    private long resultAt;
    private long resultInteraction;
    private boolean submitted;
    private NBTTagCompound seenRoll;
    private NBTTagCompound reward;
    private List<ReelItem> reel = List.of();
    private int lastCell = -1;

    boolean active() {
        return !caseId.isEmpty();
    }

    void close() {
        caseId = "";
        preview = false;
        reward = null;
        submitted = false;
        resultAt = 0L;
        reel = List.of();
        lastCell = -1;
        ClientProxy.viewRequest("cases");
    }

    void scroll(int step) {
        page += step;
    }

    void scroll(CointDashboard ui, int step) {
        if (!active()) {
            scroll(step);
        } else if (preview && ui.hover(60, 171, 980, 330)) {
            int column = clamp((int) ((ui.mouseX() - 60) / 329F), 0, 2);
            rewardScroll[column] = Math.max(0, rewardScroll[column] + step);
        }
    }

    void drawCatalog(CointDashboard ui) {
        ui.section("coint_ui.cases.title", "coint_ui.cases.subtitle");
        NBTTagCompound data = view("cases");
        NBTTagCompound pending = data.getCompoundTag("pending");
        boolean unsettled = pending.hasKey("id");
        NBTTagList catalog = data.getTagList("entries", 10);
        int total = Math.max(1, (catalog.tagCount() + 4) / 5);
        page = clamp(page, 0, total - 1);
        for (int i = 0; i < 5 && page * 5 + i < catalog.tagCount(); i++) {
            NBTTagCompound row = catalog.getCompoundTagAt(page * 5 + i);
            int x = 30 + i * 216;
            int accent = CaseCatalog.gradeColor(row.getString("grade"));
            ui.outline(x, 239, 200, 393, 14, 0xFF0D1D33, 0xFF071728, EDGE);
            if (ui.hover(x, 239, 200, 393)) ui.glow(x + 100, 343, 92, 96, accent & 0xFFFFFF | 0x48000000);
            drawArt(ui, row.getString("art"), x + 24, 257, 152);
            ui.centered(ui.shorten(row.getString("name"), 18, 176), x + 100, 430, 18, WHITE);
            ui.centered(CaseCatalog.gradeLabel(row.getString("grade")), x + 100, 457, 12, accent);
            int count = row.getInteger("count");
            ui.centered("×" + count, x + 100, 491, 27, GOLD);
            boolean canResume = unsettled && row.getString("id")
                .equals(pending.getString("case"));
            ui.action(
                msg("coint_gtnh.open_case"),
                x + 15,
                544,
                170,
                41,
                true,
                count > 0 && !unsettled || canResume,
                () -> {
                    begin(row);
                    if (canResume) resume(pending);
                    else preview = true;
                });
            ui.action(msg("coint_gtnh.case_contents"), x + 15, 591, 170, 31, false, true, () -> {
                begin(row);
                preview = true;
            });
        }
        if (total > 1) ui.pager(page, total, 647, this::scroll);
    }

    private void begin(NBTTagCompound row) {
        caseId = row.getString("id");
        name = row.getString("name");
        art = row.getString("art");
        preview = false;
        for (int i = 0; i < rewardScroll.length; i++) rewardScroll[i] = 0;
        seenRoll = view("caseRoll");
        reward = null;
        resultAt = 0L;
        submitted = false;
        reel = List.of();
        lastCell = -1;
    }

    private void spin() {
        if (requested != 0L && System.nanoTime() - requested < 350_000_000L) return;
        preview = false;
        resultAt = 0L;
        sound("clickSound", "random.click", 0.3F, 0.8F);
        requested = System.nanoTime();
        send("caseOpen", caseId, 0L);
    }

    private void resume(NBTTagCompound pending) {
        NBTTagCompound roll = view("caseRoll");
        if (caseId.equals(roll.getString("case")) && roll.getLong("ready") == pending.getLong("ready")) {
            prepare(roll);
        } else {
            reward = pending;
            resultAt = System.nanoTime();
            resultInteraction = resultAt;
        }
    }

    void tick() {
        if (!active() || preview) return;
        long now = System.nanoTime();
        NBTTagCompound roll = view("caseRoll");
        if (roll != seenRoll && caseId.equals(roll.getString("case"))) prepare(roll);
        if (reward == null) {
            if (requested > 0L && now - requested > 5_000_000_000L) close();
        } else if (resultAt == 0L && (now - reward.getLong("received")) / 1e6 >= CaseService.SPIN_DURATION_MILLIS) {
            resultAt = now;
            resultInteraction = now;
            sound("rewardSound", "random.orb", 0.75F, 1.1F);
            claim();
        } else if (resultAt != 0L && submitted
            && !view("cases").getCompoundTag("pending")
                .hasKey("id")
            && now - resultInteraction > 15_000_000_000L) {
                close();
            }
    }

    private void prepare(NBTTagCompound roll) {
        seenRoll = roll;
        reward = roll;
        List<ReelItem> values = new ArrayList<>();
        NBTTagList entries = roll.getTagList("reel", 10);
        for (int i = 0; i < entries.tagCount(); i++) {
            NBTTagCompound row = entries.getCompoundTagAt(i);
            values.add(new ReelItem(LegacyItems.read(row), row.getInteger("color")));
        }
        reel = values;
        lastCell = -1;
    }

    private void claim() {
        submitted = true;
        send("caseClaim", "", 0L);
    }

    void drawOpening(CointDashboard ui) {
        ui.text(msg("coint_gtnh.case_title"), 60, 25, 26, WHITE);
        ui.text(name, 60, 59, 16, CYAN);
        drawArt(ui, art, 947, 9, 75);
        ui.closeButton(1029, 20, this::close);
        if (preview) {
            showcase(ui);
            return;
        }
        ui.clip(43, 61, WIDTH - 86, HEIGHT - 107, () -> tesseract(ui));
        if (reward == null) {
            ui.centered(msg("coint_gtnh.case_spinning"), WIDTH / 2F, 225, 15, MUTED);
            return;
        }

        boolean spinning = resultAt == 0L;
        if (!reel.isEmpty()) reel(ui, spinning);
        if (spinning) {
            ui.centered(msg("coint_gtnh.case_spinning"), WIDTH / 2F, 225, 15, MUTED);
        } else {
            result(ui);
        }
    }

    private void showcase(CointDashboard ui) {
        NBTTagList cases = view("cases").getTagList("entries", 10);
        NBTTagList entries = new NBTTagList();
        int owned = 0;
        for (int i = 0; i < cases.tagCount(); i++) {
            NBTTagCompound row = cases.getCompoundTagAt(i);
            if (caseId.equals(row.getString("id"))) {
                entries = row.getTagList("showcase", 10);
                owned = row.getInteger("count");
                break;
            }
        }
        ui.text(msg("coint_gtnh.case_contents"), 60, 108, 19, WHITE);
        ui.text(msg("coint_gtnh.case_chances"), 60, 134, 13, MUTED);
        rewardColumn(ui, entries, 0, "common", MUTED);
        rewardColumn(ui, entries, 1, "rare", CYAN);
        rewardColumn(ui, entries, 2, "legendary", GOLD);
        boolean canSpin = owned > 0 && !view("cases").getCompoundTag("pending")
            .hasKey("id");
        ui.action(msg("coint_gtnh.case_spin"), 410, 525, 280, 54, true, canSpin, this::spin);
    }

    private void rewardColumn(CointDashboard ui, NBTTagList entries, int column, String rarity, int accent) {
        int x = 60 + column * 329;
        int gradeColor = CaseCatalog.rewardColor(rarity);
        ui.card(x, 171, 321, 330);
        double chance = 0D;
        List<NBTTagCompound> matching = new ArrayList<>();
        for (int i = 0; i < entries.tagCount(); i++) {
            NBTTagCompound row = entries.getCompoundTagAt(i);
            if (row.getInteger("color") != gradeColor) continue;
            chance += row.getDouble("chance");
            matching.add(row);
        }
        ui.text(msg("coint_gtnh.case_rarity." + rarity), x + 12, 181, 14, accent);
        ui.right(percent(chance), x + 307, 182, 13, accent);
        ui.fill(x + 11, 205, 299, 1, 0, EDGE, EDGE);
        int start = rewardScroll[column] = clamp(rewardScroll[column], 0, Math.max(0, matching.size() - 8));
        for (int i = 0; i < 8 && start + i < matching.size(); i++) {
            NBTTagCompound row = matching.get(start + i);
            ItemStack stack = LegacyItems.read(row);
            if (stack == null) continue;
            int y = 217 + i * 33;
            ui.item(stack, x + 11, y, 1.36F, false, true);
            String range = " ×" + stack.stackSize
                + (row.getInteger("max") > stack.stackSize ? "–" + row.getInteger("max") : "");
            ui.text(ui.shorten(stack.getDisplayName() + range, 13, 212), x + 39, y + 3, 13, WHITE);
            ui.right(percent(row.getDouble("chance")), x + 307, y + 3, 12, accent);
        }
    }

    private static String percent(double value) {
        return String.format(Locale.ROOT, "%.1f%%", value);
    }

    private void reel(CointDashboard ui, boolean spinning) {
        int result = clamp(reward.getInteger("resultIndex"), 0, reel.size() - 1);
        double time = (System.nanoTime() - reward.getLong("received")) / 1e6 / CaseService.SPIN_DURATION_MILLIS;
        double fraction = spinning ? Math.max(0, Math.min(1, time)) : 1;
        double initial = Math.min(4, result);
        double position = initial + (result - initial) * progress(fraction, reward.getInteger("color") == GOLD_RARITY);
        int cell = (int) Math.round(position);
        if (spinning && lastCell >= 0 && cell != lastCell)
            sound("clickSound", "random.click", 0.27F, 0.8F + (float) fraction * 0.8F);
        lastCell = cell;
        ui.clip(REEL_X, REEL_Y - 1, REEL_W, 118, () -> {
            for (int i = 0; i < reel.size(); i++) {
                float x = 550F - 42F + (float) (i - position) * STEP;
                if (x + 84F <= REEL_X || x >= REEL_X + REEL_W) continue;
                ReelItem row = reel.get(i);
                int edge = !spinning && i == result ? tint(reward.getInteger("color")) : tint(row.color);
                int top = CointUiDraw.mix(0xFF0A192D, edge, row.color == GOLD_RARITY ? 0.19F : 0.08F);
                ui.outline(x, REEL_Y, 84, 116, 10, top, DARK, edge);
                ui.item(row.stack, x + 18, REEL_Y + 18, 3F, false, false);
                if (row.stack != null) ui.centered("×" + row.stack.stackSize, x + 42, REEL_Y + 81, 12, GOLD);
            }
        });
        ui.line(550, REEL_Y - 18, 550, REEL_Y + 132, CYAN);
        CointUiDraw.triangle(544, REEL_Y - 37, 556, REEL_Y - 37, 550, REEL_Y - 25, ui.color(CYAN));
    }

    private void result(CointDashboard ui) {
        float appear = CointDashboard.ease(CointDashboard.millis(resultAt) / 260F);
        float y = 215F + (1F - appear) * 15F;
        boolean delivered = submitted && !view("cases").getCompoundTag("pending")
            .hasKey("id");
        int color = tint(reward.getInteger("color"));
        ui.outline(328, y, 444, 279, 14, 0xFF101F35, 0xFF0B1729, color);
        ItemStack stack = LegacyItems.read(reward);
        ui.item(stack, 522, y + 31, 3.5F, false, true);
        ui.centered(msg("coint_gtnh.case_reward"), 550, y + 103, 14, MUTED);
        if (stack != null) {
            ui.centered(ui.shorten(stack.getDisplayName(), 22, 400), 550, y + 131, 22, WHITE);
            ui.centered("×" + stack.stackSize, 550, y + 170, 19, GOLD);
        }
        if (delivered) ui.centered(msg("coint_gtnh.claimed"), 550, y + 205, 13, GREEN);
        ui.action(
            msg(delivered ? "coint_gtnh.case_close" : "coint_gtnh.claim"),
            438,
            y + 229,
            224,
            37,
            true,
            true,
            delivered ? this::close : this::claim);
        if (ui.hover(328, y, 444, 279)) resultInteraction = System.nanoTime();
    }

    private void tesseract(CointDashboard ui) {
        double seconds = ClientPrefs.option("effects") && requested != 0L ? (System.nanoTime() - requested) / 1e9 : 0D;
        double a = seconds * 0.48 + 0.22, b = seconds * 0.38 + 0.1, c = seconds * 0.24;
        double sa = Math.sin(a), ca = Math.cos(a), sb = Math.sin(b), cb = Math.cos(b);
        double sc = Math.sin(c), cc = Math.cos(c);
        float[][] vertices = new float[16][];
        for (int i = 0; i < vertices.length; i++) {
            double x = (i & 1) == 0 ? -1 : 1, y = (i & 2) == 0 ? -1 : 1;
            double z = (i & 4) == 0 ? -1 : 1, w = (i & 8) == 0 ? -1 : 1;
            double rx = x * ca - w * sa, rw = x * sa + w * ca;
            double ry = y * cb - z * sb, rz = y * sb + z * cb;
            double projection = 3.3D / (3.3D - rw);
            double forward = rz * cc - rx * sc;
            double lateral = rz * sc + rx * cc;
            double depth = projection * 3.8D / (3.8D - forward * projection);
            vertices[i] = new float[] { 550F + (float) (lateral * 153D * depth), 305F + (float) (ry * 153D * depth) };
        }
        ui.glow(550, 313, 275, 217, 0x301963AD);
        for (int i = 0; i < vertices.length; i++) {
            float[] aPoint = vertices[i];
            for (int axis = 0; axis < 4; axis++) {
                int next = i ^ 1 << axis;
                if (next <= i) continue;
                float[] bPoint = vertices[next];
                ui.line(aPoint[0], aPoint[1], bPoint[0], bPoint[1], 0x67738BA9);
            }
            ui.fill(aPoint[0] - 1, aPoint[1] - 1, 2, 2, 1, 0xAAAECEE6, 0xAAAECEE6);
        }
    }

    private static int tint(int color) {
        return color == 0 || color == 0xFF8FA4C8 ? EDGE : color;
    }

    private static double progress(double t, boolean legendary) {
        if (!legendary) {
            double remaining = 1D - t;
            return 1D - remaining * remaining * remaining;
        }
        if (t <= 0.42D) return 0.58D * t / 0.42D;
        if (t <= 0.68D) return 0.58D + 0.15D * (t - 0.42D) / 0.26D;
        double remaining = (1D - t) / 0.32D;
        return 1D - 0.27D * remaining * remaining;
    }

    private static void drawArt(CointDashboard ui, String key, float x, float y, float size) {
        if (!key.isBlank()) ui.image("coint_ui", "cases/" + key, x, y, size, size);
    }
}

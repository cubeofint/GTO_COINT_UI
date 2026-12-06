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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

final class CointWardrobe {

    private static final String DOMAIN = "coint_cosmetics";
    private static final String[] GROUPS = { "head", "neck", "body", "back", "legs", "pet", "aura" };
    private static final int[] ACCENTS = { 0xFF20597E, 0xFF116C60, 0xFF525493, 0xFF513781, 0xFF246849, 0xFF234F7E,
        0xFF306A86 };
    private static final List<String> HEAD = List.of("chris_antlers", "coint_thermovisor", "coint_visor");
    private static final List<String> MEDALS = List
        .of("medal_admin", "medal_curator", "medal_glmod", "medal_helper", "medal_moderator", "medal_trainee");
    private static final List<String> BACK = List.of("drone_backpack", "winter_wings");
    private static final List<String> PETS = List.of("robot_valera", "winter_fox");
    private static final int[] WING_COLORS = { 0xFF96D2FF, 0xFFDF5358, 0xFF4FD3BF };
    private static final int[] DRONE_COLORS = { 0xFFDDE7ED, 0xFFD6484C, 0xFF377DC9, 0xFF343744 };
    private static final int[] DRONE_ORDER = { 0, 3, 2, 1 };

    private int group;
    private int page;
    private String selected = "";
    private int variant;
    private boolean back;
    private boolean tuning;
    private float zoom = 1F;
    private float yaw = -12;
    private float pitch;
    private long selectionAt = System.nanoTime();

    int accent() {
        return ACCENTS[group];
    }

    void draw(CointDashboard ui) {
        for (int i = 0; i < GROUPS.length; i++) {
            int target = i;
            int y = 92 + i * 80;
            ui.action("", 24, y, 200, 72, group == i, true, () -> {
                if (group == target) return;
                group = target;
                page = 0;
                selected = "";
                tuning = false;
                selectionAt = System.nanoTime();
            });
            ui.image(DOMAIN, "icons/" + GROUPS[i], 39, y + 22, 30, 30);
            ui.text(msg("coint_cosmetics.category." + GROUPS[i]), 77, y + 23, 21, WHITE);
        }

        List<NBTTagCompound> cards = entries();
        int pages = Math.max(1, (cards.size() + 5) / 6);
        page = clamp(page, 0, pages - 1);
        NBTTagCompound picked = null;
        for (int i = page * 6; i < Math.min(cards.size(), (page + 1) * 6); i++) {
            NBTTagCompound row = cards.get(i);
            if (selected.equals(row.getString("id"))) picked = row;
        }
        if (picked == null && !cards.isEmpty()) {
            picked = cards.get(page * 6);
            select(picked);
        }
        for (int i = 0; i < 6 && page * 6 + i < cards.size(); i++) {
            card(ui, cards.get(page * 6 + i), i);
        }
        if (pages > 1) {
            ui.action("‹", 246, 459, 35, 25, false, page > 0, () -> changePage(-1));
            ui.action("›", 721, 459, 35, 25, false, page + 1 < pages, () -> changePage(1));
        }
        if (picked != null) detail(ui, picked);
        else ui.centered(msg("coint_cosmetics.menu.empty"), 495, 233, 16, MUTED);
        preview(ui);
    }

    private List<NBTTagCompound> entries() {
        NBTTagList rows = view("cosmetics").getTagList("entries", 10);
        List<NBTTagCompound> result = new ArrayList<>();
        for (int i = 0; i < rows.tagCount(); i++) {
            NBTTagCompound row = rows.getCompoundTagAt(i);
            String slot = row.getString("slot");
            int index = switch (slot) {
                case "HEAD", "ANTLERS", "FACE" -> 0;
                case "NECK" -> 1;
                case "MEDAL" -> 2;
                case "BACK" -> 3;
                case "LEGS" -> 4;
                case "PET" -> 5;
                case "AURA" -> 6;
                default -> -1;
            };
            if (index == group) result.add(row);
        }
        List<String> order = switch (group) {
            case 0 -> HEAD;
            case 2 -> MEDALS;
            case 3 -> BACK;
            case 5 -> PETS;
            default -> List.of();
        };
        if (!order.isEmpty()) result.sort(Comparator.comparingInt(row -> {
            int i = order.indexOf(row.getString("id"));
            return i < 0 ? Integer.MAX_VALUE : i;
        }));
        return result;
    }

    private void card(CointDashboard ui, NBTTagCompound row, int i) {
        String id = row.getString("id");
        int x = 240 + i % 3 * 176;
        float arrive = ClientPrefs.option("effects")
            ? CointDashboard.ease((CointDashboard.millis(selectionAt) - i * 20F) / 210F)
            : 1F;
        float y = 92 + i / 3 * 196 + (1F - arrive) * 13F;
        boolean active = selected.equals(id);
        boolean equipped = row.getBoolean("equipped");
        boolean owned = row.getBoolean("available");
        int tint = equipped ? GREEN : active ? CYAN : EDGE;
        if (equipped && id.equals("winter_wings")) tint = 0xFFB36BFF;
        ui.outline(x, y, 166, 186, 14, 0xFF102139, DARK, tint);
        if (active || equipped || ui.hover(x, y, 166, 186)) {
            ui.glow(x + 83, y + 82, 77, 80, tint & 0xFFFFFF | 0x48000000);
            if (active) {
                ui.outline(x + 3, y + 3, 160, 180, 13, 0xEE0D1D32, 0xF0071427, CointUiDraw.mix(tint, DARK, 0.6F));
            }
        }
        ui.image(DOMAIN, "cards/" + id, x + 12, y + 11, 142, 131);
        ui.centered(ui.shorten(name(id), 15, 157), x + 83, y + 151, 15, WHITE);
        if (equipped || !owned)
            ui.image(DOMAIN, equipped ? "icons/card_check" : "icons/card_lock", x + 136, y + 8, 23, 23);
        ui.hit(x, y, 166, 186, () -> select(row));
    }

    private void detail(CointDashboard ui, NBTTagCompound row) {
        int x = 240, y = 484, w = 518;
        ui.card(x, y, w, 160);
        String id = row.getString("id");
        String access = row.getString("access");
        boolean equipped = row.getBoolean("equipped");
        boolean available = row.getBoolean("available");
        boolean settings = id.equals("winter_wings") || id.equals("snow_aura");
        if (settings) {
            ui.action("", x + w - 47, y + 11, 34, 30, false, true, () -> tuning = !tuning);
            ui.image(DOMAIN, "icons/ui_gear", x + w - 39, y + 16, 20, 20);
        }
        if (tuning && settings) {
            ui.text(msg("coint_gtnh.cosmetic_speed"), x + 20, y + 24, 18, WHITE);
            int speed = ClientPrefs.cosmeticSpeed(id);
            ui.action("−", x + 133, y + 58, 50, 29, false, speed > 25, () -> ClientPrefs.cosmeticSpeed(id, speed - 25));
            ui.centered(speed + "%", x + 245, y + 60, 19, CYAN);
            ui.action(
                "+",
                x + 306,
                y + 58,
                50,
                29,
                false,
                speed < 200,
                () -> ClientPrefs.cosmeticSpeed(id, speed + 25));
        } else {
            ui.image(DOMAIN, "cards/" + art(id, variant), x + 15, y + 14, 76, 77);
            ui.text(ui.shorten(name(id), 22, 340), x + 103, y + 17, 22, WHITE);
            String badge = "PREMIUM".equals(access) ? "donate" : access.toLowerCase(java.util.Locale.ROOT);
            int tint = switch (badge) {
                case "donate" -> 0xFF946715;
                case "staff" -> 0xFF992B4A;
                default -> 0xFF33435E;
            };
            ui.fill(x + 104, y + 54, 80, 27, 13, CointUiDraw.mix(tint, GOLD, 0.39F), tint);
            ui.centered(msg("coint_cosmetics.rarity." + badge), x + 144, y + 60, 11, WHITE);
            if (row.getInteger("variants") > 1) palette(ui, row, x + 368, y + 68);
            else ui.right(
                msg("coint_cosmetics.menu.slot") + " · " + msg("coint_cosmetics.category." + GROUPS[group]),
                x + w - 13,
                y + 68,
                11,
                MUTED);
        }
        String action = equipped ? "coint_cosmetics.menu.equipped_label"
            : available ? "coint_cosmetics.menu.equip" : "coint_cosmetics.menu.buy";
        ui.action(
            msg(action),
            x + 16,
            y + 104,
            155,
            48,
            !equipped,
            !equipped && (available || "PREMIUM".equals(access)),
            () -> {
                if (available) send("cosmetic", id, 0L, variant, 1);
                else CointDashboard.openLink("https://cubeofinterest.ru/shop");
            });
        ui.action(
            msg("coint_cosmetics.menu.unequip"),
            x + 181,
            y + 104,
            155,
            48,
            false,
            equipped,
            () -> send("cosmetic", id, 0L, variant, 0));
        ui.action(
            msg("coint_cosmetics.menu.reset"),
            x + 347,
            y + 104,
            155,
            48,
            false,
            true,
            () -> send("cosmeticReset", "", 0L));
    }

    private void palette(CointDashboard ui, NBTTagCompound row, int x, int centerY) {
        boolean drone = row.getString("id")
            .equals("drone_backpack");
        int[] colors = drone ? DRONE_COLORS : WING_COLORS;
        ui.text(msg("coint_cosmetics.menu.color"), x, centerY - 6, 11, MUTED);
        int n = Math.min(row.getInteger("variants"), colors.length);
        for (int i = 0; i < n; i++) {
            int index = drone ? DRONE_ORDER[i] : i;
            int tint = colors[index];
            float cx = x + 65 + i * (drone ? 22 : 28);
            ui.fill(cx - 10, centerY - 10, 20, 20, 10, variant == index ? WHITE : EDGE, WHITE);
            ui.fill(cx - 8, centerY - 8, 16, 16, 8, tint, tint);
            ui.hit(cx - 10, centerY - 10, 20, 20, () -> {
                variant = index;
                if (row.getBoolean("equipped")) send("cosmetic", selected, 0L, variant, 1);
            });
        }
    }

    private void preview(CointDashboard ui) {
        ui.outline(772, 92, 350, 552, 15, 0xFF0B1C32, DARK, EDGE);
        if (ui.hover(782, 102, 330, 480)) {
            yaw = clamp((ui.mouseX() - 947F) / 8.25F, -22F, 22F);
            pitch = clamp((ui.mouseY() - 342F) / 12F, -17F, 17F);
        }
        ui.clip(
            782,
            102,
            330,
            499,
            () -> CosmeticRenderer.preview(selected, variant, 947, 542, 126F * zoom, (back ? 180F : 0F) + yaw, pitch));
        ui.action("", 782, 599, 38, 35, false, true, () -> back = false);
        ui.image(DOMAIN, "icons/ui_rotate_ccw", 792, 607, 18, 18);
        if (ui.hover(782, 599, 38, 35)) ui.hint(msg("coint_cosmetics.menu.front_view"));
        ui.centered(msg("coint_cosmetics.menu.preview_hint"), 947, 606, 15, MUTED);
        ui.action("", 1074, 599, 38, 35, false, true, () -> back = true);
        ui.image(DOMAIN, "icons/ui_rotate", 1084, 607, 18, 18);
        if (ui.hover(1074, 599, 38, 35)) ui.hint(msg("coint_cosmetics.menu.back_view"));
    }

    void scroll(CointDashboard ui, int step) {
        if (ui.hover(772, 92, 350, 552)) {
            zoom = clamp(zoom - step * 0.085F, 0.65F, 1.38F);
        } else if (ui.hover(240, 92, 518, 385)) {
            int pages = Math.max(1, (entries().size() + 5) / 6);
            int next = clamp(page + step, 0, pages - 1);
            if (page != next) changePage(next - page);
        }
    }

    private void changePage(int step) {
        page += step;
        selected = "";
        selectionAt = System.nanoTime();
    }

    private void select(NBTTagCompound row) {
        String id = row.getString("id");
        if (!selected.equals(id)) {
            selected = id;
            variant = row.getInteger("variant");
            tuning = false;
        }
    }

    private static String art(String id, int variant) {
        if (!id.equals("winter_wings")) return id;
        return switch (variant) {
            case 1 -> "winter_wings_krasnoe_i_beloe";
            case 2 -> "winter_wings_black_and_teal";
            default -> id;
        };
    }

    private static String name(String id) {
        return msg("item.coint_cosmetics." + id);
    }
}

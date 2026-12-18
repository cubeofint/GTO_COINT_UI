package com.coint.cosmetics.client;

import com.coint.cosmetics.CosmeticMod;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;

/**
 * Loads cosmetic textures straight from the mod jar (via the class loader) and registers them
 * with the TextureManager manually. This bypasses the ResourceManager entirely — some modpacks
 * (e.g. GTO with OpenLoader/ModernFix) fail to expose newly-added PNG files through mod_resources,
 * which makes them render as black/magenta. Registering them here guarantees they are available.
 */
public final class CosmeticTextures {
    private static final Logger LOGGER = LoggerFactory.getLogger("COINT:Cosmetics");

    private CosmeticTextures() {
    }

    /** Names of model textures (under assets/&lt;modid&gt;/textures/models/) to force-load. */
    private static final String[] MODEL_TEXTURES = {
            "medal_trainee", "medal_admin_v2", "medal_moderator_v2", "medal_helper_v2",
            "medal_curator_v2", "medal_glmod_v2", "snow_aura", "winter_wings",
            "winter_wings_krasnoe_i_beloe", "winter_wings_black_and_teal", "valkyrie_wings",
            "coint_visor", "coint_thermovisor", "winter_fox", "drakosha", "fox_ears", "fox_tail",
            "white_winter_scarf", "chris_antlers", "robot_valera", "wrench_legs",
            "drone_backpack", "drone_backpack_black", "drone_backpack_blue", "drone_backpack_red",
            "ryzhik", "barsik", "dymok", "vaska", "ugolek", "snezhok",
            "demon_horns", "halo", "ice_crown", "royal_crown", "fire_aura", "spark_aura",
            "demon_horns_glowmask", "halo_glowmask", "ice_crown_glowmask",
            "royal_crown_glowmask", "fire_aura_glowmask", "spark_aura_glowmask"
    };

    /** Registers all cosmetic model textures. Call on the client setup thread. */
    public static void registerAll() {
        for (String name : MODEL_TEXTURES) {
            registerOne("textures/models", name);
        }
        // GUI assets — force-register too so modpacks that hide new PNGs still render them.
        registerOne("textures/gui", "coint_logo");
        registerOne("textures/gui", "main_bg");
        registerOne("textures/gui", "back_view_arrow");
        registerOne("textures/gui", "hanger");
        registerOne("textures/gui", "undress");
        registerOne("textures/gui", "exit_arrow_btn");
        registerOne("textures/item", "blank");
        for (String icon : new String[]{"head", "neck", "body", "back", "legs", "pet", "aura",
                "ui_exit", "ui_rotate", "ui_prev", "ui_next", "ui_check", "ui_star",
                "ui_close", "ui_rotate_ccw", "ui_reset", "ui_info", "ui_gear",
                "card_check", "card_lock"}) {
            registerOne("textures/gui/icons", icon);
        }
        // Rarity pill backgrounds (Pixso art, 366x104 capsules).
        for (String badge : new String[]{"rarity_free", "rarity_donate", "rarity_staff"}) {
            registerOne("textures/gui/badges", badge);
        }
        // Card previews: trimmed 128x128 item art used by the middle grid.
        for (String card : new String[]{"medal_trainee", "medal_admin", "medal_moderator",
                "medal_helper", "medal_curator", "medal_glmod", "snow_aura", "winter_wings",
                "winter_wings_krasnoe_i_beloe", "winter_wings_black_and_teal", "valkyrie_wings",
                "coint_visor", "coint_thermovisor", "winter_fox", "drakosha", "fox_ears", "fox_tail",
                "white_winter_scarf", "chris_antlers", "robot_valera", "wrench_legs",
                "drone_backpack", "ryzhik", "barsik", "dymok", "vaska", "ugolek", "snezhok",
                "demon_horns", "halo", "ice_crown", "royal_crown",
                "fire_aura", "spark_aura"}) {
            registerOne("textures/gui/cards", card);
        }
    }

    private static void registerOne(String folder, String name) {
        ResourceLocation loc = new ResourceLocation(CosmeticMod.MOD_ID, folder + "/" + name + ".png");
        String path = "/assets/" + CosmeticMod.MOD_ID + "/" + folder + "/" + name + ".png";
        try (InputStream in = CosmeticTextures.class.getResourceAsStream(path)) {
            if (in == null) {
                LOGGER.warn("[CosmeticTextures] Missing in jar: {}", path);
                return;
            }
            NativeImage image = NativeImage.read(in);
            DynamicTexture texture = new DynamicTexture(image);
            // Smooth linear filtering for high-res card/preview art; no mipmaps (they bleed
            // transparent edges into dark halos at small GUI sizes).
            texture.setFilter(true, false);
            Minecraft.getInstance().getTextureManager().register(loc, texture);
            LOGGER.info("[CosmeticTextures] Registered {}", loc);
        } catch (Exception e) {
            LOGGER.warn("[CosmeticTextures] Failed to load {}: {}", path, e.toString());
        }
    }
}

package com.coint.cosmetics.item;

import com.coint.cosmetics.CosmeticMod;
import com.coint.cosmetics.api.CosmeticAnchor;
import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.api.CosmeticModelData;
import com.coint.cosmetics.api.CosmeticPlacement;
import com.coint.cosmetics.api.PaletteCosmetic;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

import java.util.List;

/**
 * Drone backpack: a quadcopter pack strapped to the player's back, rotors spinning.
 * <p>
 * Geometry, UV and animation are based on the "drone backpack" model from
 * <b>Weaver's Cosmetics</b> (Weaver_66), reworked and re-exported for COINT. The credit is also
 * kept in the item description (see the lang files).
 * <p>
 * The model is authored in body-armor coordinates (armorBody bone, y 7..32 px), so it hangs on
 * the torso anchor without extra offsets; the 180-degree Z roll undoes the entity renderer flip.
 */
public class DroneBackpack extends CosmeticItemBase implements PaletteCosmetic {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("quadcopter_idle");

    private static final List<Variant> PALETTE = List.of(
            new Variant("white", "coint_cosmetics.variant.white",
                    texture("drone_backpack"), 0xFFE8EBEF),
            new Variant("black", "coint_cosmetics.variant.black",
                    texture("drone_backpack_black"), 0xFF33373D),
            new Variant("blue", "coint_cosmetics.variant.blue",
                    texture("drone_backpack_blue"), 0xFF3F86D8),
            new Variant("red", "coint_cosmetics.variant.red",
                    texture("drone_backpack_red"), 0xFFC8453F));

    /** TEMP: black/blue/red variants are disabled for now; only the white one is offered. */
    private static final List<Variant> ACTIVE_PALETTE = List.of(PALETTE.get(0));

    public DroneBackpack(Properties properties) {
        super(properties);
    }

    private static ResourceLocation texture(String name) {
        return new ResourceLocation(CosmeticMod.MOD_ID, "textures/models/" + name + ".png");
    }

    @Override
    public List<Variant> palette() {
        return ACTIVE_PALETTE;
    }

    /** The texture is chosen by the palette; geo and animation stay the same for every colour. */
    @Override
    public CosmeticModelData modelData() {
        return new CosmeticModelData(
                new ResourceLocation(CosmeticMod.MOD_ID, "geo/drone_backpack.geo.json"),
                PALETTE.get(0).texture(),
                new ResourceLocation(CosmeticMod.MOD_ID, "animations/drone_backpack.animation.json"));
    }

    @Override
    public CosmeticCategory category() {
        return CosmeticCategory.BACK;
    }

    @Override
    public CosmeticPlacement placement() {
        // Same reference frame as the wings (BODY anchor + Z roll). The pack is a bit taller
        // (y 7.4..31.7 px vs 6.7..28 for the wings), so it sits slightly higher and hugs the
        // back surface (its own geometry is already at z 2..5 px).
        return new CosmeticPlacement(CosmeticAnchor.BODY,
                0.0F, 1.524F, 0.0F, 0.0F, 0.0F, 180.0F, 1.0F);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "idle", 0,
                state -> {
                    state.setAnimation(IDLE);
                    return PlayState.CONTINUE;
                }));
    }
}

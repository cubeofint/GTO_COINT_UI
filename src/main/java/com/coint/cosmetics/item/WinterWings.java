package com.coint.cosmetics.item;

import com.coint.cosmetics.CosmeticMod;
import com.coint.cosmetics.api.CosmeticModelData;
import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.api.CosmeticPreviewState;
import com.coint.cosmetics.api.CosmeticVariants;
import com.coint.cosmetics.api.PaletteCosmetic;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

import java.util.List;

/**
 * Winter wings: a flattened pair of wings on the player's back, animated by {@code animationIdle}.
 *
 * <p>All three colour schemes share one geo and one animation clip; the colour is a palette
 * variant stored in the item stack's NBT (see {@link PaletteCosmetic}). The two older standalone
 * items ({@code winter_wings_krasnoe_i_beloe}, {@code winter_wings_black_and_teal}) are still
 * registered for compatibility but hidden from the menu and migrated on login.</p>
 */
public class WinterWings extends CosmeticItemBase implements PaletteCosmetic {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animationIdle");
    private static final RawAnimation PREVIEW = RawAnimation.begin().thenLoop("animationPreview");

    private static final List<Variant> PALETTE = List.of(
            new Variant("winter", "coint_cosmetics.variant.winter",
                    texture("winter_wings"), 0xFF6FB3F5),
            new Variant("red_white", "coint_cosmetics.variant.red_white",
                    texture("winter_wings_krasnoe_i_beloe"), 0xFFE05A5A),
            new Variant("black_teal", "coint_cosmetics.variant.black_teal",
                    texture("winter_wings_black_and_teal"), 0xFF3ACFC0));

    public WinterWings(Properties properties) {
        super(properties);
    }

    private static ResourceLocation texture(String name) {
        return new ResourceLocation(CosmeticMod.MOD_ID, "textures/models/" + name + ".png");
    }

    @Override
    public List<Variant> palette() {
        return PALETTE;
    }

    @Override
    public String legacyVariantId() {
        return CosmeticVariants.legacyVariantId(CosmeticVariants.idOf(this));
    }

    @Override
    public String canonicalId() {
        return CosmeticVariants.canonicalId(CosmeticVariants.idOf(this));
    }

    @Override
    public boolean hiddenFromMenu() {
        return canonicalId() != null;
    }

    @Override
    public CosmeticCategory category() {
        return CosmeticCategory.BACK;
    }

    @Override
    public boolean isPremium() {
        return true; // Donate-only.
    }

    @Override
    public boolean hasSettings() {
        return true;
    }

    /**
     * All wing variants reuse the base geo/animation; only the texture follows the item id
     * ({@code textures/models/winter_wings_krasnoe_i_beloe.png}, ...).
     */
    @Override
    public CosmeticModelData modelData() {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(this);
        String path = id == null ? "winter_wings" : id.getPath();
        return new CosmeticModelData(
                new ResourceLocation(CosmeticMod.MOD_ID, "geo/winter_wings.geo.json"),
                new ResourceLocation(CosmeticMod.MOD_ID, "textures/models/" + path + ".png"),
                new ResourceLocation(CosmeticMod.MOD_ID, "animations/winter_wings.animation.json"));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "idle", 0,
                state -> {
                    state.setAnimation(CosmeticPreviewState.PREVIEWING ? PREVIEW : IDLE);
                    return PlayState.CONTINUE;
                }));
    }
}

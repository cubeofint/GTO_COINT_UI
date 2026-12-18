package com.coint.cosmetics.item;

import com.coint.cosmetics.CosmeticMod;
import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.api.CosmeticAnchor;
import com.coint.cosmetics.api.CosmeticPlacement;
import com.coint.cosmetics.api.PaletteCosmetic;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

import java.util.List;

/**
 * Winter Fox: a small companion that can sit on the player's head, left shoulder or right
 * shoulder. The seat is a {@link PaletteCosmetic} variant stored in the worn stack's NBT, so it
 * syncs like the colour palettes of wings/drone packs; each variant resolves its own
 * {@link CosmeticPlacement} (head seat follows head rotation, shoulders follow the torso).
 * <p>
 * The model is authored in player-model coordinates, so it attaches to the body/head origin
 * without an extra base offset; the entity renderer applies a 180-degree Z roll which the
 * placement cancels.
 */
public class WinterFox extends CosmeticItemBase implements PaletteCosmetic {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("FoxanimationIdle");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(CosmeticMod.MOD_ID, "textures/models/winter_fox.png");

    private static final List<Variant> PALETTE = List.of(
            new Variant("left", "coint_cosmetics.variant.left", TEXTURE, 0xFF5CC8FF),
            new Variant("head", "coint_cosmetics.variant.head", TEXTURE, 0xFFB388FF),
            new Variant("right", "coint_cosmetics.variant.right", TEXTURE, 0xFFFFB74D));

    private static final CosmeticPlacement PLACE_HEAD = new CosmeticPlacement(CosmeticAnchor.HEAD,
            0.91F, 1.025F, -0.54F, 0.0F, 0.0F, 180.0F, 1.0F);
    private static final CosmeticPlacement PLACE_LEFT = new CosmeticPlacement(CosmeticAnchor.BODY,
            1.323F, 1.525F, -0.50535214F, 0.0F, 0.0F, 180.0F, 1.0F);
    private static final CosmeticPlacement PLACE_RIGHT = new CosmeticPlacement(CosmeticAnchor.BODY,
            0.56F, 1.525F, -0.54F, 0.0F, 0.0F, 180.0F, 1.0F);

    public WinterFox(Properties properties) {
        super(properties, true); // donate cosmetic
    }

    @Override
    public CosmeticCategory category() {
        return CosmeticCategory.PET;
    }

    @Override
    public List<Variant> palette() {
        return PALETTE;
    }

    /** Right shoulder stays the default so existing wearers keep their fox where it was. */
    @Override
    public Variant defaultVariant() {
        for (Variant variant : PALETTE) {
            if ("right".equals(variant.id())) return variant;
        }
        return PALETTE.get(0);
    }

    @Override
    public String menuLabelKey() {
        return "coint_cosmetics.menu.seat";
    }

    @Override
    public boolean variantsAsButtons() {
        return true;
    }

    @Override
    public CosmeticPlacement placement() {
        return PLACE_RIGHT;
    }

    @Override
    public CosmeticPlacement placementForVariant(String variantId) {
        if ("head".equals(variantId)) {
            return PLACE_HEAD;
        }
        if ("left".equals(variantId)) {
            return PLACE_LEFT;
        }
        return PLACE_RIGHT;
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

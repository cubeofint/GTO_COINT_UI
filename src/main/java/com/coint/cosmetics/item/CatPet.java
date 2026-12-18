package com.coint.cosmetics.item;

import com.coint.cosmetics.CosmeticMod;
import com.coint.cosmetics.api.CosmeticAnchor;
import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.api.CosmeticModelData;
import com.coint.cosmetics.api.CosmeticPlacement;
import com.coint.cosmetics.api.PaletteCosmetic;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.registries.ForgeRegistries;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * COINT cats: Ryzhik the Maine Coon and his five colourways. All six share the same rig,
 * geometry and animation clips; only the 512x512 atlas (and item id) differs.
 *
 * <p>Seat and motion work exactly like {@link Drakosha}: the cat sits on the player's head, left
 * shoulder or right shoulder (a {@link PaletteCosmetic} variant stored in the worn stack's NBT),
 * plays {@code idle} most of the time and occasionally interrupts it with a weighted random wink
 * / curious / stretch clip (stretch is the rarest).</p>
 */
public class CatPet extends CosmeticItemBase implements PaletteCosmetic {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WINK = RawAnimation.begin().thenPlay("wink").thenLoop("idle");
    private static final RawAnimation CURIOUS = RawAnimation.begin().thenPlay("curious").thenLoop("idle");
    private static final RawAnimation STRETCH = RawAnimation.begin().thenPlay("stretch").thenLoop("idle");

    // Cat rig is ~13% taller than Drakosha (18.85 vs 16.6 px), so the same seat offsets at a
    // slightly smaller scale keep the same on-shoulder size. Head seat follows HEAD, shoulders
    // follow the torso.
    private static final CosmeticPlacement PLACE_HEAD = new CosmeticPlacement(CosmeticAnchor.HEAD,
            0.0F, -0.50F, 0.0F, 0.0F, 0.0F, 180.0F, 0.37F);
    private static final CosmeticPlacement PLACE_LEFT = new CosmeticPlacement(CosmeticAnchor.BODY,
            0.362F, 0.0F, 0.0F, 0.0F, 0.0F, 180.0F, 0.37F);
    private static final CosmeticPlacement PLACE_RIGHT = new CosmeticPlacement(CosmeticAnchor.BODY,
            -0.348F, 0.0F, 0.0F, 0.0F, 0.0F, 180.0F, 0.37F);

    /** Clip lengths in ticks (20 ticks/s) from the authored animation file. */
    private static final double WINK_TICKS = 2.4D * 20.0D;
    private static final double CURIOUS_TICKS = 3.2D * 20.0D;
    private static final double STRETCH_TICKS = 3.2D * 20.0D;

    private static final Map<Integer, Timeline> TIMELINES = new ConcurrentHashMap<>();

    public CatPet(Properties properties) {
        super(properties, true); // donate cosmetic
    }

    private static String itemId(CatPet cat) {
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(cat);
        return key == null ? "ryzhik" : key.getPath();
    }

    private static ResourceLocation texture(String id) {
        return new ResourceLocation(CosmeticMod.MOD_ID, "textures/models/" + id + ".png");
    }

    @Override
    public CosmeticModelData modelData() {
        return new CosmeticModelData(
                new ResourceLocation(CosmeticMod.MOD_ID, "geo/cats.geo.json"),
                texture(itemId(this)),
                new ResourceLocation(CosmeticMod.MOD_ID, "animations/cats.animation.json"));
    }

    @Override
    public CosmeticCategory category() {
        return CosmeticCategory.PET;
    }

    @Override
    public List<Variant> palette() {
        ResourceLocation tex = texture(itemId(this));
        return List.of(
                new Variant("left", "coint_cosmetics.variant.left", tex, 0xFF5CC8FF),
                new Variant("head", "coint_cosmetics.variant.head", tex, 0xFFB388FF),
                new Variant("right", "coint_cosmetics.variant.right", tex, 0xFFFFB74D));
    }

    @Override
    public Variant defaultVariant() {
        for (Variant variant : palette()) {
            if ("right".equals(variant.id())) return variant;
        }
        return palette().get(0);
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
        controllers.add(new AnimationController<>(this, "cat", 0, this::petState));
    }

    private PlayState petState(AnimationState<CatPet> state) {
        Entity wearer = state.getData(DataTickets.ENTITY);
        int key = wearer != null ? wearer.getId() : 0;
        Object rawTick = state.getData(DataTickets.TICK);
        double tick = rawTick instanceof Number n ? n.doubleValue() : 0.0D;
        if (TIMELINES.size() > 256) TIMELINES.clear();
        Timeline timeline = TIMELINES.computeIfAbsent(key, Timeline::new);
        state.setAnimation(timeline.update(tick));
        return PlayState.CONTINUE;
    }

    /** Per-wearer weighted random scheduler: idle most often, then wink, curious, stretch. */
    private static final class Timeline {
        private final Random random;
        private RawAnimation current = IDLE;
        private boolean playingClip;
        private double clipEnd;
        private double nextRoll = -1.0D;

        Timeline(int key) {
            this.random = new Random(key * 0x9E3779B97F4A7C15L + 0x5DEECE66DL);
        }

        RawAnimation update(double tick) {
            if (nextRoll < 0.0D) {
                // Start with a calm idle stretch before the first random emote.
                nextRoll = tick + 60.0D + random.nextInt(100);
                return current;
            }
            if (playingClip && tick >= clipEnd) {
                playingClip = false;
                current = IDLE;
            }
            if (!playingClip && tick >= nextRoll) {
                int roll = random.nextInt(100);
                if (roll < 55) {
                    // Idle: stays the default, just schedule the next check a bit later.
                    current = IDLE;
                    nextRoll = tick + 80.0D + random.nextInt(80);
                } else if (roll < 77) {
                    current = WINK;
                    playingClip = true;
                    clipEnd = tick + WINK_TICKS;
                    nextRoll = clipEnd + 50.0D + random.nextInt(70);
                } else if (roll < 93) {
                    current = CURIOUS;
                    playingClip = true;
                    clipEnd = tick + CURIOUS_TICKS;
                    nextRoll = clipEnd + 50.0D + random.nextInt(70);
                } else {
                    current = STRETCH;
                    playingClip = true;
                    clipEnd = tick + STRETCH_TICKS;
                    nextRoll = clipEnd + 70.0D + random.nextInt(80);
                }
            }
            return current;
        }
    }
}

package com.coint.cosmetics.api;

/**
 * Cosmetic categories. Each category is an independent slot, so a player can wear one
 * cosmetic per category at the same time (hat + medal + aura, ...).
 * <p>
 * To add a category: add a constant here, then give it a default placement. Rendering works
 * automatically through {@code CosmeticRenderers}; override that registry only for categories
 * that need special drawing (e.g. auras).
 */
public enum CosmeticCategory {
    /** Hats, helmets, hair. Attached to the head, origin at the neck. */
    HEAD("head", new CosmeticPlacement(CosmeticAnchor.HEAD,
            0.0F, -9.0F * CosmeticPlacement.PIXEL, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F)),

    /**
     * Second head slot (grouped under HEAD in the menu): lets headgear and an extra head
     * accessory — e.g. a visor plus antlers — be worn at the same time.
     */
    HEAD_EXTRA("head_extra", new CosmeticPlacement(CosmeticAnchor.HEAD,
            0.0F, -9.0F * CosmeticPlacement.PIXEL, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F)),

    /**
     * Third head slot (grouped under HEAD in the menu): face wear such as respirators, so a
     * visor, a face mask and antlers can all be worn together.
     */
    HEAD_FACE("head_face", new CosmeticPlacement(CosmeticAnchor.HEAD,
            0.0F, -9.0F * CosmeticPlacement.PIXEL, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F)),

    /**
     * Fourth head slot (grouped under HEAD in the menu): eye/face visors, independent from hats,
     * horns, halos and head accessories so a visor can be worn together with them.
     */
    HEAD_VISOR("head_visor", new CosmeticPlacement(CosmeticAnchor.HEAD,
            0.0F, -9.0F * CosmeticPlacement.PIXEL, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F)),

    /** Necklaces, scarves, ties. Hangs on the front of the chest. */
    NECK("neck", new CosmeticPlacement(CosmeticAnchor.BODY,
            0.0F, 3.0F * CosmeticPlacement.PIXEL, -5.0F * CosmeticPlacement.PIXEL, 0.0F, 0.0F, 0.0F, 1.0F)),

    /**
     * Visual group shown in the menu. Actual body pieces use the *_ANCHOR slots below;
     * BODY itself is never assigned to an item, it only groups them in one menu category.
     */
    BODY("body", new CosmeticPlacement(CosmeticAnchor.BODY,
            2.0F * CosmeticPlacement.PIXEL, 3.5F * CosmeticPlacement.PIXEL, -2.6F * CosmeticPlacement.PIXEL,
            0.0F, 0.0F, 180.0F, 1.0F)),

    /**
     * Medal anchor: one of six staff medals is worn here. They switch between each other
     * (equipping a different medal replaces the current one). Position kept from the old BODY.
     */
    MEDAL_ANCHOR("medal_anchor", new CosmeticPlacement(CosmeticAnchor.BODY,
            2.0F * CosmeticPlacement.PIXEL, 3.5F * CosmeticPlacement.PIXEL, -2.6F * CosmeticPlacement.PIXEL,
            0.0F, 0.0F, 180.0F, 1.0F)),

    /**
     * Extra body anchors for other cosmetics (badges, pins, whatever). Each is an independent
     * slot so several pieces can be worn on the chest at once without replacing each other.
     * Offsets are spread out so attached models do not overlap the medal or one another.
     */
    BODY_ANCHOR_1("body_anchor_1", new CosmeticPlacement(CosmeticAnchor.BODY,
            -3.0F * CosmeticPlacement.PIXEL, 3.5F * CosmeticPlacement.PIXEL, -2.6F * CosmeticPlacement.PIXEL,
            0.0F, 0.0F, 180.0F, 1.0F)),
    BODY_ANCHOR_2("body_anchor_2", new CosmeticPlacement(CosmeticAnchor.BODY,
            6.0F * CosmeticPlacement.PIXEL, 7.0F * CosmeticPlacement.PIXEL, -2.6F * CosmeticPlacement.PIXEL,
            0.0F, 0.0F, 180.0F, 1.0F)),
    BODY_ANCHOR_3("body_anchor_3", new CosmeticPlacement(CosmeticAnchor.BODY,
            -6.0F * CosmeticPlacement.PIXEL, 7.0F * CosmeticPlacement.PIXEL, -2.6F * CosmeticPlacement.PIXEL,
            0.0F, 0.0F, 180.0F, 1.0F)),

    /** Wings, capes, backpacks. Attached to the torso, 1 block lower and 0.5 to the player's left. */
    BACK("back", new CosmeticPlacement(CosmeticAnchor.BODY,
            0.5F, 1.0F + CosmeticPlacement.PIXEL, 2.0F * CosmeticPlacement.PIXEL,
            0.0F, 0.0F, 180.0F, 1.0F)),

    /** Knee pads, boots, belts worn lower. */
    LEGS("legs", new CosmeticPlacement(CosmeticAnchor.BODY,
            0.0F, 12.0F * CosmeticPlacement.PIXEL, -4.0F * CosmeticPlacement.PIXEL, 0.0F, 0.0F, 0.0F, 1.0F)),

    /** Companion pet. Not attached to the player model; rendered by its own handler. */
    PET("pet", CosmeticPlacement.NONE),

    /** Aura / full-body effect. Anchored at the player's feet, 1 block lower, world-aligned. */
    AURA("aura", new CosmeticPlacement(CosmeticAnchor.NONE,
            0.0F, 1.5F, 0.0F, 0.0F, 0.0F, 180.0F, 1.0F));

    private final String id;
    private final CosmeticPlacement defaultPlacement;

    CosmeticCategory(String id, CosmeticPlacement defaultPlacement) {
        this.id = id;
        this.defaultPlacement = defaultPlacement;
    }

    /** Stable id used in NBT and network packets. */
    public String id() {
        return this.id;
    }

    public CosmeticPlacement defaultPlacement() {
        return this.defaultPlacement;
    }

    /** Language key of the category display name. */
    public String displayNameKey() {
        return "coint_cosmetics.category." + this.id;
    }

    public static CosmeticCategory byId(String id) {
        for (CosmeticCategory category : values()) {
            if (category.id.equals(id)) {
                return category;
            }
        }
        return null;
    }
}

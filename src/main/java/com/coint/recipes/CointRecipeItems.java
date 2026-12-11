package com.coint.recipes;

import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;

/**
 * The 12 endgame resources of the Stargate project.
 *
 * <p>Textures are 16x128 animated strips (8 frames) with a matching {@code .mcmeta};
 * item models are plain {@code item/generated} and point at the same texture.</p>
 */
public final class CointRecipeItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, CointRecipesMod.MOD_ID);

    public static final List<RegistryObject<Item>> ORDER = new ArrayList<>();

    private CointRecipeItems() {}

    private static RegistryObject<Item> register(String id) {
        String key = "item." + CointRecipesMod.MOD_ID + "." + id;
        RegistryObject<Item> item = ITEMS.register(id,
                () -> new CointRecipeItem(new Item.Properties().stacksTo(64), key + ".desc"));
        ORDER.add(item);
        return item;
    }

    // Tier 1 — Photonic Loom
    public static final RegistryObject<Item> PHOTONIC_LATTICE = register("photonic_lattice");
    public static final RegistryObject<Item> SPACETIME_WEAVE = register("spacetime_weave");
    public static final RegistryObject<Item> NULL_PHASE_CONDUIT = register("null_phase_conduit");
    public static final RegistryObject<Item> QUANTUM_FOAM_CAPACITOR = register("quantum_foam_capacitor");
    public static final RegistryObject<Item> EVENT_HORIZON_MEMBRANE = register("event_horizon_membrane");
    public static final RegistryObject<Item> CHEVRON_ACTUATOR = register("chevron_actuator");

    // Tier 2 — Spacetime Compression Chamber
    public static final RegistryObject<Item> GATE_ADDRESS_MATRIX = register("gate_address_matrix");
    public static final RegistryObject<Item> DIALING_CORE = register("dialing_core");
    public static final RegistryObject<Item> WORMHOLE_STABILIZER = register("wormhole_stabilizer");
    public static final RegistryObject<Item> ZERO_POINT_INITIATOR = register("zero_point_initiator");

    // Tier 3 — Stargate Foundry
    public static final RegistryObject<Item> STARGATE_FRAME_SEGMENT = register("stargate_frame_segment");
    public static final RegistryObject<Item> STARGATE_KEY = register("stargate_key");
}

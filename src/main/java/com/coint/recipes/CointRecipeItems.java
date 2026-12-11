package com.coint.recipes;

import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;

/**
 * The 47 endgame resources of the Stargate project (12 original + 35 expansion).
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

    // Resource expansion — Exotic & Photonic (12)
    public static final RegistryObject<Item> PHOTON_SOLITON = register("photon_soliton");
    public static final RegistryObject<Item> ENTANGLED_PHOTON_PAIR = register("entangled_photon_pair");
    public static final RegistryObject<Item> TOPOLOGICAL_ANOMALY_SHARD = register("topological_anomaly_shard");
    public static final RegistryObject<Item> NEGATIVE_INDEX_METAMATERIAL = register("negative_index_metamaterial");
    public static final RegistryObject<Item> CASIMIR_VACUUM_CELL = register("casimir_vacuum_cell");
    public static final RegistryObject<Item> CHRONON_OSCILLATOR = register("chronon_oscillator");
    public static final RegistryObject<Item> GRAVITON_POLARIZER = register("graviton_polarizer");
    public static final RegistryObject<Item> DARK_MATTER_CLATHRATE = register("dark_matter_clathrate");
    public static final RegistryObject<Item> DARK_ENERGY_CONDENSATE = register("dark_energy_condensate");
    public static final RegistryObject<Item> ANTIMATTER_PLASMA_TORUS = register("antimatter_plasma_torus");
    public static final RegistryObject<Item> COSMIC_STRING_FILAMENT = register("cosmic_string_filament");
    public static final RegistryObject<Item> NAKED_SINGULARITY_SEED = register("naked_singularity_seed");

    // Resource expansion — Gate & Control (11; DHD postponed)
    public static final RegistryObject<Item> CHEVRON_PLASMA_LENS = register("chevron_plasma_lens");
    public static final RegistryObject<Item> ADDRESS_CRYSTAL = register("address_crystal");
    public static final RegistryObject<Item> GLYPH_SIGIL = register("glyph_sigil");
    public static final RegistryObject<Item> HORIZON_FIELD_EMITTER = register("horizon_field_emitter");
    public static final RegistryObject<Item> TIDAL_DAMPER = register("tidal_damper");
    public static final RegistryObject<Item> SUBSPACE_NAV_BEACON = register("subspace_nav_beacon");
    public static final RegistryObject<Item> NAQUADAH_CHEVRON_BANK = register("naquadah_chevron_bank");
    public static final RegistryObject<Item> GATE_INTERFACE_PORT = register("gate_interface_port");
    public static final RegistryObject<Item> HANDSHAKE_PROTOCOL_WAFER = register("handshake_protocol_wafer");
    public static final RegistryObject<Item> PHASE_SCANNER = register("phase_scanner");
    public static final RegistryObject<Item> OVERRIDE_KEY = register("override_key");

    // Resource expansion — Industry & Containment (12)
    public static final RegistryObject<Item> CRYO_SUPERCONDUCTOR_BUS = register("cryo_superconductor_bus");
    public static final RegistryObject<Item> NULL_CREEP_ALLOY = register("null_creep_alloy");
    public static final RegistryObject<Item> PLASMA_ARC_CHANNEL = register("plasma_arc_channel");
    public static final RegistryObject<Item> PHASE_CHANGE_CRYOCOOLER = register("phase_change_cryocooler");
    public static final RegistryObject<Item> NANO_ASSEMBLER_SWARM = register("nano_assembler_swarm");
    public static final RegistryObject<Item> CONTAINMENT_FIELD_EMITTER = register("containment_field_emitter");
    public static final RegistryObject<Item> ABLATIVE_SHIELD_TILE = register("ablative_shield_tile");
    public static final RegistryObject<Item> GRAIN_REFINER_CATALYST = register("grain_refiner_catalyst");
    public static final RegistryObject<Item> FLUX_GETTER_CARTRIDGE = register("flux_getter_cartridge");
    public static final RegistryObject<Item> REACTOR_LINER_SEGMENT = register("reactor_liner_segment");
    public static final RegistryObject<Item> PIEZO_STEPPER_DRIVE = register("piezo_stepper_drive");
    public static final RegistryObject<Item> SUPERFLUID_HEAT_SINK = register("superfluid_heat_sink");
}

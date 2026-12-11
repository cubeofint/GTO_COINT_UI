"""Generate the COINT recipe tree (GT recipes + workbench shaped recipes).

Deterministic output; run from the repository root:
    python src/tools/gen_recipe_tree.py

GT recipes are written to docs/recipes/expansion.json (and copied to the
instance config by the deployment step). Workbench recipes are written to
src/main/resources/data/coint_blocks/recipes/crafting/.
"""

from __future__ import annotations

import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
GT_OUT = ROOT / "docs" / "recipes" / "expansion.json"
WB_OUT = ROOT / "src" / "main" / "resources" / "data" / "coint_blocks" / "recipes" / "crafting"

NS = "coint_recipes"

# IDs that are not yet confirmed in the pack are redirected to a close,
# already-used equivalent. Keep this table explicit and review it in EMI.
SUBSTITUTIONS = {
    "gtocore:photonium_bolt": "gtocore:photonium_plate",
    "gtocore:infinity_foil": "gtocore:infinity_plate",
    "gtocore:eternity_foil": "gtocore:eternity_plate",
    "gtceu:cupronickel_coil": "gtceu:cupronickel_coil_block",
    "gtceu:naquadah_alloy_frame": "gtceu:naquadah_alloy_plate",
}


def norm(entry: dict) -> dict:
    if "item" in entry:
        entry = dict(entry)
        entry["item"] = SUBSTITUTIONS.get(entry["item"], entry["item"])
    return entry


def item(name: str, count: int = 1, **kwargs) -> dict:
    out = {"item": name, "count": count}
    out.update(kwargs)
    return norm(out)


def tag(name: str, count: int = 1) -> dict:
    return {"tag": name, "count": count}


def fluid(name: str, amount: int) -> dict:
    return {"fluid": name, "amount": amount}


def gt(recipe_id: str, inputs: list[dict], outputs: list[dict], duration: int,
       fluids: list[dict] | None = None, recipe_type: str = "gtceu:assembler") -> dict:
    recipe = {
        "enabled": True,
        "type": recipe_type,
        "id": recipe_id,
        "duration": duration,
        "eut": 2147483647,
        "item_inputs": [norm(x) for x in inputs],
        "item_outputs": outputs,
    }
    if fluids:
        recipe["fluid_inputs"] = fluids
    return recipe


# ---------------------------------------------------------------------------
# GT recipes: original 11 (T1/T2/T3) + 23 expansion
# ---------------------------------------------------------------------------

GT_RECIPES: list[dict] = []


def add(*args, **kwargs):
    GT_RECIPES.append(gt(*args, **kwargs))


# --- Original T1: Photonic Loom -------------------------------------------
add(f"{NS}:photonic_lattice",
    [item("gtocore:photonium_plate", 4), item("gtocore:infinity_foil", 2),
     item("gtocore:photon_carrying_wafer", 2), tag("gtceu:circuits/max", 1)],
    [item(f"{NS}:photonic_lattice", 2)], 1200,
    [fluid("gtocore:spacetime", 1000)])

add(f"{NS}:spacetime_weave",
    [item("gtocore:eternity_plate", 2), item("gtocore:bedrockium_dust", 4),
     item("gtocore:chaos_shard", 1)],
    [item(f"{NS}:spacetime_weave", 2)], 1200,
    [fluid("gtocore:spacetime", 2000)])

add(f"{NS}:null_phase_conduit",
    [item("gtocore:chaos_infinity_alloy_plate", 4), item("gtceu:neutronium_plate", 2),
     item("gtceu:naquadah_alloy_frame", 1), tag("gtceu:circuits/max", 1)],
    [item(f"{NS}:null_phase_conduit", 4)], 1200,
    [fluid("gtceu:soldering_alloy", 1000)])

add(f"{NS}:quantum_foam_capacitor",
    [item("gtocore:infinity_plate", 2), item("gtocore:infinity_singularity", 1),
     item("gtceu:opv_electric_motor", 4), tag("gtceu:circuits/max", 1)],
    [item(f"{NS}:quantum_foam_capacitor", 2)], 1200,
    [fluid("gtocore:spacetime", 2000)])

add(f"{NS}:event_horizon_membrane",
    [item("gtocore:eternity_foil", 2), item("gtocore:chaos_shard", 1),
     item("gtocore:bedrockium_dust", 4)],
    [item(f"{NS}:event_horizon_membrane", 2)], 1200,
    [fluid("gtocore:spacetime", 1000)])

add(f"{NS}:chevron_actuator",
    [item("gtceu:tritanium_gear", 4), item("gtceu:naquadah_alloy_rod", 2),
     item("gtocore:photonium_bolt", 2), item("gtceu:opv_electric_motor", 1)],
    [item(f"{NS}:chevron_actuator", 4)], 1200,
    [fluid("gtceu:soldering_alloy", 500)])

# --- Original T2: Spacetime Compression Chamber ---------------------------
add(f"{NS}:gate_address_matrix",
    [item(f"{NS}:photonic_lattice", 2), item("gtocore:eternity_catalyst", 1),
     item("gtocore:chaos_shard", 4), tag("gtceu:circuits/max", 4)],
    [item(f"{NS}:gate_address_matrix", 1)], 2400,
    [fluid("gtocore:spacetime", 1000)])

add(f"{NS}:dialing_core",
    [item(f"{NS}:photonic_lattice", 2), item(f"{NS}:gate_address_matrix", 1),
     item("gtocore:max_sensor", 1), item("gtocore:max_emitter", 1),
     tag("gtceu:circuits/max", 4)],
    [item(f"{NS}:dialing_core", 1)], 2400)

add(f"{NS}:wormhole_stabilizer",
    [item(f"{NS}:spacetime_weave", 2), item(f"{NS}:event_horizon_membrane", 1),
     item("gtocore:microwormhole_generator", 1), tag("gtceu:circuits/max", 4)],
    [item(f"{NS}:wormhole_stabilizer", 1)], 3600,
    [fluid("gtocore:spacetime", 2000)])

add(f"{NS}:zero_point_initiator",
    [item(f"{NS}:quantum_foam_capacitor", 2), item("gtocore:infinity_catalyst", 1),
     item("gtocore:spacetime_catalyst", 1), item("gtocore:max_field_generator", 1)],
    [item(f"{NS}:zero_point_initiator", 1)], 3600,
    [fluid("gtocore:spacetime", 2000)])

# --- Original T3: Stargate Foundry ---------------------------------------
add(f"{NS}:stargate_frame_segment",
    [item("gtocore:photonium_frame", 1), item(f"{NS}:null_phase_conduit", 1),
     item(f"{NS}:chevron_actuator", 1), item("gtocore:space_elevator_support", 1),
     item("gtocore:infinity_plate", 2), item("gtocore:eternity_plate", 2)],
    [item(f"{NS}:stargate_frame_segment", 1)], 3600,
    [fluid("gtocore:spacetime", 2000)])

# --- Expansion T1: Photonic Loom -----------------------------------------
add(f"{NS}:photon_soliton",
    [item("gtocore:photonium_plate", 4), item("gtocore:infinity_foil", 2),
     item("gtocore:photon_carrying_wafer", 1), tag("gtceu:circuits/max", 1)],
    [item(f"{NS}:photon_soliton", 4)], 1200,
    [fluid("gtocore:spacetime", 1000)])

add(f"{NS}:entangled_photon_pair",
    [item(f"{NS}:photon_soliton", 2), item(f"{NS}:photonic_lattice", 1),
     item("gtocore:photonium_plate", 1), tag("gtceu:circuits/max", 1)],
    [item(f"{NS}:entangled_photon_pair", 2)], 1800,
    [fluid("gtocore:spacetime", 500)])

add(f"{NS}:topological_anomaly_shard",
    [item("gtocore:chaos_shard", 1), item("gtocore:bedrockium_dust", 2),
     item(f"{NS}:photon_soliton", 1), tag("gtceu:circuits/max", 1)],
    [item(f"{NS}:topological_anomaly_shard", 2)], 1800,
    [fluid("gtocore:spacetime", 1000)])

add(f"{NS}:chevron_plasma_lens",
    [item("gtocore:photonium_plate", 4), item("gtceu:naquadah_alloy_ring", 2),
     item("gtocore:photonium_bolt", 2), tag("gtceu:circuits/max", 1)],
    [item(f"{NS}:chevron_plasma_lens", 4)], 900,
    [fluid("gtocore:spacetime", 500)])

add(f"{NS}:address_crystal",
    [item(f"{NS}:glyph_sigil", 2), item("gtceu:naquadah_alloy_dust", 4),
     item("gtocore:photonium_plate", 2)],
    [item(f"{NS}:address_crystal", 2)], 1200,
    [fluid("gtocore:spacetime", 500)])

add(f"{NS}:glyph_sigil",
    [item("gtceu:naquadah_alloy_plate", 2), item("gtceu:naquadah_alloy_foil", 1),
     item("gtocore:photonium_bolt", 1)],
    [item(f"{NS}:glyph_sigil", 4)], 600,
    [fluid("gtocore:spacetime", 250)])

add(f"{NS}:cryo_superconductor_bus",
    [item("gtocore:infinity_foil", 4), item("gtceu:naquadah_alloy_plate", 4),
     item(f"{NS}:phase_change_cryocooler", 2), item(f"{NS}:flux_getter_cartridge", 1)],
    [item(f"{NS}:cryo_superconductor_bus", 4)], 1200,
    [fluid("gtceu:soldering_alloy", 1000)])

add(f"{NS}:nano_assembler_swarm",
    [item("gtocore:photonium_plate", 2), item("gtceu:naquadah_alloy_rod", 2),
     item("gtocore:max_sensor", 1), tag("gtceu:circuits/max", 1),
     item(f"{NS}:negative_index_metamaterial", 1)],
    [item(f"{NS}:nano_assembler_swarm", 2)], 1200,
    [fluid("gtocore:spacetime", 1000)])

# --- Expansion T2: Spacetime Compression Chamber --------------------------
add(f"{NS}:casimir_vacuum_cell",
    [item(f"{NS}:quantum_foam_capacitor", 2), item(f"{NS}:null_phase_conduit", 2),
     item("gtocore:max_field_generator", 1), item("gtocore:infinity_plate", 1)],
    [item(f"{NS}:casimir_vacuum_cell", 2)], 2400,
    [fluid("gtocore:spacetime", 2000)])

add(f"{NS}:graviton_polarizer",
    [item(f"{NS}:event_horizon_membrane", 2), item(f"{NS}:null_phase_conduit", 2),
     item(f"{NS}:negative_index_metamaterial", 1),
     item("gtocore:graviton_field_constraint_casing", 1),
     item("gtocore:max_field_generator", 1)],
    [item(f"{NS}:graviton_polarizer", 2)], 3600,
    [fluid("gtocore:spacetime", 2000)])

add(f"{NS}:dark_matter_clathrate",
    [item("gtocore:infinity_singularity", 1), item("gtocore:bedrockium_dust", 4),
     item(f"{NS}:topological_anomaly_shard", 2), item("gtocore:max_sensor", 1)],
    [item(f"{NS}:dark_matter_clathrate", 2)], 3600,
    [fluid("gtocore:spacetime", 2000)])

add(f"{NS}:horizon_field_emitter",
    [item(f"{NS}:event_horizon_membrane", 2), item(f"{NS}:photonic_lattice", 1),
     item("gtocore:max_emitter", 2), item("gtocore:infinity_foil", 1),
     tag("gtceu:circuits/max", 4)],
    [item(f"{NS}:horizon_field_emitter", 2)], 2400,
    [fluid("gtocore:spacetime", 1000)])

add(f"{NS}:tidal_damper",
    [item(f"{NS}:spacetime_weave", 2), item(f"{NS}:null_phase_conduit", 2),
     item("gtceu:tritanium_spring", 4), item("gtocore:max_sensor", 1)],
    [item(f"{NS}:tidal_damper", 2)], 2400,
    [fluid("gtocore:spacetime", 1000)])

add(f"{NS}:subspace_nav_beacon",
    [item(f"{NS}:photonic_lattice", 1), item("gtceu:naquadah_alloy_rod", 4),
     item("gtocore:max_sensor", 2), item("gtocore:max_emitter", 1),
     tag("gtceu:circuits/max", 1)],
    [item(f"{NS}:subspace_nav_beacon", 2)], 2400,
    [fluid("gtocore:spacetime", 500)])

add(f"{NS}:plasma_arc_channel",
    [item("gtceu:tungsten_carbide_plate", 4),
     item("gtocore:chaos_infinity_alloy_plate", 2),
     item("gtocore:max_emitter", 2), item(f"{NS}:phase_change_cryocooler", 1),
     item(f"{NS}:flux_getter_cartridge", 1)],
    [item(f"{NS}:plasma_arc_channel", 2)], 2400,
    [fluid("gtocore:spacetime", 1000)])

add(f"{NS}:containment_field_emitter",
    [item("gtocore:chaos_infinity_alloy_plate", 4),
     item("gtocore:max_field_generator", 2), item("gtocore:max_emitter", 2),
     item("gtocore:graviton_field_constraint_casing", 1),
     item(f"{NS}:cryo_superconductor_bus", 1),
     item(f"{NS}:flux_getter_cartridge", 1)],
    [item(f"{NS}:containment_field_emitter", 2)], 2400,
    [fluid("gtocore:spacetime", 1000)])

# --- Expansion T3: Stargate Foundry --------------------------------------
add(f"{NS}:dark_energy_condensate",
    [item(f"{NS}:spacetime_weave", 2), item(f"{NS}:dark_matter_clathrate", 1),
     item("gtocore:spacetime_catalyst", 1), item("gtocore:chaos_shard", 4)],
    [item(f"{NS}:dark_energy_condensate", 2)], 6000,
    [fluid("gtocore:spacetime", 4000), fluid("gtocore:chaos", 2000)])

add(f"{NS}:antimatter_plasma_torus",
    [item(f"{NS}:quantum_foam_capacitor", 2), item(f"{NS}:casimir_vacuum_cell", 2),
     item("gtocore:annihilation_constrainer", 1),
     item("gtocore:max_field_generator", 2)],
    [item(f"{NS}:antimatter_plasma_torus", 2)], 6000,
    [fluid("gtocore:spacetime", 4000)])

add(f"{NS}:cosmic_string_filament",
    [item(f"{NS}:graviton_polarizer", 2), item(f"{NS}:dark_matter_clathrate", 1),
     item("gtocore:eternity_plate", 1), item("gtocore:max_emitter", 2)],
    [item(f"{NS}:cosmic_string_filament", 2)], 6000,
    [fluid("gtocore:spacetime", 4000)])

add(f"{NS}:naquadah_chevron_bank",
    [item("gtceu:naquadah_alloy_plate", 4), item("gtceu:naquadah_alloy_rod", 2),
     item(f"{NS}:quantum_foam_capacitor", 1), item("gtocore:infinity_plate", 2),
     item("gtocore:max_field_generator", 1), item(f"{NS}:chevron_plasma_lens", 1)],
    [item(f"{NS}:naquadah_chevron_bank", 2)], 3600,
    [fluid("gtocore:spacetime", 1000)])

add(f"{NS}:gate_interface_port",
    [item("gtocore:infinity_foil", 2), item("gtceu:naquadah_alloy_plate", 1),
     item(f"{NS}:handshake_protocol_wafer", 1), tag("gtceu:circuits/max", 4),
     item("gtocore:max_sensor", 1)],
    [item(f"{NS}:gate_interface_port", 4)], 1800,
    [fluid("gtocore:spacetime", 500)])

add(f"{NS}:null_creep_alloy",
    [item("gtocore:bedrockium_plate", 4),
     item("gtocore:chaos_infinity_alloy_plate", 2),
     item("gtceu:tungsten_carbide_plate", 2),
     item(f"{NS}:grain_refiner_catalyst", 1), item(f"{NS}:flux_getter_cartridge", 1)],
    [item(f"{NS}:null_creep_alloy", 2)], 3600,
    [fluid("gtocore:spacetime", 2000), fluid("gtocore:chaos", 1000)])

add(f"{NS}:reactor_liner_segment",
    [item("gtocore:bedrockium_plate", 4), item(f"{NS}:null_creep_alloy", 2),
     item("gtocore:chaos_infinity_alloy_plate", 2),
     item(f"{NS}:plasma_arc_channel", 1),
     item(f"{NS}:flux_getter_cartridge", 2),
     item(f"{NS}:containment_field_emitter", 1)],
    [item(f"{NS}:reactor_liner_segment", 2)], 3600,
    [fluid("gtocore:spacetime", 2000)])


# ---------------------------------------------------------------------------
# Station routing: each family gets its own GT recipe type / EMI category.
# ---------------------------------------------------------------------------
LOOM_IDS = {
    "photonic_lattice", "spacetime_weave", "null_phase_conduit",
    "quantum_foam_capacitor", "event_horizon_membrane", "chevron_actuator",
    "photon_soliton", "entangled_photon_pair", "topological_anomaly_shard",
    "chevron_plasma_lens", "address_crystal", "glyph_sigil",
    "cryo_superconductor_bus", "nano_assembler_swarm",
}
CHAMBER_IDS = {
    "gate_address_matrix", "dialing_core", "wormhole_stabilizer",
    "zero_point_initiator", "casimir_vacuum_cell", "graviton_polarizer",
    "dark_matter_clathrate", "horizon_field_emitter", "tidal_damper",
    "subspace_nav_beacon", "plasma_arc_channel", "containment_field_emitter",
}
FOUNDRY_IDS = {
    "stargate_frame_segment", "dark_energy_condensate",
    "antimatter_plasma_torus", "cosmic_string_filament",
    "naquadah_chevron_bank", "gate_interface_port", "null_creep_alloy",
    "reactor_liner_segment",
}

for _recipe in GT_RECIPES:
    _key = _recipe["id"].split(":", 1)[1]
    if _key in LOOM_IDS:
        _recipe["type"] = "coint_recipes:photonic_weaving"
    elif _key in CHAMBER_IDS:
        _recipe["type"] = "coint_recipes:spacetime_compression"
    elif _key in FOUNDRY_IDS:
        _recipe["type"] = "coint_recipes:stargate_assembly"
    else:
        raise SystemExit(f"unrouted GT recipe: {_key}")

# ---------------------------------------------------------------------------
# Workbench recipes: 12 expansion resources + 3 finals
# ---------------------------------------------------------------------------

def pattern_for(entries: list[tuple[str, int, bool]], size: int) -> tuple[list[str], dict]:
    """Fill a vertically symmetric grid with the requested ingredient counts.

    entries: (id, count, is_tag). The grid is filled with mirrored column pairs;
    odd counts take a cell in the centre column. This keeps every pattern
    left-right symmetric without a hand-authored mandala.
    """
    total = sum(c for _, c, _ in entries)
    if total > size * size:
        raise ValueError(f"{total} items do not fit in {size}x{size}")

    grid = [[" "] * size for _ in range(size)]
    pairs = []
    for y in range(size):
        for x in range(size // 2):
            pairs.append(((x, y), (size - 1 - x, y)))

    chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
    if len(entries) > len(chars):
        raise ValueError("too many ingredients")

    key = {}
    pi = 0
    singles = []
    for idx, (ident, count, is_tag) in enumerate(entries):
        ch = chars[idx]
        resolved = ident if is_tag else SUBSTITUTIONS.get(ident, ident)
        key[ch] = {"tag": resolved} if is_tag else {"item": resolved}
        need_pairs, odd = divmod(count, 2)
        for _ in range(need_pairs):
            if pi >= len(pairs):
                raise ValueError("out of pair cells")
            a, b = pairs[pi]
            pi += 1
            grid[a[1]][a[0]] = ch
            grid[b[1]][b[0]] = ch
        if odd:
            singles.append(ch)

    free = [(x, y) for y in range(size) for x in range(size) if grid[y][x] == " "]
    centre = (size - 1) / 2.0
    free.sort(key=lambda p: (abs(p[0] - centre) + abs(p[1] - centre), p[1], p[0]))
    if len(singles) > len(free):
        raise ValueError("not enough free cells for odd counts")
    for ch, (x, y) in zip(singles, free):
        grid[y][x] = ch

    rows = ["".join(row) for row in grid]
    return rows, key


def wb(recipe_id: str, min_size: int, result: str, count: int,
       entries: list[tuple[str, int, bool]], full: bool = False) -> dict:
    total = sum(c for _, c, _ in entries)
    if full:
        size = min_size
    else:
        size = 3
        while size < min_size:
            pairs_needed = sum(c // 2 for _, c, _ in entries)
            if (size // 2) * size >= pairs_needed:
                break
            size += 2
    rows, key = pattern_for(entries, size)
    return {
        "type": "coint_blocks:extreme_shaped",
        "min_size": min_size,
        "pattern": rows,
        "key": key,
        "result": {"item": result, "count": count},
    }


def I(name: str, count: int) -> tuple[str, int, bool]:
    return (name, count, False)


def T(name: str, count: int) -> tuple[str, int, bool]:
    return (name, count, True)


WB_RECIPES: dict[str, dict] = {}

# W9
WB_RECIPES["negative_index_metamaterial"] = wb(
    f"{NS}:negative_index_metamaterial", 9, f"{NS}:negative_index_metamaterial", 2,
    [I("gtocore:photonium_plate", 4), I("gtocore:infinity_foil", 2),
     I("gtocore:infinity_singularity", 1), I("gtocore:max_sensor", 2),
     T("gtceu:circuits/max", 1)])
WB_RECIPES["handshake_protocol_wafer"] = wb(
    f"{NS}:handshake_protocol_wafer", 9, f"{NS}:handshake_protocol_wafer", 2,
    [T("gtceu:circuits/max", 4), I("gtceu:naquadah_alloy_foil", 4),
     I("gtocore:max_sensor", 1)])
WB_RECIPES["phase_change_cryocooler"] = wb(
    f"{NS}:phase_change_cryocooler", 9, f"{NS}:phase_change_cryocooler", 4,
    [I("gtceu:ev_electric_pump", 2), I("gtceu:cupronickel_coil", 4),
     I("gtceu:steel_plate", 2), I("gtceu:small_fluid_pipe", 1),
     I("gtceu:rubber_ring", 1)])
WB_RECIPES["flux_getter_cartridge"] = wb(
    f"{NS}:flux_getter_cartridge", 9, f"{NS}:flux_getter_cartridge", 8,
    [I("gtceu:carbon_dust", 4), I("gtceu:steel_plate", 2),
     I("gtceu:small_fluid_pipe", 1), I("gtceu:rubber_ring", 1)])

# W11
WB_RECIPES["grain_refiner_catalyst"] = wb(
    f"{NS}:grain_refiner_catalyst", 11, f"{NS}:grain_refiner_catalyst", 4,
    [I("gtocore:bedrockium_dust", 4), I("gtceu:tungsten_carbide_dust", 2),
     I("gtocore:chaos_shard", 1), I("minecraft:glass", 4)])
WB_RECIPES["piezo_stepper_drive"] = wb(
    f"{NS}:piezo_stepper_drive", 11, f"{NS}:piezo_stepper_drive", 2,
    [I("gtceu:naquadah_alloy_rod", 4), I("gtocore:photonium_plate", 2),
     I("gtceu:tritanium_gear", 2), I("gtceu:fine_naquadah_alloy_wire", 1)])
WB_RECIPES["superfluid_heat_sink"] = wb(
    f"{NS}:superfluid_heat_sink", 11, f"{NS}:superfluid_heat_sink", 2,
    [I("gtceu:naquadah_alloy_plate", 4), I("gtocore:infinity_foil", 2),
     I("gtceu:cupronickel_coil", 2), I(f"{NS}:phase_change_cryocooler", 1),
     I(f"{NS}:flux_getter_cartridge", 1), I("gtceu:small_fluid_pipe", 1)])
WB_RECIPES["chronon_oscillator"] = wb(
    f"{NS}:chronon_oscillator", 11, f"{NS}:chronon_oscillator", 2,
    [I(f"{NS}:casimir_vacuum_cell", 4), I(f"{NS}:spacetime_weave", 4),
     I("gtocore:eternity_plate", 1), I("gtocore:max_sensor", 2)])
WB_RECIPES["phase_scanner"] = wb(
    f"{NS}:phase_scanner", 11, f"{NS}:phase_scanner", 1,
    [I("gtceu:naquadah_alloy_plate", 4), T("gtceu:circuits/max", 8),
     I("gtocore:max_sensor", 3), I(f"{NS}:photonic_lattice", 1),
     I(f"{NS}:subspace_nav_beacon", 1)])

# W13
WB_RECIPES["naked_singularity_seed"] = wb(
    f"{NS}:naked_singularity_seed", 13, f"{NS}:naked_singularity_seed", 1,
    [I(f"{NS}:dark_matter_clathrate", 2), I(f"{NS}:casimir_vacuum_cell", 2),
     I(f"{NS}:graviton_polarizer", 1), I(f"{NS}:chronon_oscillator", 1),
     I("gtocore:infinity_singularity", 1), I("gtocore:microwormhole_generator", 1),
     I("gtocore:max_field_generator", 1)])
WB_RECIPES["override_key"] = wb(
    f"{NS}:override_key", 13, f"{NS}:override_key", 1,
    [I(f"{NS}:phase_scanner", 1), I(f"{NS}:handshake_protocol_wafer", 1),
     I(f"{NS}:address_crystal", 2), I("gtocore:max_emitter", 1),
     I("gtocore:max_sensor", 1), I("gtceu:naquadah_alloy_plate", 4),
     T("gtceu:circuits/max", 4), I("gtocore:infinity_foil", 1)])
WB_RECIPES["ablative_shield_tile"] = wb(
    f"{NS}:ablative_shield_tile", 13, f"{NS}:ablative_shield_tile", 4,
    [I("gtocore:bedrockium_plate", 8),
     I("gtocore:chaos_infinity_alloy_plate", 4),
     I("gtocore:infinity_foil", 2), I(f"{NS}:cryo_superconductor_bus", 2),
     I(f"{NS}:containment_field_emitter", 1),
     I(f"{NS}:grain_refiner_catalyst", 1),
     I("gtocore:max_field_generator", 2)])

# Finals
WB_RECIPES["stargate_casing"] = wb(
    f"{NS}:stargate_casing", 9, f"{NS}:stargate_casing", 4,
    [I(f"{NS}:negative_index_metamaterial", 4),
     I(f"{NS}:handshake_protocol_wafer", 4),
     I(f"{NS}:phase_change_cryocooler", 4),
     I(f"{NS}:flux_getter_cartridge", 4),
     I(f"{NS}:cryo_superconductor_bus", 4),
     I(f"{NS}:chevron_plasma_lens", 4),
     I(f"{NS}:photonic_lattice", 4), I(f"{NS}:null_phase_conduit", 4),
     I(f"{NS}:quantum_foam_capacitor", 2),
     I(f"{NS}:event_horizon_membrane", 2),
     I(f"{NS}:chevron_actuator", 2), I(f"{NS}:nano_assembler_swarm", 2),
     I(f"{NS}:entangled_photon_pair", 2),
     I(f"{NS}:topological_anomaly_shard", 2),
     I(f"{NS}:photon_soliton", 1),
     I("gtocore:photonium_frame", 4), I("gtocore:infinity_plate", 4),
     I("gtocore:eternity_plate", 2), I("gtocore:spacetime_plate", 1),
     I("gtocore:chaos_infinity_alloy_plate", 1),
     I("gtocore:bedrockium_plate", 1)], full=True)

WB_RECIPES["stargate_controller"] = wb(
    f"{NS}:stargate_controller", 11, f"{NS}:stargate_controller", 1,
    [I(f"{NS}:stargate_casing", 4), I(f"{NS}:chronon_oscillator", 2),
     I(f"{NS}:phase_scanner", 2), I(f"{NS}:piezo_stepper_drive", 2),
     I(f"{NS}:superfluid_heat_sink", 1), I(f"{NS}:grain_refiner_catalyst", 1),
     I(f"{NS}:casimir_vacuum_cell", 2), I(f"{NS}:graviton_polarizer", 1),
     I(f"{NS}:dark_matter_clathrate", 1), I(f"{NS}:horizon_field_emitter", 2),
     I(f"{NS}:tidal_damper", 1), I(f"{NS}:subspace_nav_beacon", 1),
     I(f"{NS}:plasma_arc_channel", 1),
     I(f"{NS}:containment_field_emitter", 1),
     I(f"{NS}:negative_index_metamaterial", 1),
     I(f"{NS}:handshake_protocol_wafer", 2),
     I(f"{NS}:cryo_superconductor_bus", 2), I(f"{NS}:address_crystal", 1),
     I(f"{NS}:entangled_photon_pair", 1),
     I(f"{NS}:nano_assembler_swarm", 1), I(f"{NS}:chevron_plasma_lens", 2),
     I(f"{NS}:photon_soliton", 1),
     I(f"{NS}:topological_anomaly_shard", 1),
     I(f"{NS}:chevron_actuator", 4), I(f"{NS}:gate_address_matrix", 1),
     I(f"{NS}:dialing_core", 1), I(f"{NS}:wormhole_stabilizer", 1),
     I(f"{NS}:zero_point_initiator", 1),
     I("gtocore:max_field_generator", 4), I("gtocore:max_emitter", 4),
     I("gtocore:max_sensor", 4), T("gtceu:circuits/max", 4),
     I("gtocore:annihilation_constrainer", 2),
     I("gtocore:graviton_field_constraint_casing", 2),
     I("gtocore:photonium_frame", 2), I("gtocore:infinity_plate", 2),
     I("gtocore:eternity_plate", 2), I("gtocore:spacetime_plate", 2),
     I("gtocore:chaos_infinity_alloy_plate", 2)], full=True)

WB_RECIPES["stargate_key"] = wb(
    f"{NS}:stargate_key", 13, f"{NS}:stargate_key", 1,
    [I(f"{NS}:naked_singularity_seed", 1), I(f"{NS}:override_key", 1),
     I(f"{NS}:ablative_shield_tile", 2),
     I(f"{NS}:stargate_frame_segment", 1),
     I(f"{NS}:dark_energy_condensate", 1),
     I(f"{NS}:antimatter_plasma_torus", 1),
     I(f"{NS}:cosmic_string_filament", 2),
     I(f"{NS}:naquadah_chevron_bank", 2),
     I(f"{NS}:gate_interface_port", 2), I(f"{NS}:null_creep_alloy", 2),
     I(f"{NS}:reactor_liner_segment", 1), I(f"{NS}:dialing_core", 1),
     I(f"{NS}:wormhole_stabilizer", 1), I(f"{NS}:zero_point_initiator", 1),
     I(f"{NS}:gate_address_matrix", 1),
     I("gtocore:chaos_shard", 4), I("gtocore:infinity_catalyst", 1),
     I("gtocore:eternity_catalyst", 1), I("gtocore:spacetime_catalyst", 1),
     I("gtocore:microwormhole_generator", 1),
     I("gtocore:max_field_generator", 2), I("gtocore:max_emitter", 2),
     I("gtocore:max_sensor", 2), T("gtceu:circuits/max", 2)], full=True)


def main() -> None:
    GT_OUT.parent.mkdir(parents=True, exist_ok=True)
    GT_OUT.write_text(json.dumps({"recipes": GT_RECIPES}, indent=2) + "\n", encoding="utf-8")
    WB_OUT.mkdir(parents=True, exist_ok=True)
    for name, recipe in WB_RECIPES.items():
        path = WB_OUT / f"{name}.json"
        path.write_text(json.dumps(recipe, indent=2) + "\n", encoding="utf-8")
    print(f"gt recipes: {len(GT_RECIPES)} -> {GT_OUT}")
    print(f"workbench recipes: {len(WB_RECIPES)} -> {WB_OUT}")


if __name__ == "__main__":
    main()

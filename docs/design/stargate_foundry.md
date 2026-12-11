# Stargate Foundry — GT-style multiblock design

Status: **design proposal**, 3D models are canceled. The machine is a normal
GTCEu multiblock: visible casing/frame/glass structure + controller with a
front overlay. No GeckoLib, no BER, no 3D overlay.

Machine ID: `coint_recipes:stargate_foundry`
Casing ID: `coint_recipes:stargate_foundry_casing`
Controller ID: `coint_recipes:stargate_foundry`

---

## 1. Names

| Role | EN | RU |
|---|---|---|
| Machine | Stargate Foundry | Литейня звёздных врат |
| Casing | Stargate Foundry Casing | Корпус литейни звёздных врат |
| Controller | Stargate Foundry Controller | Контроллер литейни звёздных врат |
| Main pattern | Chevron Gantry Hall | Шевронная эстакада |
| Simple pattern | Simple Cage | Простая клетка |

---

## 2. Structure

### 2.1. Footprint and controller

| Axis | From | To | Blocks |
|---|---|---|---|
| X | -7 | +7 | 15 |
| Y | 0 | +10 | 11 |
| Z | -14 | 0 | 15 |

- Controller: **front bottom centre**, world `(0, 0, 0)`, facing **+Z**.
  In the layer tables this is the **bottom row centre** cell.
- The body extends to **-Z** (back). The front face is world `Z = 0` (last row
  of every layer table); the back wall is world `Z = -14` (first row).
- The controller block is a normal GT multiblock controller; the structure is
  built around it. There is no hidden 3D model and no block hiding.

### 2.2. Pattern legend

| Char | Block / predicate | Count |
|---|---|---|
| `F` | `gtocore:photonium_frame` — structural frame | 262 |
| `B` | `coint_recipes:stargate_foundry_casing` | 53 |
| `G` | `gtocore:infinity_glass` (fallback `gtocore:chaos_infinity_glass`) | 188 |
| `D` | `gtocore:space_elevator_support` — foundation pads | 8 |
| `E` | casing + `PartAbility.INPUT_ENERGY` (2 placed, max 3) | 2 |
| `M` | casing + `PartAbility.MAINTENANCE` | 1 |
| `C` | controller | 1 |
| `.` | air — `Predicates.any()` | — |

Non-air blocks: **515** (of 2475 cells, ~20.8 %).

Pattern predicates:

```java
.where('F', Predicates.blocks(rl("gtocore", "photonium_frame")))
.where('B', Predicates.blocks(ModBlocks.STARGATE_FOUNDRY_CASING.get()))
.where('G', Predicates.blocks(rl("gtocore", "infinity_glass")))
// fallback for the glass: rl("gtocore", "chaos_infinity_glass")
.where('D', Predicates.blocks(rl("gtocore", "space_elevator_support")))
.where('E', Predicates.blocks(ModBlocks.STARGATE_FOUNDRY_CASING.get())
        .or(Predicates.abilities(PartAbility.INPUT_ENERGY).setMaxGlobalLimited(3)))
.where('M', Predicates.blocks(ModBlocks.STARGATE_FOUNDRY_CASING.get())
        .or(Predicates.abilities(PartAbility.MAINTENANCE)))
.where('C', Predicates.controller(definition))
.where('.', Predicates.any())
```

### 2.3. Layer-by-layer pattern

Read each layer from top to bottom as **Z = -14 (back) … 0 (front)**.
Inside a row, the 15 characters are **X = -7 … +7** (left to right).
`Y = 10` is the roof, `Y = 0` is the floor/controller layer.

#### Y = 10

```
z=-14  FFFFFFFFFFFFFFF
z=-13  FGGGGGGFGGGGGGF
z=-12  FGGGGGGFGGGGGGF
z=-11  FGGGGGGFGGGGGGF
z=-10  FGGGGGGFGGGGGGF
z= -9  FGGGGGGFGGGGGGF
z= -8  FGGGGGGFGGGGGGF
z= -7  FFFFFFFFFFFFFFF
z= -6  FGGGGGGFGGGGGGF
z= -5  FGGGGGGFGGGGGGF
z= -4  FGGGGGGFGGGGGGF
z= -3  FGGGGGGFGGGGGGF
z= -2  FGGGGGGFGGGGGGF
z= -1  FGGGGGGFGGGGGGF
z=  0  FFFFFFFFFFFFFFF
```

#### Y = 9

```
z=-14  F......F......F
z=-13  ...............
z=-12  ...............
z=-11  ...............
z=-10  ...............
z= -9  ...............
z= -8  ...............
z= -7  F.............F
z= -6  ...............
z= -5  ...............
z= -4  ...............
z= -3  ...............
z= -2  ...............
z= -1  ...............
z=  0  F..F.......F..F
```

#### Y = 8

```
z=-14  F......F......F
z=-13  ...............
z=-12  ...............
z=-11  ...............
z=-10  ...............
z= -9  ...............
z= -8  ...............
z= -7  FFFFFFFFFFFFFFF
z= -6  ...............
z= -5  ...............
z= -4  ...............
z= -3  ...............
z= -2  ...............
z= -1  ...............
z=  0  F..F.......F..F
```

#### Y = 7

```
z=-14  F......F......F
z=-13  ...............
z=-12  ...............
z=-11  ...............
z=-10  ...............
z= -9  ...............
z= -8  ...............
z= -7  F.............F
z= -6  ...............
z= -5  ...............
z= -4  ...............
z= -3  ...............
z= -2  ...............
z= -1  ...............
z=  0  F..F.......F..F
```

#### Y = 6

```
z=-14  F......F......F
z=-13  ...............
z=-12  ...............
z=-11  ...............
z=-10  ...............
z= -9  ...............
z= -8  ...............
z= -7  F.............F
z= -6  ...............
z= -5  ...............
z= -4  ...............
z= -3  ...............
z= -2  ...............
z= -1  ...............
z=  0  F..F.......F..F
```

#### Y = 5

```
z=-14  FFFFFFFFFFFFFFF
z=-13  F.............F
z=-12  F.............F
z=-11  F.............F
z=-10  F.............F
z= -9  F.............F
z= -8  F.............F
z= -7  F.............F
z= -6  F.............F
z= -5  F.............F
z= -4  F.............F
z= -3  F.............F
z= -2  F.............F
z= -1  F.............F
z=  0  FFFF.......FFFF
```

#### Y = 4

```
z=-14  F.GGG..F..GGG.F
z=-13  ...............
z=-12  G.............G
z=-11  G.............G
z=-10  G.............G
z= -9  ...............
z= -8  ...............
z= -7  F.............F
z= -6  ...............
z= -5  ...............
z= -4  G.............G
z= -3  G.............G
z= -2  G.............G
z= -1  ...............
z=  0  FGGF.......FGGF
```

#### Y = 3

```
z=-14  F.GGG..F..GGG.F
z=-13  ...............
z=-12  G.............G
z=-11  G.............G
z=-10  G.............G
z= -9  ...............
z= -8  ...............
z= -7  F.............F
z= -6  ...............
z= -5  ...............
z= -4  G.............G
z= -3  G.............G
z= -2  G.............G
z= -1  ...............
z=  0  FGGF.......FGGF
```

#### Y = 2

```
z=-14  F.BEB..F..BEB.F
z=-13  ...............
z=-12  B.............B
z=-11  B.............B
z=-10  B.............B
z= -9  ...............
z= -8  ...............
z= -7  F.............F
z= -6  ...............
z= -5  ...............
z= -4  B.............B
z= -3  B.............B
z= -2  B.............B
z= -1  ...............
z=  0  FBBBBB...BBBBBF
```

#### Y = 1

```
z=-14  F.BBM..F..BBB.F
z=-13  ...............
z=-12  B.............B
z=-11  B.............B
z=-10  B.............B
z= -9  ...............
z= -8  ...............
z= -7  F.............F
z= -6  ...............
z= -5  ...............
z= -4  B.............B
z= -3  B.............B
z= -2  B.............B
z= -1  ...............
z=  0  FBBBBB...BBBBBF
```

#### Y = 0

```
z=-14  DFFFFFFFFFFFFFD
z=-13  F.............F
z=-12  F.D.........D.F
z=-11  F.............F
z=-10  F.............F
z= -9  F.............F
z= -8  F.............F
z= -7  F.............F
z= -6  F.............F
z= -5  F.............F
z= -4  F.............F
z= -3  F.............F
z= -2  F.D.........D.F
z= -1  F.............F
z=  0  DFFFFFFCFFFFFFD
```


### 2.4. Key cells (world, relative to the controller)

| Cell | World | Notes |
|---|---|---|
| Controller | `(0, 0, 0)` | front bottom centre, facing +Z |
| Energy hatch 1 | `(-4, 2, -14)` | back wall, left casing panel |
| Energy hatch 2 | `(+4, 2, -14)` | back wall, right casing panel |
| Maintenance | `(-3, 1, -14)` | back wall, left of centre |
| Front arch opening | X `-3…+3`, Y `3…9`, Z `0` | 7×7 decorative mouth |
| Roof skylight | 4 quadrants around the central frame cross | Y=10 |

All hatches are on the **back** wall. The front arch is decorative; do not put
energy/maintenance there.

### 2.5. Buildability / structural notes

- The floor ring at `Y=0` is the foundation. The lower casing panels at
  `Y=1…2` stand on it; the glass at `Y=3…4` stands on the casing.
- The front arch columns at `X=±4, Z=0` stand on the front casing at `Y=1…2`
  and meet the roof ring at `Y=10`.
- The mid ring at `Y=5` ties the columns and caps the lower glass band.
- The roof glass quadrants are supported by the perimeter frame ring and the
  central frame cross (`X=7` / `Z=-7` in pattern coordinates).
- The gantry crane beam at `Y=8` is anchored into the side columns at `Z=-7`;
  no floating blocks.
- The four inner `D` pads sit on the ground inside the hall. They are not
  connected to the shell, but they are placed on the world floor and are
  buildable.
- The upper cage (`Y=6…9`) is intentionally open: a foundry hall, not a sealed
  box. It keeps the structure readable in EMI and lets the controller/overlay
  read from the front. If a sealed box is required, fill the upper bays with
  casing (about +80 `B`), but that is not recommended.

### 2.6. Simple variant (budget)

If 262 frames is too expensive for the pack, use **Simple Cage**:

- remove the `Y=5` mid ring (`-49 F`);
- remove the crane beam (`-13 F`);
- remove the roof cross beams (`-25 F`) and the four glass quadrants; keep a
  7×7 central skylight with its own frame;
- keep the casing band, side/back windows, front arch, energy/maintenance
  positions, and the controller.

Approximate result: ~175 `F`, ~90 `G`, 53 `B`, 8 `D`, 3 hatches, 1 controller.
Same 15×11×15 footprint; same controller position and overlay.

### 2.7. Java pattern (`FactoryBlockPattern` order)

`docs/design/pattern_java_stargate_foundry.txt` contains the same array. Order:

- **aisles = LEFT** — X `-7…+7`, 15 aisles, left to right;
- **strings = UP** — Y `10…0`, 11 strings, top first;
- **chars = BACK** — Z `-14…0`, 15 chars, back first;
- controller: **aisle 7, string 10, char 14**;
- every string is exactly **15 characters**; `.` is air
  (`.where('.', Predicates.any())`).

The coder must verify the array with `/coint structure export`. If the export
comes out mirrored, reverse only the aisle order; do not flip the strings or
the chars.

```java
// Stargate Foundry 15x11x15
// aisles = LEFT (X -7..+7, 15 aisles)
// strings = UP (Y 10..0, 11 strings, top first)
// chars = BACK (Z -14..0, 15 chars, back first)
// controller = aisle 7, string 10, char 14
// F frame, B casing, G infinity glass, D support,
// E energy hatch, M maintenance, C controller, . air
public static final String[][] STARGATE_FOUNDRY_PATTERN = {
    {
        "FFFFFFFFFFFFFFF",
        "F......F......F",
        "F......F......F",
        "F......F......F",
        "F......F......F",
        "FFFFFFFFFFFFFFF",
        "F.GGG..F..GGG.F",
        "F.GGG..F..GGG.F",
        "F.BBB..F..BBB.F",
        "F.BBB..F..BBB.F",
        "DFFFFFFFFFFFFFD",
    },
    {
        "FGGGGGGFGGGGGGF",
        "...............",
        ".......F.......",
        "...............",
        "...............",
        "F.............F",
        "..............G",
        "..............G",
        "..............B",
        "..............B",
        "F.............F",
    },
    {
        "FGGGGGGFGGGGGGF",
        "...............",
        ".......F.......",
        "...............",
        "...............",
        "F.............F",
        "G.............G",
        "G.............G",
        "B.............B",
        "B.............B",
        "F.D.........D.F",
    },
    {
        "FGGGGGGFGGGGGGF",
        "..............F",
        ".......F......F",
        "..............F",
        "..............F",
        "F.............F",
        "G.............F",
        "G.............F",
        "E.............B",
        "B.............B",
        "F.............F",
    },
    {
        "FGGGGGGFGGGGGGF",
        "...............",
        ".......F.......",
        "...............",
        "...............",
        "F..............",
        "G..............",
        "G..............",
        "B.............B",
        "M.............B",
        "F.............F",
    },
    {
        "FGGGGGGFGGGGGGF",
        "...............",
        ".......F.......",
        "...............",
        "...............",
        "F..............",
        "...............",
        "...............",
        "..............B",
        "..............B",
        "F.............F",
    },
    {
        "FGGGGGGFGGGGGGF",
        "...............",
        ".......F.......",
        "...............",
        "...............",
        "F..............",
        "...............",
        "...............",
        "...............",
        "...............",
        "F.............F",
    },
    {
        "FFFFFFFFFFFFFFF",
        "F..............",
        "F......F.......",
        "F..............",
        "F..............",
        "F..............",
        "F..............",
        "F..............",
        "F..............",
        "F..............",
        "F.............C",
    },
    {
        "FGGGGGGFGGGGGGF",
        "...............",
        ".......F.......",
        "...............",
        "...............",
        "F..............",
        "...............",
        "...............",
        "...............",
        "...............",
        "F.............F",
    },
    {
        "FGGGGGGFGGGGGGF",
        "...............",
        ".......F.......",
        "...............",
        "...............",
        "F..............",
        "...............",
        "...............",
        "..............B",
        "..............B",
        "F.............F",
    },
    {
        "FGGGGGGFGGGGGGF",
        "...............",
        ".......F.......",
        "...............",
        "...............",
        "F..............",
        "G..............",
        "G..............",
        "B.............B",
        "B.............B",
        "F.............F",
    },
    {
        "FGGGGGGFGGGGGGF",
        "..............F",
        ".......F......F",
        "..............F",
        "..............F",
        "F.............F",
        "G.............F",
        "G.............F",
        "E.............B",
        "B.............B",
        "F.............F",
    },
    {
        "FGGGGGGFGGGGGGF",
        "...............",
        ".......F.......",
        "...............",
        "...............",
        "F.............F",
        "G.............G",
        "G.............G",
        "B.............B",
        "B.............B",
        "F.D.........D.F",
    },
    {
        "FGGGGGGFGGGGGGF",
        "...............",
        ".......F.......",
        "...............",
        "...............",
        "F.............F",
        "..............G",
        "..............G",
        "..............B",
        "..............B",
        "F.............F",
    },
    {
        "FFFFFFFFFFFFFFF",
        "F......F......F",
        "F......F......F",
        "F......F......F",
        "F......F......F",
        "FFFFFFFFFFFFFFF",
        "F.GGG..F..GGG.F",
        "F.GGG..F..GGG.F",
        "F.BBB..F..BBB.F",
        "F.BBB..F..BBB.F",
        "DFFFFFFFFFFFFFD",
    },
};
```

---

## 3. Casing — `coint_recipes:stargate_foundry_casing`

### 3.1. Block properties

| Property | Value |
|---|---|
| ID | `coint_recipes:stargate_foundry_casing` |
| Appearance | full cube, tileable casing |
| Hardness / resistance | `5.0F` / `6.0F` |
| Tool | pickaxe, diamond tier (`mineable/pickaxe`, `needs_diamond_tool`) |
| Sound | `SoundType.METAL` |
| Map color | `MapColor.COLOR_BLACK` |
| `noOcclusion` | `false` (full solid cube) |
| Flammable | no |
| Wrench | optional `gtceu:wrench_pickup` if the pack supports it |

Suggested Java shape (not implemented here; the coder owns registration):

```java
new Block(BlockBehaviour.Properties.of()
        .mapColor(MapColor.COLOR_BLACK)
        .strength(5.0F, 6.0F)
        .sound(SoundType.METAL)
        .requiresCorrectToolForDrops());
```

### 3.2. Textures

All 16×16, nearest-neighbour, one palette:

- `side.png` — dark blue-gray plate, gold corner bolts, recessed panel,
  **centered chevron diamond** (red, cyan horizontal core). This is the shipped
  variant. Three studies were generated: centered V, chevron diamond (shipped),
  and conduit/ring; see `casing_side_variants.png`.
- `top.png` — circular vent: dark well, red ring, cyan inner ring, gold hub,
  four gold corner bolts.
- `bottom.png` — darker service face, X-brace, plain steel bolts, small gold
  centre pad. No glow.

Palette anchors: `#0B1118`, `#16212C`, `#22303E`, `#33465A`, `#4A6480`,
`#2A7F9E`, `#4FC3D9`, `#9FF3FF`, `#5A1620`, `#A32638`, `#E0444F`,
`#8A5A1E`, `#D99A2B`, `#FFD36B`.

### 3.3. Model and assets

```
assets/coint_recipes/textures/block/stargate_foundry_casing/side.png
assets/coint_recipes/textures/block/stargate_foundry_casing/top.png
assets/coint_recipes/textures/block/stargate_foundry_casing/bottom.png
assets/coint_recipes/models/block/stargate_foundry_casing.json
assets/coint_recipes/blockstates/stargate_foundry_casing.json   (bonus)
assets/coint_recipes/models/item/stargate_foundry_casing.json    (bonus)
```

The block model is `minecraft:block/cube_bottom_top` with `side` / `top` /
`bottom` and `particle = side`. The blockstate is the default single variant.
The item model parents to the block model.

### 3.4. Casing recipe (proposal)

Type: `gtceu:assembler` — MAX EU/t — **600 ticks** — output **6**.

| Input | Count |
|---|---|
| `gtocore:photonium_frame` | 2 |
| `gtocore:photonium_plate` | 4 |
| `gtocore:infinity_plate` | 2 |
| `gtocore:eternity_plate` | 2 |
| `gtocore:spacetime_plate` | 1 |
| `gtocore:chaos_infinity_alloy_plate` | 1 |
| `gtocore:bedrockium_plate` | 1 |
| `gtocore:space_elevator_support` | 2 |
| `coint_recipes:chevron_actuator` | 1 |
| `#gtceu:circuits/max` | 2 |
| `gtocore:spacetime` fluid | 2000 mB `TODO(verify in EMI)` |
| `gtocore:chaos` fluid | 1000 mB `TODO(verify in EMI)` |

Why 6: the structure uses **53** casings. 53 / 6 = 9 crafts, which is a
reasonable endgame batch. Output 4 would need 14 crafts; output 8 would need 7.
All inputs are existing GTOCore / Loom (Tier 1) materials — **no Foundry
outputs**, so there is no crafting circle.

---

## 4. Controller — `coint_recipes:stargate_foundry`

### 4.1. Registration

- `GTRegistrate.multiblock("stargate_foundry", ...)`
- `RotationState.NON_Y_AXIS` (4 horizontal facings; no up/down).
- `appearanceBlock(coint_recipes:stargate_foundry_casing)`.
- The controller is a normal `MetaMachineBlock`; no GeckoLib, no BER.
- The base model is a full cube with the casing textures; the front overlay is
  a quad rendered by `WorkableCasingMachineRenderer`.

### 4.2. Renderer and models

Base model:
`assets/coint_recipes/models/block/machines/stargate_foundry/controller_base.json`
— a full 0…16 cube with `side` / `top` / `bottom` casing textures.

Overlay directory:
`assets/coint_recipes/textures/block/machines/stargate_foundry/`

```
overlay_front.png                    16×16, idle, transparent background
overlay_front_active.png             16×96, 6 frames, active
overlay_front_emissive.png           16×16, idle full-bright
overlay_front_active_emissive.png    16×96, 6 frames, active full-bright
overlay_front_active.png.mcmeta      frametime 4, interpolate false
overlay_front_active_emissive.png.mcmeta
```

Renderer proposal:

```java
public class StargateFoundryRenderer extends WorkableCasingMachineRenderer {
    public StargateFoundryRenderer() {
        super(new ResourceLocation("coint_recipes",
                      "block/machines/stargate_foundry/controller_base"),
              new ResourceLocation("coint_recipes",
                      "block/machines/stargate_foundry"),
              false); // not tinted
    }
}
```

GT selects `_active` while the machine is working and `_emissive` for the
full-bright pass. The overlay is on the **front** face only; the other five
faces are the casing.

### 4.3. Overlay design

A **12×12 control plate** inset by 2 px, so the casing border stays visible.

- **Idle:** dim cyan status LED, standby screen with one dim trace, dark red
  chevron with a dim cyan core, empty progress bar, gold corner bolts.
- **Active:** bright cyan LED, waveform + moving scanline, bright red/cyan
  chevron, progress bar filling over 6 frames, red alarm pixel.
- **Emissive:** only the LED, status bars, screen traces, chevron core and
  progress bar. The rest is transparent, so the casing does not glow.

The red chevron is the COINT identity; the cyan core ties it to the Stargate
palette. The active strip loops every 24 ticks (6 frames × 4 ticks).

### 4.4. Key recipe — `coint_recipes:stargate_key`

The key is a **non-consumable catalyst** for the controller. Per review, the
key is made first; its recipe does **not** require the controller. It stays per
`COINT_RECIPES.md` (Tier 3, `stargate_assembly`, 12,000 ticks).

Type: `coint_recipes:stargate_assembly` — MAX EU/t — **12,000 ticks** — output **1**.

| Input | Count |
|---|---|
| `coint_recipes:dialing_core` | 1 |
| `coint_recipes:wormhole_stabilizer` | 1 |
| `coint_recipes:zero_point_initiator` | 1 |
| `coint_recipes:gate_address_matrix` | 1 |
| `gtocore:chaos_shard` | 4 |
| `gtocore:infinity_catalyst` | 1 |
| `gtocore:eternity_catalyst` | 1 |
| `gtocore:spacetime_catalyst` | 1 |
| `gtocore:microwormhole_generator` | 1 |
| `gtocore:spacetime` fluid | 4000 mB `TODO(verify in EMI)` |

The key recipe contains **no controller**. It is a Foundry recipe type (or the
later 13×13 Foundry variant, per review); the key is a prerequisite for the
controller, not the other way around.

### 4.5. Controller recipe (proposal)

Type: `gtceu:assembler` — MAX EU/t — **72,000 ticks** (1 hour) — output **1**.

| Input | Count |
|---|---|
| `coint_recipes:stargate_foundry_casing` | 6 |
| `coint_recipes:stargate_key` | 1 (`not_consumable: true`) |
| `coint_recipes:chevron_actuator` | 4 |
| `gtocore:annihilation_constrainer` | 1 |
| `gtocore:graviton_field_constraint_casing` | 1 |
| `gtocore:max_field_generator` | 4 |
| `gtocore:max_emitter` | 4 |
| `gtocore:max_sensor` | 4 |
| `#gtceu:circuits/max` | 8 |
| `gtocore:spacetime` fluid | 16,000 mB `TODO(verify in EMI)` |
| `gtocore:chaos` fluid | 8,000 mB `TODO(verify in EMI)` |

The key is **not consumed**; it remains in the controller as the “key of the
finale”. The key's own recipe (4.4) does not require the controller, so the
chain is **key → controller**, not a circle.

---

## 5. Progression / no-circle check

```
Photonic Loom (Tier 1)  →  Spacetime Chamber (Tier 2)  →  Key (12,000 ticks)
        chevron_actuator        dialing_core                 no controller
                                gate_address_matrix                 |
                                wormhole_stabilizer                 v
                                zero_point_initiator   Controller (72,000 ticks)
                                                       + casing (Loom actuator)
```

- Casing inputs: GTOCore endgame materials + Loom `chevron_actuator`; no
  Foundry output.
- Key inputs: Chamber systems + GTOCore catalysts; no controller.
- Controller inputs: casing + key (non-consumable) + GTOCore endgame parts.
- The controller uses a Foundry output (the key), but the key recipe does not
  require the controller; the review accepts this ordering. The player makes
  the key first, then the controller.

---

## 6. Assets and previews

Textures:
```
src/main/resources/assets/coint_recipes/textures/block/stargate_foundry_casing/side.png
src/main/resources/assets/coint_recipes/textures/block/stargate_foundry_casing/top.png
src/main/resources/assets/coint_recipes/textures/block/stargate_foundry_casing/bottom.png
src/main/resources/assets/coint_recipes/textures/block/machines/stargate_foundry/overlay_front.png
src/main/resources/assets/coint_recipes/textures/block/machines/stargate_foundry/overlay_front_active.png
src/main/resources/assets/coint_recipes/textures/block/machines/stargate_foundry/overlay_front_emissive.png
src/main/resources/assets/coint_recipes/textures/block/machines/stargate_foundry/overlay_front_active_emissive.png
```

Models:
```
src/main/resources/assets/coint_recipes/models/block/stargate_foundry_casing.json
src/main/resources/assets/coint_recipes/models/block/machines/stargate_foundry/controller_base.json
```

Previews:
- `docs/design/previews/stargate_foundry/casing_block.png`
- `docs/design/previews/stargate_foundry/casing_tiling.png`
- `docs/design/previews/stargate_foundry/casing_textures.png`
- `docs/design/previews/stargate_foundry/casing_side_variants.png`
- `docs/design/previews/stargate_foundry/casing_side_variant_1.png`
- `docs/design/previews/stargate_foundry/casing_side_variant_2.png`
- `docs/design/previews/stargate_foundry/casing_side_variant_3.png`
- `docs/design/previews/stargate_foundry/structure_palette.png`
- `docs/design/previews/stargate_foundry/controller_idle.png`
- `docs/design/previews/stargate_foundry/controller_active.png`
- `docs/design/previews/stargate_foundry/overlay_frames.png`
- `docs/design/previews/stargate_foundry/overlay_emissive_frames.png`

Pattern:
- `docs/design/pattern_java_stargate_foundry.txt` — code-ready `String[][]` (LEFT / UP / BACK).

---

## 7. Open questions / assumptions

### Verified IDs (per review)

`gtocore:infinity_plate`, `eternity_plate`, `spacetime_plate`,
`chaos_infinity_alloy_plate`, `bedrockium_plate`, `max_field_generator`,
`max_emitter`, `max_sensor`, `infinity_catalyst`, `eternity_catalyst`,
`spacetime_catalyst`, `chaos_shard`, `microwormhole_generator`,
`annihilation_constrainer`, `graviton_field_constraint_casing`,
`infinity_glass`; `coint_recipes:*` IDs per `COINT_RECIPES.md`.

### TODO(verify in EMI)

- `gtocore:photonium_frame`, `gtocore:photonium_plate`,
  `gtocore:space_elevator_support` — used by the old Stargate, re-check.
- `gtocore:spacetime` and `gtocore:chaos` fluids.
- `gtocore:chaos_infinity_glass` fallback.
- New block IDs `coint_recipes:stargate_foundry_casing` and
  `coint_recipes:stargate_foundry` — registration/lang names owned by the coder.

1. **Key.** Included in the controller as `not_consumable: true`; key recipe
   stays per `COINT_RECIPES.md` (12,000 ticks) and must not require the
   controller. Confirm the 13×13 Foundry availability and the recipe editor's
   non-consumable flag.
2. **Energy hatches.** Two placed at `(±4, 2, -14)`; the predicate allows up to
   three (`setMaxGlobalLimited(3)`). Back strip only.
3. **Glass.** `gtocore:infinity_glass` primary; `gtocore:chaos_infinity_glass`
   fallback. The 188 glass cells are unchanged.
4. **Controller occlusion/render type.** The base is a full cube, so
   `noOcclusion` is not required. If GT culls the front face under the overlay,
   add `noOcclusion()` on the controller block and keep the base model solid.
5. **Pattern choice.** Rich (262 F / 188 G / 53 B) is the final machine; the
   simple variant is a fallback only.
6. **Pattern export.** `pattern_java_stargate_foundry.txt` is in `FactoryBlockPattern` order
   (LEFT / UP / BACK). Verify with `/coint structure export`; mirror = reverse
   only the aisle order.
7. **Roof glass and rain.** The roof is infinity glass; if the pack’s glass is
   not `noOcclusion` or the machine must be weather-sealed, use a solid casing
   roof variant.
8. **Wrench / dismantling.** Decide whether the casing is wrench-pickable and
   whether the controller uses GT’s standard wrench behavior.
9. **Tier gating.** The casing uses the Loom’s `chevron_actuator`; the key uses
   Chamber systems. If the Foundry must be independent, replace them with
   GTOCore parts (for example `gtocore:max_emitter` or
   `gtocore:photonium_plate`).
10. **Casing side variant.** Chevron Diamond is shipped as `side.png`. Centered
    V and Conduit studies are in `casing_side_variants.png`; if art review
    prefers Conduit, swap `side.png` and regenerate `casing_block.png`,
    `casing_tiling.png`, `casing_textures.png`.

---

## 8. Hand-off checklist

- [x] 15×11×15 footprint, controller front bottom centre.
- [x] Layer-by-layer pattern with legend and counts.
- [x] `pattern_java_stargate_foundry.txt` in FactoryBlockPattern order (15-char rows).
- [x] Energy/maintenance on the back, not the front.
- [x] Casing ID, textures, model, block properties.
- [x] Casing side variants (centered V, diamond, conduit); diamond shipped.
- [x] Controller ID, appearance, base model, 4 overlays + active mcmeta.
- [x] Key recipe (12,000 ticks) + controller recipe (72,000 ticks, key
      non-consumable, no controller in the key recipe).
- [x] Previews for casing, tiling, variants, controller idle/active, overlays.
- [ ] Coder: register blocks, renderer, pattern, shapeInfo, recipes.
- [ ] Reviewer: confirm TODO(verify) IDs, key/13×13 availability, casing
      variant choice.

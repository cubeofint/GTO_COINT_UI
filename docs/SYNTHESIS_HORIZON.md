# Synthesis Horizon — extreme workbenches (implementation)

Status: implemented in the `coint_blocks` namespace, no new mod entry, no `mods.toml` edit.

## Names

- Family: **Горизонт Синтеза / Synthesis Horizon**
- Tiers:
  - 9×9 — **Фотонный верстак / Photonic Workbench**
  - 11×11 — **Пространственный верстак / Spacetime Workbench**
  - 13×13 — **Континуум-верстак / Continuum Workbench**
- EMI category: **Extreme Crafting / Экстремальный крафт**

## Blocks and IDs

| Block | Item | Grid | Light |
|---|---|---|---|
| `coint_blocks:photonic_workbench` | same | 9×9 | 3 |
| `coint_blocks:spacetime_workbench` | same | 11×11 | 5 |
| `coint_blocks:continuum_workbench` | same | 13×13 | 7 |

- Single 1×1×1 block with GUI; transient grid like a vanilla crafting table.
- Creative tab: `coint_blocks:synthesis` (`itemGroup.coint_blocks.synthesis`).
- Blockstates/models: `cube_bottom_top`, textures in
  `assets/coint_blocks/textures/block/crafting/`.
- GUI slot textures: `assets/coint_blocks/textures/gui/crafting/`.

## Code

`src/main/java/com/coint/blocks/crafting/`

- `CraftingRegistry` — blocks, items, tab, menu, recipe types/serializers.
- `SynthesisWorkbenchBlock` — opens the menu with tier + position.
- `SynthesisWorkbenchMenu` — 81/121/169 grid slots + 36 player + 1 result.
- `SynthesisResultSlot` — vanilla take loop, but remaining items are queried with
  `coint_blocks:extreme_crafting` (vanilla `ResultSlot` hardcodes `RecipeType.CRAFTING`).
- `SynthesisShapedRecipe` / `SynthesisShapelessRecipe` — subclasses of vanilla
  recipes with `min_size` (9/11/13). Matching, tags, NBT and mirrored shaped
  matching are inherited.
- `WorkbenchLayout` — per-tier fixed slot geometry.
- `client/SynthesisWorkbenchScreen` — custom COINT/GT hybrid panel, auto-compact
  via uniform UI scaling.
- `client/SynthesisClientSetup` — `MenuScreens.register` in client setup.
- `client/SynthesisEmiPlugin` / `SynthesisEmiRecipe` — EMI category and mini-grid.

Integration: one line in `CointBlocksMod.init(...)` attaches `CraftingRegistry`.
No `mods.toml`, no new `@Mod`.

## Recipe types

- `coint_blocks:extreme_crafting` — `RecipeType`
- `coint_blocks:extreme_shaped`
- `coint_blocks:extreme_shapeless`

`CraftingRegistry.init` calls `ShapedRecipe.setCraftingSize(13, 13)` before recipe
loading. Forge's default max is 3; the call only raises the limit, so vanilla
3×3 recipes are unchanged. It also raises the vanilla shapeless ingredient limit
from 9 to 169.

`min_size` prevents a recipe intended for the 13×13 bench from matching in a
smaller grid. Higher tiers accept lower-tier recipes; exact-size recipes win.

## GUI / 13×13

Slot coordinates are final in 1.20.1, so the menu always uses the full 18 px
geometry. The screen scales the entire panel uniformly when the logical window
is too small (auto-compact). This keeps all 13×13 cells reachable without pages.

- 9×9 panel: 207×276
- 11×11 panel: 243×312
- 13×13 panel: 279×348
- At 1080p GUI scale 2 and 3 the panel is 1:1; at scale 4 it scales to ~0.75.
- Result slot is to the right of the grid; player inventory/hotbar below.
- `ContainerScreenSkin` applies its tint before `renderBg`; the screen resets
  `setColor(1,1,1,1)` and then draws the COINT navy/cyan frame with GT-style
  sunken slot wells.

## Example recipes

`data/coint_blocks/recipes/`

- `photonic_workbench.json` — vanilla 3×3, expensive GT components.
- `crafting/spacetime_workbench.json` — 9×9 shaped, min 9.
- `crafting/continuum_workbench.json` — 11×11 shaped, min 11.
- `crafting/photonic_loom.json` — 9×9 shaped → `coint_recipes:photonic_loom`,
  wrapped in `forge:conditional` + `forge:item_exists`.
- `crafting/spacetime_compression_chamber.json` — 11×11 shaped → controller.
- `crafting/stargate_foundry.json` — 13×13 shaped → controller.
- `crafting/max_field_generator.json` — 9×9 GT endgame shaped example.
- `crafting/microwormhole_generator.json` — 11×11 GT endgame shapeless example.

The three controller recipes are conditional so this worktree can load before the
COINT: Recipes coder merges the controller items. Once `coint_recipes:photonic_loom`,
`spacetime_compression_chamber` and `stargate_foundry` exist, the recipes activate.

The workbench recipes deliberately do **not** use `coint_recipes:*` ingredients:
the bench tree is independent of the multiblock progression.

### KubeJS example

```js
ServerEvents.recipes(event => {
  event.custom({
    type: "coint_blocks:extreme_shaped",
    min_size: 13,
    pattern: [
      "             ",
      " AAAAAAAAAAA ",
      " ABBBBBBBBBA ",
      " ABCCCCCCCBA ",
      " ABCDDDDDCBA ",
      " ABCDEEEDCBA ",
      " ABCDEFEDCBA ",
      " ABCDEEEDCBA ",
      " ABCDDDDDCBA ",
      " ABCCCCCCCBA ",
      " ABBBBBBBBBA ",
      " AAAAAAAAAAA ",
      "             "
    ],
    key: {
      A: { item: "gtocore:chaos_shard" },
      B: { item: "gtocore:graviton_field_constraint_casing" },
      C: { item: "gtocore:max_field_generator" },
      D: { item: "gtocore:annihilation_constrainer" },
      E: { item: "gtocore:max_emitter" },
      F: { item: "gtocore:microwormhole_generator" }
    },
    result: { item: "coint_recipes:stargate_foundry", count: 1 }
  })
})
```

Empty cells in JSON patterns must be **spaces**, not dots: vanilla
`ShapedRecipe` treats `" "` as empty and any other character as a key.

## EMI

`SynthesisEmiPlugin` is discovered through `@EmiEntrypoint` (Forge mod scan data).
It registers one `Extreme Crafting` category, all three workbench items as
workstations, and every recipe from `RecipeManager`. 13×13 is rendered as a
10 px mini-grid with per-cell hover tooltips; 9×9/11×11 use 12/11 px cells.

## Build / test status

- `gradlew build --offline` — successful.
- JSON resources parsed with a standalone checker (new files valid).
- Layout arithmetic checked for GUI scale 2/3/4 on 1080p/768p/1440p.
- Full client/server launch was not performed in this headless subagent; the
  controller recipes need the COINT: Recipes module at runtime, which is why
  they are conditional.

## Ownership / merge notes

- Added one integration line to `com.coint.blocks.core.CointBlocksMod`.
- Added keys to existing `assets/coint_blocks/lang/{ru_ru,en_us}.json`.
- No edits to `coint_recipes`, stargate assets, modeler worktrees, or `mods.toml`.
- `docs/` and `*.md` are gitignored; this file and
  `CRAFTING_TABLE_QUESTIONS.md` must be force-added.

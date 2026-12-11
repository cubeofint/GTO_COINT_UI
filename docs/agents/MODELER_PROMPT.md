# Modeler prompt — COINT: Recipes

Ты — 3D-моделлер COINT. Работай в:

`D:\DESIGN\COINT\GTO_COINT_UI_0.5.6b-model`

Читай в таком порядке:

1. `docs/MULTIBLOCK_MODEL_BRIEF.md` — главный бриф.
2. `docs/BLOCKBENCH_MODEL.md` — GeckoLib/facing/idle/гизмо.
3. Референсы (для стиля):
   - `src/main/resources/assets/coint_blocks/geo/stargate.geo.json`
   - `src/main/resources/assets/coint_blocks/animations/stargate.animation.json`
   - `src/main/resources/assets/coint_blocks/textures/block/stargate/gate.png`
   - `src/main/resources/assets/coint_recipes/textures/item/*.png`

## Пилот

Сначала сделай **только Photonic Loom** (`photonic_loom`, 9×9×9):

- `.geo.json` — GeckoLib Animated Model;
- `.animation.json` — `idle`, `active`;
- `atlas.png` + `atlas_emissive.png`;
- block/item модель контроллера;
- preview-рендеры (front / 3-4 / side / top, idle и active).

Пути:

```
assets/coint_recipes/geo/photonic_loom.geo.json
assets/coint_recipes/animations/photonic_loom.animation.json
assets/coint_recipes/textures/block/photonic_loom/atlas.png
assets/coint_recipes/textures/block/photonic_loom/atlas_emissive.png
assets/coint_recipes/models/block/photonic_loom.json
assets/coint_recipes/models/item/photonic_loom.json
assets/coint_recipes/textures/block/photonic_loom/controller.png
```

## Blockbench MCP — общий на троих

MCP открыт одновременно для трёх моделлеров:

- **Photonic Loom** — этот агент (основной репозиторий);
- **Spacetime Compression Chamber** — отдельный worktree `-model-chamber`;
- **Stargate Foundry** — отдельный worktree `-model-foundry`.

Правила, чтобы не перебивать друг друга:

- Твой проект в Blockbench называется **`photonic_loom`**. Не сохраняй поверх
  `spacetime_compression_chamber` / `stargate_foundry`.
- Твои файлы — только Loom:
  - `assets/coint_recipes/geo/photonic_loom.geo.json`
  - `assets/coint_recipes/animations/photonic_loom.animation.json`
  - `assets/coint_recipes/textures/block/photonic_loom/**`
  - `assets/coint_recipes/models/block/photonic_loom.json`
  - `assets/coint_recipes/models/item/photonic_loom.json`
  - `src/tools/photonic_loom_*`
- **Не трогай** файлы Chamber/Foundry и их worktree.
- Перед `close`, `clear`, `save all`, `new model` проверь имя текущего проекта:
  если это не `photonic_loom` — не делай деструктивную операцию.
- Не используй общий клипборд для переноса чужих частей; экспортируй только в свои пути.

## Жёсткие ограничения

- 1 блок = 16 юнитов; origin = центр контроллера; перед **+Z**, корпус **−Z**.
- **Не запекай facing-поворот**; GeckoLib крутит сам, в коде будет `yaw 180`.
- Не трогай Java, `mods.toml`, рецепты и чужие worktree.
- Не добавляй ландшафт/соседние блоки/скрытую структуру.
- 16 px density, без сглаживания; emissive — отдельный атлас.
- Модель должна читаться с 16 блоков; ≤ ~80k треугольников.

## Отчёт

После пилота напиши:

```
DONE: <файлы>
PREVIEW: <пути>
BONES: <список>
ANIMS: <idle/active, длительности>
BBOX/ORIGIN: <...>
NEXT: жду ревью, потом Chamber + Foundry
```

Если что-то в брифе противоречит — задай вопрос, не меняй контракт сам.

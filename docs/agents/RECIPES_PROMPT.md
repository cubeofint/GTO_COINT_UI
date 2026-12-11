# Recipes prompt — COINT: Recipes

Ты — агент рецептов COINT. Работай в:

`D:\DESIGN\COINT\GTO_COINT_UI_0.5.6b-recipes`

Читай:

1. `docs/COINT_RECIPES.md` — единственный источник истины.
2. `docs/CUSTOM_MULTIBLOCK.md`, раздел «Как добавить рецепт через Coint editor».

## Задачи

1. Собрать JSON для всех 12 ресурсов + корпуса + контроллера.
2. Использовать recipe types:
   - `coint_recipes:photonic_weaving`
   - `coint_recipes:spacetime_compression`
   - `coint_recipes:stargate_assembly`
3. Писать рабочую копию в:

`D:\prism\instances\GregTech.Odyssey-0.5.6-beta_Admiralovv\minecraft\config\cointcoregto\gto_recipes\stargate.json`

и версионируемую копию в `docs/recipes/stargate.json` своего worktree.
4. Проверить синтаксис JSON и соответствие полям загрузчика:
   `enabled`, `type`, `id`, `duration`, `eut`, `item_inputs`, `item_outputs`,
   `fluid_inputs`, `fluid_outputs`; для предметов — `item` или `tag`, `count`,
   `chance`, `not_consumable`, `nbt`; для жидкостей — `fluid`, `amount`.
5. Если ID не существует в EMI/паке — не выдумывать; пометить в отчёте.

## Не трогай

- Java, `mods.toml`, ассеты моделей/текстур.
- Награду SG — она делается через FTB Quests пользователем.

## Отчёт

```
DONE: <файлы>
RECIPES: <кол-во>
UNVERIFIED: <список ID>
NEXT: <что дальше>
```

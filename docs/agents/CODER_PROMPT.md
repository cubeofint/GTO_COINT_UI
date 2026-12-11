# Coder prompt — COINT: Recipes

Ты — кодер COINT. Работай в основном репозитории:

`D:\DESIGN\COINT\GTO_COINT_UI_0.5.6b`

Читай:

1. `docs/CUSTOM_MULTIBLOCK.md` — регистрация, coremod, паттерны, скрытие.
2. `docs/COINT_RECIPES.md` — 12 предметов, recipe types, станции.
3. `docs/MULTIBLOCK_MODEL_BRIEF.md` — разделы 1–4: координаты, габариты, контроллер.

## Задачи

1. Добавить третий mod-entry `coint_recipes` / `COINT: Recipes` в `META-INF/mods.toml`.
2. `com.coint.recipes.CointRecipesMod` — `@Mod("coint_recipes")`, регистрация item-реестра,
   creative tab, `GTRegistrate` в конструкторе.
3. 12 предметов `coint_recipes:<id>` с item-моделями `item/generated` и тултипами.
   Текстуры уже готовы: `assets/coint_recipes/textures/item/*.png` (16×128 + `.mcmeta`).
4. Custom recipe types:
   - `coint_recipes:photonic_weaving`
   - `coint_recipes:spacetime_compression`
   - `coint_recipes:stargate_assembly`
5. Три мультиблока:
   - `coint_recipes:photonic_loom` — 9×9×9
   - `coint_recipes:spacetime_compression_chamber` — 11×11×11
   - `coint_recipes:stargate_foundry` — 15×11×15
   Контроллер — передний нижний центр, origin (0,0,0), перед +Z.
   Паттерны — placeholder под габариты; реальные паттерны позже под модели.
6. Coremod-хук в `GTOMachines.init()` для регистрации машин.
7. Сборка, деплой в оба инстанса, локальный коммит.

## Владение

Только:

- `src/main/java/com/coint/recipes/**`
- `src/main/resources/META-INF/mods.toml`
- `src/main/resources/META-INF/coremods.json`
- `src/main/resources/coremods/coint_recipes_*.js`
- `src/main/resources/assets/coint_recipes/lang/**`
- `src/main/resources/assets/coint_recipes/models/item/**`

Не трогай:

- `assets/coint_recipes/geo|animations|textures/block|models/block` — Modeler;
- `config/cointcoregto/gto_recipes/**` — Recipes;
- `coint_blocks`/`coint_ui` код без необходимости.

## Отчёт

```
DONE: <файлы>
BUILD: <успех/ошибка>
NEXT: <что дальше>
BLOCKED: <чего не хватает>
```

# Оркестрация: COINT: Recipes + 3 мультиблока

Цель: параллельно сделать **модели**, **код** и **рецепты**, не мешая друг другу.
Роли:

| Роль | Кто | Где работает |
|---|---|---|
| **Modeler** | внешний агент, session `ses_e26c740b2ffeYi7Z1OJQ3fhOxW` | worktree `..\GTO_COINT_UI_0.5.6b-model` |
| **Coder** | этот агент | основной репозиторий `GTO_COINT_UI_0.5.6b` |
| **Recipes** | отдельный агент/пользователь | worktree `..\GTO_COINT_UI_0.5.6b-recipes` + `config/cointcoregto/gto_recipes/` |

## Контракт (не менять без согласования)

- Модуль: `coint_recipes`, display `COINT: Recipes`, пакет `com.coint.recipes`.
- 12 предметов: `coint_recipes:<id>` из [`COINT_RECIPES.md`](COINT_RECIPES.md).
- Текстуры предметов: `assets/coint_recipes/textures/item/<id>.png` (16×128, 8 кадров, `.mcmeta`).
- Recipe types:
  - `coint_recipes:photonic_weaving`
  - `coint_recipes:spacetime_compression`
  - `coint_recipes:stargate_assembly`
- Мультиблоки:
  - `coint_recipes:photonic_loom` — 9×9×9
  - `coint_recipes:spacetime_compression_chamber` — 11×11×11
  - `coint_recipes:stargate_foundry` — 15×11×15
- Контроллер: передний нижний центр, origin (0,0,0), перед +Z, корпус −Z.
  Подробно — [`MULTIBLOCK_MODEL_BRIEF.md`](MULTIBLOCK_MODEL_BRIEF.md).
- Корпус/контроллер врат остаются `coint_blocks:*`.

## Владение файлами

| Путь | Владелец |
|---|---|
| `src/main/java/com/coint/recipes/**` | Coder |
| `src/main/resources/META-INF/mods.toml` | Coder |
| `src/main/resources/META-INF/coremods.json` + `coremods/coint_recipes_*.js` | Coder |
| `src/main/resources/assets/coint_recipes/lang/**` | Coder |
| `src/main/resources/assets/coint_recipes/models/item/**` | Coder |
| `src/main/resources/assets/coint_recipes/geo/**` | Modeler |
| `src/main/resources/assets/coint_recipes/animations/**` | Modeler |
| `src/main/resources/assets/coint_recipes/textures/block/**` | Modeler |
| `src/main/resources/assets/coint_recipes/models/block/**` | Modeler |
| `config/cointcoregto/gto_recipes/**` | Recipes |
| `docs/agents/**`, `docs/ORCHESTRATION.md` | координатор |

Правило: **никто не редактирует чужие пути**. Если нужен интерфейс — пишем в этот файл,
а не в чужой код.

## Таск-борд

| # | Задача | Владелец | Статус | Выход |
|---|---|---|---|---|
| 1 | Пилот: Photonic Loom (geo/anim/atlas/emissive/controller) | Modeler | TODO | `assets/coint_recipes/geo/photonic_loom.geo.json` и др. |
| 2 | Скелет модуля + 12 item + lang + tab | Coder | TODO | `com/coint/recipes/**`, `mods.toml` |
| 3 | 3 recipe types + 3 machine definition + placeholder patterns | Coder | TODO | `CointRecipeMachines` |
| 4 | Рендереры/BER после пилота | Coder | BLOCKED | ждёт #1 |
| 5 | JSON рецептов 12 ресурсов + корпус/контроллер | Recipes | TODO | `config/cointcoregto/gto_recipes/stargate.json` |
| 6 | Проверка ID в EMI/редакторе | Recipes + пользователь | TODO | отчёт |
| 7 | Сборка/деплой/коммит | Coder | TODO | jar + commit |

## Порядок слияния

1. Coder: скелет + item registry + recipe types + placeholder-машины.
2. Modeler: пилот Photonic Loom → ревью → остальные две модели.
3. Coder: BER + реальные паттерны под габариты моделей.
4. Recipes: JSON + проверка ID.
5. Финальная сборка, деплой, коммит.

## Worktree

```powershell
cd D:\DESIGN\COINT\GTO_COINT_UI_0.5.6b
git worktree add ..\GTO_COINT_UI_0.5.6b-model -b coint-model
git worktree add ..\GTO_COINT_UI_0.5.6b-recipes -b coint-recipes
```

Modeler работает только в `..\GTO_COINT_UI_0.5.6b-model`.
Recipes — в `..\GTO_COINT_UI_0.5.6b-recipes` (JSON-копия) и в
`D:\prism\instances\GregTech.Odyssey-0.5.6-beta_Admiralovv\minecraft\config\cointcoregto\gto_recipes\`
(рабочая копия).

## Протокол статуса

Каждый агент после этапа пишет в свой worktree/чат:

```
DONE: <пути>
NEXT: <что дальше>
BLOCKED: <чего не хватает>
```

Координатор (я) свожу, проверяю сборку и делаю общий коммит в основной репозиторий.

## Промпты

- [`agents/MODELER_PROMPT.md`](agents/MODELER_PROMPT.md)
- [`agents/CODER_PROMPT.md`](agents/CODER_PROMPT.md)
- [`agents/RECIPES_PROMPT.md`](agents/RECIPES_PROMPT.md)

# COINT: Recipes — ресурсы и рецепты Звёздных врат

Статус: **дизайн согласован**, модуль `coint_recipes` ещё не реализован.
Документ — источник истины по предметам, станциям и дереву крафта.
Модели мультиблоков — в [`MULTIBLOCK_MODEL_BRIEF.md`](MULTIBLOCK_MODEL_BRIEF.md).
Общая интеграция мультиблоков — в [`CUSTOM_MULTIBLOCK.md`](CUSTOM_MULTIBLOCK.md).

---

## 0. Модуль

- Новый mod-entry: **`coint_recipes`**, display name **`COINT: Recipes`**
  (третий entry в том же jar, рядом с `coint_ui` и `coint_blocks`).
- Пакет: `com.coint.recipes`.
- Предметы: 12 новых ресурсов, ID `coint_recipes:<name>`.
- Текстуры: `assets/coint_recipes/textures/item/<name>.png` — **16×128**, 8 кадров,
  `.png.mcmeta` с `frametime: 3` (петля 1.2 с).
- Корпус и контроллер остаются в `coint_blocks`:
  - `coint_blocks:stargate_casing`
  - `coint_blocks:stargate_controller`
- Рецепты добавляются через **CointCoreGTO recipe editor**:
  предмет `cointcoregto:recipe_editor`, JSON в `config/cointcoregto/gto_recipes/`.
- Новые recipe types (регистрируются модулем):
  - `coint_recipes:photonic_weaving`
  - `coint_recipes:spacetime_compression`
  - `coint_recipes:stargate_assembly`

> Все рецепты — **MAX-тир**. В качестве компонентов используются
> `gtocore:max_field_generator`, `gtocore:max_emitter`, `gtocore:max_sensor`,
> тег `#gtceu:circuits/max`, эндгейм-материалы GTOCore.
> Точные ID предметов/жидкостей проверяются в EMI/редакторе при реализации.

---

## 1. Ресурсы

### Tier 1 — Photonic Loom (`coint_recipes:photonic_weaving`)

| ID | Название | Выход | Рецепт | Время |
|---|---|---|---|---|
| `photonic_lattice` | Фотонная решётка | ×2 | 4× Photonium plate + 2× Infinity foil + 2× Photon-carrying wafer + 1× `#gtceu:circuits/max` + 1000 мБ Spacetime | 1200 тиков |
| `spacetime_weave` | Ткань пространства-времени | ×2 | 2× Eternity plate + 4× Bedrockium dust + 1× Chaos Shard + 2000 мБ Spacetime | 1200 тиков |
| `null_phase_conduit` | Нуль-фазовый проводник | ×4 | 4× Chaos Infinity Alloy plate + 2× Neutronium plate + 1× Naquadah Alloy frame + 1× `#gtceu:circuits/max` + 1000 мБ Soldering Alloy | 1200 тиков |
| `quantum_foam_capacitor` | Конденсатор квантовой пены | ×2 | 2× Infinity plate + 1× Infinity Singularity + 4× OpV electric motor + 1× `#gtceu:circuits/max` + 2000 мБ Spacetime | 1200 тиков |
| `event_horizon_membrane` | Мембрана горизонта событий | ×2 | 2× Eternity foil + 1× Chaos Shard + 4× Bedrockium dust + 1000 мБ Spacetime | 1200 тиков |
| `chevron_actuator` | Шевронный актуатор | ×4 | 4× Tritanium gear + 2× Naquadah Alloy rod + 2× Photonium bolt + 1× OpV electric motor + 500 мБ Soldering Alloy | 1200 тиков |

**Тултипы:**

- **Фотонная решётка** — «Свет, запертый в решётке. Адрес не рассеивается.»
- **Ткань пространства-времени** — «Пространство — станок, время — нить.»
- **Нуль-фазовый проводник** — «Материя проходит. Реальность — нет.»
- **Конденсатор квантовой пены** — «Вакуум не пуст. Он — батарейка.»
- **Мембрана горизонта событий** — «Край дыры, которой не должно быть.»
- **Шевронный актуатор** — «Девять замков. Девять шансов оказаться в другом месте.»

### Tier 2 — Spacetime Compression Chamber (`coint_recipes:spacetime_compression`)

| ID | Название | Выход | Рецепт | Время |
|---|---|---|---|---|
| `gate_address_matrix` | Матрица адресов врат | ×1 | 2× Photonic Lattice + 1× Eternity Catalyst + 4× Chaos Shard + 4× `#gtceu:circuits/max` + 1000 мБ Spacetime | 2400 тиков |
| `dialing_core` | Ядро набора | ×1 | 2× Photonic Lattice + 1× Gate Address Matrix + 1× `gtocore:max_sensor` + 1× `gtocore:max_emitter` + 4× `#gtceu:circuits/max` | 2400 тиков |
| `wormhole_stabilizer` | Стабилизатор червоточины | ×1 | 2× Spacetime Weave + 1× Event Horizon Membrane + 1× `gtocore:microwormhole_generator` + 4× `#gtceu:circuits/max` + 2000 мБ Spacetime | 3600 тиков |
| `zero_point_initiator` | Инициатор нулевой точки | ×1 | 2× Quantum Foam Capacitor + 1× Infinity Catalyst + 1× Spacetime Catalyst + 1× `gtocore:max_field_generator` + 2000 мБ Spacetime | 3600 тиков |

**Тултипы:**

- **Матрица адресов врат** — «Шесть символов — место. Седьмой — дом.»
- **Ядро набора** — «Оно знает, куда ты хочешь, раньше тебя.»
- **Стабилизатор червоточины** — «Червоточина — крик в пространстве-времени. Это не даёт ей оборваться.»
- **Инициатор нулевой точки** — «Он занимает энергию у ничего.»

### Tier 3 — Stargate Foundry (`coint_recipes:stargate_assembly`)

| ID | Название | Выход | Рецепт | Время |
|---|---|---|---|---|
| `stargate_frame_segment` | Сегмент рамы врат | ×1 | 1× Photonium frame + 1× Null-Phase Conduit + 1× Chevron Actuator + 1× Space Elevator Support + 2× Infinity plate + 2× Eternity plate + 2000 мБ Spacetime | 3600 тиков |
| `stargate_key` | Ключ звёздных врат | ×1 | 1× Dialing Core + 1× Wormhole Stabilizer + 1× Zero-Point Initiator + 1× Gate Address Matrix + 4× Chaos Shard + 1× Infinity Catalyst + 1× Eternity Catalyst + 1× Spacetime Catalyst + 1× `gtocore:microwormhole_generator` + 4000 мБ Spacetime | 12000 тиков |

**Тултипы:**

- **Сегмент рамы врат** — «Кость врат. Держит то, что не должно держаться.»
- **Ключ звёздных врат** — «Врата открываются не всем. Только тому, у кого есть ключ.»

---

## 2. Корпус и контроллер

### Корпус звёздных врат — `coint_blocks:stargate_casing`

Recipe type: `coint_recipes:stargate_assembly`
Выход: **1** (нужно **15** на структуру).
Время: **6000 тиков** (5 минут). EUt: MAX.

- 1× Stargate Frame Segment
- 2× Null-Phase Conduit
- 1× Event Horizon Membrane
- 2× Quantum Foam Capacitor
- 1× Infinity plate
- 1× Eternity plate
- 1× Spacetime plate
- 1× Chaos Infinity Alloy plate
- 1× Bedrockium plate
- 1× `gtocore:max_field_generator`
- 4× `#gtceu:circuits/max`
- 4000 мБ Spacetime
- 2000 мБ Chaos

### Контроллер звёздных врат — `coint_blocks:stargate_controller`

Recipe type: `coint_recipes:stargate_assembly`
Выход: **1**. Время: **72 000 тиков** (1 час). EUt: MAX.

- 4× `coint_blocks:stargate_casing`
- 1× **Stargate Key** (`not_consumable: true`)
- 4× Chevron Actuator
- 1× `gtocore:annihilation_constrainer`
- 1× `gtocore:graviton_field_constraint_casing`
- 4× `gtocore:max_field_generator`
- 4× `gtocore:max_emitter`
- 4× `gtocore:max_sensor`
- 8× `#gtceu:circuits/max`
- 16 000 мБ Spacetime
- 8 000 мБ Chaos

> Ключ не расходуется: он остаётся в машине/инвентаре как трофей.
> Это осознанный «ключ от финала», а не одноразовый ингредиент.

---

## 3. Полная стоимость (ориентир)

На **15 корпусов + 1 контроллер**:

- 15× Stargate Frame Segment
- 45× Null-Phase Conduit (15 в сегментах + 30 в корпусах)
- 15× Event Horizon Membrane
- 30× Quantum Foam Capacitor
- 19× Chevron Actuator (15 в сегментах + 4 в контроллере)
- 15× Photonium frame
- 15× Space Elevator Support
- 45× Infinity plate (30 в сегментах + 15 в корпусах)
- 45× Eternity plate
- 15× Spacetime plate
- 15× Chaos Infinity Alloy plate
- 15× Bedrockium plate
- 19× `gtocore:max_field_generator` (15 в корпусах + 4 в контроллере)
- 68× `#gtceu:circuits/max`
- 1× Stargate Key
- 1× `gtocore:annihilation_constrainer`
- 1× `gtocore:graviton_field_constraint_casing`
- 4× `gtocore:max_emitter` + 4× `gtocore:max_sensor`
- ~100 000+ мБ Spacetime и ~50 000+ мБ Chaos (с учётом компонентов)

Плюс сама структура в мире: **156 Photonium frames, 17 Space Elevator Supports, 15 корпусов, контроллер, энерголюк**.

---

## 4. Награда SG = stargate

Реализуется **через FTB Quests** — пользователь настраивает квест и выдачу роли сам.
Модуль `coint_recipes`, мультиблоки и рецепты **не выдают роль и не выполняют команды**.
Этот раздел в коде не реализуется; он остаётся только как дизайн-заметка.

---

## 5. Как добавить рецепт через Coint editor

1. `/give @s cointcoregto:recipe_editor` (нужен креатив / OP 2 / LuckPerms `cointcoregto.recipe_editor`).
2. ПКМ в воздухе → редактор GT-рецепта; ПКМ по машине → сразу её recipe type;
   ПКМ по верстаку → shaped/shapeless-редактор.
3. В поле `type` указать нужный ID:
   - `coint_recipes:photonic_weaving`
   - `coint_recipes:spacetime_compression`
   - `coint_recipes:stargate_assembly`
4. Заполнить `id`, `duration`, `eut`, `item_inputs`, `item_outputs`, `fluid_inputs`, `fluid_outputs`.
5. Сохранить. JSON попадёт в `config/cointcoregto/gto_recipes/`.
6. Перезапустить игру/мир — рецепты грузятся на старте GTOCore.
   В EMI редактор синкает их для предпросмотра.

Формат JSON (пример):

```json
{
  "recipes": [
    {
      "enabled": true,
      "type": "coint_recipes:photonic_weaving",
      "id": "coint_recipes:photonic_lattice",
      "duration": 1200,
      "eut": 2147483647,
      "item_inputs": [
        { "item": "gtocore:photonium_plate", "count": 4 },
        { "tag": "gtceu:circuits/max", "count": 1 }
      ],
      "item_outputs": [
        { "item": "coint_recipes:photonic_lattice", "count": 2 }
      ],
      "fluid_inputs": [
        { "fluid": "gtocore:spacetime", "amount": 1000 }
      ]
    }
  ]
}
```

---

## 6. Что уточнить при реализации

- Точные ID пластин/фольги эндгейм-материалов (`gtocore:infinity_plate`, `eternity_plate`,
  `spacetime_plate`, `chaos_infinity_alloy_plate`, `bedrockium_plate`, `photonium_plate`,
  `photonium_bolt`, `infinity_foil`, `eternity_foil`).
- ID жидкости `gtocore:spacetime` и `gtocore:chaos` (если Chaos — только шарды, заменить на шарды).
- Наличие `gtocore:max_field_generator`, `max_emitter`, `max_sensor` и тега `#gtceu:circuits/max`.
- `eut`: значение MAX-тира; если пак не любит `2147483647`, подобрать максимальное рабочее.
- Длительности можно подкрутить в редакторе без перекомпиляции.

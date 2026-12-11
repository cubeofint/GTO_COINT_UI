# Photonic Loom — GT-мультиблок

Статус: **дизайн** (3D-модели отменены, см. `docs/GT_MULTIBLOCK_DESIGN_BRIEF.md`).
Машина: **Photonic Loom** / «Фотонный ткацкий станок».
Тир: **MAX**. Габарит: **9 × 9 × 9**. Контроллер: передний нижний центр.

```
Recipe type : coint_recipes:photonic_weaving
Machine ID  : coint_recipes:photonic_loom
Casing ID   : coint_recipes:photonic_loom_casing   (новый блок)
Frame       : gtocore:photonium_frame               (существующий)
Coil        : gtceu:fusion_coil                     (существующий)
Glass       : gtceu:fusion_glass                    (существующий)
```

---

## 1. Идея и читаемость

Станок «ткёт» свет: фотонная решётка наматывается на центральное веретено.
Читаемость снаружи:

- **низ** — глухой цоколь из корпуса, по углам — рама;
- **фронт** — широкое стеклянное окно (7 × 3), за ним видно веретено;
- **фланги** — полосы катушек (4 × 3) слева и справа, как ткацкие ремизки;
- **верх** — стеклянный фонарь (2 блока) с рамой-крестовиной и висящим веретеном;
- **крыша** — рама с фотонным люком 3 × 3;
- **тыл** — рабочий: энергохэтчи, maintenance, шины, fluid hatch. Декор туда не ставим.

Внутри — одно вертикальное веретено из катушек (6 блоков) по центру камеры, подвешенное
к крыше. Оно и есть «ткань»: его видно через фронтальное окно и через фонарь сверху.

Схема (превью): `docs/design/previews/photonic_loom/structure_iso.png`.

---

## 2. Блоки структуры

| Символ | Блок | Роль | Альтернатива |
|---|---|---|---|
| `A` | `gtocore:photonium_frame` | рама: рёбра, углы, крыша | `gtceu:naquadah_alloy_frame` |
| `B` | `coint_recipes:photonic_loom_casing` | корпус | — |
| `C` | `gtceu:fusion_coil` | фотонные катушки, веретено | `gtceu:superconducting_coil` |
| `G` | `gtceu:fusion_glass` | окна и фонарь | `gtceu:tempered_glass` |
| `K` | `coint_recipes:photonic_loom` | контроллер | — |
| `E` | energy hatch (MAX) | энергия, ×2 | — |
| `M` | maintenance hatch | обслуживание | — |
| `F` | fluid input hatch | Spacetime/Radon | — |
| `I` | item input bus | вход рецепта | — |
| `O` | item output bus | выход рецепта | — |
| `' '` | воздух | внутренняя камера | — |

Предикаты (для реализации):

```java
.where('A', Predicates.blocks(photoniumFrame))            // gtocore:photonium_frame
.where('B', Predicates.blocks(ModBlocks.PHOTONIC_LOOM_CASING.get()))
// primary: gtceu:fusion_coil, fallback: gtceu:superconducting_coil
.where('C', Predicates.blocks(fusionCoil).or(Predicates.blocks(superconductingCoil)))
// primary: gtceu:fusion_glass, fallback: gtceu:tempered_glass
.where('G', Predicates.blocks(fusionGlass).or(Predicates.blocks(temperedGlass)))
.where('K', Predicates.controller(definition))
// 2 хэтча в паттерне + разрешён третий в тылу
.where('E', Predicates.blocks(casing).or(Predicates.abilities(PartAbility.INPUT_ENERGY))
        .setMaxGlobalLimited(3))
.where('M', Predicates.blocks(casing).or(Predicates.abilities(PartAbility.MAINTENANCE)))
.where('F', Predicates.blocks(casing).or(Predicates.abilities(PartAbility.IMPORT_FLUIDS)))
.where('I', Predicates.blocks(casing).or(Predicates.abilities(PartAbility.IMPORT_ITEMS)))
.where('O', Predicates.blocks(casing).or(Predicates.abilities(PartAbility.EXPORT_ITEMS)))
.where(' ', Predicates.any())
```

Каждый символ хэтча — это клетка корпуса, поэтому `blocks(casing).or(abilities(...))`
позволяет поставить туда и обычный корпус (структура всё равно соберётся).

---

## 3. Структура 9 × 9 × 9

Координаты: `x` — слева направо (вид спереди), `z` — от фронта (`z=0`) к тылу (`z=8`),
`y` — снизу (`y=0`) вверх (`y=8`). Контроллер — `(4, 0, 0)`, перед +Z, корпус в −Z.

<!-- PATTERN:BEGIN -->
`9 x 9 x 9`, solid `392` blocks (air `337`).

```
A photonium frame           92
B photonic loom casing     185
C fusion coil               30
G fusion glass              78
K controller                1
E/M/F/I/O hatches            6
```

### 3.1. Level by level (x = left to right, z = front to back)

Level y=0 (floor):
```
        x=012345678
z=0  AAAAKAAAA
z=1  ABBBBBBBA
z=2  ABBBBBBBA
z=3  ABBBBBBBA
z=4  ABBBBBBBA
z=5  ABBBBBBBA
z=6  ABBBBBBBA
z=7  ABBBBBBBA
z=8  ABBBBBBBA
```

Level y=1 (level):
```
        x=012345678
z=0  ABBBBBBBA
z=1  B.......B
z=2  B.......B
z=3  B.......B
z=4  B.......B
z=5  B.......B
z=6  B.......B
z=7  B.......B
z=8  ABEBMBEBA
```

Level y=2 (level):
```
        x=012345678
z=0  AGGGGGGGA
z=1  B.......B
z=2  B.......B
z=3  C.......C
z=4  C...C...C
z=5  C.......C
z=6  B.......B
z=7  B.......B
z=8  ABFBBBIBA
```

Level y=3 (level):
```
        x=012345678
z=0  AGGGGGGGA
z=1  B.......B
z=2  B.......B
z=3  C.......C
z=4  C...C...C
z=5  C.......C
z=6  B.......B
z=7  B.......B
z=8  ABBBBBBBA
```

Level y=4 (level):
```
        x=012345678
z=0  AGGGGGGGA
z=1  B.......B
z=2  B.......B
z=3  C.......C
z=4  C...C...C
z=5  C.......C
z=6  B.......B
z=7  B.......B
z=8  ABBBBBBBA
```

Level y=5 (level):
```
        x=012345678
z=0  ABBBBBBBA
z=1  B.......B
z=2  B.......B
z=3  C.......C
z=4  C...C...C
z=5  C.......C
z=6  B.......B
z=7  B.......B
z=8  ABBBBBOBA
```

Level y=6 (level):
```
        x=012345678
z=0  AGGGAGGGA
z=1  G.......G
z=2  G.......G
z=3  G.......G
z=4  A...C...A
z=5  G.......G
z=6  G.......G
z=7  G.......G
z=8  AGGGAGGGA
```

Level y=7 (level):
```
        x=012345678
z=0  AGGGAGGGA
z=1  G.......G
z=2  G.......G
z=3  G.......G
z=4  A...C...A
z=5  G.......G
z=6  G.......G
z=7  G.......G
z=8  AGGGAGGGA
```

Level y=8 (roof):
```
        x=012345678
z=0  AAAAAAAAA
z=1  ABBBBBBBA
z=2  ABBBBBBBA
z=3  ABBGGGBBA
z=4  ABBGGGBBA
z=5  ABBGGGBBA
z=6  ABBBBBBBA
z=7  ABBBBBBBA
z=8  AAAAAAAAA
```

### 3.2. Java pattern (GT `FactoryBlockPattern`)

Aisles: front (`z=0`, the controller slice) to back. Rows inside an aisle: bottom (`y=0`) to top. Characters: `x=0..8` left to right. The layout is X-symmetric, so GT's terminal mirror quirk cannot break it.

> Готовая к вставке версия (`String[][]` + предикаты с `TODO(verify in EMI)`) — `docs/design/pattern_java_photonic_loom.txt`.

```java
                    .aisle(
                            "AAAAKAAAA",
                            "ABBBBBBBA",
                            "AGGGGGGGA",
                            "AGGGGGGGA",
                            "AGGGGGGGA",
                            "ABBBBBBBA",
                            "AGGGAGGGA",
                            "AGGGAGGGA",
                            "AAAAAAAAA"
                    )
                    .aisle(
                            "ABBBBBBBA",
                            "B       B",
                            "B       B",
                            "B       B",
                            "B       B",
                            "B       B",
                            "G       G",
                            "G       G",
                            "ABBBBBBBA"
                    )
                    .aisle(
                            "ABBBBBBBA",
                            "B       B",
                            "B       B",
                            "B       B",
                            "B       B",
                            "B       B",
                            "G       G",
                            "G       G",
                            "ABBBBBBBA"
                    )
                    .aisle(
                            "ABBBBBBBA",
                            "B       B",
                            "C       C",
                            "C       C",
                            "C       C",
                            "C       C",
                            "G       G",
                            "G       G",
                            "ABBGGGBBA"
                    )
                    .aisle(
                            "ABBBBBBBA",
                            "B       B",
                            "C   C   C",
                            "C   C   C",
                            "C   C   C",
                            "C   C   C",
                            "A   C   A",
                            "A   C   A",
                            "ABBGGGBBA"
                    )
                    .aisle(
                            "ABBBBBBBA",
                            "B       B",
                            "C       C",
                            "C       C",
                            "C       C",
                            "C       C",
                            "G       G",
                            "G       G",
                            "ABBGGGBBA"
                    )
                    .aisle(
                            "ABBBBBBBA",
                            "B       B",
                            "B       B",
                            "B       B",
                            "B       B",
                            "B       B",
                            "G       G",
                            "G       G",
                            "ABBBBBBBA"
                    )
                    .aisle(
                            "ABBBBBBBA",
                            "B       B",
                            "B       B",
                            "B       B",
                            "B       B",
                            "B       B",
                            "G       G",
                            "G       G",
                            "ABBBBBBBA"
                    )
                    .aisle(
                            "ABBBBBBBA",
                            "ABEBMBEBA",
                            "ABFBBBIBA",
                            "ABBBBBBBA",
                            "ABBBBBBBA",
                            "ABBBBBOBA",
                            "AGGGAGGGA",
                            "AGGGAGGGA",
                            "AAAAAAAAA"
                    )
```

> Порядок проверять экспортом `gtocore:debug_structure_writer`: если структура встанет вверх ногами — перевернуть только **порядок строк внутри** `aisle`; если зеркалом — только порядок aisles (`CUSTOM_MULTIBLOCK.md` §2.2). Строки внутри aisle по отдельности не переворачивать.

### 3.3. Hatch cells (relative to the controller: right, up, forward)

`forward` is negative into the machine, same convention as `StargateControllerBlockEntity.STRUCTURE`.

| symbol | block | right | up | forward |
|---|---|---|---|---|
| `E` | energy hatch | -2 | +1 | -8 |
| `M` | maintenance hatch | +0 | +1 | -8 |
| `E` | energy hatch | +2 | +1 | -8 |
| `F` | fluid input hatch | -2 | +2 | -8 |
| `I` | item input bus | +2 | +2 | -8 |
| `O` | item output bus | +2 | +5 | -8 |

<!-- PATTERN:END -->

### 3.4. Почему так

- **Один связный объём.** Проверено генератором: `solid` — одна компонента, «висящих»
  клеток нет, каждая непустая клетка касается воздуха.
- **Веретено подвешено к крыше**: его верхний блок (`y=7`) упирается в стекло люка `y=8`,
  поэтому ставится сверху вниз и не висит в воздухе.
- **Окна не глухие**: фронт — 7 × 3 стекла, фонарь — 2 блока с рамой-крестовиной
  (`x=4` / `z=4`), крыша — люк 3 × 3. Всё остальное — глухой корпус.
- **Хэтчи только в тылу** (`z=8`, `y=1..5`): не портят фронт и не мешают окнам.
- **X-симметрия**: паттерн симметричен по X (кроме хэтчей), поэтому известный
  баг терминала с зеркалом по X структуру не ломает.

---

## 4. Новый корпус

**ID:** `coint_recipes:photonic_loom_casing`
**Название:** Photonic Loom Casing / «Корпус фотонного станка»
**Модель:** `minecraft:block/cube_bottom_top` (`assets/coint_recipes/models/block/photonic_loom_casing.json`)

| Параметр | Значение |
|---|---|
| hardness | `8.0` |
| resistance (blast) | `12.0` |
| tool | `mineable/pickaxe`, `needs_iron_tool` |
| sound | `SoundType.METAL` (`block.metal.*`) → `minecraft:block.metal` |
| map color | `MapColor.COLOR_BLUE` (синий металл) |
| light emission | `0` — не светим 185 блоков; свечение дают overlay/emissive и катушки |
| occlusion | полный блок, `noOcclusion` не нужен |
| flammability | 0 |
| render type | обычный solid |
| creative tab | `coint_recipes` (рядом с корпусом врат) |

Текстуры (16 × 16, тайлятся, hard pixels):

| Файл | Что нарисовано |
|---|---|
| `textures/block/photonic_loom_casing/side.png` | 2 × 2 панели с фаской, тёмная сетка, фотонный узел 2 × 2 в центре |
| `textures/block/photonic_loom_casing/top.png` | плита с портом-люком и фаской |
| `textures/block/photonic_loom_casing/bottom.png` | тёмная структурная плита с крестом швов, без свечения |

Палитра — из брифа: `#0B1118 #16212C #22303E #33465A #4FC3D9 #9FF3FF #D99A2B`.
Свет сверху-слева: верх/лево — светлая фаска, низ/право — тень.

Регистрация (предложение): `BlockEntry<Block>` в `com.coint.recipes.registry.ModBlocks`,
`BlockBehaviour.Properties.of().strength(8f, 12f).sound(SoundType.METAL).requiresCorrectToolForDrops()`,
плюс `BlockEntry` нужен для EMI/творческой вкладки и для `Predicates.blocks(...)`.
Если хочется CTM как у GT-корпусов — `CasingBlock`/`BlockEntry` из GTCEu вместо ванильного
`Block` (тогда `side/top/bottom` должны иметь `_ctm`-варианты; сейчас не делаем).

---

## 5. Контроллер

**ID:** `coint_recipes:photonic_loom`
**Название:** Photonic Loom Controller / «Контроллер фотонного станка»
**Внешний вид:** корпус (`appearanceBlock = photonic_loom_casing`) + лицевая панель-overlay.

| Параметр | Значение |
|---|---|
| блок | `MetaMachineBlock` |
| предмет | `MetaMachineItem` |
| BE | `PhotonicLoomBlockEntity` |
| rotation | `RotationState.NON_Y_AXIS` (4 стороны, вверх/вниз нельзя) |
| recipe type | `coint_recipes:photonic_weaving` |
| renderer | `WorkableCasingMachineRenderer` (корпус + overlay фронта) |
| appearance block | `coint_recipes:photonic_loom_casing` |

### 5.1. Overlay

Пути (стандартная раскладка GT для мультиблоков):

```
assets/coint_recipes/textures/block/machines/photonic_loom/
  overlay_front.png                    — покой
  overlay_front_active.png             — работа
  overlay_front_emissive.png           — свечение в покое (для шейдеров)
  overlay_front_active_emissive.png    — свечение в работе (для шейдеров)
assets/coint_recipes/models/block/machines/photonic_loom/
  controller_base.json                 — cube_bottom_top с текстурами корпуса
```

Как читается:

- **покой** — стальная рамка с золотыми заклёпками, чёрный экран, на экране 4 тусклые
  циановые нити + ремизка, внизу статус-полоса с одним горящим LED;
- **работа** — те же нити в полную яркость, белый челнок, яркая полоса прогресса,
  зелёный LED; активная версия ярче и «живее»;
- **emissive** — только светящиеся пиксели (нити, челнок, LED, прогресс) на прозрачном
  фоне; рисуются full-bright поверх базы.

Активное состояние берётся из `isActive()` машины: GT-рендерер сам выбирает
`overlay_front` / `overlay_front_active` и соответствующий `_emissive` (шейдер-паки).
Отдельное свойство blockstate `active` не нужно.

`controller_base.json` — тот же `cube_bottom_top`, что и корпус: это «внешний вид =
корпус» (нужен для предмета/EMI и как fallback, если контроллер рисуется без overlay).

---

## 6. Рецепты (предложение)

Всё — MAX, дорого, без зависимости от продукции самого Loom (никаких `photonic_lattice`,
`spacetime_weave` и т.п. в рецептах корпуса/контроллера — иначе круг).

### 6.1. Корпус

| Поле | Значение |
|---|---|
| type | `gtceu:assembler` |
| output | `coint_recipes:photonic_loom_casing` × **8** |
| duration | **1200** тиков (60 с) |
| EUt | **MAX** (`2147483647`) |

Входы:

| Кол-во | Предмет / тег | Проверка |
|---|---|---|
| 1 | `gtocore:photonium_frame` | ok |
| 4 | `gtocore:photonium_plate` | `TODO(verify in EMI)` |
| 1 | `gtocore:infinity_plate` | `TODO(verify in EMI)` |
| 1 | `gtocore:eternity_plate` | `TODO(verify in EMI)` |
| 2 | `gtocore:spacetime_plate` | `TODO(verify in EMI)` |
| 1 | `gtocore:space_elevator_support` | ok |
| 2 | `#gtceu:circuits/max` | ok |

Жидкости: `1000 mB gtocore:spacetime`.

### 6.2. Контроллер

| Поле | Значение |
|---|---|
| type | `gtceu:assembler` |
| output | `coint_recipes:photonic_loom` × **1** |
| duration | **24000** тиков (20 мин) |
| EUt | **MAX** |

Входы:

| Кол-во | Предмет / тег | Проверка |
|---|---|---|
| 8 | `coint_recipes:photonic_loom_casing` | ok |
| 2 | `gtocore:photonium_frame` | ok |
| 2 | `gtocore:max_field_generator` | `TODO(verify in EMI)` |
| 2 | `gtocore:max_emitter` | `TODO(verify in EMI)` |
| 2 | `gtocore:max_sensor` | `TODO(verify in EMI)` |
| 1 | `gtocore:annihilation_constrainer` | `TODO(verify in EMI)` |
| 1 | `gtocore:graviton_field_constraint_casing` | `TODO(verify in EMI)` |
| 4 | `#gtceu:circuits/max` | ok |

Жидкости: `8000 mB gtocore:spacetime`, `2000 mB gtceu:radon` (`TODO(verify in EMI)`).

Пример JSON (формат Coint editor, см. `COINT_RECIPES.md` §5):

```json
{
  "recipes": [
    {
      "enabled": true,
      "type": "gtceu:assembler",
      "id": "coint_recipes:photonic_loom_casing",
      "duration": 1200,
      "eut": 2147483647,
      "item_inputs": [
        { "item": "gtocore:photonium_frame", "count": 1 },
        { "item": "gtocore:photonium_plate", "count": 4 },
        { "item": "gtocore:infinity_plate", "count": 1 },
        { "item": "gtocore:eternity_plate", "count": 1 },
        { "item": "gtocore:spacetime_plate", "count": 2 },
        { "item": "gtocore:space_elevator_support", "count": 1 },
        { "tag": "gtceu:circuits/max", "count": 2 }
      ],
      "item_outputs": [
        { "item": "coint_recipes:photonic_loom_casing", "count": 8 }
      ],
      "fluid_inputs": [
        { "fluid": "gtocore:spacetime", "amount": 1000 }
      ]
    }
  ]
}
```

### 6.3. Смета структуры

| Блок | Кол-во | Закупка |
|---|---|---|
| `coint_recipes:photonic_loom_casing` | 185 | 24 крафта по 8 (24 × 60 с) |
| `gtocore:photonium_frame` | 92 | — |
| `gtceu:fusion_coil` | 30 | — |
| `gtceu:fusion_glass` | 78 | — |
| хэтчи | 6 | 2× energy, 1× maintenance, 1× fluid in, 1× item in, 1× item out |
| контроллер | 1 | 1 крафт (20 мин) |

---

## 7. Поведение

- Структура **остаётся видимой** после сборки (классический GT): никаких BER,
  hide-пакетов и невидимых shell-блоков, как у врат, не нужно.
- `onStructureFormed` — только `super`, плюс (опционально) включение idle-анимации
  overlay через `isActive`.
- Рецепты Loom (`coint_recipes:photonic_weaving`) в этот документ не входят — они уже
  описаны в `COINT_RECIPES.md`.
- Blockstate: `facing` (NON_Y_AXIS) + `formed` (если GT его даёт) + `upwards_facing`
  (внутренний маркер GT, всегда `north`).

---

## 8. Решения по ревью

1. **ID.** Известные (`gtocore:photonium_frame`, `gtocore:space_elevator_support`,
   `gtceu:fusion_coil`, `gtceu:fusion_glass`, `gtceu:superconducting_coil`,
   `gtceu:tempered_glass`) — как есть. Неуверенные помечены `TODO(verify in EMI)`
   в §6 и в `docs/design/pattern_java_photonic_loom.txt`.
2. **Катушки / стекло.** Основной вариант — `gtceu:fusion_coil` + `gtceu:fusion_glass`
   (фотоника/синтез), счёт и паттерн — на них. Fallback `gtceu:superconducting_coil` /
   `gtceu:tempered_glass` остаётся в предикате. Если fusion ID не найдётся — переключаемся
   на fallback без пересчёта структуры.
3. **Размер.** Rich **9 × 9 × 9** (92 F / 185 B / 78 G / 30 C) — основной. Дорого, но
   собирается. Cheaper-план — только fallback (§8.2).
4. **Свет корпуса.** `0`. Свечение — overlay/emissive и катушки; 185 светящихся блоков не делаем.
5. **Энергохэтчи.** 2 MAX в паттерне, `E` = `casing.or(INPUT_ENERGY).setMaxGlobalLimited(3)` —
   третий можно воткнуть в тыл (свободная клетка `x=2, y=3, z=8`).
6. **`controller_base.json`** — модель корпуса (appearanceBlock). Overlay сам содержит панель,
   отдельный «машинный» фронт не нужен.

### 8.1. Осталось проверить (`TODO(verify in EMI)`)

- `gtocore:photonium_plate`, `gtocore:infinity_plate`, `gtocore:eternity_plate`,
  `gtocore:spacetime_plate`
- `gtocore:max_field_generator`, `gtocore:max_emitter`, `gtocore:max_sensor`
- `gtocore:annihilation_constrainer`, `gtocore:graviton_field_constraint_casing`
- `gtceu:radon`, `gtocore:spacetime` (жидкость)

### 8.2. Fallback: дешёвая версия 9 × 7 × 9

Если rich-версия окажется неподъёмной:

- убрать уровень `y=8` (крыша) и один уровень фонаря → 9 × 7 × 9;
- часть `A` на крыше/цоколе заменить на `B`;
- фонарь (уровни `y=6..7`) заменить на глухой корпус.

Паттерн-генератор (`pattern.py`) пересчитывает слои, смету и `pattern_java_photonic_loom.txt` одной правкой.

---

## 9. Файлы

Ассеты:

```
assets/coint_recipes/textures/block/photonic_loom_casing/side.png
assets/coint_recipes/textures/block/photonic_loom_casing/top.png
assets/coint_recipes/textures/block/photonic_loom_casing/bottom.png
assets/coint_recipes/models/block/photonic_loom_casing.json
assets/coint_recipes/textures/block/machines/photonic_loom/overlay_front.png
assets/coint_recipes/textures/block/machines/photonic_loom/overlay_front_active.png
assets/coint_recipes/textures/block/machines/photonic_loom/overlay_front_emissive.png
assets/coint_recipes/textures/block/machines/photonic_loom/overlay_front_active_emissive.png
assets/coint_recipes/models/block/machines/photonic_loom/controller_base.json
```

Превью: `docs/design/previews/photonic_loom/`

| Файл | Что |
|---|---|
| `casing_tiles.png` | side 3 × 3 (тайлинг) + top + bottom, ×3 |
| `casing_block.png` | объёмный блок корпуса (front + top + side) |
| `controller_front_idle.png` | фронт контроллера в покое (×14) |
| `controller_front_active.png` | фронт контроллера в работе (×14) |
| `controller_idle.png` | объёмный контроллер, покой |
| `controller_active.png` | объёмный контроллер, работа |
| `controller_overlays.png` | все 4 overlay на шахматке |
| `structure_iso.png` | схема структуры 9 × 9 × 9 (цвета условные) |

Паттерн для кодера: `docs/design/pattern_java_photonic_loom.txt` — `String[][]` в порядке
`FactoryBlockPattern` (aisles front→back, strings up, chars right), ровно 9 строк по 9
символов, легенда, предикаты с `TODO(verify in EMI)` и порядок проверки через
`/coint structure export`.

Инструменты (генераторы, детерминированные):

```
src/tools/photonic_loom_gt/pattern.py   — паттерн, валидация, смета, патч этого документа
src/tools/photonic_loom_gt/assets.py    — текстуры, модели, превью
```

Пересобрать: `python src/tools/photonic_loom_gt/pattern.py && python src/tools/photonic_loom_gt/assets.py`.

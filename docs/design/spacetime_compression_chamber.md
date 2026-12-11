# Spacetime Compression Chamber — GT-style multiblock

**Статус:** дизайн-предложение, 3D-модель отменена. Классический GT-мультиблок:
видимая структура из блоков + контроллер, без GeckoLib/BER.

**Машина:** `coint_recipes:spacetime_compression_chamber`
**Тип рецепта:** `coint_recipes:spacetime_compression`
**EN:** Spacetime Compression Chamber
**RU:** Камера сжатия пространства-времени

---

## 1. Идея

Камера сжимает пространство-время в точку, удерживая её гравитационными
кольцами. Снаружи — тяжёлый GT-корпус с двумя горизонтальными кольцами
катушек, вертикальной клеткой-каркасом и большими смотровыми окнами.
Фиолетово-циановые окна и ядро читаются издалека; контроллер — пульт
с гравитационным кольцом на лицевой панели.

Габарит: **11×11×11** (X×Y×Z), контроллер в переднем нижнем центре.
Перед структуры — **+Z**, корпус уходит в **−Z**.

---

## 2. Названия

| Что | EN | RU |
|---|---|---|
| Машина | Spacetime Compression Chamber | Камера сжатия пространства-времени |
| Корпус | Spacetime Compression Casing | Корпус камеры сжатия пространства-времени |
| Контроллер | Spacetime Compression Chamber Controller | Контроллер камеры сжатия пространства-времени |

ID:

- корпус — `coint_recipes:spacetime_compression_casing`;
- контроллер — `coint_recipes:spacetime_compression_chamber`.

---

## 3. Структура 11×11×11

### 3.1. Оси и положение контроллера

- X: −5…+5 (11 блоков), Z: −5…+5 (11), Y: 0…10 (11).
- Контроллер: `(x=0, y=0, z=+5)` — передний нижний центр.
- Перед +Z; за контроллером корпус уходит в −Z.
- Контроллер смотрит в +Z, `RotationState.NON_Y_AXIS`.

### 3.2. Легенда

| Символ | Блок | Примечание |
|---|---|---|
| `#` | `coint_recipes:spacetime_compression_casing` | новый корпус |
| `F` | `gtocore:photonium_frame` | рама, 4 угловые колонны + клетка |
| `C` | контроллер | ровно 1, передний нижний центр |
| `G` | `gtocore:chaos_infinity_glass` | окна; fallback `gtocore:infinity_glass` |
| `K` | `gtocore:infinity_coil_block` | кольца катушек; fallback `gtocore:eternity_coil_block` |
| `E` | корпус **или** энергохэтч | `PartAbility.INPUT_ENERGY` |
| `M` | корпус **или** maintenance hatch | `PartAbility.MAINTENANCE` |
| `.` | воздух | `Predicates.any()` |

Сетки ниже — слои по Y (0 — низ, 10 — верх). В каждой сетке строки идут
от `z=+5` (перед) к `z=−5` (зад); 11 символов в строке — это x
от −5 (слева) до +5 (справа).

### 3.3. Слои

**Слой Y=0** — дно, сплошной корпус; контроллер в переднем центре.

```
      x -5 ............ +5
z+5  F####C####F
z+4  ###########
z+3  ###########
z+2  ###########
z+1  ###########
z+0  ###########
z-1  ###########
z-2  ###########
z-3  ###########
z-4  ###########
z-5  F#########F
```

**Слой Y=1** — нижняя юбка; энергохэтчи сзади/справа, maintenance слева.

```
z+5  F#########F
z+4  #.........#
z+3  #.........#
z+2  #.........#
z+1  #.........#
z+0  M.........#
z-1  #.........#
z-2  #.........E
z-3  #.........#
z-4  #.........#
z-5  F#E#####E#F
```

**Слой Y=2** — начало больших окон: фронт 5×7, бока по 2+2 панели,
сзади пока корпус.

```
z+5  F##GGGGG##F
z+4  #.........#
z+3  #.........#
z+2  G.........G
z+1  G.........G
z+0  #.........#
z-1  G.........G
z-2  G.........G
z-3  #.........#
z-4  #.........#
z-5  F#########F
```

**Слой Y=3** — нижнее кольцо катушек `3×3` + боковые лапы к стенам;
сзади открывается окно 3×3.

```
z+5  F##GGGGG##F
z+4  #.........#
z+3  #.........#
z+2  G.........G
z+1  G...KKK...G
z+0  ####K.K####
z-1  G...KKK...G
z-2  G.........G
z-3  #.........#
z-4  #.........#
z-5  F###GGG###F
```

**Слои Y=4…6** — вертикальная клетка `F` по углам 3×3-кольца; окна
фронта/боков/сзади открыты.

```
z+5  F##GGGGG##F
z+4  #.........#
z+3  #.........#
z+2  G.........G
z+1  G...F.F...G
z+0  #.........#
z-1  G...F.F...G
z-2  G.........G
z-3  #.........#
z-4  #.........#
z-5  F###GGG###F
```

**Слой Y=7** — верхнее кольцо катушек; сзади окно уже закончилось.

```
z+5  F##GGGGG##F
z+4  #.........#
z+3  #.........#
z+2  G.........G
z+1  G...KKK...G
z+0  ####K.K####
z-1  G...KKK...G
z-2  G.........G
z-3  #.........#
z-4  #.........#
z-5  F#########F
```

**Слой Y=8** — верхняя часть окон; клетка идёт к крыше.

```
z+5  F##GGGGG##F
z+4  #.........#
z+3  #.........#
z+2  G.........G
z+1  G...F.F...G
z+0  #.........#
z-1  G...F.F...G
z-2  G.........G
z-3  #.........#
z-4  #.........#
z-5  F#########F
```

**Слой Y=9** — над окнами; только клетка.

```
z+5  F#########F
z+4  #.........#
z+3  #.........#
z+2  #.........#
z+1  #...F.F...#
z+0  #.........#
z-1  #...F.F...#
z-2  #.........#
z-3  #.........#
z-4  #.........#
z-5  F#########F
```

**Слой Y=10** — крыша: сплошной корпус, стеклянный зенит 5×5,
внутренние углы зенита — продолжение клетки `F`.

```
z+5  F#########F
z+4  ###########
z+3  ###########
z+2  ###GGGGG###
z+1  ###GFGFG###
z+0  ###GGGGG###
z-1  ###GFGFG###
z-2  ###GGGGG###
z-3  ###########
z-4  ###########
z-5  F#########F
```

### 3.3.1. Copy-paste (ровно 11 символов)

Каждая строка — ровно 11 символов, порядок от `z=+5` (перед) к `z=−5`
(зад). Это дизайнерские Y-слои; при экспорте GTOCore переворачивается
только порядок aisle, строки внутри не трогать.

```java
// Y=0
{"F####C####F","###########","###########","###########","###########","###########","###########","###########","###########","###########","F#########F"},
// Y=1
{"F#########F","#.........#","#.........#","#.........#","#.........#","M.........#","#.........#","#.........E","#.........#","#.........#","F#E#####E#F"},
// Y=2
{"F##GGGGG##F","#.........#","#.........#","G.........G","G.........G","#.........#","G.........G","G.........G","#.........#","#.........#","F#########F"},
// Y=3
{"F##GGGGG##F","#.........#","#.........#","G.........G","G...KKK...G","####K.K####","G...KKK...G","G.........G","#.........#","#.........#","F###GGG###F"},
// Y=4
{"F##GGGGG##F","#.........#","#.........#","G.........G","G...F.F...G","#.........#","G...F.F...G","G.........G","#.........#","#.........#","F###GGG###F"},
// Y=5
{"F##GGGGG##F","#.........#","#.........#","G.........G","G...F.F...G","#.........#","G...F.F...G","G.........G","#.........#","#.........#","F###GGG###F"},
// Y=6
{"F##GGGGG##F","#.........#","#.........#","G.........G","G...F.F...G","#.........#","G...F.F...G","G.........G","#.........#","#.........#","F###GGG###F"},
// Y=7
{"F##GGGGG##F","#.........#","#.........#","G.........G","G...KKK...G","####K.K####","G...KKK...G","G.........G","#.........#","#.........#","F#########F"},
// Y=8
{"F##GGGGG##F","#.........#","#.........#","G.........G","G...F.F...G","#.........#","G...F.F...G","G.........G","#.........#","#.........#","F#########F"},
// Y=9
{"F#########F","#.........#","#.........#","#.........#","#...F.F...#","#.........#","#...F.F...#","#.........#","#.........#","#.........#","F#########F"},
// Y=10
{"F#########F","###########","###########","###GGGGG###","###GFGFG###","###GGGGG###","###GFGFG###","###GGGGG###","###########","###########","F#########F"},
```

### 3.4. Что где

- **Контроллер** — `(0,0,+5)`, под фронтальным окном; над ним 1 блок
  корпуса-перемычки (Y=1), окно начинается с Y=2.
- **Энергохэтчи** — 3 клетки `E`: две в задней стене (`x=±3, y=1, z=−5`)
  и одна в правой (`x=+5, y=1, z=−2`). Предикат: корпус **или**
  `PartAbility.INPUT_ENERGY`.
- **Maintenance** — `M`: левая стена `(−5,1,0)`. Предикат: корпус **или**
  maintenance hatch.
- **Кольца катушек** — два горизонтальных кольца `3×3` на Y=3 и Y=7,
  8 coil-блоков каждое, центр — воздух (поле сжатия). Кольца держатся
  на боковых лапах из корпуса (`x=±2…±4, z=0`) и вертикальной клетке `F`.
- **Окна** — фронт `5×7` (Y=2…8), бока `2+2` панели (разделены
  корпусной стойкой `z=0`), зад `3×4` (Y=3…6). Стекло — `G`.
- **Крыша** — сплошная, зенит `5×5` из стекла; 4 внутренних угла
  зенита (`±1,±1`) — `F`, чтобы клетка не висела.
- **Рама** — 4 угловые колонны `F` от Y=0 до Y=10; они же углы слоёв.

### 3.5. Количества блоков

| Блок | Кол-во |
|---|---:|
| Корпус `#` | **437** |
| Photonium frame `F` | **68** |
| Chaos-infinity glass `G` | **124** |
| Infinity coil `K` | **16** |
| Контроллер | **1** |
| Энергохэтчи `E` (клетки) | **3** |
| Maintenance `M` (клетка) | **1** |
| Воздух | 681 |
| **Всего не-воздуха** | **650** |

> 437 корпусов при выходе **16** за крафт — это **28 крафтов**
> (437 / 16 = 27,3). Если игрок ставит корпус в клетки `E`/`M`, будет
> 441 корпус — те же 28 крафтов. Зенит 5×5 забрал 16 клеток у корпуса
> и отдал их стеклу.

### 3.6. Сборка и `String[][]`

Паттерн выше — **дизайнерские Y-слои**. В коде он превращается в
`FactoryBlockPattern` так же, как у Stargate:

- экспорт GTOCore Debug Structure Writer;
- **переворачивается только порядок aisle** (зеркало по X), строки
  внутри aisle не трогать;
- `PREVIEW_PATTERN` — тот же экспорт без переворота для EMI;
- `where('E', casing.or(Predicates.abilities(PartAbility.INPUT_ENERGY)))`,
  `where('M', casing.or(Predicates.abilities(PartAbility.MAINTENANCE)))`,
  `where('.', Predicates.any())`;
- `where('C', Predicates.controller(definition))`.

Структура проверена на связность: все 650 не-воздушных клеток
соединены по 6 соседям, висящих блоков нет.

---

## 4. Корпус

### 4.1. ID и свойства

| Параметр | Значение |
|---|---|
| ID | `coint_recipes:spacetime_compression_casing` |
| Класс | обычный `Block` (полный куб) |
| Hardness / resistance | `50.0F` / `1200.0F` (obsidian-класс) |
| Tool | `mineable/pickaxe`, `requiresCorrectToolForDrops` |
| Sound | `SoundType.METAL` |
| Map color | `MapColor.COLOR_PURPLE` (fallback `COLOR_BLACK`; тёмная текстура — допустим black) |
| Light | `0` — свечение только у controller overlay/emissive и катушек |
| `noOcclusion` | **нет** — куб непрозрачный |
| Модель | `coint_recipes:block/spacetime_compression_casing` |
| Текстуры | `block/spacetime_compression_casing/{side,top,bottom}.png` |

### 4.2. Модель

```json
{
  "parent": "minecraft:block/cube_bottom_top",
  "textures": {
    "side": "coint_recipes:block/spacetime_compression_casing/side",
    "top": "coint_recipes:block/spacetime_compression_casing/top",
    "bottom": "coint_recipes:block/spacetime_compression_casing/bottom",
    "particle": "coint_recipes:block/spacetime_compression_casing/side"
  }
}
```

### 4.3. Текстуры

16×16, GT-style, тайлируемые:

- **side** — тёмная стальная плита с фаской, 4 золотыми болтами по углам,
  вентрешётками сверху/снизу и центральной гравитационной ячейкой
  (фиолетовое кольцо + циановое ядро). При тайлинге ячейки образуют
  стену гравитационных узлов.
- **top** — «гравитационный колодец»: концентрические фиолетово-циановые
  кольца, тёмный центр, 4 белых спарка, болты и вентрешётки по краям.
- **bottom** — тёмная плита с крестовой стяжкой и болтами, без свечения.

Свет: верхний-левый; тени вправо-вниз. Палитра — из брифа
(`#0B1118`, `#16212C`, `#22303E`, `#33465A`, `#4B2E7A`, `#7D5BC6`,
`#4FC3D9`, `#9FF3FF`, `#D99A2B`).

---

## 5. Контроллер

### 5.1. ID и свойства

| Параметр | Значение |
|---|---|
| ID | `coint_recipes:spacetime_compression_chamber` |
| Тип | GT multiblock controller |
| Rotation | `RotationState.NON_Y_AXIS` |
| Recipe type | `coint_recipes:spacetime_compression` |
| Appearance block | `coint_recipes:spacetime_compression_casing` |
| Base-модель | `coint_recipes:block/machines/spacetime_compression_chamber/controller_base` |
| Overlay path | `coint_recipes:block/machines/spacetime_compression_chamber` |
| Renderer | `WorkableCasingMachineRenderer(casing, overlay, false)` |

`controller_base.json` — тот же `cube_bottom_top` с текстурами корпуса.
GT-рендерер рисует поверх передней грани overlay; корпус остаётся
видимым по краям панели.

### 5.2. Overlay

Все overlay — 16×16 RGBA, прозрачный фон, панель 12×12 по центру:

| Файл | Назначение |
|---|---|
| `overlay_front.png` | idle: статичный; тёмная панель, экран, фиолетовое кольцо, циановые индикаторы |
| `overlay_front_active.png` | active: **4 кадра**, `16×64` strip + `.mcmeta` (`frametime 4`); кольцо ярче, дуги/экран пульсируют |
| `overlay_front_active_static.png` | fallback: статичный active-кадр 16×16, если GT-рендер не анимирует strip |
| `overlay_front_emissive.png` | emissive idle: только свечение (кольцо, экран, индикаторы), fullbright |
| `overlay_front_active_emissive.png` | emissive active: статичный; белое ядро, дуги, яркий экран |

Поведение:

- idle — машина собрана, но не работает;
- active — идёт рецепт; GT-рендерер/override `renderMachine` выбирает
  `_active`-вариант;
- emissive — поверх diffuse, полная яркость; в темноте кольцо и экран
  светятся;
- active diffuse анимирован через `.mcmeta`; active emissive оставлен
  статичным, чтобы свечение не перекрывало движение дуг. Если
  GT-рендерер не поддерживает анимацию overlay-текстур — заменить
  `overlay_front_active.png` на `overlay_front_active_static.png`
  и отметить в коде.

### 5.3. Регистрация (ориентир)

```java
REGISTRATE.multiblock("spacetime_compression_chamber", ...)
    .rotationState(RotationState.NON_Y_AXIS)
    .recipeType(COINTRecipeTypes.SPACETIME_COMPRESSION)
    .appearanceBlock(ModBlocks.SPACETIME_COMPRESSION_CASING)
    .pattern(...)     // см. §3
    .shapeInfo(...)   // PREVIEW_PATTERN без переворота
    .renderer(() -> new WorkableCasingMachineRenderer(
        rl("coint_recipes", "block/spacetime_compression_casing/side"),
        rl("coint_recipes", "block/machines/spacetime_compression_chamber"),
        false))
    .register();
```

Контроллер **не скрывается** после сборки: структура видимая, это
классический GT-мультиблок.

---

## 6. Рецепты (предложение)

Все рецепты — **MAX-тир**. Оба рецепта — **GT Assembler**, чтобы не
завязываться на саму камеру и не делать круг.

### 6.1. Корпус — `coint_recipes:spacetime_compression_casing`

- Type: `gtceu:assembler`
- EUt: **MAX**
- Duration: **600 тиков** (30 с)
- Output: **16×** `coint_recipes:spacetime_compression_casing`

Входы:

| Кол-во | Ингредиент |
|---:|---|
| 4 | `gtocore:photonium_frame` |
| 8 | `gtocore:infinity_plate` |
| 8 | `gtocore:eternity_plate` |
| 4 | `gtocore:spacetime_plate` |
| 1 | `gtocore:graviton_field_constraint_casing` |
| 1 | `gtocore:max_field_generator` |
| 4 | `#gtceu:circuits/max` |
| 2000 мБ | `gtocore:spacetime` — `TODO(verify in EMI)` |
| 1000 мБ | `gtocore:chaos` — `TODO(verify in EMI)` |

> 437 корпусов / 16 = **28 крафтов**. 28 max_field_generator и
> 28 graviton-корпусов — уже дорого, но реально; 228 генераторов
> (как было при 8×) — нет.

### 6.2. Контроллер — `coint_recipes:spacetime_compression_chamber`

- Type: `gtceu:assembler`
- EUt: **MAX**
- Duration: **24 000 тиков** (20 минут)
- Output: **1×** `coint_recipes:spacetime_compression_chamber`

Входы:

| Кол-во | Ингредиент |
|---:|---|
| 8 | `coint_recipes:spacetime_compression_casing` |
| 4 | `gtocore:photonium_frame` |
| 4 | `gtocore:max_field_generator` |
| 4 | `gtocore:max_emitter` |
| 4 | `gtocore:max_sensor` |
| 2 | `gtocore:graviton_field_constraint_casing` |
| 1 | `gtocore:annihilation_constrainer` |
| 1 | `gtocore:microwormhole_generator` |
| 1 | `gtocore:infinity_catalyst` |
| 1 | `gtocore:eternity_catalyst` |
| 1 | `gtocore:spacetime_catalyst` |
| 8 | `#gtceu:circuits/max` |
| 16 000 мБ | `gtocore:spacetime` — `TODO(verify in EMI)` |
| 8 000 мБ | `gtocore:chaos` — `TODO(verify in EMI)` |

### 6.3. Почему без круга

- Корпус и контроллер — **assembler**, а не `coint_recipes:spacetime_compression`.
- В рецептах нет предметов, которые делает сама камера
  (`gate_address_matrix`, `dialing_core`, `wormhole_stabilizer`,
  `zero_point_initiator`).
- `graviton_field_constraint_casing`, пластины, катализаторы и жидкости —
  существующие GTOCore-материалы.

---

## 7. Ассеты

Пути ниже — от `src/main/resources/` (стандартный resource root проекта).

```
assets/coint_recipes/textures/block/spacetime_compression_casing/side.png
assets/coint_recipes/textures/block/spacetime_compression_casing/top.png
assets/coint_recipes/textures/block/spacetime_compression_casing/bottom.png
assets/coint_recipes/models/block/spacetime_compression_casing.json
assets/coint_recipes/models/item/spacetime_compression_casing.json

assets/coint_recipes/textures/block/machines/spacetime_compression_chamber/overlay_front.png
assets/coint_recipes/textures/block/machines/spacetime_compression_chamber/overlay_front_active.png          # 16×64, 4 frames
assets/coint_recipes/textures/block/machines/spacetime_compression_chamber/overlay_front_active.png.mcmeta   # frametime 4
assets/coint_recipes/textures/block/machines/spacetime_compression_chamber/overlay_front_active_static.png   # fallback 16×16
assets/coint_recipes/textures/block/machines/spacetime_compression_chamber/overlay_front_emissive.png
assets/coint_recipes/textures/block/machines/spacetime_compression_chamber/overlay_front_active_emissive.png
assets/coint_recipes/models/block/machines/spacetime_compression_chamber/controller_base.json
assets/coint_recipes/models/item/spacetime_compression_chamber.json
```

Превью — `docs/design/previews/spacetime_compression_chamber/`:

- `overview.png` — сводная sheet;
- `structure_layers.png` — все 11 Y-слоёв цветовой схемой (5×5 зенит, кольца, хэтчи);
- `casing_side.png`, `casing_top.png`, `casing_bottom.png`;
- `casing_block_iso.png`;
- `controller_front_idle.png`, `controller_front_active.png`;
- `controller_iso_idle.png`, `controller_iso_active.png`;
- `overlay_front_active_frames.png` — 4 кадра active overlay;
- `overlay_front*.png` — overlay на прозрачном/чёрном фоне.

---

## 8. Открытые вопросы / TODO(verify in EMI)

1. **Жидкости**: `gtocore:spacetime` и `gtocore:chaos` — проверить ID в EMI.
   Если Chaos — только шарды (`gtocore:chaos_shard`), заменить fluid-input
   на item-input.
2. **Coil/glass fallback**: если `gtocore:infinity_coil_block` или
   `gtocore:chaos_infinity_glass` отсутствуют — `gtocore:eternity_coil_block`
   и `gtocore:infinity_glass` соответственно.
3. **Анимация overlay**: active diffuse — 4-frame `.mcmeta`; если
   GT-рендерер не крутит animated overlay, заменить на
   `overlay_front_active_static.png` (16×16) и оставить статичный active.
4. **Controller item model**: `models/item/spacetime_compression_chamber.json`
   стоит parent’ом на `controller_base`; если GT генерирует свой item-модель
   автоматически — этот файл можно удалить/TODO.
5. **MapColor**: выбран `COLOR_PURPLE`; если на карте слишком ярко —
   `COLOR_BLACK` (тёмная текстура это допускает).
6. **Maintenance**: одной клетки слева достаточно? Опционально вторая
   на правой стене (`x=+5, z=0`).
7. **Coil/glass visual**: текстуры `gtocore:*` не входят в наш worktree;
   превью показывает только casing/controller. После подключения пака
   проверить, как кольца/стекло читаются в структуре.

---

## 9. Итог

- 11×11×11, контроллер в переднем нижнем центре, перед +Z.
- 437 корпусов + 68 photonium frame + 124 chaos-infinity glass + 16
  infinity coil; 650 не-воздушных блоков, связность проверена.
- Корпус — тайлируемый GT-куб с фиолетовой гравитационной ячейкой,
  5×5 зенит, кольца катушек на Y=3/7.
- Контроллер — корпус + overlay с гравитационным кольцом, idle/active;
  active diffuse — 4-frame `.mcmeta`, static fallback; emissive-слой.
- Рецепты — assembler MAX; корпус 16× за 600 тиков (28 крафтов),
  контроллер 1× за 24 000 тиков; без круга на камеру.

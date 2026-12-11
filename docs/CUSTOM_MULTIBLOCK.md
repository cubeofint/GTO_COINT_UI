# COINT: новый мультиблок GTCEu + 3D-модель (GTO 0.5.6 / GTCEu 26.7.3)

Проверенная на Stargate схема. Все пути — от корня `GTO_COINT_UI_0.5.6b`.

Модель (Blockbench → GeckoLib, facing, idle, гизмо) — отдельный документ:
[`BLOCKBENCH_MODEL.md`](BLOCKBENCH_MODEL.md).

Новые ресурсы/рецепты: [`COINT_RECIPES.md`](COINT_RECIPES.md).
Бриф на 3D-модели трёх новых мультиблоков: [`MULTIBLOCK_MODEL_BRIEF.md`](MULTIBLOCK_MODEL_BRIEF.md).

---

## 0. Чеклист «с нуля»

1. Зарегистрировать корпус и контроллер (п.1), повесить coremod-хук (п.1.3).
2. Собрать структуру в мире, выгрузить паттерн (п.2), вставить в `pattern(...)`.
3. Сделать `shapeInfo(...)` для EMI (п.3).
4. Экспортировать модель из Blockbench, подключить BE/рендерер (см. `BLOCKBENCH_MODEL.md`).
5. Если блоки должны «исчезать» под моделью — включить клиентское скрытие (п.4).
6. Собрать, раскатать, проверить по таблице отладки (п.6).

---

## 1. Блоки и регистрация машины

### 1.1 Корпус

`com/coint/blocks/stargate/StargateCasingBlock.java` — обычный `Block`, регистрируется через
`ModBlocks` (там же попадает в творческую вкладку). Если нужен «невидимый» режим — добавь
`BooleanProperty FORMED` и `getRenderShape() → INVISIBLE`.

### 1.2 Контроллер

Регистрация — `GTRegistrate.multiblock(...)` **с явными фабриками блока/предмета/BE**:

```java
gate = REGISTRATE.multiblock("my_machine",
        MyMachine::new,                                  // контроллер
        MetaMachineBlock::new,                           // блок
        MetaMachineItem::new,                            // предмет
        MyMachineBlockEntity::create)                    // BE (см. модель)
    .langValue("My Machine")
    .rotationState(RotationState.NON_Y_AXIS)
    .recipeType(GTRecipeTypes.DUMMY_RECIPES)
    .appearanceBlock(ModBlocks.MY_CASING)
    .pattern(...)      // см. п.2
    .shapeInfo(...)    // см. п.3
    .renderer(MyRenderer::new)
    .register();
```

`GTRegistrate.create("coint_blocks")`, `registerEventListeners(modBus)` — **в конструкторе мода**.

#### `RotationState` — что выбрать

| Значение | Направления | Свойство blockstate |
|---|---|---|
| `ALL` | все 6 (включая вверх/вниз) | `BlockStateProperties.FACING` |
| `NONE` | только north (фиксировано) | кастомное `facing` |
| `Y_AXIS` | только вверх/вниз | `GTBlockStateProperties.VERTICAL_FACING` |
| `NON_Y_AXIS` | только 4 стороны света | `BlockStateProperties.HORIZONTAL_FACING` |

Для звёздных врат нужен **`NON_Y_AXIS`** — вверх/вниз поставить нельзя физически.
`upwards_facing` в blockstate — внутренний маркер GT, а не направление установки; всегда `north`.

#### Рендерер блока контроллера

`StargateRenderer extends WorkableCasingMachineRenderer` — рисует обычную модель контроллера,
пока структура не собрана:

```java
@Override
public void renderMachine(List<BakedQuad> quads, MachineDefinition definition, MetaMachine machine,
                          Direction frontFacing, Direction side, RandomSource random,
                          Direction modelFacing, ModelState rotation) {
    if (machine instanceof MyMachine gate && gate.isFormed()) return; // модель врат рисуется BER-ом
    super.renderMachine(quads, definition, frontFacing, side, random, modelFacing, rotation);
}
```

### 1.3 Coremod-хук

`src/main/resources/META-INF/coremods.json`:

```json
{ "coint_my_registration": "coremods/coint_my_registration.js" }
```

`coremods/coint_my_registration.js` — копия `coint_stargate_registration.js`: вставляет
`INVOKESTATIC <класс регистрации>.register()V` перед каждым `RETURN` в
`com.gtocore.common.data.GTOMachines#init()V`. Регистрация идемпотентна (`if (gate != null) return;`).

В `mods.toml` обязательно:

```toml
[[dependencies.coint_ui]]
    modId="gtocore"
    versionRange="[0,)"
    ordering="BEFORE"
```

Причины — в разделе 0 старой версии этого документа: миксины в GT-классы не работают,
реестр машин замораживается в `GTOMachines.init()`, `GTRegistrate` подключается в конструкторе
мода, `MetaMachine` не имеет `markDirty()` (используй `getHolder().setChanged()`).

---

## 2. Паттерн: только экспорт GTOCore

### 2.1 Как получить

1. Включи Developer Mode в GTOCore, перезапусти игру.
2. Возьми `gtocore:debug_structure_writer`.
3. Собери структуру в мире.
4. Кнопки инструмента: `[1] rotate X`, `[2] rotate Y`, `[3] binding mode`, `[4] export as log`.
5. Экспорт пишется в `logs/latest.log` в виде `.aisle(...)`.
   В шапке: `Порядок экспорта: C:LEFT S:UP A:BACK`.

### 2.2 Как вставлять

`GATE_PATTERN` — это **экспорт GTOCore, у которого перевёрнут только порядок aisle**
(зеркало вдоль оси facing контроллера). Строки внутри aisle (вертикаль) **не трогать**:
их переворот ставит структуру вверх ногами — это уже ловили.

```java
// GATE_PATTERN = экспорт, aisle в обратном порядке
// PREVIEW_PATTERN = тот же экспорт БЕЗ переворота (для EMI)
```

Почему перевёрнуты aisle: терминал GT строил зеркало по X относительно исходной постройки.
Сравнение экспортов (`/coint structure export` оригинал vs построенное терминалом) дало
`mirror X` с 0 отличий после переворота **только порядка aisles**. Строки и символы не менялись.

Проверка после изменений:

1. Собери структуру терминалом (Shift+ПКМ).
2. Выдели её WorldEdit-топором.
3. `/coint structure export` → `config/coint_ui/structure_export.txt`.
4. Сравни с исходным экспортом: если снова зеркало — крути только порядок aisles.

### 2.3 Код паттерна

```java
.pattern(definition -> {
    FactoryBlockPattern pattern = FactoryBlockPattern.start(definition);
    for (String[] aisle : GATE_PATTERN) pattern.aisle(aisle);
    return pattern
            .where('A', Predicates.blocks(ForgeRegistries.BLOCKS.getValue(
                    new ResourceLocation("gtocore", "photonium_frame"))))
            .where('B', Predicates.blocks(ModBlocks.STARGATE_CASING.get()))
            .where('C', Predicates.controller(definition))
            .where('D', Predicates.blocks(ForgeRegistries.BLOCKS.getValue(
                    new ResourceLocation("gtocore", "space_elevator_support"))))
            .where(' ', Predicates.any())
            .build();
})
```

Важно:

- `FactoryBlockPattern.start(definition)` — именно этот вариант; попытки задавать
  `RelativeDirection.FRONT/UP/LEFT` вручную давали зеркало/поворот.
- `.where(' ', Predicates.any())` обязателен для пустых клеток.
- `Predicates.controller(definition)` — контроллер, не `definition.get()`.
- Энергетический люк ставится на клетку корпуса (`B`). Не добавляй отдельную клетку корпуса
  под люк — это уже давало лишний корпус в структуре.
- Если нужен отдельный символ под люк — добавь его в паттерн и предикат
  `Predicates.blocks(casing).or(Predicates.abilities(PartAbility.INPUT_ENERGY))`,
  но не сдвигай остальные клетки.

### 2.4 `STRUCTURE` — координаты для скрытия/логики

`StargateControllerBlockEntity.STRUCTURE` — таблица `{right, up, forward, blockId}` относительно
контроллера (сам контроллер в таблицу не входит). Пересчёт в мир:

```java
private BlockPos cell(Direction facing, int right, int up, int forward) {
    return getPos()
            .relative(facing.getClockWise(), right) // right
            .above(up)                              // up
            .relative(facing, forward);             // forward
}
```

`StargateMachine.structureCells()` использует эту таблицу, а не кэш GT: на момент
`onStructureFormed()` кэш не всегда заполнен. Если меняешь паттерн — перегенерируй `STRUCTURE`
из того же экспорта, иначе скрытие/восстановление будут бить не по тем клеткам.

---

## 3. Shape для EMI

```java
.shapeInfo(definition -> {
    var builder = MultiblockShapeInfo.builder();
    for (String[] aisle : PREVIEW_PATTERN) builder.aisle(aisle);
    return builder
            .where('A', () -> ForgeRegistries.BLOCKS.getValue(rl("gtocore", "photonium_frame")))
            .where('B', ModBlocks.MY_CASING)
            .where('C', definition, Direction.SOUTH)   // ВАЖНО: definition, не definition.get()
            .where('D', () -> ForgeRegistries.BLOCKS.getValue(rl("gtocore", "space_elevator_support")))
            .build(definition);
})
```

- `definition` — `Supplier`, не `definition.get()`; иначе контроллер не находится и GTOCore
  падает с `pos is null`.
- `PREVIEW_PATTERN` — экспорт GTOCore без переворота aisles (см. п.2.2).
- 3D-модель в EMI **не рисуется**: в `actuallyRender`/`renderRecursively` стоит гейт на
  `com.lowdragmc.lowdraglib.utils.TrackedDummyWorld` (см. `BLOCKBENCH_MODEL.md`).

---

## 4. Поведение после сборки: клиентское скрытие

Сервер **не подменяет блоки**. В мире остаются настоящие photonium frame / support / casing.
Клиенту отправляется пакет «скрыть эти позиции», и он локально ставит невидимый твёрдый
`coint_blocks:stargate_shell` (коллизия есть, можно бить и ходить).

### 4.1 Поток

```java
@Override
public void onStructureFormed() {
    super.onStructureFormed();
    hideForClients();   // BpNetwork.sendHideBlocks(serverLevel, structureCells())
}

@Override
public void onStructureInvalid() {
    showForClients();   // BpNetwork.sendShowBlocks(serverLevel, structureCells())
    super.onStructureInvalid();
}
```

### 4.2 Пакет

`BpNetwork.HideBlocksPacket` (протокол `11`):

- `boolean hide`;
- `List<BlockPos>`;
- `List<BlockState>` — реальные состояния, снятые **на сервере** в момент отправки
  (`Block.getId` / `Block.stateById`).

На `hide` клиент запоминает `pos → realState` и ставит shell.
На `show` — восстанавливает состояния и убирает позиции из памяти.

### 4.3 Клиент

`StargateClientHiding`:

- `hide(...)` — ставит shell, запоминает реальное состояние;
- `show(...)` — возвращает реальные блоки;
- `tick()` — **каждый клиентский тик** переставляет shell туда, где проскочило настоящее
  состояние (self-healing);
- `isHidden(pos)` — для гашения кликов.

`StargateClientEvents`:

- `PlayerInteractEvent.RightClickBlock` + `InputEvent.InteractionKeyMappingTriggered` —
  ПКМ по shell **не уходит на сервер**. Иначе клик попадает в настоящий фотоний, GT
  перепроверяет структуру и на мгновение показывает блоки;
- `TickEvent.ClientTickEvent` (END) → `StargateClientHiding.tick()`;
- `ClientPlayerNetworkEvent.LoggingOut` → очистка карты.

### 4.4 Главная ловушка: гонка пакетов

**Нельзя** на `onStructureInvalid()` делать `serverLevel.sendBlockUpdated(...)` по клеткам.
Ванильные block-update'ы уходят в конце серверного тика, то есть **после** mod-пакета `hide`.
Клиент применял hide, затем получал настоящие блоки и структура оставалась видимой.
Именно это выглядело как «ПКМ по скрытым блокам проявляет всю структуру».

Правильно: show-пакет с явными состояниями (п.4.2) + self-healing на клиенте.

### 4.5 Слом

Ломаешь shell → на сервере ломается настоящий блок → GT инвалидирует мультиблок →
`onStructureInvalid()` → show-пакет → все блоки возвращаются, модель гаснет.
Ничего не «пересоздаётся» и не закрывается shell'ом на сервере.

---

## 5. Сборка и раскатка

```powershell
cd D:\DESIGN\COINT\GTO_COINT_UI_0.5.6b
(Get-Content gradle.properties) -replace "mod_version=3.5.NN-0.5.6b","mod_version=3.5.NN+1-0.5.6b" | Set-Content gradle.properties -Encoding utf8
cmd /c "gradlew.bat build --offline --console=plain"
# build\libs\coint_ui-<ver>.jar → mods обоих инстансов
git add -A; git commit -m "3.5.NN: ..."
```

`libs/gtceu-*.jar`, `libs/gtolib-*.jar`, `libs/ldlib-*.jar` — **compileOnly**
(в рантайме их дают GTOCore/пак). `-Pedition=expert` — экспертная сборка, `-PnoTheme` — без темы.
Версии только `3.5.x`, монотонно (+1), без скачков на 3.6/3.7.

---

## 6. Отладка

| Симптом | Причина / решение |
|---|---|
| Предмета контроллера нет | GT-машина не зарегистрирована: `coremods.json`, `ordering="BEFORE" gtocore`, `registerEventListeners` в конструкторе |
| Логин падает `HashMap.keysToArray` | машина зарегистрирована поздно (динамические ID) → регистрат раньше |
| Структура не собирается | `facing` контроллера не совпадает с постройкой; смотри `config/coint_ui/stargate_debug.txt` |
| Терминал строит зеркало | перевёрнут порядок aisles; сравни `/coint structure export` с оригиналом (`mirror X` → только reverse aisles) |
| Структура вверх ногами | перевёрнуты строки внутри aisle (вертикаль) — этого делать нельзя |
| Лишний корпус у люка | добавлена отдельная клетка под люк; люк ставится на существующую клетку корпуса |
| EMI «Ошибка при рендере» / пусто | `where('C', definition.get(), ...)` вместо `definition`; модель лезет в `TrackedDummyWorld` |
| Модель видна без структуры | проверка `isFormed()` не в `renderRecursively` |
| Модель «разложена» | нет idle-клипа / `speed=0` |
| Модель чёрная без шейдеров | BER получил `packedLight = 0`; рисуй full-bright `0xF000F0` |
| Модель повёрнута на 90° на части сторон | **двойное вращение**: GeckoLib уже крутит по facing, не добавляй `-facing.toYRot()` в `preRender` |
| ПКМ по скрытым блокам проявляет структуру | ванильные `sendBlockUpdated` на invalid + гонка каналов; используй state-carrying show-пакет и self-healing |
| Блоки не скрываются | `STRUCTURE` не совпадает с паттерном; пакет ушёл до загрузки чанков/мира |

---

## 7. Полезные файлы

- `src/main/java/com/coint/blocks/stargate/` — вся логика Stargate.
- `src/main/java/com/coint/blocks/stargate/client/StargateClientHiding.java` — клиентское скрытие.
- `src/main/java/com/coint/blocks/stargate/client/StargateClientEvents.java` — тик и гашение ПКМ.
- `src/main/java/com/coint/ui/network/BpNetwork.java` — пакет `HideBlocksPacket` (протокол 11).
- `src/main/resources/coremods/coint_stargate_registration.js` — ASM-хук.
- `src/main/resources/META-INF/coremods.json` — список coremods.
- `src/main/resources/assets/coint_blocks/geo|animations|textures/block/stargate` — модель.
- `src/tools/` — генераторы текстур/иконок/паттерна/idle-клипа.
- `config/coint_ui/structure_export.txt`, `stargate_model.json`, `stargate_debug.txt` — рантайм.

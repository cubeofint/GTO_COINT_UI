# Casing / controller rework — Photonic Loom, Spacetime Compression Chamber, Stargate Foundry

Дата: 2026-12-12. Детерминированный пиксель-арт, без AI-картинок.
Генератор: `tools/generate_casing_rework.py` (Pillow, фиксированные hash-функции).

## Что изменено

Для каждого корпуса:

- `textures/block/<casing>/all.png` — 16×16, одна текстура на все 6 сторон.
- `textures/block/<casing>/all.png.mcmeta` — `ldlib.connection` на `all_ctm`.
- `textures/block/<casing>/all_ctm.png` — 32×32, LDLib CTM atlas 4×4.
- `models/block/<casing>.json` — `cube_all` с `all`.
- `models/block/machines/<machine>/controller_base.json` — `cube_all` с тем же `all`.
  Важно: этот JSON влияет на item-модель/fallback. В мире GT-контроллер
  рисуется через `WorkableCasingMachineRenderer`, и его `baseCasing` задаётся
  в Java (см. `JAVA_CHANGES_NEEDED`), а не этим JSON.

Для каждого контроллера:

- `overlay_front.png` — 16×16 idle.
- `overlay_front_active.png` — 16×96, 6 кадров, mcmeta `frametime:4`.
- `overlay_front_emissive.png` — 16×16.
- `overlay_front_active_emissive.png` — 16×96, 6 кадров, mcmeta `frametime:4`.

Старые `side/top/bottom` и их `.mcmeta`/`_ctm` не тронуты: они больше не
используются моделями, но остаются в ресурсах (запрет на правку старых 12 ресурсов).

## CTM atlas: точный layout LDLib

`all_ctm.png` — 32×32. Это 4×4 патча по 8×8 px. Индекс = `row * 4 + col`.
LDLib `Submap.uvs` читает 4×4 UV-единицы = 8 px в текстуре 32×32.

| idx | квадрант | состояние |
|----|----------|-----------|
| 0  | TL | UP + LEFT connected |
| 1  | TR | UP + RIGHT connected |
| 2  | TL | UP connected, LEFT not |
| 3  | TR | UP connected, RIGHT not |
| 4  | BL | DOWN + LEFT connected |
| 5  | BR | DOWN + RIGHT connected |
| 6  | BL | DOWN connected, LEFT not |
| 7  | BR | DOWN connected, RIGHT not |
| 8  | TL | LEFT connected, UP not |
| 9  | TR | RIGHT connected, UP not |
| 12 | BL | LEFT connected, DOWN not |
| 13 | BR | RIGHT connected, DOWN not |
| 10, 11, 14, 15 | — | reserved; заполнены fully-connected патчами 0/1/4/5, не «плоские» |

Состояние «ни одна сторона не соединена» в CTM atlas **не хранится**: LDLib
берёт 8×8 квадрант обычного спрайта (`Submap` 16–19). Поэтому квадранты
`all.png` обязаны совпадать с no-connection патчами — генератор это проверяет.

Квадранты: `0 = BL`, `1 = BR`, `2 = TR`, `3 = TL` (`Quad.UVs.getQuadrant`).

## CTM root cause (почему в прошлый раз швы остались)

1. **`_ctm.png` был не atlas, а повторяющимся полосатым паттерном.** В каждом
   8×8 субтайле были жёсткие тёмные/светлые края. LDLib выбирал нужный субтайл,
   но в любом состоянии в нём оставался бортик. Ни одно состояние не убирало
   границу — поэтому шов не исчезал. 32×32 и `.mcmeta` были корректны; проблема
   в семантике и содержимом патчей, а не в пути/размере.
2. **Модель была `cube_bottom_top`.** `side/top/bottom` — три разных спрайта
   (и три разных `_ctm`). Даже идеальный CTM по каждому спрайту не делает куб
   непрерывным: на стыке боковой и верхней грани разные текстуры. Нужен
   `cube_all` с одним `all`.
3. **Контроллер не мог соединиться с корпусом.** `CointRecipeRenderer` получал
   `block/<casing>/side`, а `MachineRenderer.isConnected` сравнивает BlockState
   (reference equality). Контроллер и корпус — разные блоки, поэтому CTM
   никогда не считал их соединёнными. Со стороны корпуса
   `ICTMPredicate.DEFAULT` тоже сравнивает block identity. Это лечится только
   Java-правкой (см. ниже).

Что **не** было проблемой:

- `.mcmeta` JSON и путь `coint_recipes:block/<casing>/<tex>_ctm` — верные.
- 32×32 — верный размер (4×4 × 8×8).
- `SpriteResourceLoaderMixin` (LDLib 1.0.52.a) добавляет `all_ctm.png` в block
  atlas как `SingleFile` для каждого спрайта с `ldlib.connection`.
- `ClientProxyImpl.modelBake` (`ModelEvent.ModifyBakingResult`) оборачивает
  обычную baked model в `CustomBakedModelImpl`, если её текстура имеет
  непустую `ldlib` секцию. `ModelBakerImplMixin` собирает `SCRAPED_TEXTURES`.
- GTCEu `machine_casing_heatproof.png` + `.png.mcmeta` + `_ctm.png 32×32` —
  рабочий пример ровно такого layout.

## JAVA_CHANGES_NEEDED

Файлы не правились (запрет). Нужны три правки:

### 1. `CointRecipeMachines.java` — base texture path

Три вызова `new CointRecipeRenderer(...)`:

```java
// было: "block/photonic_loom_casing/side"
new ResourceLocation("coint_recipes", "block/photonic_loom_casing/all")
// было: "block/spacetime_compression_casing/side"
new ResourceLocation("coint_recipes", "block/spacetime_compression_casing/all")
// было: "block/stargate_foundry_casing/side"
new ResourceLocation("coint_recipes", "block/stargate_foundry_casing/all")
```

И передать сам блок корпуса третьим аргументом (см. п. 2), например:

```java
.renderer(() -> new CointRecipeRenderer(
        new ResourceLocation("coint_recipes", "block/photonic_loom_casing/all"),
        new ResourceLocation("coint_recipes", "block/machines/photonic_loom"),
        CointRecipeBlocks.PHOTONIC_LOOM_CASING.get()))
```

### 2. `CointRecipeRenderer.java` — соединять контроллер с его корпусом

```java
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class CointRecipeRenderer extends WorkableCasingMachineRenderer {
    private final Block casing;

    public CointRecipeRenderer(ResourceLocation baseCasing, ResourceLocation overlayDir, Block casing) {
        super(baseCasing, overlayDir, false);
        this.casing = casing;
    }

    @Override
    public boolean isConnected(BlockAndTintGetter level, BlockState state, BlockPos pos,
                               BlockState neighborState, BlockPos neighborPos, Direction face) {
        return neighborState.is(casing)
                || super.isConnected(level, state, pos, neighborState, neighborPos, face);
    }
}
```

### 3. `CointRecipeBlocks.java` — корпус должен видеть контроллер

Иначе сторона корпуса использует `ICTMPredicate.DEFAULT` (block identity) и
рисует бортик к контроллеру. Нужен блок-класс:

```java
import com.lowdragmc.lowdraglib.client.model.custommodel.ICTMPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import java.util.function.Supplier;

public class CtmCasingBlock extends Block implements ICTMPredicate {
    private final Supplier<Block> controller;

    public CtmCasingBlock(Properties properties, Supplier<Block> controller) {
        super(properties);
        this.controller = controller;
    }

    @Override
    public boolean isConnected(BlockAndTintGetter level, BlockState state, BlockPos pos,
                               BlockState neighborState, BlockPos neighborPos, Direction face) {
        Block ctrl = controller.get();
        return neighborState.is(this) || (ctrl != null && neighborState.is(ctrl));
    }
}
```

Регистрация, например:

```java
public static final RegistryObject<Block> PHOTONIC_LOOM_CASING = BLOCKS.register(
        "photonic_loom_casing",
        () -> new CtmCasingBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLUE)
                .strength(8F, 12F)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops(),
                () -> CointRecipeMachines.photonicLoom().getBlock()));
```

Аналогично для `spacetime_compression_casing` и `stargate_foundry_casing`.
`ICTMPredicate` лежит в common-части LDLib и не тянет client-only классы;
на dedicated server класс доступен.

Без п. 2–3 ассеты корректны, но контроллер всё равно будет рисовать рамку к
корпусу: `MachineRenderer.isConnected` сравнивает BlockState, а не текстуру.

## Валидация

`validation.json` (рядом):

- 12 используемых слотов `all_ctm.png` совпадают с эталонными патчами;
- ни один из 16 слотов не «плоский» (≥3 цветов), включая reserved 10/11/14/15;
- квадранты `all.png` совпадают с no-connection патчами;
- `all.png` 16×16, `all_ctm.png` 32×32, overlay 16×16 / 16×96;
- `.mcmeta` парсится, `ldlib.connection` указывает на существующий `all_ctm`;
- модели парсятся и являются `cube_all`;
- accent ratio = 13–14/256 = 5.08–5.47% (в целевом диапазоне 5–10%);
- seam score (средняя разница на границе блоков, меньше = лучше):
  - CTM: boundary `18.188`, interior `15.438–48.438`;
  - без CTM: boundary `113.625` — видны рамки, как и должно быть.

`controller_in_wall_*` — превью 5×5 с контроллером в центре. Оно **предполагает
выполненные Java-правки 2–3**: без них контроллер нарисует рамку к корпусу.

## Превью

В каждой папке `<machine>/`:

- `block_single_10x.png`
- `wall_5x5_no_ctm_10x.png` — видны рамки каждого блока
- `wall_5x5_ctm_10x.png` — бесшовно, бортик только по контуру
- `controller_idle_10x.png`
- `controller_active_10x.png`
- `controller_in_wall_idle_10x.png` / `controller_in_wall_active_10x.png`
- `ctm_atlas_annotated_10x.png` — схема 16 субтайлов
- `overlay_active_frames_8x.png` / `overlay_active_emissive_frames_8x.png`

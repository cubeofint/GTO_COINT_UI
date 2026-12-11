# Дерево рецептов расширения: 35 ресурсов COINT: Recipes

Статус: **дизайн-предложение**, только документ. Java, JSON, ассеты, рецепты и
`config/cointcoregto/**` не менялись; коммитов нет.

Документ описывает логику дерева, а не готовые игровые рецепты. Количества,
время и выходы — предложение для баланса; они крутятся в редакторе без
перекомпиляции.

ID новых предметов взяты из `src/main/java/com/coint/recipes/CointRecipeItems.java`
(35 expansion). ID блоков/контроллеров — из `CointRecipeBlocks`, `CointRecipeMachines`
и `StargateRegistry`/`StargateRegistration`.

---

## 0. Цели и ограничения

### 0.1. Цели и bootstrap-инфраструктура

| # | Цель | ID | Станция | Роль |
|---:|---|---|---|---|
| 1 | Корпус звёздных врат | `coint_recipes:stargate_casing` | `coint_blocks:photonic_workbench`, 9×9 | структурная цель; 15 блоков в мире + 4 в контроллере |
| 2 | Контроллер звёздных врат | `coint_recipes:stargate_controller` | `coint_blocks:spacetime_workbench`, 11×11 | управляющая цель; финальная сборка врат |
| 3 | Ключ звёздных врат | `coint_recipes:stargate_key` | `coint_blocks:continuum_workbench`, 13×13 | капстоун-трофей; потребляет всю T3-ветку Foundry |
| 4 | Контроллер Stargate Foundry | `coint_recipes:stargate_foundry` | `gtceu:assembly_line`, MAX | bootstrap-вход в T3; без продуктов Foundry и без ключа |

Инфраструктура, которая должна остаться bootstrap-безопасной:

- `coint_recipes:photonic_loom` — контроллер Loom, 9×9, только GTOCore;
- `coint_recipes:spacetime_compression_chamber` — контроллер Chamber, 9×9, только GTOCore;
- `coint_recipes:stargate_foundry_casing` — корпус Foundry, assembler, без продуктов Foundry;
- `coint_blocks:photonic_workbench`, `coint_blocks:spacetime_workbench`,
  `coint_blocks:continuum_workbench` — лестница 9×9 → 11×11 → 13×13, только GTOCore.

### 0.2. Ограничения

1. Старт — существующие GTO/GTCEu предметы, жидкости, теги и MAX-компоненты.
2. T2 не требует продукт T3. Контроллер Foundry не требует продукт Foundry.
   Ключ не требует контроллер.
3. Каждый из 35 новых предметов — выход хотя бы одного рецепта и вход хотя бы
   в один рецепт, который ведёт к корпусу/контроллеру, ключу или Foundry-контроллеру.
4. 9×9-корпус использует 9×9-ресурсы + Loom/T1 + GTO.
5. 11×11-контроллер использует 11×11-ресурсы + T1/T2 + GTO. Без T3, без ключа,
   без 13×13.
6. 13×13-ключ использует 13×13-ресурсы + T3/Foundry + T2. В рецепте нет
   Stargate-контроллера, корпуса и предмета контроллера Foundry; T3-выходы
   требуют, чтобы машина Foundry уже была построена.
7. `dhd_console` не используется.
8. Все GT-рецепты — MAX EU/t (`2147483647`; если пак не любит это значение,
   подставить максимальное рабочее). Workbench-рецепты — мгновенные, без EU и
   жидкостей.

### 0.3. Принятые решения

**D1. Контроллер врат — без ключа.**
11×11-контроллер не содержит `stargate_key`. Причины:

- shaped-рецепт верстака не умеет `not_consumable`; ключ был бы одноразовым;
- текущий `stargate_controller.json` тоже без ключа;
- палитра контроллера по ТЗ — T1/T2 + 11×11 + GTO, без T3.

Ключ остаётся отдельным финальным предметом. Если ключ обязан быть обязательным
катализатором контроллера, контроллер надо переносить в GT assembler/assembly line
с `not_consumable: true` или добавлять кастомный remainder в верстак (см. §7, Q1).

**D2. Ключ — капстоун, а не компонент контроллера.**
Ключ потребляет все 7 Foundry-выходов, `stargate_frame_segment` и все 13×13-ресурсы.
Он не нужен ни контроллеру врат, ни контроллеру Foundry. Это осознанный третий
финальный предмет, разрешённый ТЗ («ключ / финальные компоненты»).

**D3. `stargate_frame_segment` перенесён из корпуса в ключ.**
В старых документах сегмент рамы входил в корпус. Корпус по ТЗ — 9×9/T1-only,
поэтому T3-сегмент уходит в ключ. Корпус остаётся собираемым до Foundry.

**D4. Существующие 12 промежуточных рецептов не расширяются.**
Их стоимости из `COINT_RECIPES.md` остаются как есть. Исключение — финальный
`stargate_key`: он пересобран в 13×13-капстоун (§3.3). Корпус и контроллер —
отдельные финальные рецепты, не входящие в 12. Все 35 новых ресурсов
потребляются новыми рецептами и финалами; расширение промежуточных 12 —
опциональный второй проход (§2.7), не обязательный для покрытия.

**D5. Workbench-станции — параллельные, но граф станций ацикличен.**
9×9 — чистый GTO-вход. Loom потребляет 9×9. Chamber потребляет Loom. 11×11
потребляет 9×9 и Chamber. 13×13 потребляет 11×11, 9×9, Loom и Chamber. Foundry
потребляет 9×9, Loom, Chamber и 11×11. Ключ потребляет Foundry и 13×13.
Контроллер потребляет корпус, 9×9, 11×11, Loom и Chamber. Обратных рёбер нет.

**D6. Количества — предложение.**
Выходы ×2/×4/×8 и время 600–6 000 тиков для новых ресурсов (Foundry-контроллер —
72 000) можно менять. Важна топология и то, что каждый ресурс имеет выход и вход.

**D7. 9×9 — чистый GTO-вход.**
В ранних expansion-документах `negative_index_metamaterial` требовал
`photon_soliton` + `topological_anomaly_shard`, а `nano_assembler_swarm` —
`grain_refiner_catalyst` (11×11). Здесь оба входа заменены:
`negative_index` — GTO-only, `nano_assembler_swarm` — `negative_index`.
Это сделано, чтобы 9×9 не зависел от Loom, а Loom не зависел от 11×11
(иначе на уровне станций получился бы цикл
`Loom → 11×11 → Chamber → Loom`, а 9×9 был бы лишь входом Loom).
Item-граф и так был бы ацикличен, но station-граф тоже должен быть чистым.

---

## 1. Палитра существующих GTO-входов

Обозначения проверки:

- **OK (JSON)** — ID уже встречается в `data/coint_blocks/recipes/**` или
  `docs/recipes/stargate.json`;
- **OK (pricecalc)** — ID есть в `data/coint_economy/pricecalc/preferred_recipes.json`;
- **TODO** — ID не подтверждён в репозитории, проверить в EMI (см. §6).

### 1.1. Фотоника и экзотика GTOCore

| ID | Роль в дереве | Проверка |
|---|---|---|
| `gtocore:photonium_plate` | фотонная подложка, пластины | OK (JSON) |
| `gtocore:photonium_frame` | рама/каркас | OK (JSON) |
| `gtocore:photonium_bolt` | крепёж, оптика | TODO |
| `gtocore:photon_carrying_wafer` | носитель фотонов | TODO |
| `gtocore:infinity_plate` | бесконечная пластина | OK (JSON) |
| `gtocore:infinity_foil` | фольга, экраны | TODO |
| `gtocore:infinity_catalyst` | катализатор | OK (JSON) |
| `gtocore:infinity_singularity` | сингулярность для метаматериала/сида | TODO |
| `gtocore:eternity_plate` | вечная пластина | OK (JSON) |
| `gtocore:eternity_catalyst` | катализатор | OK (JSON) |
| `gtocore:spacetime_plate` | пластина пространства-времени | OK (JSON) |
| `gtocore:spacetime_catalyst` | катализатор | OK (JSON) |
| `gtocore:chaos_infinity_alloy_plate` | хаос-сплав | OK (JSON) |
| `gtocore:chaos_shard` | осколок хаоса | OK (JSON) |
| `gtocore:bedrockium_plate` | структурная плита | TODO |
| `gtocore:bedrockium_dust` | пыль/клетка | TODO |

### 1.2. MAX-компоненты GTOCore

| ID | Роль в дереве | Проверка |
|---|---|---|
| `gtocore:max_field_generator` | поля, удержание | OK (JSON) |
| `gtocore:max_emitter` | эмиссия, накачка | OK (JSON) |
| `gtocore:max_sensor` | сенсорика, контроль | OK (JSON) |
| `gtocore:annihilation_constrainer` | удержание аннигиляции | OK (JSON) |
| `gtocore:graviton_field_constraint_casing` | гравитационный контур | OK (JSON) |
| `gtocore:microwormhole_generator` | микрочервоточина | OK (JSON, крафтится в 11×11) |
| `gtocore:space_elevator_support` | несущая опора | OK (JSON) |
| `#gtceu:circuits/max` | управление MAX-тира | OK (JSON) |

### 1.3. GTCEu-материалы и детали

| ID | Роль в дереве | Проверка |
|---|---|---|
| `gtceu:naquadah_alloy_plate` | наквадовые плиты | TODO |
| `gtceu:naquadah_alloy_rod` | стержни, приводы | TODO |
| `gtceu:naquadah_alloy_ring` | кольца, оптика | TODO |
| `gtceu:naquadah_alloy_foil` | фольга, пластины | TODO |
| `gtceu:naquadah_alloy_dust` | пыль, допирование | TODO |
| `gtceu:tritanium_spring` | пружины демпфера | TODO |
| `gtceu:tritanium_gear` | шестерни привода | TODO |
| `gtceu:tungsten_carbide_plate` | жаропрочные плиты | OK (pricecalc) |
| `gtceu:tungsten_carbide_dust` | карбидная пыль | OK (pricecalc) |
| `gtceu:cupronickel_coil` | катушки охлаждения | TODO |
| `gtceu:carbon_dust` | сорбент | OK (pricecalc) |
| `gtceu:steel_plate` | корпус/картридж | TODO |
| `gtceu:small_fluid_pipe` | трубка | TODO |
| `gtceu:rubber_ring` | уплотнение | OK (pricecalc) |
| `gtceu:ev_electric_pump` | насос криокулера | TODO |
| `gtceu:fine_naquadah_alloy_wire` | пьезообмотка | TODO |

### 1.4. Жидкости, теги, ваниль

| ID | Роль в дереве | Проверка |
|---|---|---|
| `gtceu:soldering_alloy` (fluid) | пайка шины | TODO |
| `gtocore:spacetime` (fluid) | рабочее тело Loom/Chamber/Foundry | OK (JSON; проверить fluid ID) |
| `gtocore:chaos` (fluid) | рабочее тело Foundry | OK (JSON; проверить fluid ID) |
| `#gtceu:circuits/max` | управление | OK (JSON) |
| `minecraft:glass` | ампулы катализатора | OK |

---

## 2. Рецепты по станциям

Сокращения:

- **Loom** — `coint_recipes:photonic_weaving`, MAX EU/t;
- **Chamber** — `coint_recipes:spacetime_compression`, MAX EU/t;
- **Foundry** — `coint_recipes:stargate_assembly`, MAX EU/t;
- **W9/W11/W13** — `coint_blocks:extreme_shaped`, `min_size` 9/11/13,
  мгновенно, без EU и жидкостей.

### 2.1. Photonic Loom — T1 (8 ресурсов)

| # | Выход | Кол-во | Станция | Входы | Время | Почему такой вход |
|---|---|---:|---|---|---|---|
| L1 | `coint_recipes:photon_soliton` | 4 | Loom | 4× `gtocore:photonium_plate`; 2× `gtocore:infinity_foil`; 1× `gtocore:photon_carrying_wafer`; 1× `#gtceu:circuits/max`; 1000 mB `gtocore:spacetime` | 1200 t | entry point фотонной ветки: световой пакет из фотония и несущей пластины, без новых ресурсов |
| L2 | `coint_recipes:entangled_photon_pair` | 2 | Loom | 2× `coint_recipes:photon_soliton`; 1× `coint_recipes:photonic_lattice`; 1× `gtocore:photonium_plate`; 1× `#gtceu:circuits/max`; 500 mB `gtocore:spacetime` | 1800 t | решётка фазирует два солитона; сама решётка не требует пары |
| L3 | `coint_recipes:topological_anomaly_shard` | 2 | Loom | 1× `gtocore:chaos_shard`; 2× `gtocore:bedrockium_dust`; 1× `coint_recipes:photon_soliton`; 1× `#gtceu:circuits/max`; 1000 mB `gtocore:spacetime` | 1800 t | солитон — зонд-импульс, chaos shard засевает дефект, bedrockium держит клетку |
| L4 | `coint_recipes:chevron_plasma_lens` | 4 | Loom | 4× `gtocore:photonium_plate`; 2× `gtceu:naquadah_alloy_ring`; 2× `gtocore:photonium_bolt`; 1× `#gtceu:circuits/max`; 500 mB `gtocore:spacetime` | 900 t | пассивная оптика: наквадовое кольцо держит плазму, фотоний фокусирует; актуатор не нужен |
| L5 | `coint_recipes:address_crystal` | 2 | Loom | 2× `coint_recipes:glyph_sigil`; 4× `gtceu:naquadah_alloy_dust`; 2× `gtocore:photonium_plate`; 500 mB `gtocore:spacetime` | 1200 t | сигил — мастер-символ, наквадовая пыль допирует кристалл, фотоний — подложка |
| L6 | `coint_recipes:glyph_sigil` | 4 | Loom | 2× `gtceu:naquadah_alloy_plate`; 1× `gtceu:naquadah_alloy_foil`; 1× `gtocore:photonium_bolt`; 250 mB `gtocore:spacetime` | 600 t | самый дешёвый T1-вход: гравировка на наквадовой пластине |
| L7 | `coint_recipes:cryo_superconductor_bus` | 4 | Loom | 4× `gtocore:infinity_foil`; 4× `gtceu:naquadah_alloy_plate`; 2× `coint_recipes:phase_change_cryocooler`; 1× `coint_recipes:flux_getter_cartridge`; 1000 mB `gtceu:soldering_alloy` | 1200 t | шина без потерь: 9×9-криокулер и геттер держат холод/чистоту; 9×9 собирается до Loom |
| L8 | `coint_recipes:nano_assembler_swarm` | 2 | Loom | 2× `gtocore:photonium_plate`; 2× `gtceu:naquadah_alloy_rod`; 1× `gtocore:max_sensor`; 1× `#gtceu:circuits/max`; 1× `coint_recipes:negative_index_metamaterial`; 1000 mB `gtocore:spacetime` | 1200 t | метаматериал фокусирует рой, сенсор координирует; 9×9 собирается до Loom |

### 2.2. Spacetime Compression Chamber — T2 (8 ресурсов)

| # | Выход | Кол-во | Станция | Входы | Время | Почему такой вход |
|---|---|---:|---|---|---|---|
| C1 | `coint_recipes:casimir_vacuum_cell` | 2 | Chamber | 2× `coint_recipes:quantum_foam_capacitor`; 2× `coint_recipes:null_phase_conduit`; 1× `gtocore:max_field_generator`; 1× `gtocore:infinity_plate`; 2000 mB `gtocore:spacetime` | 2400 t | конденсатор копит флуктуации, conduit изолирует пластины, field generator сжимает зазор |
| C2 | `coint_recipes:graviton_polarizer` | 2 | Chamber | 2× `coint_recipes:event_horizon_membrane`; 2× `coint_recipes:null_phase_conduit`; 1× `coint_recipes:negative_index_metamaterial`; 1× `gtocore:graviton_field_constraint_casing`; 1× `gtocore:max_field_generator`; 2000 mB `gtocore:spacetime` | 3600 t | мембрана — поверхность линзы, метаматериал гнёт луч, constraint casing задаёт ось гравитации |
| C3 | `coint_recipes:dark_matter_clathrate` | 2 | Chamber | 1× `gtocore:infinity_singularity`; 4× `gtocore:bedrockium_dust`; 2× `coint_recipes:topological_anomaly_shard`; 1× `gtocore:max_sensor`; 2000 mB `gtocore:spacetime` | 3600 t | сингулярность — затравка невидимой массы, аномалии — стенки клетки, bedrockium — клатратная решётка |
| C4 | `coint_recipes:horizon_field_emitter` | 2 | Chamber | 2× `coint_recipes:event_horizon_membrane`; 1× `coint_recipes:photonic_lattice`; 2× `gtocore:max_emitter`; 1× `gtocore:infinity_foil`; 4× `#gtceu:circuits/max`; 1000 mB `gtocore:spacetime` | 2400 t | мембрана пассивна, эмиттеры активно держат поверхность горизонта |
| C5 | `coint_recipes:tidal_damper` | 2 | Chamber | 2× `coint_recipes:spacetime_weave`; 2× `coint_recipes:null_phase_conduit`; 4× `gtceu:tritanium_spring`; 1× `gtocore:max_sensor`; 1000 mB `gtocore:spacetime` | 2400 t | ткань гасит приливный сдвиг, пружины — механический удар, сенсор читает градиент |
| C6 | `coint_recipes:subspace_nav_beacon` | 2 | Chamber | 1× `coint_recipes:photonic_lattice`; 4× `gtceu:naquadah_alloy_rod`; 2× `gtocore:max_sensor`; 1× `gtocore:max_emitter`; 1× `#gtceu:circuits/max`; 500 mB `gtocore:spacetime` | 2400 t | пассивный ответчик: решётка — антенна, стержни — тренога, sensor/emitter — приём/ответ |
| C7 | `coint_recipes:plasma_arc_channel` | 2 | Chamber | 4× `gtceu:tungsten_carbide_plate`; 2× `gtocore:chaos_infinity_alloy_plate`; 2× `gtocore:max_emitter`; 1× `coint_recipes:phase_change_cryocooler`; 1× `coint_recipes:flux_getter_cartridge`; 1000 mB `gtocore:spacetime` | 2400 t | карбид вольфрама держит жар, эмиттеры — магнитная клетка, криокулер/геттер охлаждают и чистят |
| C8 | `coint_recipes:containment_field_emitter` | 2 | Chamber | 4× `gtocore:chaos_infinity_alloy_plate`; 2× `gtocore:max_field_generator`; 2× `gtocore:max_emitter`; 1× `gtocore:graviton_field_constraint_casing`; 1× `coint_recipes:cryo_superconductor_bus`; 1× `coint_recipes:flux_getter_cartridge`; 1000 mB `gtocore:spacetime` | 2400 t | универсальная бутыль для плазмы/антиматерии/нанитов; шина питает катушки, геттер чистит |

### 2.3. Stargate Foundry — T3 (7 ресурсов)

| # | Выход | Кол-во | Станция | Входы | Время | Почему такой вход |
|---|---|---:|---|---|---|---|
| F1 | `coint_recipes:dark_energy_condensate` | 2 | Foundry | 2× `coint_recipes:spacetime_weave`; 1× `coint_recipes:dark_matter_clathrate`; 1× `gtocore:spacetime_catalyst`; 4× `gtocore:chaos_shard`; 4000 mB `gtocore:spacetime`; 2000 mB `gtocore:chaos` | 6000 t | ткань — оболочка, клатрат удерживает вакуумную энергию, spacetime catalyst запускает расширение |
| F2 | `coint_recipes:antimatter_plasma_torus` | 2 | Foundry | 2× `coint_recipes:quantum_foam_capacitor`; 2× `coint_recipes:casimir_vacuum_cell`; 1× `gtocore:annihilation_constrainer`; 2× `gtocore:max_field_generator`; 4000 mB `gtocore:spacetime` | 6000 t | foam capacitor — предзаряд, Casimir cell — давление вакуума, constrainer — магнитный узел тора |
| F3 | `coint_recipes:cosmic_string_filament` | 2 | Foundry | 2× `coint_recipes:graviton_polarizer`; 1× `coint_recipes:dark_matter_clathrate`; 1× `gtocore:eternity_plate`; 2× `gtocore:max_emitter`; 4000 mB `gtocore:spacetime` | 6000 t | поляризатор растягивает дефект, клатрат даёт массу, eternity plate фиксирует струну |
| F4 | `coint_recipes:naquadah_chevron_bank` | 2 | Foundry | 4× `gtceu:naquadah_alloy_plate`; 2× `gtceu:naquadah_alloy_rod`; 1× `coint_recipes:quantum_foam_capacitor`; 2× `gtocore:infinity_plate`; 1× `gtocore:max_field_generator`; 1× `coint_recipes:chevron_plasma_lens`; 1000 mB `gtocore:spacetime` | 3600 t | общая наквадовая шина на девять шевронов; линза распределяет импульс зажигания |
| F5 | `coint_recipes:gate_interface_port` | 4 | Foundry | 2× `gtocore:infinity_foil`; 1× `gtceu:naquadah_alloy_plate`; 1× `coint_recipes:handshake_protocol_wafer`; 4× `#gtceu:circuits/max`; 1× `gtocore:max_sensor`; 500 mB `gtocore:spacetime` | 1800 t | I/O-граница: wafer — протокол рукопожатия, сенсор читает ту сторону |
| F6 | `coint_recipes:null_creep_alloy` | 2 | Foundry | 4× `gtocore:bedrockium_plate`; 2× `gtocore:chaos_infinity_alloy_plate`; 2× `gtceu:tungsten_carbide_plate`; 1× `coint_recipes:grain_refiner_catalyst`; 1× `coint_recipes:flux_getter_cartridge`; 2000 mB `gtocore:spacetime`; 1000 mB `gtocore:chaos` | 3600 t | конструкционная плита: катализатор измельчает зерно, геттер убирает примеси, карбид держит форму |
| F7 | `coint_recipes:reactor_liner_segment` | 2 | Foundry | 4× `gtocore:bedrockium_plate`; 2× `coint_recipes:null_creep_alloy`; 2× `gtocore:chaos_infinity_alloy_plate`; 1× `coint_recipes:plasma_arc_channel`; 2× `coint_recipes:flux_getter_cartridge`; 1× `coint_recipes:containment_field_emitter`; 2000 mB `gtocore:spacetime` | 3600 t | жертвенное горячее лицо: канал ведёт плазму, containment держит её, null creep — холодная подложка |

### 2.4. 9×9 Photonic Workbench (4 ресурса)

Все рецепты — `coint_blocks:extreme_shaped`, `min_size: 9`, без EU и жидкостей.
9×9 — чистый GTO-вход: ни один 9×9-ресурс не требует Loom/Chamber/Foundry.

| # | Выход | Кол-во | Входы | Почему такой вход |
|---|---|---:|---|---|
| W9-1 | `coint_recipes:negative_index_metamaterial` | 2 | 4× `gtocore:photonium_plate`; 2× `gtocore:infinity_foil`; 1× `gtocore:infinity_singularity`; 2× `gtocore:max_sensor`; 1× `#gtceu:circuits/max` | метаматериал отрицательного преломления: фотониевая матрица + сингулярность; entry 9×9, чтобы не завязывать 9×9 на Loom |
| W9-2 | `coint_recipes:handshake_protocol_wafer` | 2 | 4× `#gtceu:circuits/max`; 4× `gtceu:naquadah_alloy_foil`; 1× `gtocore:max_sensor` | криптографическое рукопожатие: MAX-схемы по углам, наквадовая фольга крестом, сенсор в центре |
| W9-3 | `coint_recipes:phase_change_cryocooler` | 4 | 2× `gtceu:ev_electric_pump`; 4× `gtceu:cupronickel_coil`; 2× `gtceu:steel_plate`; 1× `gtceu:small_fluid_pipe`; 1× `gtceu:rubber_ring` | активный фазовый криокулер: EV-насос гоняет хладагент, катушки отводят тепло; entry 9×9 |
| W9-4 | `coint_recipes:flux_getter_cartridge` | 8 | 4× `gtceu:carbon_dust`; 2× `gtceu:steel_plate`; 1× `gtceu:small_fluid_pipe`; 1× `gtceu:rubber_ring` | расходуемый сорбент: углерод ловит примеси, стальной корпус и трубка — картридж; дешёвая партия |

### 2.5. 11×11 Spacetime Workbench (5 ресурсов)

Все рецепты — `coint_blocks:extreme_shaped`, `min_size: 11`, без EU и жидкостей.
11×11 использует 9×9 и T2, но не Loom и не Foundry.

| # | Выход | Кол-во | Входы | Почему такой вход |
|---|---|---:|---|---|
| W11-1 | `coint_recipes:grain_refiner_catalyst` | 4 | 4× `gtocore:bedrockium_dust`; 2× `gtceu:tungsten_carbide_dust`; 1× `gtocore:chaos_shard`; 4× `minecraft:glass` | металлургический катализатор: bedrockium/карбид — затравочные зёрна, chaos shard — экзотический активатор; entry 11×11 |
| W11-2 | `coint_recipes:piezo_stepper_drive` | 2 | 4× `gtceu:naquadah_alloy_rod`; 2× `gtocore:photonium_plate`; 2× `gtceu:tritanium_gear`; 1× `gtceu:fine_naquadah_alloy_wire` | пьезостеппер: наквадовый стек, тритановые шестерни, тонкая обмотка; точная доводка шевронов |
| W11-3 | `coint_recipes:superfluid_heat_sink` | 2 | 4× `gtceu:naquadah_alloy_plate`; 2× `gtocore:infinity_foil`; 2× `gtceu:cupronickel_coil`; 1× `coint_recipes:phase_change_cryocooler`; 1× `coint_recipes:flux_getter_cartridge`; 1× `gtceu:small_fluid_pipe` | пассивный радиатор: криокулер задаёт сверхтекучий контур, геттер держит его чистым |
| W11-4 | `coint_recipes:chronon_oscillator` | 2 | 4× `coint_recipes:casimir_vacuum_cell`; 4× `coint_recipes:spacetime_weave`; 1× `gtocore:eternity_plate`; 2× `gtocore:max_sensor` | тикающий кристалл: Casimir-ячейки питают тик, ткань — временная пружина, eternity plate — якорь |
| W11-5 | `coint_recipes:phase_scanner` | 1 | 4× `gtceu:naquadah_alloy_plate`; 8× `#gtceu:circuits/max`; 3× `gtocore:max_sensor`; 1× `coint_recipes:photonic_lattice`; 1× `coint_recipes:subspace_nav_beacon` | сканер дальней стороны: beacon — опорный сигнал, решётка — апертура, MAX-сенсоры — чтение |

### 2.6. 13×13 Continuum Workbench (3 ресурса)

Все рецепты — `coint_blocks:extreme_shaped`, `min_size: 13`, без EU и жидкостей.
13×13 не использует Foundry-выходы, чтобы сид/ключ можно было собрать до
первого контроллера Foundry.

| # | Выход | Кол-во | Входы | Почему такой вход |
|---|---|---:|---|---|
| W13-1 | `coint_recipes:naked_singularity_seed` | 1 | 2× `coint_recipes:dark_matter_clathrate`; 2× `coint_recipes:casimir_vacuum_cell`; 1× `coint_recipes:graviton_polarizer`; 1× `coint_recipes:chronon_oscillator`; 1× `gtocore:infinity_singularity`; 1× `gtocore:microwormhole_generator`; 1× `gtocore:max_field_generator` | голая сингулярность: клатрат + Casimir + поляризатор + хронон; без Foundry, поэтому годится для bootstrap Foundry-контроллера |
| W13-2 | `coint_recipes:override_key` | 1 | 1× `coint_recipes:phase_scanner`; 1× `coint_recipes:handshake_protocol_wafer`; 2× `coint_recipes:address_crystal`; 1× `gtocore:max_emitter`; 1× `gtocore:max_sensor`; 4× `gtceu:naquadah_alloy_plate`; 4× `#gtceu:circuits/max`; 1× `gtocore:infinity_foil` | аварийный авторитет: сканер + рукопожатие + кристаллы адреса; без Foundry |
| W13-3 | `coint_recipes:ablative_shield_tile` | 4 | 8× `gtocore:bedrockium_plate`; 4× `gtocore:chaos_infinity_alloy_plate`; 2× `gtocore:infinity_foil`; 2× `coint_recipes:cryo_superconductor_bus`; 1× `coint_recipes:containment_field_emitter`; 1× `coint_recipes:grain_refiner_catalyst`; 2× `gtocore:max_field_generator` | жертвенная броня: containment держит абляционный слой, cryo bus размазывает тепло, катализатор уплотняет зерно; без Foundry |

### 2.7. Интеграция с существующими 12

Каноническое дерево **не меняет** существующие 12 промежуточных рецептов из
`COINT_RECIPES.md`. Исключение — финальный `stargate_key`: он пересобран в
13×13-капстоун (§3.3). Это сделано, чтобы не пересчитывать согласованные
стоимости промежуточных предметов и не создавать лишних рёбер. Все 35 новых
ресурсов потребляются новыми рецептами (§2.1–2.6) и финалами (§3).

Опциональный второй проход (не обязателен для покрытия; менять только после
решения владельца):

| Существующий рецепт | Возможный новый вход | Проверка на цикл |
|---|---|---|
| `chevron_actuator` | +1 `chevron_plasma_lens` | Loom → Loom; линза не требует актуатора |
| `gate_address_matrix` | +6 `address_crystal` | Loom → Chamber; кристалл не требует матрицы |
| `dialing_core` | +1 `handshake_protocol_wafer`, +2 `subspace_nav_beacon` | W9/Chamber → Chamber; ни пластина, ни маяк не требуют ядра |
| `wormhole_stabilizer` | +1 `horizon_field_emitter`, +2 `tidal_damper` | Chamber → Chamber; ни эмиттер, ни демпфер не требуют стабилизатора |
| `stargate_frame_segment` | +1 `naquadah_chevron_bank`, +1 `null_creep_alloy` | T3 → T3; банк и сплав не требуют сегмента |

Эти добавки не включены в таблицы §2.1–2.6 и не нужны для 35/35 покрытия.
`stargate_key` в этой таблице нет: его канонический рецепт (§3.3) уже содержит
`override_key` и `naked_singularity_seed`.

---

## 3. Финальные рецепты

### 3.1. Корпус звёздных врат — `coint_recipes:stargate_casing`

- **Станция:** `coint_blocks:photonic_workbench`, 9×9, `min_size: 9`, shaped.
- **Выход:** 4.
- **Время/EUt:** нет, ручной крафт.
- **Бюджет слотов:** 58 из 81.
- **Текущий прототип:** `stargate_casing.json` даёт 8; здесь 4, чтобы
  19 корпусов (15 в структуре + 4 в контроллере) требовали 5 крафтов.
  Если оставить 8, пропорционально уменьшить входы.
- **Форма:** 9×9 shaped, 58 из 81; логические кольца: внешнее — GTO-рама/плиты,
  среднее — T1, внутреннее — 9×9, центр — `photon_soliton`. Текущий 7×7-прототип
  не вместит 58 предметов: либо 9×9-паттерн, либо уменьшить количества.
- **Ограничение:** только 9×9 + T1 + GTO. Ни T2, ни T3, ни `stargate_frame_segment`,
  ни ключ.

| Вход | Кол-во | Почему |
|---|---:|---|
| `coint_recipes:negative_index_metamaterial` | 4 | панель с отрицательным преломлением; держит поле адреса в корпусе |
| `coint_recipes:handshake_protocol_wafer` | 4 | протокол стыковки сегментов корпуса |
| `coint_recipes:phase_change_cryocooler` | 4 | сброс тепла при зажигании шевронов |
| `coint_recipes:flux_getter_cartridge` | 4 | очистка контура от flux-примесей |
| `coint_recipes:cryo_superconductor_bus` | 4 | силовая жила без потерь |
| `coint_recipes:chevron_plasma_lens` | 4 | оптика зажигания шеврона |
| `coint_recipes:photonic_lattice` | 4 | несущая фотонная решётка корпуса |
| `coint_recipes:null_phase_conduit` | 4 | фазовый проводник через корпус |
| `coint_recipes:quantum_foam_capacitor` | 2 | буфер энергии зажигания |
| `coint_recipes:event_horizon_membrane` | 2 | внутренняя мембрана кольца |
| `coint_recipes:chevron_actuator` | 2 | механический замок сегмента |
| `coint_recipes:nano_assembler_swarm` | 2 | микросварка корпуса |
| `coint_recipes:entangled_photon_pair` | 2 | коррелированный канал адреса |
| `coint_recipes:topological_anomaly_shard` | 2 | дефект, не дающий мембране схлопнуться |
| `coint_recipes:photon_soliton` | 1 | центральный световой пакет |
| `gtocore:photonium_frame` | 4 | рама корпуса |
| `gtocore:infinity_plate` | 4 | несущая плита |
| `gtocore:eternity_plate` | 2 | долговечная плита |
| `gtocore:spacetime_plate` | 1 | пластина пространства-времени |
| `gtocore:chaos_infinity_alloy_plate` | 1 | хаос-сплав |
| `gtocore:bedrockium_plate` | 1 | структурная плита |

> Почему без `stargate_frame_segment`: сегмент — Foundry T3. Если положить его в
> корпус, корпус перестанет быть 9×9/T1-only и потребует Foundry. Сегмент
> перенесён в ключ (§3.3).

### 3.2. Контроллер звёздных врат — `coint_recipes:stargate_controller`

- **Станция:** `coint_blocks:spacetime_workbench`, 11×11, `min_size: 11`, shaped.
- **Выход:** 1.
- **Время/EUt:** нет, ручной крафт.
- **Бюджет слотов:** 72 из 121.
- **Форма:** 11×11 shaped, 72 из 121; внешнее кольцо — корпус, следующее — T2,
  внутреннее — T1/11×11, центр — MAX field generator.
- **Ограничение:** только 11×11 + T1/T2 + GTO + корпус. Ни T3, ни 13×13, ни ключ.

| Вход | Кол-во | Почему |
|---|---:|---|
| `coint_recipes:stargate_casing` | 4 | силовой каркас контроллера |
| `coint_recipes:chronon_oscillator` | 2 | такт набора |
| `coint_recipes:phase_scanner` | 2 | чтение дальней стороны горизонта |
| `coint_recipes:piezo_stepper_drive` | 2 | точная доводка шевронов |
| `coint_recipes:superfluid_heat_sink` | 1 | пассивный теплоотвод |
| `coint_recipes:grain_refiner_catalyst` | 1 | уплотнение зерна корпуса |
| `coint_recipes:casimir_vacuum_cell` | 2 | давление вакуума для удержания |
| `coint_recipes:graviton_polarizer` | 1 | направление гравитации в горло |
| `coint_recipes:dark_matter_clathrate` | 1 | клетка невидимой массы |
| `coint_recipes:horizon_field_emitter` | 2 | активное поле горизонта |
| `coint_recipes:tidal_damper` | 1 | гашение приливных градиентов |
| `coint_recipes:subspace_nav_beacon` | 1 | навигационный ответчик |
| `coint_recipes:plasma_arc_channel` | 1 | плазменный инжектор |
| `coint_recipes:containment_field_emitter` | 1 | удержание плазмы/антиматерии |
| `coint_recipes:negative_index_metamaterial` | 1 | оптика контроллера |
| `coint_recipes:handshake_protocol_wafer` | 2 | аутентификация набора |
| `coint_recipes:cryo_superconductor_bus` | 2 | питание катушек |
| `coint_recipes:address_crystal` | 1 | контрольная сумма адреса |
| `coint_recipes:entangled_photon_pair` | 1 | коррелированный канал |
| `coint_recipes:nano_assembler_swarm` | 1 | микросборка |
| `coint_recipes:chevron_plasma_lens` | 2 | резервная оптика девяти шевронов |
| `coint_recipes:photon_soliton` | 1 | импульс набора |
| `coint_recipes:topological_anomaly_shard` | 1 | стабилизация дефекта |
| `coint_recipes:chevron_actuator` | 4 | приводы шевронов |
| `coint_recipes:gate_address_matrix` | 1 | память адреса |
| `coint_recipes:dialing_core` | 1 | логика набора |
| `coint_recipes:wormhole_stabilizer` | 1 | удержание горла |
| `coint_recipes:zero_point_initiator` | 1 | поджиг нулевой точки |
| `gtocore:max_field_generator` | 4 | поля удержания |
| `gtocore:max_emitter` | 4 | эмиссия |
| `gtocore:max_sensor` | 4 | сенсорика |
| `#gtceu:circuits/max` | 4 | управление |
| `gtocore:annihilation_constrainer` | 2 | удержание аннигиляции |
| `gtocore:graviton_field_constraint_casing` | 2 | гравитационный контур |
| `gtocore:photonium_frame` | 2 | рама |
| `gtocore:infinity_plate` | 2 | плита |
| `gtocore:eternity_plate` | 2 | плита |
| `gtocore:spacetime_plate` | 2 | плита |
| `gtocore:chaos_infinity_alloy_plate` | 2 | плита |

> Почему без ключа: shaped-рецепт верстака не умеет `not_consumable`; ключ был бы
> одноразовым. Ключ — отдельный капстоун (§3.3). Если ключ обязателен, см. Q1.

### 3.3. Ключ звёздных врат — `coint_recipes:stargate_key`

- **Станция:** `coint_blocks:continuum_workbench`, 13×13, `min_size: 13`, shaped.
- **Выход:** 1.
- **Время/EUt:** нет, ручной крафт.
- **Бюджет слотов:** 36 из 169.
- **Форма:** 13×13 shaped, 36 из 169; внешнее кольцо — T3/Foundry, следующее —
  13×13, внутреннее — существующие T2, центр — `microwormhole_generator`.
- **Ограничение:** в рецепте нет Stargate-контроллера, корпуса и предмета
  контроллера Foundry. Потребляет все 7 Foundry-выходов и
  `stargate_frame_segment`, поэтому крафтится после постройки машины Foundry.

| Вход | Кол-во | Почему |
|---|---:|---|
| `coint_recipes:naked_singularity_seed` | 1 | сырой endpoint сингулярности |
| `coint_recipes:override_key` | 1 | аварийный авторитет |
| `coint_recipes:ablative_shield_tile` | 2 | защита ключа |
| `coint_recipes:stargate_frame_segment` | 1 | кость врат; T3-сегмент |
| `coint_recipes:dark_energy_condensate` | 1 | растяжение пространства |
| `coint_recipes:antimatter_plasma_torus` | 1 | аннигиляционный заряд |
| `coint_recipes:cosmic_string_filament` | 2 | струна между адресами |
| `coint_recipes:naquadah_chevron_bank` | 2 | питание девяти шевронов |
| `coint_recipes:gate_interface_port` | 2 | интерфейс управления |
| `coint_recipes:null_creep_alloy` | 2 | несущая плита |
| `coint_recipes:reactor_liner_segment` | 1 | горячая футеровка |
| `coint_recipes:dialing_core` | 1 | логика набора |
| `coint_recipes:wormhole_stabilizer` | 1 | удержание горла |
| `coint_recipes:zero_point_initiator` | 1 | поджиг |
| `coint_recipes:gate_address_matrix` | 1 | адрес |
| `gtocore:chaos_shard` | 4 | хаос-заряд |
| `gtocore:infinity_catalyst` | 1 | катализатор |
| `gtocore:eternity_catalyst` | 1 | катализатор |
| `gtocore:spacetime_catalyst` | 1 | катализатор |
| `gtocore:microwormhole_generator` | 1 | микрочервоточина |
| `gtocore:max_field_generator` | 2 | поле |
| `gtocore:max_emitter` | 2 | эмиссия |
| `gtocore:max_sensor` | 2 | сенсорика |
| `#gtceu:circuits/max` | 2 | управление |

> Ключ — терминальный предмет: он ничего не питает и не требуется контроллером.
> Это осознанный трофей за всю T3-ветку. Если нужен обязательный ключ в вратах,
> см. Q1.

### 3.4. Контроллер Stargate Foundry — `coint_recipes:stargate_foundry`

- **Станция:** `gtceu:assembly_line`, MAX EU/t.
- **Выход:** 1.
- **Время:** 72 000 тиков (1 час).
- **Bootstrap:** не требует ключ, `stargate_casing`, `stargate_controller` и ни
  одного продукта Foundry. `naked_singularity_seed` — pre-Foundry (13×13).
- **Катализатор:** `naked_singularity_seed` — `not_consumable: true` (как
  bootstrap-сид; если пак не поддерживает флаг в assembly line, расходовать).

| Вход | Кол-во | Почему |
|---|---:|---|
| `coint_recipes:stargate_foundry_casing` | 16 | корпус машины; сам крафтится в assembler без Foundry |
| `coint_recipes:chevron_actuator` | 8 | приводы шевронов Foundry |
| `coint_recipes:naked_singularity_seed` | 1 (`not_consumable`) | bootstrap-затравка сингулярности; pre-Foundry |
| `gtocore:annihilation_constrainer` | 4 | удержание аннигиляции |
| `gtocore:graviton_field_constraint_casing` | 4 | гравитационный контур |
| `gtocore:max_field_generator` | 16 | поля |
| `gtocore:max_emitter` | 16 | эмиссия |
| `gtocore:max_sensor` | 16 | сенсорика |
| `#gtceu:circuits/max` | 16 | управление |
| `gtocore:space_elevator_support` | 8 | несущие опоры |
| `gtocore:microwormhole_generator` | 2 | микрочервоточины |
| `gtocore:photonium_frame` | 16 | рама |
| `gtocore:spacetime` (fluid) | 32 000 mB | рабочее тело |
| `gtocore:chaos` (fluid) | 16 000 mB | рабочее тело |

**Почему это не круг:**

1. `stargate_foundry_casing` — assembler, входы: GTOCore + `chevron_actuator`
   (Loom T1). Ни одного Foundry-выхода.
2. `naked_singularity_seed` — 13×13, входы: T2/11×11/9×9/GTO (и T1 через
   `chronon_oscillator`). Ни одного Foundry-выхода.
3. Контроллер не использует `stargate_key`. Ключ делает Foundry-выходы, а не
   наоборот: сначала контроллер, потом T3, потом ключ.

### 3.5. Корпус Foundry и контроллеры станций

#### Корпус Foundry — `coint_recipes:stargate_foundry_casing`

- **Станция:** `gtceu:assembler`, MAX EU/t.
- **Выход:** 6.
- **Время:** 600 тиков.
- **Bootstrap:** только GTOCore + Loom T1; ни одного продукта Foundry.

| Вход | Кол-во |
|---|---:|
| `gtocore:photonium_frame` | 2 |
| `gtocore:photonium_plate` | 4 |
| `gtocore:infinity_plate` | 2 |
| `gtocore:eternity_plate` | 2 |
| `gtocore:spacetime_plate` | 1 |
| `gtocore:chaos_infinity_alloy_plate` | 1 |
| `gtocore:space_elevator_support` | 2 |
| `coint_recipes:chevron_actuator` | 1 |
| `#gtceu:circuits/max` | 2 |
| `gtocore:spacetime` (fluid) | 2 000 mB |

> `chevron_actuator` — Loom T1, не Foundry. Это единственный «COINT»-вход и он
> bootstrap-безопасен. Опционально можно добавить +2 `cryo_superconductor_bus`
> (тоже T1), но это не требуется для топологии.

#### Контроллер Loom — `coint_recipes:photonic_loom`

- **Станция:** `coint_blocks:photonic_workbench`, 9×9, `min_size: 9`.
- **Выход:** 1.
- **Bootstrap:** только GTOCore. Не использует ни один Loom-выход.
- **Текущий JSON:** `data/coint_blocks/recipes/crafting/photonic_loom.json`.

| Вход | Кол-во |
|---|---:|
| `gtocore:space_elevator_support` | 24 |
| `gtocore:infinity_catalyst` | 16 |
| `#gtceu:circuits/max` | 8 |
| `gtocore:max_emitter` | 1 |

#### Контроллер Chamber — `coint_recipes:spacetime_compression_chamber`

- **Станция:** `coint_blocks:photonic_workbench`, 9×9, `min_size: 9`.
- **Выход:** 1.
- **Bootstrap:** только GTOCore. Не использует ни один Chamber-выход.
- **Текущий JSON:** `data/coint_blocks/recipes/crafting/spacetime_compression_chamber.json`.

| Вход | Кол-во |
|---|---:|
| `gtocore:annihilation_constrainer` | 28 |
| `gtocore:eternity_catalyst` | 20 |
| `gtocore:max_sensor` | 12 |
| `gtocore:max_field_generator` | 2 |
| `gtocore:microwormhole_generator` | 1 |

> Количества взяты из текущего 9×9-паттерна; при правке паттерна их надо
> пересчитать. Важно не добавлять в эти контроллеры продукты Loom/Chamber —
> иначе bootstrap-круг.

#### Лестница верстаков

| Верстак | Где крафтится | Входы | Проверка |
|---|---|---|---|
| `coint_blocks:photonic_workbench` | ванильный 3×3 | 4× `gtocore:infinity_catalyst`, 4× `#gtceu:circuits/max`, 1× `gtocore:space_elevator_support` | только GTO |
| `coint_blocks:spacetime_workbench` | 9×9 | GTOCore catalysts/emitter/circuits + `photonic_workbench` | только GTO |
| `coint_blocks:continuum_workbench` | 11×11 | GTOCore chaos/field/sensor/casing + `spacetime_workbench` | только GTO |

---

## 4. Граф зависимостей и топологический порядок

### 4.1. Граф станций

Стрелка `A → B` означает «B требует A».

```mermaid
flowchart TD
  GTO[GTO / GTCEu base]
  W9[9x9 Photonic Workbench]
  W11[11x11 Spacetime Workbench]
  W13[13x13 Continuum Workbench]
  LOOM[Photonic Loom T1]
  CHAMBER[Spacetime Chamber T2]
  FOUNDRY[Stargate Foundry T3]
  CASING[Stargate casing]
  CONTROLLER[Stargate controller]
  KEY[Stargate key]
  FCASE[Foundry casing]
  FCTRL[Foundry controller]

  GTO --> W9
  W9 --> W11
  W9 --> LOOM
  LOOM --> CHAMBER
  CHAMBER --> W11
  W11 --> W13
  W9 --> W13
  LOOM --> W13
  CHAMBER --> W13
  W9 --> FOUNDRY
  LOOM --> FOUNDRY
  CHAMBER --> FOUNDRY
  W11 --> FOUNDRY
  FOUNDRY --> KEY
  W13 --> KEY
  W9 --> CASING
  LOOM --> CASING
  CASING --> CONTROLLER
  W9 --> CONTROLLER
  LOOM --> CONTROLLER
  CHAMBER --> CONTROLLER
  W11 --> CONTROLLER
  LOOM --> FCASE
  FCASE --> FCTRL
  W13 --> FCTRL
  LOOM --> FCTRL
  FCTRL --> FOUNDRY
```

Проверка: все стрелки идут «вперёд» по порядку
`GTO → W9 → Loom → Chamber → W11 → W13 → Key`, `Foundry → Key`,
`Casing → Controller`. Обратных стрелок нет. `W11 → Foundry` и `W9 → Foundry`
не создают цикла, потому что Foundry не питает W9/W11.

### 4.2. Граф новых предметов (только новые рёбра)

Показаны только зависимости между новыми ресурсами. Существующие 12 и GTO
опущены для читаемости; они не создают обратных рёбер.

```text
# 9x9 entry (GTO only)
phase_change_cryocooler
flux_getter_cartridge
handshake_protocol_wafer
negative_index_metamaterial

# Loom T1
photon_soliton          <- GTO
glyph_sigil             <- GTO
chevron_plasma_lens     <- GTO
cryo_superconductor_bus <- phase_change_cryocooler + flux_getter_cartridge
nano_assembler_swarm    <- negative_index_metamaterial
entangled_photon_pair   <- photon_soliton (+ photonic_lattice)
topological_anomaly_shard <- photon_soliton
address_crystal         <- glyph_sigil

# Chamber T2
casimir_vacuum_cell      <- (existing T1)
horizon_field_emitter    <- (existing T1)
tidal_damper             <- (existing T1)
subspace_nav_beacon      <- (existing T1)
plasma_arc_channel       <- phase_change_cryocooler + flux_getter_cartridge
dark_matter_clathrate    <- topological_anomaly_shard
containment_field_emitter <- cryo_superconductor_bus + flux_getter_cartridge
graviton_polarizer       <- negative_index_metamaterial (+ existing T1)

# 11x11
grain_refiner_catalyst   <- GTO
piezo_stepper_drive      <- phase_change_cryocooler + flux_getter_cartridge
superfluid_heat_sink     <- phase_change_cryocooler + flux_getter_cartridge
chronon_oscillator       <- casimir_vacuum_cell (+ spacetime_weave)
phase_scanner            <- subspace_nav_beacon (+ photonic_lattice)

# Foundry T3
antimatter_plasma_torus  <- casimir_vacuum_cell
naquadah_chevron_bank    <- chevron_plasma_lens
gate_interface_port      <- handshake_protocol_wafer
null_creep_alloy         <- grain_refiner_catalyst + flux_getter_cartridge
dark_energy_condensate   <- dark_matter_clathrate (+ spacetime_weave)
cosmic_string_filament   <- graviton_polarizer + dark_matter_clathrate
reactor_liner_segment    <- null_creep_alloy + plasma_arc_channel
                            + containment_field_emitter + flux_getter_cartridge

# 13x13
override_key             <- phase_scanner + handshake_protocol_wafer + address_crystal
ablative_shield_tile     <- cryo_superconductor_bus + containment_field_emitter
                            + grain_refiner_catalyst
naked_singularity_seed   <- dark_matter_clathrate + casimir_vacuum_cell
                            + graviton_polarizer + chronon_oscillator

# Finals
stargate_casing          <- photon_soliton + entangled_photon_pair
                            + topological_anomaly_shard + chevron_plasma_lens
                            + cryo_superconductor_bus + nano_assembler_swarm
                            + negative_index_metamaterial + handshake_protocol_wafer
                            + phase_change_cryocooler + flux_getter_cartridge
                            (+ existing T1)
stargate_key             <- naked_singularity_seed + override_key
                            + ablative_shield_tile + all 7 T3 Foundry outputs
                            + stargate_frame_segment (+ existing T2)
stargate_controller      <- stargate_casing + all 5 11x11 + all 8 T2
                            + W9 + most T1 + existing T2
stargate_foundry_controller <- naked_singularity_seed + stargate_foundry_casing
                            + chevron_actuator (+ GTO)
```

### 4.3. Топологический порядок

Существующие 12 не включены в таблицу: они образуют собственную лестницу
T1 → T2 → T3 из `COINT_RECIPES.md` и используются как входы. В таблице — 35
новых ресурсов и финалы; каждый вход идёт раньше выхода.

| # | Ресурс | Зависит от новых | Станция |
|---:|---|---|---|
| 1 | `phase_change_cryocooler` | — | W9 |
| 2 | `flux_getter_cartridge` | — | W9 |
| 3 | `handshake_protocol_wafer` | — | W9 |
| 4 | `negative_index_metamaterial` | — | W9 |
| 5 | `grain_refiner_catalyst` | — | W11 |
| 6 | `photon_soliton` | — | Loom |
| 7 | `glyph_sigil` | — | Loom |
| 8 | `chevron_plasma_lens` | — | Loom |
| 9 | `cryo_superconductor_bus` | 1, 2 | Loom |
| 10 | `nano_assembler_swarm` | 4 | Loom |
| 11 | `topological_anomaly_shard` | 6 | Loom |
| 12 | `entangled_photon_pair` | 6 | Loom |
| 13 | `address_crystal` | 7 | Loom |
| 14 | `casimir_vacuum_cell` | — (existing T1) | Chamber |
| 15 | `horizon_field_emitter` | — (existing T1) | Chamber |
| 16 | `tidal_damper` | — (existing T1) | Chamber |
| 17 | `subspace_nav_beacon` | — (existing T1) | Chamber |
| 18 | `plasma_arc_channel` | 1, 2 | Chamber |
| 19 | `dark_matter_clathrate` | 11 | Chamber |
| 20 | `containment_field_emitter` | 9, 2 | Chamber |
| 21 | `graviton_polarizer` | 4 (existing T1) | Chamber |
| 22 | `piezo_stepper_drive` | 1, 2 | W11 |
| 23 | `superfluid_heat_sink` | 1, 2 | W11 |
| 24 | `chronon_oscillator` | 14 (existing T1) | W11 |
| 25 | `phase_scanner` | 17 (existing T1) | W11 |
| 26 | `antimatter_plasma_torus` | 14 | Foundry |
| 27 | `naquadah_chevron_bank` | 8 | Foundry |
| 28 | `gate_interface_port` | 3 | Foundry |
| 29 | `null_creep_alloy` | 5, 2 | Foundry |
| 30 | `dark_energy_condensate` | 19 (existing T1) | Foundry |
| 31 | `cosmic_string_filament` | 21, 19 | Foundry |
| 32 | `reactor_liner_segment` | 29, 18, 20, 2 | Foundry |
| 33 | `override_key` | 25, 3, 13 | W13 |
| 34 | `ablative_shield_tile` | 9, 20, 5 | W13 |
| 35 | `naked_singularity_seed` | 19, 14, 21, 24 | W13 |

Финалы идут после:

| # | Предмет | Зависит от | Станция |
|---:|---|---|---|
| 36 | `stargate_frame_segment` | существующие T1/T2 + GTO | Foundry |
| 37 | `stargate_casing` | 1–4, 6, 8–12 + existing T1 | W9 |
| 38 | `stargate_key` | 26–32, 33–35, 36 + existing T2 | W13 |
| 39 | `stargate_controller` | 37, 3–6, 8–25 + existing T2 | W11 |
| 40 | `stargate_foundry_casing` | Loom T1 + GTO | assembler |
| 41 | `stargate_foundry_controller` | 40, 35, Loom T1 + GTO | assembly line |

> Это **item-level** порядок. Контроллер Foundry (41) — машина, а не предметный
> вход T3-рецептов, поэтому в таблице он стоит после 26–32. В практическом
> порядке он должен быть построен до T3 (см. §4.5).

### 4.4. Проверка на циклы

1. **T2 не требует T3.** Все 8 Chamber-рецептов используют только новые T1,
   W9, существующие T1 и GTO. Ни один не использует Foundry-выход.
2. **T1 не требует T2/T3.** Все 8 Loom-рецептов используют только GTO, W9,
   новые T1 и существующие T1. `cryo_superconductor_bus` и
   `nano_assembler_swarm` смотрят в 9×9, но 9×9 — чистый GTO-вход.
3. **Контроллер Foundry не требует Foundry.** Его входы: `stargate_foundry_casing`
   (assembler, без Foundry), `chevron_actuator` (Loom T1), `naked_singularity_seed`
   (W13, без Foundry) и GTOCore. Ни ключа, ни T3.
4. **Ключ не требует контроллер.** В ключе нет `stargate_controller`,
   `stargate_casing`, `stargate_foundry`; есть только T3-выходы, 13×13 и T2.
5. **Контроллер врат не требует ключ/T3.** В 11×11-контроллере нет `stargate_key`,
   нет 13×13 и нет Foundry-выходов.
6. **Граф станций ацикличен.** Порядок: W9 → Loom → Chamber → W11 → W13;
   контроллер Foundry — после W13 (`naked_singularity_seed`) и после
   W9/Loom/Chamber/W11; T3-рецепты — после контроллера; Key — после Foundry и
   W13; Casing — после W9/Loom; Controller — после Casing/W9/Loom/Chamber/W11.
7. **Топологический порядок §4.3** доказывает ацикличность item-графа: все
   зависимости имеют меньший номер.

### 4.5. Практический порядок сборки

1. GTO-база.
2. `photonic_workbench` (ванильный 3×3).
3. W9-ресурсы: `phase_change_cryocooler`, `flux_getter_cartridge`,
   `handshake_protocol_wafer`, `negative_index_metamaterial`.
4. Loom: контроллер (9×9, GTOCore) + корпус (assembler, GTOCore).
5. Loom T1: `photon_soliton`, `glyph_sigil`, `chevron_plasma_lens`,
   `cryo_superconductor_bus`, `nano_assembler_swarm`, `topological_anomaly_shard`,
   `entangled_photon_pair`, `address_crystal`.
6. `stargate_casing` (9×9) — можно собрать сразу после Loom.
7. `spacetime_workbench` (9×9, GTOCore).
8. Chamber: контроллер (9×9, GTOCore) + корпус (assembler, GTOCore).
9. Chamber T2: все 8.
10. W11-ресурсы: `grain_refiner_catalyst`, `piezo_stepper_drive`,
    `superfluid_heat_sink`, `chronon_oscillator`, `phase_scanner`.
    > После шага 10 `stargate_controller` уже можно собрать: он не требует
    > Foundry, ключ или 13×13. Шаги 11–15 — отдельная ветка ключа/Foundry.
11. `continuum_workbench` (11×11, GTOCore).
12. W13-ресурсы: `override_key`, `ablative_shield_tile`,
    `naked_singularity_seed`.
13. Foundry: корпус (assembler) + контроллер (assembly line, bootstrap).
14. Foundry T3: все 7 + `stargate_frame_segment`.
15. `stargate_key` (13×13) — капстоун.
16. `stargate_controller` (11×11) — финальная цель.

---

## 5. Таблица покрытия 35 ресурсов

Столбец «Вход в» перечисляет рецепты, где ресурс потребляется. «Путь» — куда
в итоге ведёт цепочка.

| # | Ресурс | Выход | Вход в | Путь к цели |
|---:|---|---|---|---|
| 1 | `photon_soliton` | L1 | L2, L3, Casing, Controller | casing/controller |
| 2 | `entangled_photon_pair` | L2 | Casing, Controller | casing/controller |
| 3 | `topological_anomaly_shard` | L3 | C3, Casing, Controller | casing/controller/key |
| 4 | `chevron_plasma_lens` | L4 | F4, Casing, Controller | casing/controller/key |
| 5 | `address_crystal` | L5 | W13-2, Controller | controller/key |
| 6 | `glyph_sigil` | L6 | L5 | controller/key (через address_crystal) |
| 7 | `cryo_superconductor_bus` | L7 | C8, W13-3, Casing, Controller | casing/controller/key |
| 8 | `nano_assembler_swarm` | L8 | Casing, Controller | casing/controller |
| 9 | `casimir_vacuum_cell` | C1 | W11-4, F2, W13-1, Controller | controller/key |
| 10 | `graviton_polarizer` | C2 | F3, W13-1, Controller | controller/key |
| 11 | `dark_matter_clathrate` | C3 | F1, F3, W13-1, Controller | controller/key |
| 12 | `horizon_field_emitter` | C4 | Controller | controller |
| 13 | `tidal_damper` | C5 | Controller | controller |
| 14 | `subspace_nav_beacon` | C6 | W11-5, Controller | controller/key |
| 15 | `plasma_arc_channel` | C7 | F7, Controller | controller/key |
| 16 | `containment_field_emitter` | C8 | F7, W13-3, Controller | controller/key |
| 17 | `dark_energy_condensate` | F1 | Key | key |
| 18 | `antimatter_plasma_torus` | F2 | Key | key |
| 19 | `cosmic_string_filament` | F3 | Key | key |
| 20 | `naquadah_chevron_bank` | F4 | Key | key |
| 21 | `gate_interface_port` | F5 | Key | key |
| 22 | `null_creep_alloy` | F6 | F7, Key | key |
| 23 | `reactor_liner_segment` | F7 | Key | key |
| 24 | `negative_index_metamaterial` | W9-1 | L8, C2, Casing, Controller | casing/controller/key |
| 25 | `handshake_protocol_wafer` | W9-2 | F5, W13-2, Casing, Controller | casing/controller/key |
| 26 | `phase_change_cryocooler` | W9-3 | L7, C7, W11-2, W11-3, Casing | casing/controller/key |
| 27 | `flux_getter_cartridge` | W9-4 | L7, C7, C8, F6, F7, W11-2, W11-3, Casing | casing/controller/key |
| 28 | `chronon_oscillator` | W11-4 | W13-1, Controller | controller/key |
| 29 | `phase_scanner` | W11-5 | W13-2, Controller | controller/key |
| 30 | `grain_refiner_catalyst` | W11-1 | F6, W13-3, Controller | controller/key |
| 31 | `piezo_stepper_drive` | W11-2 | Controller | controller |
| 32 | `superfluid_heat_sink` | W11-3 | Controller | controller |
| 33 | `naked_singularity_seed` | W13-1 | Key, Foundry controller | key/bootstrap |
| 34 | `override_key` | W13-2 | Key | key |
| 35 | `ablative_shield_tile` | W13-3 | Key | key |

**Итог:** 35/35 имеют выход и вход. Ни одного «мёртвого» ресурса.
`dhd_console` не используется.

---

## 6. TODO(verify) по ID

Все ID ниже не подтверждены в репозитории; проверить в EMI/редакторе.

| ID | Где используется | Что проверить |
|---|---|---|
| `gtocore:photonium_bolt` | L4, L6 | существует ли bolt, а не только plate/foil |
| `gtocore:photon_carrying_wafer` | L1 | точное имя wafer |
| `gtocore:infinity_foil` | L1, L7, C4, F5, W9-1, W11-3, W13-2, W13-3 | foil vs plate |
| `gtocore:infinity_singularity` | C3, W9-1, W13-1 | точное имя сингулярности |
| `gtocore:bedrockium_plate` | F6, F7, W13-3 | plate существует? |
| `gtocore:bedrockium_dust` | L3, C3, W11-1 | dust существует? |
| `gtceu:naquadah_alloy_plate` | L6, L7, F4, F5, W11-5, W13-2 | plate/rod/ring/foil/dust — точные суффиксы |
| `gtceu:naquadah_alloy_rod` | L8, C6, F4, W11-2 | то же |
| `gtceu:naquadah_alloy_ring` | L4 | то же |
| `gtceu:naquadah_alloy_foil` | L6, W9-2 | то же |
| `gtceu:naquadah_alloy_dust` | L5 | то же |
| `gtceu:tritanium_spring` | C5 | spring существует? |
| `gtceu:tritanium_gear` | W11-2 | gear существует? |
| `gtceu:tungsten_carbide_plate` | C7, F6 | OK по pricecalc, но проверить pack |
| `gtceu:tungsten_carbide_dust` | W11-1 | OK по pricecalc, но проверить pack |
| `gtceu:cupronickel_coil` | W9-3, W11-3 | coil vs coil_block |
| `gtceu:ev_electric_pump` | W9-3 | `gtceu:electric_pump` (EV) vs `gtceu:ev_electric_pump` |
| `gtceu:fine_naquadah_alloy_wire` | W11-2 | точный размер провода |
| `gtceu:steel_plate` | W9-3, W9-4 | common, но проверить |
| `gtceu:small_fluid_pipe` | W9-3, W9-4, W11-3 | common, но проверить |
| `gtceu:soldering_alloy` (fluid) | L7 | fluid ID |
| `gtocore:spacetime` (fluid) | L1–L6, L8, C1–C8, F1–F7; Foundry casing/controller | fluid ID; уже используется в JSON |
| `gtocore:chaos` (fluid) | F1, F6, Foundry controller | fluid ID; если Chaos — только шарды, заменить на `gtocore:chaos_shard` (×4 за 1000 mB) |
| `coint_recipes:stargate_casing` | Casing | в docs встречается `coint_blocks:stargate_casing`; реестр — `coint_recipes` |
| `coint_recipes:stargate_controller` | Controller | в docs встречается `coint_blocks:stargate_controller`; реестр — `coint_recipes` |

Дополнительно проверить, нет ли в GTOCore готовых предметов с именами
`metamaterial`, `singularity`, `dark_matter`, `antimatter`, чтобы новые
`negative_index_metamaterial`/`naked_singularity_seed`/`dark_matter_clathrate`/
`antimatter_plasma_torus` не дублировали существующие визуально и по смыслу.

---

## 7. QUESTIONS

1. **Ключ и контроллер.** Workbench shaped-рецепт не умеет `not_consumable`.
   Канонический 11×11-контроллер сделан **без ключа**, ключ — отдельный капстоун.
   Если ключ обязан быть обязательным катализатором врат, выбираем:
   (a) контроллер в GT assembler/assembly line с `not_consumable: true`;
   (b) ключ расходуется в 11×11;
   (c) кастомный remainder/катализаторный слот в верстаке.
   Что выбираем?

2. **Bootstrap Foundry.** В `docs/recipes/stargate.json` контроллер Foundry
   требует `stargate_key` (`not_consumable`). Это старый круг: ключ делает
   Foundry, а Foundry-контроллер требует ключ. В этом документе `stargate_key`
   убран из рецепта контроллера Foundry, вместо него —
   `naked_singularity_seed` (pre-Foundry). Подтвердить, что это заменяет
   старый рецепт.

3. **`stargate_frame_segment`.** В старых документах сегмент входит в корпус.
   Здесь он перенесён в ключ, чтобы корпус остался 9×9/T1-only. Подтвердить.

4. **Существующие 12 промежуточных.** Оставляем их без новых входов (D4) или
   принимаем опциональные EXPANSION-добавки из §2.7? Если принимаем — это
   второй проход, он не влияет на 35/35. `stargate_key` уже пересобран в §3.3,
   это отдельное исключение.

5. **Независимость верстаков.** `SYNTHESIS_HORIZON.md` говорит, что верстаки
   не используют `coint_recipes:*`. Здесь W9 остаётся GTO-only, но W11
   использует W9/T2 (`chronon` → `casimir`, `phase_scanner` → `beacon`),
   W13 использует W11/Loom/T2, а Loom использует W9 (`negative_index` →
   `nano_assembler_swarm`). Это осознанно: иначе у T1/T2 не будет стоков.
   Подтвердить или перенести эти ресурсы на мультиблоки.

6. **T1 → 9×9 и отступления от expansion-документов.** `cryo_superconductor_bus`
   и `nano_assembler_swarm` (T1) требуют 9×9-ресурсы. 9×9 — чистый GTO-вход,
   поэтому циклов нет. Но если T1 обязан быть строго «GTO + T1», заменить эти
   входы на GTO-аналоги. Отдельно: `negative_index` здесь GTO-only, а
   `nano_assembler_swarm` использует `negative_index`, а не
   `grain_refiner_catalyst` (11×11), — это отличие от
   `resource_expansion_exotic.md`/`resource_expansion_industry.md`, сделанное
   ради ацикличности station-графа (см. D7). Если важнее лор — вернуть старые
   входы и принять station-level 2-cycle.

7. **`gtceu:ev_electric_pump`.** В `resource_expansion_industry.md` указан
   `gtceu:electric_pump` (EV). В GTCEu это, скорее всего, `gtceu:ev_electric_pump`.
   Подтвердить ID; если это блок-машина, заменить на компонентный предмет.

8. **Жидкости в верстаках.** Корпус/контроллер/ключ — workbench-рецепты, поэтому
   в них нет `gtocore:spacetime`/`chaos`. Если нужны жидкости, эти рецепты надо
   делать GT-рецептами (assembler/assembly line) или добавлять контейнеры.
   Подтвердить, что item-only — ок.

9. **Ключ как трофей.** Если ключ не требуется контроллером, T3-ветка Foundry
   становится необязательной для врат. Это приемлемо? Если нет — см. Q1.

10. **`naked_singularity_seed` в Foundry-контроллере.** Мы используем его как
    `not_consumable` bootstrap-катализатор. Если assembly line не поддерживает
    флаг для этого рецепта, расходовать сид (тогда нужно два: один в контроллер,
    один в ключ). Подтвердить.

11. **ID корпуса/контроллера.** В документах встречаются и `coint_recipes:stargate_casing`,
    и `coint_blocks:stargate_casing`. Реестр (`StargateRegistry`) регистрирует
    в `coint_recipes`. Подтвердить канонические ID и поправить docs.

12. **DHD.** `dhd_console` исключён. DHD-соседние ресурсы (`address_crystal`,
    `handshake_protocol_wafer`, `phase_scanner`) используются в других цепочках.
    Подтвердить, что DHD не нужен ни в одном финале.

13. **Количества.** 19 корпусов врат (15 в структуре + 4 в контроллере),
    выход корпуса ×4 → 5 крафтов. Foundry-корпус: 53 в структуре + 16 в
    контроллере = 69, выход 6 → 12 крафтов. Контроллер 72/121 слота,
    ключ 36/169. Устраивает такой бюджет или крутим выходы/количества?

14. **Assembler vs assembly line.** Foundry-контроллер сделан в `gtceu:assembly_line`.
    Если в паке assembly line слишком поздний/неудобный, можно `gtceu:assembler`
    с теми же входами и 72 000 тиков. Подтвердить.

---

## 8. Итог

- 35 новых ресурсов: 8 Loom T1, 8 Chamber T2, 7 Foundry T3, 4 W9, 5 W11, 3 W13.
- 35/35 — выход и вход; мёртвых ресурсов нет.
- 0 item-level циклов; граф станций ацикличен.
- Корпус — 9×9/T1/GTO; контроллер — 11×11/T1-T2/GTO; ключ — 13×13/T3/T2;
  Foundry-контроллер — assembly line, bootstrap без ключа и T3.
- `dhd_console` не используется.

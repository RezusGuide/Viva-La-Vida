# Viva Core — правила для сессий Claude Code

Мод Viva Core для сборки Minecraft «Viva La Vida». Ставится каждому игроку и на сервер.
Репозиторий: https://github.com/RezusGuide/Viva-La-Vida (локально `C:\dev\viva-core` — с задачи 20; старая копия в
OneDrive больше не рабочая). Рядом в OneDrive остались `C:\Users\batyr\OneDrive\Документы\Minecraft Projects\Viva La Vida\Borya Fork` (форк кота) и
`C:\Users\batyr\OneDrive\Документы\Minecraft Projects\Viva La Vida\vlv-models` (исходники моделей агента).

## Команда
Агентов четверо. Роль — **по папке**: `C:\dev\viva-core` — **Кодер** (`docs/roles/coder.md`), `C:\dev\viva-design` — геймдизайнер
(`docs/roles/designer.md`), `C:\dev\viva-writing` — писатель (`docs/roles/writer.md`), `C:\dev\viva-village` — агент деревни
(`docs/roles/village.md`). Читать свою роль и свои входящие; порядок обмена — `docs/team/README.md`. Ниже — для кодера.
- **Начало сессии:** `git pull origin main` → `docs/roles/coder.md` → новые записи `docs/team/log.md` → `docs/team/inbox/coder.md` → заметка 18.
- **Конец сессии:** `./gradlew checkLang build runServer runGameTestServer` → запись в `log.md` → входящие (сделанное отметить, задачи другим) →
  `git pull`, слить → push. Красное — не пушить, записать в отчёт и `inbox/thinker.md`.
- **Тексты** для игроков ведёт агент-писатель (заметка 22). Новые ключи lang ru/en — с честным черновиком, и каждый новый или изменённый ключ —
  строкой в `docs/team/inbox/writer.md` (ключ, где показывается, кто говорит, на какой стадии, что должно сообщить). Готовые тексты писателя не
  переписывать; нужно изменить ключ по смыслу — задача туда же, а не правка.
- **Знания и баланс** — зона геймдизайнера: новые знания, стадии, числа испытаний — задачей в `docs/team/inbox/designer.md`.
- Перед правкой lang и данных знаний — `git pull`: другие сливают свои ветки в main.

## Окружение
- Minecraft 1.21.1, NeoForge 21.1.264, Java 21, ModDevGradle (шаблон NeoForge MDK 1.21.1).
- mod id `vivacore`, пакет `dev.rezus.vivacore`.
- В сборке: Create 6.0.10, Create Aeronautics 1.3.2, Sable 2.0.6, GeckoLib 4.9.3, Jade 15.10.6, Curios 9.5.1.
- Create в dev: `com.simibubi.create:create-1.21.1:6.0.10-280:slim` (сборка 280 = git ac0c444, тот же коммит, что jar в инстансе),
  Ponder 1.0.82+mc1.21.1, Flywheel 1.0.6, Registrate MC1.21-1.3.0+67. Версии — в `gradle.properties`.
- Create: Chromeware 1.5.1 (с 22.12; задача 16; мост работает и с 1.4.3, 1.3.0) — **необязательная** зависимость, подключена только
  рефлексией (`compat/ChromewareBridge`):
  build не требует jar Chromeware. Jar для изучения и тестов совместимости можно держать в корне (в git не кладём:
  All Rights Reserved; `/*.jar` в .gitignore) и временно класть в `run/mods`.
- GeckoLib 4.9.3: `software.bernie.geckolib:geckolib-neoforge-1.21.1:4.9.3` с
  `https://dl.cloudsmith.io/public/geckolib3/geckolib/maven/` (sha1 совпадает с jar инстанса).
- Инстансы Prism: `C:\Users\batyr\AppData\Roaming\PrismLauncher\instances\`. Основной — «Viva La Vida» (`minecraft\mods`
  клиента, `сервер` — серверная сборка, `убрано` — вынутые jar и конфиги); старый «Viva La Vida» не трогать.
  Jar для сборки ищутся в корне проекта, потом в `gradle.properties: viva_instance_mods` (= моды «Viva La Vida»).
  Если зависимости нет на maven — бери jar оттуда (`compileOnly` / `localRuntime`), не качай с непонятных сайтов.
- Хранилище Obsidian (заметки о сборке): `C:\Users\batyr\OneDrive\Документы\Obsidian\Viva La Vida` — **только читать, ничего не менять**.
  Главные: «06 Viva Core», «03 Этап 1 — Земля», «07 Книга знаний», «16 Враги-армия», «17 Три стороны конфликта», «09 Тесты».

## Команды Gradle
- `./gradlew build` — сборка.
- `./gradlew runServer` — dev-сервер (Create + Viva Core), мир в `run/world`. EULA в dev не спрашивается.
  Консоль сервера читает stdin: можно вводить команды (`viva home list`, `stop`) прямо в терминале,
  или подать их через pipe — так проверялись команды в задаче 1.
- `./gradlew runGameTestServer` — все GameTest с namespace `vivacore`, сервер выходит с ошибкой, если тест упал.
  GameTestServer быстрый (~40 с), но у него нет usercache — тесты не должны на него полагаться.
- Проверка совместимости с модами сборки: временно положить их jar в `run/mods` (папка в .gitignore),
  прогнать runGameTestServer / runServer, потом убрать. Так в задаче 2 проверено, что миксины колёс уживаются
  с Create Deep Seas (create_submarine 3.3.0), Sable 2.0.6 и Aeronautics 1.3.2. Внимание: моды с измерениями
  оставляют их в `run/world` — потом будет безвредная ERROR про неизвестное измерение.
- `./gradlew runClient` — dev-клиент.
- `./gradlew runClient -PvivaQuickPlay=<мир>` — клиент сам заходит в мир из `run/saves/<мир>` и включает
  `client/DevScreenshots`: 5 скриншотов в `run/screenshots/vivacore-dev-N.png`, потом клиент закрывается.
  Так агент смотрит модели в игре без ручного управления (картинки читаются инструментом Read). После 60 тиков хук
  держит поворот камеры (окно клиента ловит мышь пользователя). `-PvivaDevScreen=code_terminal` — последний кадр
  с открытым экраном терминала. `-PvivaDevAction=wave` — волна у игрока на тике 130; `-PvivaDevAction=profile` —
  средний MSPT встроенного сервера в лог (профиль встроенного сервера при этом не пишется — для разбивки нагрузки
  используй dedicated-сервер и `/perf start` из консоли: отчёт в `run/debug/profiling/*.zip`). Сцену ставит датапак
  мира (`run/saves/<мир>/datapacks/...`, функция в теге `minecraft:tick`). Свежий мир: временно `level-name` в
  `run/server.properties` → runServer → stop → перенести папку мира в `run/saves`.

## Структура
- `VivaCore` — точка входа; `VivaConfig` — серверный конфиг; `command/VivaCommands` — корень `/viva`.
- Модули (пакеты, в каждом `package-info.java` со ссылкой на заметку): `knowledge`, `home`, `army`, `zones`,
  `protection`, `wheels`, `zhiva`, `planets`.
- Lang: `src/main/resources/assets/vivacore/lang/{en_us,ru_ru}.json`.
- GameTest: в main-исходниках, `@GameTestHolder("vivacore")`, шаблоны `vivacore:empty`
  (`data/vivacore/structure/empty.nbt`, 1×1×1 воздух) и `vivacore:wheels` (12×8×14 воздух).
  Вода для колёс в тестах — пузырьковые столбы над песком душ (Create считает их потоком).
- Тесты 31 (`structures/SiteGameTests`), 32 (`zones/ZoneGameTests`), 34 (`protection/ProtectionGameTests`):
  каждый тест — в своей пачке, общее состояние построек/стадии/флагов сбрасывают в конце (`Structures.resetForTests`).
  Постройки в тестах ставятся далеко (x 30 000+), чтобы не задеть площадки других тестов.
- Тесты по «09 Тесты»: 35 — дома (`home/HomeGameTests`), 17 — лимит водяных колёс (`wheels/WheelGameTests`; с 19.12 по умолчанию выключен),
  36 — твист с имплантом Живы и 33 (любая из 7 оптик Kiroshi) — `zhiva/ZhivaGameTests`, 24 (первый шаг армии:
  дрон-разведчик) — `army/ArmyGameTests`. Тест 7 (баланс Chromeware) — разведка в `docs/chromeware-balance.md`.
- Армия (`army/`, тесты 24 и 27): 13 машин в `MachineType` (данные моделей и значения по умолчанию; баланс — конфиг
  `army.<id>.*`), основа `OrionMachine` (наземные), `FlyingMachine` (летающие), `ScoutDrone` (поднимает тревогу).
  Регистрация — `ArmyEntities`, рендереры — `client/MachineRenderer` (+ `Swarm`: одна сущность, N моделек — клиентский
  конфиг `army.swarmUnits`). Тревога участков — `Alarm`/`AlarmData`, волны и лимиты — `Waves`, выключатели и события —
  `Army` (армия активна = `army.enabled` и программа ОРИОНа не отменена). Дроп — `data/vivacore/loot_table/entities/`.
  Модели — `assets/vivacore/{geo,animations,textures}/entity/<id>*`, исходники — `art/models/<id>.bbmodel`.
  Цели машин добавляются в конструкторе `OrionMachine`, а не в `registerGoals` (тот вызывается до присвоения полей).
- Оружие (задача 7): `MachineCombat` (очереди, лазер снайпера, ракеты, аура роя), снаряд `OrionProjectile`
  (BULLET / PIERCING / SHELL / ROCKET, спрайты агента моделей), частицы `ArmyParticles` (вспышка, искры, обломки).
  Позиции стволов — данные в `MachineType.muzzles()` (pivot костей muzzle* из .geo.json; на сервере моделей нет).
  Числа — `army.<id>.*` (+ ракеты, щит, лазер, аура). Свои своих не бьют (`Factions.sameSide`).
- Размер машин (задача 11): масштаб модели и стволов `army.<id>.scale` (танк 2, вертолёт 2,6, мех 1,45), хитбокс
  `army.<id>.hitboxWidth / hitboxHeight` — через `OrionMachine.getDefaultDimensions` (размер типа сущности задан до
  загрузки конфига). Танк и мех (`drivesDirect`): если путь к цели не строится — едут напрямую
  (`army.combat.directDriveTicks`) и при включённом vivaArmyGriefing ломают перед собой листву, траву, цветы, саженцы,
  снег (`breakSoftBlocksAhead`, через LivingDestroyBlockEvent); высота шага 1. В волнах тяжёлым нужен блок свободного
  места вокруг хитбокса.
- Отмена программы ОРИОНа (задача 11): незаражённые машины не «спят», а отключаются в течение
  `army.combat.shutdownSeconds` (анимация death, без дропа и опыта); заражённые остаются.
  Машина, вызванная яйцом / командой / раздатчиком уже ПОСЛЕ отмены, не отключается (`keepAfterCancel`, в NBT).
- Поведение армии (`ArmyBehaviorGameTests`, тесты 24 и 26): цель берут все машины, и безоружные дроны тоже — заметивший
  показывает врага своим (`army.combat.alertRange`); ударившего атакуют, даже если его нет в списках
  (`army.combat.grudgeTicks`). Взрывы своих ракет не ранят стрелка и союзников.
- Вертолёт — `AttackHelicopter`: свой полёт без навигации (высота, круг, заходы) — `army.helicopter.flight.*`.
  Дальности берутся как max(старый ключ, flight.*): у игроков в сохранённом конфиге остаются старые значения, новые
  значения по умолчанию существующих ключей до них не доходят. GameTest полёта: `skyAccess = true` (иначе барьерный
  потолок) и forced-чанки вокруг. Сцена: `-PvivaDevAction=helicopter`.
- Вспышка выстрела — полуразмер `army.muzzleFlashSize` (клиент, 0.15); вспышки, трассеры и снаряды ближе
  `army.hideNearCamera` (1.5) к камере не рисуются — задача 11: «огромная жёлтая фигура перед камерой» у Батыра —
  скорее всего вспышка (квадрат 0,7 блока) или снаряд у самого лица; в dev точно не воспроизведена.
- Дверь ОРИОНа: створка сдвигается целиком (translate), не сжимается; открытая — в двух блоках над проёмом.
- Экономия в бою (задача 9, тест 38): пули (очереди, пулемёт вертолёта, снайпер) — мгновенный выстрел `Hitscan`
  без сущности: поиск сущности на всём луче, потом блоки только до неё; клиенту — один пакет `ArmyNetwork.Tracer`
  («из A в B», только игрокам ближе `army.combat.tracerSendRange`), клиент (`client/Tracers`) рисует черту, вспышку
  и искры (скорость/длина/толщина — клиентский конфиг `army.tracer*`). Сущностями остаются ракеты, снаряд танка и
  сквозной снаряд тяжёлых; лимиты `ArmyLimits`: снарядов-сущностей на участок `army.combat.maxProjectilesPerSector`
  (сверх — выстрел пропускается), взрывов за тик `army.combat.maxExplosionsPerTick` (сверх — только урон рядом, без
  блоков). `army.combat.hitscanBullets = false` — пули снова сущности (для сравнения нагрузки).
  Блоки — общая трассировка `ShotTrace` (Sable, pierceable / blast_proof). Замер: `/viva devbench combat <прогрев>
  <замер> [групп]` (только dev, `army/CombatBench`): группа = 4 неуязвимых разбойника + 20 машин, как в задаче 7;
  `Hitscan.STATS` — время мгновенных выстрелов и тиков снарядов. Главная цена боя — взрывы (~3 мс на взрыв).
- Правило игры `vivaArmyGriefing` (`ArmyRules`): вкл — взрывы ванильные (`ExplosionInteraction.TNT`, проходят через
  `ExplosionEvent.Detonate` — приват OPAC их фильтрует); выкл — танк и ракеты вертолёта стреляют сквозными (тег
  `vivacore:pierceable`, стоп на `vivacore:blast_proof`), и такие машины выбирают цели за лёгкой стеной.
- Трассировка снарядов — через `level.clip`, а не `BlockGetter.traverseBlocks`: `clip` подменяет Sable, и снаряд
  видит блоки кораблей. Точка попадания в блок корабля приходит в координатах участка корабля (plot) — `ShotTrace`
  сразу переводит её в мир через `compat/SableCompat` (рефлексия:
  `dev.ryanhcode.sable.companion.SableCompanion.INSTANCE.projectOutOfSubLevel(Level, Vec3)` — так делает сам Sable в
  своём миксине взрывов); `getBlockPos()` остаётся позицией в участке (по ней читается блок). Взрывы Sable переносит в
  мир сам (миксин `ServerLevel.explode`). До задачи 9 искры падали в участок, а поиск сущностей шёл по лучу до точки
  участка (тысячи блоков).
- Три стороны (`Factions`): списки целей — `army.targets.orion` / `army.targets.infected`. Мобы Spore — по пространству
  имён `spore`. Захват заражением: машину убил моб Spore или заражённая → с шансом `army.infection.convertChance`
  встаёт заражённая версия (`MachineType.infectedVariant`).
- Волны — на участок (`Waves.tickAll`/`tickSector`), место — по тегу `vivacore:wave_spawn_ground`; под землёй
  (карта высот выше игрока) — только `fitsCave()` машины на его высоте ±8.
- Цели Mob оценивает только в тики с чётным `(tickCount + id)` — периодические проверки в `canUse` делать с учётом id.
- GameTest с машинами — каждый в своей пачке (batch): машины воюют между собой, а тесты одной пачки стоят рядом.
  Тест Sable (`SableHitGameTests`, необязательный) работает, только если Sable лежит в `run/mods`. Платформа
  `/sable spawn platform 5` — это 11×11; корабль падает, ложится на пол наклонно и «утопает» в нём до блока, а в
  плоском мире GameTest иногда проваливается сквозь пол (3 из 8 прогонов) — прицел строится от доски палубы (её позиция
  в участке → мир), выстрелы — сверху вниз, если корабль не лежит на полу, проверки палубы пропускаются (WARN в лог).
  `SableCompanion.getVelocity` ждёт точку в участке корабля, не в мире.
  Таран (`protection/SableRamGameTests`, необязательный): по коду Sable 2.0.6 ломает только блоки со свойством
  `sable:fragile` (тег `#sable:fragile`: листва, бамбук, арбуз, тыква, кактус, лёд, лилия) —
  `FragileBlockCallback.onHit` → `ServerLevel.destroyBlock`, без событий; блоки-взрывчатка взрываются через обычный
  взрыв (его фильтрует защита). В шаблонах построек хрупких блоков нет; закрыть хрупкую местность в отступе можно только
  миксином во внутренний класс Sable — не сделано.
  Модели плагина смотрят в −Z (так же, как сущности в игре — проверено скриншотами), правая сторона модели +X;
  имена костей left/right в моделях могут быть перепутаны — в коде к костям по именам не обращаться.
- Тестовый игрок в GameTest: **не** `makeMockServerPlayerInLevel` — Create шлёт игроку в мире свои пакеты, фальшивое
  соединение их не принимает, сервер падает. Бери `gametest/TestPlayers.player(h, rel)`: ServerPlayer вне мира с «глухим»
  соединением. `ServerPlayer.moveTo` без соединения падает — используй `setPos`.
- ОРИОН (`orion/`): блоки обломков корабля и лаборатории (`orion/block/OrionBlocks`), дверь с латунным замком
  (`OrionDoorBlock`: свой BlockSetType «не открывается рукой», редстоун игнорируется; створка уезжает вверх/вниз —
  рисует `client/OrionDoorRenderer` через блок-сущность нижней половины), терминал кода (`CodeTerminalBlock`,
  экран `client/CodeTerminalScreen`, пакеты `orion/net`), флаг мира «программа отменена» (`OrionData`,
  `Orion.isProgramCancelled(server)`), записка с кодом (attachment `vivacore:orion_note_given`), детали армии
  (`OrionItems`). Тест 34 (часть) — `orion/OrionGameTests`. Исходники моделей блоков — `art/blocks/`.
- Формы блоков (хитбоксы) — по моделям, для facing=north, поворот как у blockstate (`FacingShapedBlock.rotateClockwise`).
  Двухблочные блоки (капсула) — как дверь: половины lower/upper, лут только из нижней.
- Свечение моделей по маскам агента моделей (`*_glowmask.png`, прозрачный фон):
  блоки — копии элементов с текстурой маски, на 0.01 px больше, с `"neoforge_data": {"block_light": 15, "sky_light": 15}`
  и `render_type: cutout` (в 1.21.1 работает: NeoForge парсит neoforge_data у элементов);
  предметы — `"loader": "neoforge:item_layers"`, слой 1 = маска, `neoforge_data.layers.1` = 15/15.
  Генератор, которым это делалось в задаче 5, лежал в `run/tmp-task5/make_resources.py` (не в git).
- Постройки (`structures/`, тест 31): `SiteType` (crash / lab / nexus → имя .nbt), `SitePlanner` (угол из сида,
  противоположные точки, поиск суши по шуму биомов генератора — без генерации чанков), `Structures` (размещение по
  меткам, кеш для зон и защиты, `position(server, type)` для квестов), `SiteData` (SavedData: план, коробки, ядра,
  «Нексус уничтожен»), команды `SiteCommands`. Шаблоны-черновики собирает `StructureGenerator`
  (`/viva sites build <crash|lab|nexus>` — только в dev, пишет в `src/main/resources/data/vivacore/structure/`;
  из консоли с pipe — команда приходит без мира, генератор берёт overworld). Код размещения знает только имя файла
  и метки (structure_block, режим DATA, поле metadata): `vivacore:ground` (уровень земли), `core`, `player_spawn`,
  `guardian`, `guard`. Метки в мир не ставятся (BlockIgnoreProcessor). После шаблона — столбы фундамента до земли
  (`foundationMaxDepth`; у земли 3 блока — то, что под ней: земля под травой, песчаник под песком; выше — камень
  местности), расчистка нависающего грунта сверху (`clearAboveDepth`) и сведение краёв (`blendEdges`: полоса
  `edgeBlend` снаружи — smoothstep к местности, склон ≤ `edgeSlope` на блок, неровность ±1; уровень у края — верх
  природной земли ближайшего столбца коробки, у стен лаборатории — уровень земли постройки; кайма `edgeInner` внутри —
  только природная земля). У Нексуса и отсека края шаблона — structure_void: там остаётся местность.
  Поиск места (задача 9): суша по сетке `landGridStep` на всей площади (половина большей стороны шаблона +
  `landMargin`) и не островок — связная суша ≥ площадь × `islandFactor` (заливка по сетке 2 × шаг); ~70–120 мс на мир. Вода местности (озеро рядом —
  планировщик обходит только океан/реку/пляж по биомам) убирается из коробки, кольцо в 1 блок вокруг коробки
  засыпается — иначе вода затекает в постройку (найдено на скриншоте Нексуса у океана, тест `waterDoesNotFlood`).
- Когда ставятся: отсек — `ServerStartedEvent` (чанки спавна загружены), спавн мира → метка player_spawn, spawnRadius 0
  (иначе спавн уезжает на крышу: `adjustSpawnLocation` берёт верх карты высот — метка стоит под дырой в крыше).
  Лаборатория и Нексус — раз в секунду `hasChunk` чанка центра; загрузился → ставим (флаг в SavedData). В GameTestServer
  авторазмещения нет. «Поставить здесь» — без поворота (предсказуемые ракурсы dev-скриншотов).
- Стадия сервера (`stage/ServerStage`) хранится в AStages: все проверки — только `ServerStage.get(server)`.
- Знания (`knowledge`, задача 12, тесты 11–13): файлы `data/vivacore/knowledge/*.json`, инструкция — `docs/knowledge.md`.
  AStages — только хранение и синхронизация, весь доступ к нему через `compat/AStagesBridge` (сервер) и
  `compat/AStagesClientBridge` (клиент); запреты и «???» — свои, почему — `docs/astages-recon.md`.
  Можно ли пользоваться предметом — только `KnowledgeAccess.allowed(player, …)`. Новый способ использовать предмет в
  обход ПКМ (своё меню, свой пакет) обязан спросить эту проверку сам.
  Слот готового продукта — `KnowledgeEvents.blocksResult`: `ResultContainer`, `FurnaceResultSlot` и классы слотов модов из
  конфига `knowledge.resultSlots` (задача 13: выход печей раньше не проверялся). Воронка и другие машины знания не
  спрашивают — закрыт сам предмет: им всё равно не воспользоваться.
- Знания сборки (задача 18): ~300 JSON пишет `python -I tools/knowledge/gen.py` из `tools/knowledge/stage1…5.py` —
  руками JSON знаний не править. Генератору нужен реестр сервера полной сборки (`run/tmp-task18/registry.json`,
  `dump.csv` из `/viva knowledge dump`) — lang и модели модов врут: часть ключей без предметов. Стадии модов —
  `tools/knowledge/item_stages.py` → копия в `VivaConfig` (`itemStages`). План, дыры и решения — `docs/knowledge-plan.md`.
  Движок: стадия по рецепту (`RecipeStages`, с превращениями в мире `WorldTransforms` и нагревом Create `RecipeHeat`),
  природное (`LootItems`: таблицы добычи + блоки из генерации мира + `naturalItems`), аудит тупиков (`KnowledgeAudit`,
  `/viva knowledge audit <стадия>`), маски руд (`OreMasks`), закрытые измерения (`dimensionStages`). Проверка контента —
  только на сервере полной сборки (dev без модов: знания модов пропускаются как AbsentMod).
  Сюжетные предметы (латунный ключ, устройство Живы) и общие блоки построек (кнопки) в знания не класть: блок из
  знания закрыт до изучения.
- Виды знаний (часть Б, `docs/knowledge/part-b.md`, `Knowledge.Kind`): умение запирает предметы и идёт в испытание и пороги событий; встреча и
  подвиг — нет. Что **запирает** — `KnowledgeIndex.of(item)`, что **рассказывает** — `about(item)`: не путать. Цепочки `requires` — очередь
  `KnowledgeQueue` (attachment), выдаёт `Learning.release`; учить мимо `Learning.learn` нельзя. Подвиги — `Feat` (данные), `Feats` (простые),
  `MachineFeats` (корабль, подлодка, поезд, сеть Create, пушка), счёт — `FeatProgress` у игрока и `FeatData` на сервер. Новый тип подвига:
  `Feat.Type` + замер + `feats.py`. У снаряда и урона Big Cannons нет хозяина — стрелок это ближайший к пушке игрок. JSON подвигов пишет
  `feats.py --install` из `feats.py`, не руками. Тесты — `PartBGameTests`; `featsFullPack` проверяет моды только в полной сборке.
- «Летопись» (en Chronicle; планшет знаний, задача 13, номера в «09 Тесты» нет). Для игроков — только это название, в коде и
  id осталось `tablet`: предмет `vivacore:tablet` и attachment уже есть у игроков. Открывается клавишей (O); предмет
  больше не выдаётся (Батыр 15.12: «слишком футуристично»), но остался в творческой вкладке и `/give`, без рецепта —
  ПКМ им тоже открывает. Сервер — `knowledge/Tablet` (данные экрана, заметки) и
  `knowledge/net/TabletNetwork`; клиент — `client/TabletScreen`, вид — `TabletTheme` (warm / tech, одинаковые имена
  спрайтов). Экран открывает только сервер пакетом `State`; заметки лежат в attachment `vivacore:tablet`, другим
  игрокам не уходят. Картинки рисует `python art/tablet/make_tablet.py` (чистый Python, без PIL; техническому виду нужен
  `vlv-models/gui/tablet_screen.png` в OneDrive, путь — аргументом) — png руками не править. Скриншоты и проверки: `-PvivaDevAction=tablet`, кадры —
  в `client/TabletDevScene`. Самый тесный экран — 320×240 единиц GUI (960×720, масштаб 3): новое проверять на нём.
  Символ Живы на знамёнах — `VivaClientConfig.DEFAULT_EMBLEM` = 2 (солнце и росток, выбор Батыра).
  Сюжетные страницы Живы — только в Летописи; терминал устройства открывает их пакетом `Open("@zhiva")`.
- Ивенты (`events/`, задача 14, номера в «09 Тесты» нет): `EventKind` (список видов) → `EventLogic` (поведение вида,
  состояние только в `ActiveEvent.data()`), `EventManager` (запуск, конфликты, таймер, плашки,
  сообщения), `EventData` (SavedData `vivacore_events`), команды `EventCommands`. На экране — плашки внизу справа
  (`client/EventHud`: иконка, «3д»/«14ч», полоска времени, без названий — Батыр 15.12 вместо полос босса), данные шлёт
  `EventNetwork.Hud` при изменении и раз в `events.barInterval`. Иконка луны — `python art/events/make_icons.py`. Спавн — `EventSpawns` на
  `FinalizeSpawnEvent` (после зон влияния; отменённый там моб ваниль засчитывает в стаю — мобов не больше обычного).
  Зомби ивента — метка `vivacore:event_zombie` в persistent data + `ZombieMixin` (`isSunSensitive`). Рейд — настоящий
  ванильный `Raid` (заводится через `RaidsAccessor`, волны — `RaidAccessor`); ваниль снимает рейд вне деревни —
  `RaidMixin` считает «деревней» круг рейда ивента. Босс ставится, только когда его чанк тикает (запуск не генерирует
  чанки), помечен `vivacore:event_boss` = номер ивента; ивент кончился, пока чанк выгружен, — босс не загрузится
  (`EventSpawns.onJoin`). Кровавая луна ведёт таймер по времени суток (`BloodMoonEvent.update`).
  В GameTest не менять время мира и не ставить `runAfterDelay` изнутри отложенных действий (падение сервера): время
  общее на все тесты — так ломался тест вертолёта. Сцена скриншотов: `-PvivaDevAction=events -PvivaDevShots=150,230,300,390`.
- AStages 2.5.3 — обязательная зависимость, All Rights Reserved: jar лежит в корне (`/*.jar` в .gitignore) или в
  инстансе Prism, в репозиторий и внутрь мода не попадает. Имена jar — в `gradle.properties`.
- GameTest знаний подменяют индекс и стадию в пределах одного тика (`KnowledgeGameTests.with`). Тестам боя и построек
  с игроком в выживании нужен предмет без знания и без закрытой стадии — иначе сработает запрет.
- Зоны влияния (`zones/`, тест 32): `InfluenceZones` (доли, решение на `MobSpawnEvent.PositionCheck` — только NATURAL,
  MONSTER, не машины и не Spore; две дистанции до ядер из кеша), `LabZone` (машина вместо пропущенного моба — 1:1,
  состав `zones.labComposition`; не работает, если армия неактивна: `army.enabled = false` по умолчанию или программа
  отменена — тогда вся зона лаборатории выключена, обычные мобы идут как обычно), `InfectionZone` (точка входа для
  Spore, пока заглушка — заражённые машины; после «Нексус уничтожен» зоны нет). Число машин для лимита — кеш на 5 с.
- Защита (`protection/`, тест 34): `SiteProtection` — события NeoForge (ломание, установка, инструменты, вытаптывание,
  ведро — через `RightClickItem` + луч, событий ведра в 21.1 нет; взрыв `Detonate`; `LivingDestroyBlockEvent`;
  `EntityMobGriefingEvent`; жемчуг и хорус `EntityTeleportEvent`). Create: сдвиг — API
  `BlockMovementChecks.registerMovementAllowedCheck` (`CreateProtection`); разрушение — миксины (событие у Create не
  шлётся: `BlockHelper.destroyBlock` зовёт `destroyBlockAs` с player = null, без BreakEvent). Ящики припасов — тег
  `vivacore:protection_exempt`. Оператор (уровень `protection.opPermissionLevel`) в творческом — может всё.
  Задача 9 (ванильные миксины, события нет): раздатчик снаружи внутрь (`DispenserBlockMixin`), огонь в коробке
  (`BaseFireBlockMixin` — любой огонь сразу убирается, кроме огня шаблона во время установки, `Structures.isBuilding`;
  `FireBlockMixin` — снаружи не сжигает блоки внутри), жидкость снаружи внутрь (`FlowingFluidMixin`), огниво и огненный
  заряд игрока — `RightClickBlock`. Create: разборка контрапции в коробку (`CreateContraptionMixin`). Огонь, который
  оператор ставит в коробку `/setblock`, тоже убирается.
  Spore (задача 17): мод Spore растит грибницу и меняет блоки прямо из тиков своих сущностей, без событий. `SporeGuard`
  считает тики сущностей из `protection.sporeGuardNamespaces` (spore, inqui; `EntityTickEvent.Pre/Post`, счётчик
  сбрасывается каждый серверный тик), а `LevelSetBlockMixin` (`Level.setBlock` HEAD) в это время не даёт менять
  блоки в коробках построек. Тест 34, `protection/SporeGuardGameTests`.
- Spore закрыта стадией (тест 4, «до Понимания мобов Spore нет»): пока `ServerStage.get < protection.sporeOpenStage`
  (4), `SporeGuard.onJoin` отменяет появление сущностей Spore и Spore Inquisition — и новых, и из чанков. Найдено в
  задаче 17: Inquisition при первом запуске мира ставит курган «Will of the father» и 8 апостолов у спавна мира,
  то есть прямо в аварийном отсеке. Минус: мобы из структур Spore, сгенерированных до открытия стадии, тоже
  пропадают. Таймер «N игровых дней после открытия стадии» из заметки не сделан. Inquisition `start1` (spawnRadius
  750) в сборке заменён пустой функцией через KubeJS (`kubejs/data/inqui/function/calls/start1.mcfunction`).
- Рейды воздушных кораблей Hostile Skies закрыты стадией (тест 28, `protection/AirRaidGate`): до
  `protection.hostileSkiesRaidStage` (3) миксин `HostileSkiesRaidSpawnMixin` (`@Pseudo`, `require = 0`: в dev мода нет)
  пропускает `RaidSpawnSystem.tick` — единственный путь автоматического рейда в 0.3.0. Смена замка пишется в лог
  («рейды Hostile Skies закрыты/открыты») — так проверяется, что миксин встал в полной сборке.
- Щиты (`shield/`, задача 19, номера в «09 Тесты» нет): три блока `vivacore:shield_small|medium|large` — кинетические
  блоки Create (`ShieldBlock extends KineticBlock`, вал снизу, ось Y), нагрузка `shield.<уровень>.stressPerRpm` (Create
  умножает на скорость; при 64 об/мин 512 / 1024 / 2048 SU). Включён = скорость ≥ `shield.minRpm`, сеть не перегружена,
  стадия ≥ `shield.<уровень>.stage` (3/4/5). **Зона — квадрат чанков** вокруг чанка щита на всю высоту мира
  (`shield.<уровень>.chunkRadius` 1/2/3 → 3×3, 5×5, 7×7 чанков = 48/80/112 блоков; Батыр 16.12: «этот чанк защищён»).
  Включённые щиты — `Shields` (измерение → блок → радиус в чанках, только сервер): в зоне взрыв не трогает блоки
  (`Detonate`), мобы не грифят (`EntityMobGriefingEvent`, `LivingDestroyBlockEvent`), Spore не меняет блоки
  (`SporeGuard.denies`), блок-сущность раз в `shield.scanInterval` гасит вражеские снаряды (хозяин — `Enemy` или
  машина ОРИОНа, либо тип из `shield.hostileProjectiles`) и бьёт летающие машины; пули армии (`Hitscan`) обрываются о
  стену зоны (`Shields.clipShot`, луч против прямоугольника XZ). Игроку при входе/выходе — строка над хотбаром
  (`shield.notifyInterval`). **Перегрев** (задача 20, решение Батыра 16.12): погашенный снаряд, пуля о стену (через
  `Shields.Zone.pendingHeat` → `takeHeat`), уберегённый взрыв и летающая машина в зоне греют щит (`shield.heat.*`,
  × `shield.<уровень>.heatMultiplier`: 1 / 0,25 / 0 — большой не перегревается), нагрев остывает; на пороге —
  `Status.OVERHEATED` на `shield.heat.overheatSeconds`: зона снята целиком, игрокам в зоне — сообщение, потом щит сам
  включается с нулевым нагревом. Доля нагрева уходит клиенту (`vivacore:heat`): луч, герб и стена краснеют, выше 75 %
  стена пульсирует, перегретый — мигает красным. Расчёт по волнам армии — `docs/shield.md`. Вид — `client/ShieldRenderer`: луч маяка цвета уровня (`BeaconRenderer.renderBeaconBeam`),
  герб с солнцем Живы над щитом (лицом к камере), стена по границе зоны с бегущей полосой и столбиками на стыках чанков;
  включение/выключение анимируется по `ShieldBlockEntity.changedAt` (время сервера в NBT — при повторной загрузке чанка
  анимация не играет). Клиентский конфиг `shield.beam/borderAlpha/borderHeight/emblemHeight/emblemSize/animTicks`.
  Сцена: `-PvivaDevAction=shield -PvivaDevShots=108,118,150,300,370` (в небе на высоте 150; с 230 — малый щит рядом
  греется и на ~331 перегревается). Модели — элементы с
  текстурами корпусов Create. GameTest `shield/ShieldGameTests` — настоящее вращение от творческого мотора Create.
- keepInventory: `world/ServerDefaults` включает правило на каждом запуске сервера (`world.keepInventory`, по умолчанию
  true; решение Батыра 15.12 — могил и ragdoll_corpse в сборке нет).
- Испытание стадии — доля **умений** (`knowledge.trialPercent`, по стадиям: 80 / 65 / 65 / 60 / 60 %, число вниз; часть Б, Батыр 22.12), `StageTrial.required`.
- Близость с Живой (`zhiva/ZhivaCloseness`, attachment `vivacore:zhiva_bond`, конфиг `zhivaBond.*`, задача 19): очки
  за каждое новое знание (`Learning.learn`), уровни по порогам. Уровень даёт предупреждения об отложенных ивентах
  (`/viva event delay <минуты> <тип> [параметры]` — запуск хранится в `EventData.pending` и выполняется командой
  `viva event start …`), подарок раз в игровой день (таблицы `data/vivacore/loot_table/zhiva/gift_<уровень>`), монеты
  Numismatics за знания (дневной лимит). Имплант вынут (REMOVED) — ни слова, ни подарков, ни монет; очки копятся.
  Команды `/viva zhiva bond <игрок> [set <очки>|gift]`, `/viva zhiva look old|new` (любой игрок).
  Число нового уровня — над хотбаром, слова свои у каждого (`vivacore.zhiva.bond.level_up.<уровень>`).
- Жива с первой минуты (`zhiva/ZhivaStory`, attachment `vivacore:zhiva_memory`, конфиг `zhivaStory.*`): первые реплики, стадии, конец ОРИОНа
  и Нексуса — по разу на игрока, близость не нужна. Новая реплика — ключ в `next()` и в `docs/lore/new-texts.md`. После правды
  (REVEALED) `ZhivaVoice.dialog` сам берёт ключ с `.after`, если он есть в lang. Пока открыт экран, окно реплик ждёт.
- Окно реплик Живы (визуальная новелла): пакет `ZhivaNetwork.Dialog(повод, текст)`, клиент `client/ZhivaDialogHud`
  (сверху экрана, печать по буквам, не ловит ввод; клиентский конфиг `zhivaDialog.*`). Портреты с 21.12 — листы Батыра
  `textures/gui/zhiva/face/<before|after>/<calm|joy|sad|fear|anger>.png`: до правды живая, после — голограмма (в git нет, режет
  `art/zhiva/make_faces.ps1` из `art/zhiva/private/`); повод → лицо — `ZhivaDialogHud.FACES`, лицо события — `ZhivaCloseness.eventFace`. Нет картинок (клон) —
  заглушки `<before|after>/<повод>.png` (`art/zhiva/make_portraits.py`).
  Сцена: `-PvivaDevAction=zhiva -PvivaQuickPlay=<мир> -PvivaDevShots=115,175,235,295,355,415,475,535,595,655,730` (без мира клиент
  останется в меню; 730 — терминал импланта).
- Магазин (`shop/`, задача 19, п. 5): `/viva shop place [<x y z> <сторона>] | remove | list` — ряд
  `numismatics:creative_vendor` (бесконечный запас). Товары — конфиг `shop.entries` (`sell|buy|предмет|штук|шпор|сделок в
  день`); раз в `shop.syncSeconds` Viva Core переписывает автоматам NBT (ключи Numismatics 1.1.0: `Filter`, `Mode` 0 = SELL /
  1 = BUY, `Prices`{монета}, `Owner` = нулевой UUID — настройки не открыть). Товар со знанием выше стадии сервера — пустой
  фильтр. Лимит сделок — свой (`ShopData`, отмена ПКМ; сделка засчитывается по изменению числа предметов у игрока на
  следующем тике). VendorFlow в сборке нет. Numismatics читает `log4j2.configurationFile` через `URI.create` и падал на пути Windows с
  `\` (не на кириллице, как думали в задаче 19) — `build.gradle` (`configureEach`) передаёт тот же файл как `file:/…`.
  С jar Numismatics в `run/mods` тест `shopPlacesVendors` ставит настоящие автоматы, без него — проверяет «−1».
- Вместимость Chromeware (`compat/CyberCapacity`, конфиг `cyberCapacity.*`): база = старт + умения × 0,4 + встречи × 0,1 + подвиги × 1 + бонус стадии
  через attachment Chromeware `CAPACITY_LIMIT` + `CAPACITY_CUSTOM_LIMIT`; бонус Create (5 × 68 задач) урезан до
  `createPercent`. Без миксина; расчёт — `docs/chromeware-balance.md`, раздел «Вместимость от знаний».
- `runGameTestServer` и `runServer` работают с одной папкой `run/world` (тот же сид; площадки тестов ставятся в
  случайном далёком месте этого мира). Тесты задачи 8 в конце сбрасывают постройки (`Structures.resetForTests`), стадию
  и флаг ОРИОНа — и это сохраняется в `run/world`: после runGameTestServer следующий runServer считает, что построек
  нет, и ставит отсек заново. Для dev-мира неважно, но не держи в `run/world` ничего ценного. Блоки, которые тест
  ставит в мир, тоже остаются: тест, который строит рельеф, берёт новое случайное место каждый прогон.
- GameTest-площадки обнесены барьером: цели и машины за краем шаблона друг друга не видят и туда не пройдут.
- Сцены dev-скриншотов в старых мирах `run/saves`: если функция одного датапака не грузится (например, старая сцена
  вызывает переименованную команду), падает весь тег `minecraft:tick` — и новые сцены тоже не работают. Функции
  датапака выполняются с правами 2: dev-команды для сцен — с `requires(2)` (`/viva devdoor <pos> <true|false>`).
- Dev-замер нагрузки зон: `/viva devbench <прогрев> <замер>` (только dev) — 5 ботов (`TestPlayers.detached`,
  добавлены в мир: вокруг них грузятся чанки и идёт естественный спавн), стадия 4, армия вкл, ночь; итоги в лог
  «Viva Core bench: …», сервер останавливается сам. `-PvivaDevShots=100,180,…` — свои тики кадров dev-скриншотов;
  при телепорте сценой (прыжок > 4 блоков) хук перехватывает поворот камеры заново.
  Сцены задачи 9 (скрипты в `run/tmp-task9/`, не в git): `shoot_seed.py <сид>` — свежий мир с сидом на
  dedicated-сервере, постройки по плану, перенос в `run/saves`, 5 кадров клиентом. Подводные камни: `positioned over
  world_surface` в незагруженном чанке молча не срабатывает (сначала простой tp, потом через ~100 тиков — над
  поверхностью); при генерации чанков сервер тикает медленнее клиента — кадр ставить посередине между ракурсами (~250
  тиков до и после); для съёмки трассеров — каменная площадка в воздухе и `tracerSpeed = 1` в `run/config/vivacore-client.toml`
  (вернуть 6).
  В сценах скриншотов давай ночное видение без частиц: `effect give @s minecraft:night_vision infinite 0 true`.
- Свет блоков в 1.21.1 кешируется в BlockState при регистрации (до загрузки конфига): уровень из конфига — через
  позиционный `getLightEmission(state, level, pos)` (NeoForge), статический `lightLevel` — значение по умолчанию.
- Жива (`zhiva/`): состояние — attachment `vivacore:zhiva` (IMPLANTED → REMOVED → REVEALED, copyOnDeath, синхронизация
  только владельцу); логика — `Zhiva`; голос — `ZhivaVoice` (антиспам); помощь — `ZhivaHelp` (здоровье + пустые точки
  входа для рейдов и советов); устройство — `zhiva/device`, пакеты терминала — `zhiva/net`, экран — `client/`.
- Chromeware: всё только через `compat/ChromewareCompat` (без ссылок на классы Chromeware) → `ChromewareBridge`
  (рефлексия: классы и метод ищутся один раз, кеш в static-полях; не нашлось → «нет» + одна строка в логе). Кушетка —
  событие NeoForge `EntityMountEvent` на сущность `chromeware:surgery_seat`, без миксинов. Хрупкие места при обновлении
  Chromeware: id `chromeware:surgery_seat`, `KiroshiOptics.ALL` (запасной путь — имена 7 оптик в enum `Implant`),
  `Implant#installed(LivingEntity)` (в 1.3.0 — `installed(Player)`: мост ищет оба; без этого 1.4.3 молча давал «нет»),
  attachment `chromeware:face` (только в тесте). Проверка новой версии: jar в `run/mods` → runGameTestServer (тесты
  `zhivaCyberOptics` и `zhivaCouchSeatMount` сверяют 7 оптик и кушетку на настоящем Chromeware), сравнение сигнатур —
  `javap -cp <jar> com.chromeware.cyberware.Implant` старой и новой версии.
- Личный кот (`companion/`, мод borya_local) — `docs/borya.md`. С задачи 15 в сборке — наш форк на NeoForge
  (папка `C:\Users\batyr\OneDrive\Документы\Minecraft Projects\Viva La Vida\Borya Fork`, только локальный git; автор оригинала разрешил форки). Мод ARR: его jar, код и фразы в этот
  репозиторий не кладём. Связь — только `compat/BoryaBridge` (рефлексия; реплики своего кота — через `BoryaApi`
  форка). `completeAttributes` нужен только старому jar через Connector. Реакции на сюжет — `companion/CatReactions`.
- Кот-строитель (`builder/`, Р2) — `docs/builder.md`: роль по нику `builder.nicks`, бумаги, заявки, стадия 3 по домам. Перебираешь игроков — пропускай `Builder.is(p)`, для врагов есть
  `Builder.untouchable(p)`.
- Деревня, староста, Drawn Magic (`village/`, задача 24) — `docs/village.md`. Портреты жителей — рисунки Батыра
  (`art/village/residents/`, в git). Прежние чужие картинки лежат только локально в `art/village/private/` (в .gitignore), в jar не идут.
- Проверка полной сборки в настоящем клиенте: из копии убирать e4mc (при открытии мира для LAN он сразу выдаёт публичный
  адрес) и EuphoriaPatcher (меняет буфер обмена); тестовый сервер — только `server-ip=127.0.0.1`.
- Серверная сборка (папка `сервер` инстанса «Viva La Vida»), отличия клиента и сервера, скины в офлайне (Quick Skin —
  и на сервере), aeroclaims на FTB Teams / FTB Chunks (OPAC в сборке нет), замер MSPT — `docs/server-pack.md`.
- Конфиги NeoForge 21.1.264 (и наш, и чужие) лежат в `config/` (в dev — `run/config/`), не в `world/serverconfig/`.
- Миксины: `src/main/resources/vivacore.mixins.json`, классы в `dev.rezus.vivacore.mixin`:
  - `CreateBlockHelperMixin` (Create `BlockHelper.destroyBlockAs`, static): HEAD cancellable → в коробке постройки
    блок не ломается (дрели, пилы, катки, деплоер).
  - `CreateBreakingMovementMixin` (`BlockBreakingMovementBehaviour.canBreak`): RETURN → false в коробке — контрапция
    упирается, как в бедрок. `CreateBreakingBlockEntityMixin` (`BlockBreakingKineticBlockEntity.canBreak(BlockState,
    float)`, позиция — `getBreakingPos()`): стоячие дрель/пила не начинают ломать.
  - `CreateContraptionMixin` (Create `Contraption.addBlocksToWorld`): `@WrapOperation` вызова
    `BlockState.getDestroySpeed` → в коробке −1, и Create сам выбрасывает блок контрапции предметом (иначе стоящий блок
    ломается `destroyBlock`, и на его место встаёт блок контрапции).
  - Ванильные (задача 9, защита): `DispenserBlockMixin` (`dispenseFrom` HEAD), `BaseFireBlockMixin` (`onPlace` HEAD),
    `FireBlockMixin` (`checkBurnOut` HEAD, у NeoForge есть параметр Direction), `FlowingFluidMixin` (`spreadTo` HEAD).
  - `WaterWheelBlockEntityMixin` (Create `WaterWheelBlockEntity`): `getGeneratedSpeed` HEAD cancellable → 0 у лишнего
    колеса; `setFlowScoreAndUpdate` INVOKE перед `updateGeneratedRotation` → проверка лимита; `write` TAIL /
    `read` RETURN → NBT `vivacore:limited`, `vivacore:order`.
  - `GeneratingKineticBlockEntityMixin` (Create `GeneratingKineticBlockEntity`): `tick` TAIL → перепроверка
    лимита; `addToGoggleTooltip` RETURN → строка в очках инженера.
  - `HostileSkiesRaidSpawnMixin` (Hostile Skies `RaidSpawnSystem.tick(MinecraftServer)`, static): HEAD cancellable →
    до стадии рейдов автоматический рейд не выбирается. При обновлении Hostile Skies — сверить имя класса и метода.
  - При обновлении Create: сверить сигнатуры этих методов в исходниках новой сборки
    (`create-1.21.1-<версия>-sources.jar` на maven.createmod.net). Инжекты `defaultRequire: 1` — если метод
    исчез, игра упадёт при загрузке с понятной ошибкой миксина, а не сломается тихо.

## Правила
- Язык: код и идентификаторы — английский; комментарии — русский; сообщения игрокам — только через lang-файлы
  (`Component.translatable`), никаких строк в коде.
- Все числа — в конфиге (`VivaConfig`), в коде не зашивать.
- Тексты для игроков — готовые черновики на русском и английском (задача 11), правит их агент-писатель. Заглушек
  `[ТЕКСТ: …]` / `[TEXT: …]` в lang быть не должно: задача Gradle `checkLang` (входит в `check` и `build`) падает на
  заглушке и на расхождении ключей ru_ru / en_us. Новые тексты — сразу нормальные, в тоне лора.
- Каждая функция связана с тестом из заметки «09 Тесты» — номер теста в комментарии или в описании коммита.
  Если подходящего теста в заметке нет — так и написать.
- Команды — только английские (задача 11: русские псевдонимы убраны, в подсказках по Tab были оба набора):
  `/viva home | zhiva | orion | army | knowledge | stage | sites | nexus | event`. Сообщения — на языке клиента через lang. Тест
  `HomeGameTests#englishCommandsOnly`.
- Перед миксинами в чужие моды (Create, Sable, Aeronautics, Chromeware) — прочитать их код (jar из инстанса)
  и описать в отчёте, куда и почему вмешиваешься.
- Не менять ничего вне репозитория без прямой просьбы. Временные файлы — только внутри репозитория, в папках из
  .gitignore (например `run/tmp-<задача>/`), не в корне диска и не рядом с репозиторием.
- **Процессы:** закрывать только те, что запустил сам, — по запомненному PID. Окна игры и сервера Батыра не трогать никогда, даже если
  они похожи на свои; мешают — написать Батыру (19.12 агент закрыл игру, в которой Батыр играл).
- **Jar в инстанс кладёт только кодер**, собранный в `C:\dev\viva-core`: портретов жителей и Живы в других клонах нет.
- Push: Батыр разрешил (задача 2) пушить в `main` после того, как build, runServer и runGameTestServer зелёные.
  Если что-то красное — не пушить, а описать в отчёте.

## Отчёт после каждой задачи
- Что сделано.
- Файлы.
- Как проверял: команды и их результат.
- Что НЕ сделано.
- Все проблемы и ошибки, включая уже исправленные — ничего не скрывать и не сглаживать.

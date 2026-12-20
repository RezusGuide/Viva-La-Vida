# Серверная сборка «Viva La Vida 2» (задача 19, п. 2, 3, 9)

Проверено 16.12.2026 на копии серверной папки (`сервер` инстанса → тестовый сервер агента, `server-ip=127.0.0.1`).
Номера теста в «09 Тесты» нет.

## Что лежит где
- Клиент: `PrismLauncher/instances/Viva La Vida 2/minecraft/mods` — 311 jar.
- Сервер: `…/Viva La Vida 2/сервер/mods` — 270 jar: всё, что в клиенте, кроме 41 клиентского мода (список ниже). Модов
  «только на сервере» нет.
- Запуск: `сервер/run.bat` (NeoForge 21.1.265, `user_jvm_args.txt`). EULA в папке `сервер` агент не принимал — это
  делает Батыр сам (`eula.txt` → `eula=true`).
- `online-mode=false` (офлайн, без мода авторизации — решение Батыра). `server-ip=` пустой — сервер слушает все адреса;
  для игры через интернет так и надо, тестовые серверы агента — только `127.0.0.1`.
- Квесты (`config/ftbquests`) клиента и сервера совпадают полностью (проверено `diff -r`). Квесты FTB Quests берёт
  **с сервера**, поэтому перевод (`lang/ru_ru.snbt`) положен в обе папки.

## Проверка запуска
Тестовая копия с тем же набором модов (`diff` списков jar пустой) и последними jar Viva Core и кота:
- старт до `Done`, сервер работает и останавливается штатно. ERROR в логе есть, но не мешают: таблицы добычи
  совместимости модов, которых нет в сборке (Steam 'n' Rails — рельсы TFC/BYG/Quark…, Create Connected — красители),
  теги физики Sable для отсутствующих блоков (copycats, framedblocks), access transformer wdutils, попытки миксинов
  загрузить клиентские классы на выделенном сервере;
- `neoforge tps` без игроков: верхний мир 1,9 мс/тик, всего 2,3 мс.

## Отличия клиента и сервера — 41 мод только у клиента
Графика и интерфейс, на сервере не нужны (у части в `neoforge.mods.toml` прямо `clientSideOnly` / `displayTest`):
BetterAdvancements, CTM, Controlling, DefaultWorldType, ExtremeSoundMuffler, ImmediatelyFast, MouseTweaks, OptiLeaves,
Searchables, ToastControl, chat_heads, create_blueprinted, createjeicompat, cwb, defaultoptions, drippyloadingscreen
(2 jar), durabilitytooltip, enchdesc, entity_model_features, entity_texture_features, fallingleaves, fancymenu, freecam,
gpumemleakfix, hideexperimentalwarning, iris, jeed, konkrete, lambdynamiclights, melody, notenoughanimations, ok_zoomer,
reeses-sodium-options, rolling-tones, skinlayers3d, sodium, sodium-extra, sounds, voxy.

**Quick Skin добавлен на сервер** (16.12): у него `side = "BOTH"` и 93 серверных класса (`server/`, `ServerNetworkHandler`) —
без него на сервере игроки не видят скины друг друга, каждый видит только свой. Это и есть п. 2 задачи 19.

## Скины в офлайне (п. 2)
Офлайн-сервер не может взять скин с серверов Mojang: у игрока «Стив/Алекс». Quick Skin грузит скин с клиента на сервер,
сервер раздаёт его остальным (лимит текстуры — `quickskin-server.json`, `maxTextureUploadKilobytes`). Мод на сервере
стоит и грузится («Quick Skin accepts skins and capes up to 16384 KiB»).
**Не проверено двумя клиентами**: на машине 15,6 ГБ памяти, свободно ~4,6 ГБ — два клиента по 311 модов не поместятся.
Проверить Батыру: два клиента с разными никами, у каждого скин в Quick Skin, зайти на сервер и посмотреть друг на друга.

## Приваты, aeroclaims, MSPT (п. 3)
- FTB Chunks на сервере настроен Батыром 15.12 (копия `ftbchunks-world.snbt.bak-1512`): `disable_protection: true`
  (приват только держит чанки загруженными, землю не защищает — сервер для своих), `force_load_mode: "always"`,
  `max_claimed_chunks: 32`, `max_force_loaded_chunks: 16`. Не менял.
- **Исправлено: aeroclaims смотрел в OPAC.** В `aeroclaims-server.toml` (клиент, сервер, тестовый) стояло
  `partyProvider = "OPAC"`, `claimProvider = "OPAC"`, а Open Parties and Claims в сборке нет — в логе:
  «openpartiesandclaims is not loaded! … Claim slot transfers will be unavailable». Поставил `FTB_TEAMS` / `FTB_CHUNKS`;
  после перезапуска: «Using FTB Teams for party permission checks», «Using FTB Chunks as claim provider». Старые файлы —
  `убрано/aeroclaims-15.12/`. Защита кораблей aeroclaims — своя (взрывы, снаряды CBC, дрели и пилы Create), она работает
  и при `disable_protection: true` у FTB Chunks; слоты приватов кораблей берутся из слотов FTB Chunks.
- Защита построек Viva Core (отсек, лаборатория, Нексус) от приватов не зависит — события и миксины Viva Core
  (тест 34, `protection/*GameTests`). Приват FTB поверх отсека ничего не ломает.
- **MSPT:** 256 чанков вокруг спавна принудительно загружены (`forceload`) и 120 чанков в привате серверной команды
  (`ftbchunks admin claim_as`) — это больше, чем 5 игроков × 32 привата. Через 1,5 мин: верхний мир 2,35–2,44 мс/тик,
  всего 2,86–2,98 мс (норма 50). **Механизмов и игроков на этих чанках не было** — нагрузку настоящих баз (Create,
  корабли Sable) так не измерить; это делается на мире Батыра: `/neoforge tps` и `/perf start` → `/perf stop` (отчёт в
  `debug/profiling`).

## Задача 20 (16.12): свежий мир и Chunky

- `сервер/world/` до первого запуска содержит **только** `datapacks/` с двумя датапаками физики Sable из Aero SMP 2
  (`shvairPressure.zip`, `sturdy_leaves.zip`; в клиенте — `minecraft/datapacks`). Это не старый мир: при первом
  `start.bat` мир создаётся с ними. Удалять папку нельзя — без неё мир создастся без этих правил.
- FTB Chunks берёт `config/ftbchunks-world.snbt` как значения сборки; `world/serverconfig/` только переопределяет.
- Старая задача Chunky автора Aero убрана в `убрано/chunky-task-aero-16.12/`. Инструкция по прогрузке и замеры —
  `docs/plan-check.md`, раздел 4.
- Create: Octo Arms 2.0.0-beta.159 (`tentaworks`, MIT) — в клиенте и на сервере (нужен обеим сторонам), добавлен вручную
  16.12 (скачал Батыр): Prism о нём не знает. Сервер полной сборки с ним стартует без ошибок мода.

## Задача 22 (18.12): моды уюта Батыра от 17.12 — на сервер

Все 11 — контентные (`side = "BOTH"`, свои блоки, предметы, сущности, рецепты), без них на сервере игроки не зайдут.
Положены в `сервер/mods`, их общие конфиги (`*-common`, `jackpot-server`) — в `сервер/config` (копии из клиента).
Список модов «только клиент» выше не изменился: из новых ни один не клиентский.

| Мод | jar | Зависимости (на сервере уже были) |
|---|---|---|
| Kiwi | Kiwi-1.21.1-NeoForge-15.8.9 | — (библиотека Snow Real Magic) |
| Snow Real Magic | SnowRealMagic-1.21.1-NeoForge-12.2.11 | Kiwi |
| Winter Overhaul | WinterOverhaul-NeoForge-4.0.2+1.21.1 | Architectury, GeckoLib |
| Snowy Spirit | snowyspirit-1.21.1-3.2.2-neoforge | Moonlight |
| Fairy Lights | fairylights-neoforge-1.21.1-1.2.4 | — |
| Macaw's Holidays | mcw-holidays-1.1.2-mc1.21.1neoforge | — |
| Let's Do Vinery | letsdo-vinery-neoforge-1.5.6 | Architectury, [Let's Do] Foundation (внутри jar) |
| Let's Do Herbal Brews | letsdo-herbalbrews-neoforge-1.1.4 | Architectury |
| Yeon's Bites and Sips (`pantry`) | yeons-bites-and-sips-neoforge-1.21.1-1.3.1 | — |
| Jackpot | jackpot-1.0.9 | — |
| DragN's Livestock Overhaul | DragNs_Livestock_Overhaul-1.21.1-4.0.1 | GeckoLib, Patchouli |

**Стадии.** Вино, отвары, кладовая, праздники, гирлянды, зимние забавы и казино — стадия 2, как другие простые моды уюта
(решение 15.12); 8 новых знаний в `tools/knowledge/stage2.py`, вино из хоруса — стадия 3. DragN's Livestock без строки
стадии: его звери заменяют ванильных, мясо, молоко, яйца и шерсть нужны с первой стадии; знание «Скотный двор» (стадия 2)
закрывает только инструменты, сёдла и конскую броню. Аудит 1–5 на полной сборке — 0 тупиков.

**Что влияет на баланс (конфиги не меняли, решает Батыр):**
- Livestock (`livestock-overhaul-common.toml`): заменяет всех ванильных животных своими породами (`Replace … = true`),
  своя добыча (`Use Vanilla Animal Loot = false`), молоко раз в 2 игровых дня (`Average Milking Cooldown` 48000), яйцо
  раз в полдня (12000), шерсть отрастает за день, пол влияет на разведение и продукты. Ловит ли механический спавнер
  O-животных — не проверено.
  В логе 3 ошибки таблиц добычи для TerraFirmaCraft (`tfc:food/...`) — без TFC они просто не грузятся, не мешают.
- Snow Real Magic: снег копится слоями до 6 (`accumulation.maxLayers`) только во время снежной бури, тает сам
  (`naturalMelting`); снег замедляет и снижает урон от падения.
- Jackpot: Дилер появляется сам (как странствующий торговец) и меняет фишки; «Корень всех зол» падает из золотой руды.

## Задача 22, п. 5 (19.12): драконы, Эфир, космос

Все, кроме ServerCore, — в клиенте и на сервере; ServerCore — только на сервере.

| Мод | jar | Стадия |
|---|---|---|
| Ice and Fire CE | IceAndFireCE-1.21.1-neoforge-2.2.3 (+ jupiter 2.3.7, uranus 3.0) | 3 |
| Dragonworks | dragonworks-1.2.12 | 3 |
| Aether | aether-1.21.1-1.5.10-neoforge | 3 |
| Deep Aether | deep_aether-1.21.1-1.1.5.1 | 3 |
| Aether Villages | AetherVillages-1.21.1-1.0.8-neoforge | — (постройки) |
| Create: Northstar | Northstar-0.6.6+1.21.1 | 5 |
| CN Bridge | cnbridge-1.0.0 | по Create Nuclear |
| ServerCore | servercore-neoforge-1.5.19+1.21.1 | — |

- **Драконы и щит.** Ice and Fire ломает блоки напрямую, без событий NeoForge. Поэтому сущности из `protection.blockGuardTypes`
  не меняют блоки в зоне щита и в защищённых постройках. Проверено настоящим огненным драконом.
- **Топливо Dragonworks.** Рецепты `*_jet_fuel` требуют TFMG, которого в сборке нет, — без него они выключены и в JEI не висят.
- **Нагрузка (spark).** Без игроков: медиана тика 1,3 мс. 32 огненных дракона и 17 циклопов разом: медиана 6,0 мс,
  95 % — 9,1 мс, TPS 20. С живыми игроками не мерили.
- **Аудит знаний 1–5** на полной сборке — 0 тупиков.

## Задача 24 (19.12): магия

| Мод | jar | Стадия |
|---|---|---|
| Drawn Magic (`glyphcast` 1.1.0) | drawn-magic-1.21.1-neoforge | 2, знание «Дружба — это магия» от старосты |

Клиент и сервер. Настройки — `config/glyphcast-common.toml`: `allowGriefing` (заклинания ломают блоки), `castCooldownTicks`, выключатель
у каждого заклинания. Маны и платы нет. С 21.12 (решение Батыра): пауза 100 тиков (5 с), «Возврат» выключен (`recallEnabled = false`) — он
переносил домой с любого расстояния и из любого измерения. Файл лежит в `сервер/config` и в клиенте; прежний — `убрано/configs-21.12`. Подробно — `docs/village.md`.

## Подготовка мира к запуску (21.12): новый мир, Chunky, Voxy

Делается последним, когда сборка и мод больше не меняются. Проверено на копии сервера полной сборки (новый мир, Chunky радиус 600,
5929 чанков); дальний ландшафт на клиенте глазами не проверен.

**Старый мир.** В `сервер/world` уже лежит мир от первого запуска 17.12 (15 МБ, только спавн, игроков не было). Он создан до драконов, Эфира,
космоса и Г1–Г2. Сервер загрузит его, а не создаст новый. Перед запуском: перенести `сервер/world` в `убрано/world-17.12`, создать пустую
`сервер/world` и вернуть в неё только `datapacks` (два датапака физики Sable, без них мир создастся без этих правил).

**Voxy и Voxy Server Side.** Voxy 0.2.15 — клиент (Fabric-мод, грузится через Sinytra Connector). Voxy Server Side (`lss` 0.20.0) — клиент и сервер:
сервер сам строит дальнюю прорисовку (LOD) из файлов мира и раздаёт её. Команды импорта и сборки на клиенте не нужно.
- Настройки — `сервер/config/vss-server-config.yaml` (создаётся при первом запуске; заранее положен свой, см. ниже). Команды — `/vsslod …`.
- LOD хранится в `world/vss-lod/store.db` (SQLite). Это производные данные: удалить можно всегда, сервер построит заново.
- **По умолчанию мод сам генерирует мир** под дальнюю прорисовку: 512 чанков (8 км) вокруг каждого игрока, до 40 чанков одновременно. Для нашей
  тяжёлой сборки это лаги и гигабайты мира за пределами прогрузки. В положенном файле: `generation.enabled: false` (мир делает только Chunky),
  радиус верхнего мира и Энда — 128 чанков (2048 блоков). Незер — 64, как было.
- Рентген: дальняя прорисовка прячет руды, сундуки и обсидиан ниже Y 64 (`privacy.xray`, по умолчанию).
- Дальние игроки (`far_players`) видны до 2048 блоков — по умолчанию включено.

**Порядок:**
1. Убрать старый мир (выше). `start.bat`, дождаться «Done». Батыр строит деревню, ставит старосту, защиту и прочее по `docs/village.md`.
2. Chunky в консоли сервера — как в `docs/plan-check.md`, раздел 4 (`chunky spawn`, `chunky shape square`, `chunky radius 3000`, `chunky start`).
   Скорость на копии: 26 чанков/с в начале, 46 к концу; 3000 блоков = 140 625 чанков — **около часа**, около 2,8 ГБ мира (20 КБ на чанк).
   Деревню строить до Chunky или после — всё равно; после прогрузки она войдёт в LOD шагом 4.
3. Когда Chunky написал «Task finished»: `save-all flush`.
4. Построить LOD заново по всем чанкам:
   ```
   vsslod store invalidate all
   vsslod store backfill start
   vsslod store backfill status
   ```
   Ждать в логе «Store backfill complete». На копии: 285 столбцов/с, 3000 блоков — **около 8–10 мин**, около 1,6 ГБ (11 КБ на столбец сжатым).
   Проверка: `vsslod store status` — `dep=` примерно равно числу чанков Chunky (на копии 5954 из 5929 + 25 в другом измерении).
5. Почему не просто `backfill start`: фоновый проход идёт и сам, при каждом запуске, но регион, уже отмеченный пройденным, второй раз не читает,
   а Chunky дописывает регионы после. На копии без шага 4 построилось 2182 столбца из 5929, после шага 4 — все.
6. Проверка клиентом: зайти, отойти от спавна — дальний ландшафт виден сразу, без беготни. В логе клиента «Voxy detected — registered raw ingest bridge».

**Стоимость.** Процессор: проход шага 4 уступает игрокам (`yields to players`), при игре его не запускать. Диск: LOD примерно 0,6 размера мира.
Трафик: новый игрок при радиусе 128 чанков получает около 51 000 столбцов — **около 0,6 ГБ один раз**, дальше клиент держит их у себя и докачивает
только изменённое. Предел — 25 МиБ/с на игрока и 75 на всех (несжатые, `network.bandwidth`). Пятеро новых сразу — около 3 ГБ отдачи с сервера.
Домашнему интернету с медленной отдачей — уменьшить радиус (64 = 0,15 ГБ на игрока).

**Шейдеры.** В клиенте Iris 1.8.14 и Complementary Reimagined r5.9. Voxy в логе клиента 19.12: «External opaque/translucent shader patch applied» —
с Complementary дальняя прорисовка рисуется шейдером. В BSL 10.1.1 файлы для Voxy тоже есть. В Bliss 2.1.2 их нет: с ним дальний ландшафт либо
без шейдера, либо не виден — советовать Complementary или BSL.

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

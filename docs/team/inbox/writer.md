# Входящие писателя

Строка: ключ — где показывается — кто говорит — стадия — что должно сообщить. Все тексты ниже — черновики кодера в тоне лора, ru и en уже есть.
`*` — все ключи с таким началом.

## Задача 24 (деревня, староста, магия)

- [x] 2026-12-19 от Кодера: `vivacore.elder.first` — окно старосты — староста — первая встреча, любая стадия — мы видели падающую звезду, вы спящие, здесь рады, можно спросить о помощи. `%s` — имя игрока.
- [x] 2026-12-19 от Кодера: `vivacore.elder.hello.<1–5>.<1–2>` — окно старосты — староста — по стадии сервера (первая цифра) — приветствие при каждом разговоре, как меняется игрок и мир вокруг.
- [x] 2026-12-19 от Кодера: `vivacore.elder.ask.*` — кнопки под окном старосты — игрок — любая — просьбы деревни, сказание, вопрос о знаках, прощание. До ~25 букв.
- [x] 2026-12-19 от Кодера: `vivacore.elder.tale.later`, `….done` — окно старосты — староста — любая — следующее сказание позже / все рассказаны.
- [x] 2026-12-19 от Кодера: `vivacore.elder.magic.early|orders|hint|given|known` — окно старосты — староста — 1 / 2+ — о знаках рано / помоги ещё (`%s` — сколько просьб) / подойди, научу / обучение / уже умеешь.
- [x] 2026-12-19 от Кодера: `vivacore.magic.silent` — над хотбаром — рассказчик — любая — без знания колдовать нельзя, учит староста.
- [x] 2026-12-19 от Кодера: `vivacore.knowledge.elder_only` — над хотбаром — рассказчик — 2+ — это знание не записать в кристалл и не прочесть.
- [x] 2026-12-19 от Кодера: `vivacore.knowledge.druzhba_eto_magiya`, `….text`, `….hint` — Летопись — 2 — «Дружба — это магия»; название задал Батыр. Источник — `tools/knowledge/stage2.py`.
- [x] 2026-12-19 от Кодера: `vivacore.journal.entry.tale_1…5` и `….text` — журнал и окно старосты — староста — стадии 1, 1, 2, 3, 4 — звезда упала; спящие; почему у каждого свой кот; железные звери; почему не смотрим вверх. Источник — `tools/journal/entries.py`.
- [x] 2026-12-19 от Кодера: `vivacore.companion.react.village.lead|arrive|elder.<1–3>` — пузырь кота — кот игрока — 1 — веду в деревню / пришли / староста заговорил с тобой.
- [x] 2026-12-19 от Кодера: `vivacore.village.mark|arrived|unknown|where`, `vivacore.tablet.village*`, `vivacore.tablet.side.*` — чат и первая страница Летописи — рассказчик — 1 — метка «Деревня», где она, дошёл. `%1$s`…`%4$s` — расстояние, сторона, координаты.
- [x] 2026-12-19 от Кодера: `vivacore.village.command.*`, `vivacore.elder.command.*`, `vivacore.elder.name` — ответы команд оператору и имя — служебные — любая — низкий приоритет.
- [x] 2026-12-19 от Кодера: `assets/glyphcast/lang/ru_ru.json` целиком — книга знаков и сообщения Drawn Magic — мод — 2+ — мой перевод мода на русский, 16 заклинаний. Английский — в самом моде, его не меняем.

## Задача 23 (события, журнал, заказы, чертежи, проект)

- [x] 2026-12-19 от Кодера: `vivacore.journal.entry.*` — журнал Летописи — ОРИОН, экипаж, заражённые, Жива, отсек, лаборатория — стадия и источник каждой записи в `docs/journal-table.md` — 25 записей. Источник — `tools/journal/entries.py`.
- [x] 2026-12-19 от Кодера: `vivacore.journal.section|empty|pick|new|later|done|module.*`, `vivacore.tablet.tab.*` — вкладка «Журнал» и чат — рассказчик — 1+ — новая запись, пусто, прочитается позже, всё собрано.
- [x] 2026-12-19 от Кодера: `item.vivacore.memory_module*`, `item.vivacore.crew_diary*`, `item.vivacore.infected_diary*`, `vivacore.knowledge.page*` — предметы и подсказки — рассказчик — 2–5 — что это и что с этим делать.
- [x] 2026-12-19 от Кодера: `vivacore.orders.<заказ>` и `….text` (31 заказ) — доска и окно просьб — фелины — стадия каждого в `orders.pool` (`VivaConfig`) — кому и зачем нужна помощь. Текст — до двух строк по ~50 букв.
- [x] 2026-12-19 от Кодера: `vivacore.orders.title|closed|none|today|total|pay|button|goal|group|done|kill|parcel.*`, `block.vivacore.order_board`, `item.vivacore.parcel*` — окно просьб, чат, посылка — рассказчик — 1+ — интерфейс заказов.
- [x] 2026-12-19 от Кодера: `vivacore.project.phase.*`, `vivacore.project.start.*`, `vivacore.project.ready|launched|stage|knowledge_left|coins|phase_done*`, `block.vivacore.project_terminal` — терминал «Пусковой комплекс» и чат — рассказчик — 4 — пять фаз общей стройки и пуск.
- [x] 2026-12-19 от Кодера: `vivacore.project.zhiva.*` — окно Живы — Жива — 4 — её слова после каждой фазы; `start` — прощание с землёй.
- [x] 2026-12-19 от Кодера: `vivacore.companion.react.project.*` — пузырь кота — кот — 4 — фазы и пуск глазами кота.
- [x] 2026-12-19 от Кодера: `vivacore.schematic.vlv_shelter` — название чертежа-награды — рассказчик — 1 — навес у дороги. Остальные `vivacore.schematic.*`, `vivacore.event.command.*`, `vivacore.orders.command.*`, `vivacore.project.command.*`, `vivacore.journal.command.*` — ответы оператору, низкий приоритет.
- [x] 2026-12-19 от Кодера: `vivacore.knowledge.numismatics.text` — Летопись — 4 — изменён смысл: монеты и магазин теперь открыты с 1-й стадии, знание даёт свой автомат, банкомат и карту.

## Г1, часть А: новая система знаний стадий 1–2 в main

- [x] 2026-12-20 от Геймдизайнера: `vivacore.knowledge.<id>`, `.text`, `.hint` — Летопись — рассказчик — стадия 1 (`writing`) и 2 (`iron_tools`, `iron_armor`, `golden_gear`, `diamond_tools`, `blast_furnace`, `navigation`, `mechanisms`, `explosives`, `nether_quartz`, `backpack`, `backpack_upgrades`, `storage_upgrades`, `sup_containers`, `storage_basic`, `cutting_board`, `skillet`, `cooking_pot`, `fd_crops`, `co_gear`, `sleeping_bags`, `livestock_tools`) — знания вобрали соседей, название и описание написаны заново, это черновики. Что вошло в каждое: `docs/knowledge/a-list.md`. Подсказка должна вести к главному предмету группы, остальное придёт с ним
- [x] 2026-12-20 от Геймдизайнера: тексты остальных знаний стадий 1–2 можно править (`docs/lore/audit.md`, «Знания»): список стадий больше не меняется. «На Земле» из `diamond_tools` убрано. **Править в `tools/knowledge/stage1.py` и `stage2.py`, потом `python -I tools/knowledge/gen.py`**: правку прямо в lang генератор сотрёт. Стадии 3–5 ещё будут меняться (`docs/knowledge/balance-by-mod.md`)

## 20.12: тексты П1 вошли в игру (0ea295c)

- [x] 2026-12-20 от Кодера: `vivacore.zhiva.bond.level_up.1` и `.6` — окно Живы — Жива — уровень близости 1 (первые знания) и 6 (последний, может быть и до, и после правды) — мой черновик: в списке Д были только уровни 2–5.
- [x] 2026-12-20 от Кодера: `vivacore.zhiva.bond.level` — над хотбаром — рассказчик — любая — число нового уровня, `%s` (раньше стояло в хвосте реплики).
- [x] 2026-12-20 от Кодера: `vivacore.event.error.village` — ответ команды оператору — служебная — цель в деревне или рядом, туда ни рейд, ни ракета не идут.

## Г2: стадии 3–5 (21.12)

Править в `tools/knowledge/stage3–5.py`, потом `python -I tools/knowledge/gen.py`. Списки стадий 3–5 больше не меняются, можно чистить всё. Подсказка — до 90 знаков.

- [x] 2026-12-21 от Геймдизайнера: **новые** `vivacore.knowledge.<id>`, `.text`, `.hint` — Летопись — рассказчик — мои черновики, ru и en: rubber (3); ship_blueprints, air_freight, bee_couriers, coasters (4); northstar_telescope, northstar_circuits, northstar_air, northstar_metals (5)
- [x] 2026-12-21 от Геймдизайнера: **изменился состав** (знания слиты), текст дополнен, те же ключи: andesite_alloy, bearings_and_pistons, cannon_basics, cbc_advanced, cgs_guns, chocolate, create_redstone, crushing_wheels, cyberdecks, gearbox, ia_firearms, iaf_creature_gear, iaf_dragonforge, iaf_silver, inquisition, millstone, minecart_contraptions, netherite, northstar_life_support, northstar_planets, northstar_rocketry, octo_rig, oil, packaging, sa_gear, shafts_and_cogs, ship_controls, toolbox, viva_shield_heavy
- [x] 2026-12-21 от Геймдизайнера: «Инквизиция» остаётся, но не четвёртая сила: охотники, пришедшие извне, без своей линии в сюжете. Черновик — в `inquisition`
- [x] 2026-12-21 от Геймдизайнера: число 20 в подсказке `blaze_burner` не нужно: испытание стадии 3 — доля знаний

## Проверка Батыра 21.12 (05:44): кот, деревня, лавка, испытание стадии 3

Все тексты — мои черновики, ru и en. Можно переписать целиком, ключи и `%s` оставить.

- [x] 2026-12-21 от Кодера: `vivacore.companion.intro.1`–`.5` — над хотбаром — кот игрока — стадия 1, первое пробуждение — кот напуган крушением, шипит, потом рад, что ты очнулся, рассказывает, как было страшно, и ведёт к старосте (не к центру деревни). Строка в 5 с: 5 строк до «идём»
- [x] 2026-12-21 от Кодера: `vivacore.reputation.*` — HUD и чат — рассказчик и кот — любая — репутация деревни: `down`/`up` (смайлик и строка 4 с), `level` (переход уровня, чат), `name.friend|own|cold|stranger|outcast` («Друг», «Свой», «Холодно», «Чужак», «Изгой»), `gift.moving` (у тебя 10 мин переставить подарок), `gift.moved`, `cat.offended` (сломал подарок деревни — кот обижен), `cat.grumble` (холодно, раз в день), `cat.flee` (чужак, раз в день), `lightning` (изгою — молния), `friend_gift` (другу — подарок), `elder_thanks` (староста взял рыбу), `elder_full` (на сегодня хватит)
- [x] 2026-12-21 от Кодера: `vivacore.tablet.village.reputation` — Летопись, под меткой деревни — рассказчик — любая — «Репутация: %s (%s)»: число и уровень
- [x] 2026-12-21 от Кодера: `vivacore.elder.silent` — окно старосты — староста — изгою — сейчас «…»: староста молчит
- [x] 2026-12-21 от Кодера: `vivacore.orders.goal.place` — доска заказов — рассказчик — любая — новый вид заказа «поставь в деревне»: «Поставить %s: %s/%s»
- [x] 2026-12-21 от Кодера: `vivacore.village.command.*` (building, path, resident, reputation…) — ответы команд оператору — служебная — разметка домов и тропинок, коты-жители, репутация игрока. Только Батыру, можно оставить как есть
- [x] 2026-12-21 от Кодера: `block.vivacore.shop_stall` и `vivacore.stall.*` — окно лавки — рассказчик (деревня) — любая — лавка одним блоком: заголовок, «Купить/Продать», причины «Нет денег», «Закрыто стадией», «На сегодня всё», «Не для тебя», «Нечего продать»; строка товара `row.sell`/`row.buy`, остаток дня, деньги в сумке и на карте, `closed` (изгою), `empty`; `placed`/`removed` — команды
- [x] 2026-12-21 от Кодера: `vivacore.rods.*` — чат всем — рассказчик (терминал корабля) — стадия 3 — испытание «20 стержней ифрита»: `given` (кто сдал, сколько, всего), `someone` (сдала воронка), `status`, `full`, `knowledge_left`, `opened` (стадия 4 открыта), `command`. И `vivacore.tablet.trial.rods`, `.rods_hint`, `.rods_done` — Летопись, вкладка «Испытание»
- [x] 2026-12-21 от Кодера: **лор испытания стадии 3**: зачем терминалу на месте крушения 20 стержней ифрита. Решение Батыра 21.12: стадию 4 открывают 20 стержней (общий счёт сервера) и 60 % знаний стадии 3. Нужна строка в Летописи (`rods_hint`) и, если хочешь, запись журнала. Подсказку `blaze_burner` можно вернуть к стержням
- [x] 2026-12-21 от Кодера: кот (форк «Бори», не Viva Core): `borya_local.vlv.summon.ok` «%s бежит к тебе.» и `.summon.near` «%s и так рядом. Смотри под ноги.» — чат — кот — любая — ответ на Alt+R. Файл: `C:\dev\borya-fork\src\main\resources\assets\borya_local\lang\`

## Подарки деревне (21.12)

- [x] 2026-12-21 от Геймдизайнера: 20 новых ключей ru и en, мои черновики: `vivacore.orders.<id>` (название) и `.text` — доска заказов и староста — говорит житель
  деревни — просьба поставить блок в деревне насовсем. По стадиям: 1 `gift_bed`, `gift_flowers`; 2 `gift_shelf`, `gift_chest`; 3 `gift_clock`,
  `gift_bell`; 4 `gift_lamp`, `gift_big_bell`; 5 `gift_telescope`, `gift_moon`. Что за блок — docs/knowledge/gift-orders.md. Больше двух строк на доске не видно
- [x] 2026-12-21 от Кодера: `vivacore.village.command.path*` (изменён `path`; новые `path_block`, `path_outside`, `path_full`, `path_unmarked`, `path_removed`) и `vivacore.village.command.intro_reset` — ответы команд оператору — служебная — разметка дорожек и сброс первого пробуждения. Только Батыру, можно оставить как есть

## Жители деревни (21.12)

- [x] 2026-12-21 от Агента деревни: `vivacore.resident.<id>.name` (id: `elder`, `fisher`, `counter`, `grumbler`, `gardener`, `painter`, `reader`, `trader`) и `entity.vivacore.resident`, ru и en — имя
  над головой и в окне разговора — любая стадия. Сейчас мои черновики по занятию («Рыбак», «Ворчун»). Нужны имена и по две строки характера: по ним пойдут
  реплики (ещё около 120 ключей, пришлю в части 3.4). Как выглядят — `textures/gui/resident/`, подробно: docs/village-npc.md, §3 и §8
- [ ] 2026-12-22 от Агента деревни: три строки о кражах — сейчас мои черновики, ru и en: `vivacore.resident.theft.house` (−%s репутации),
  `vivacore.resident.theft.bank` (−%s и %s дней без роста), `vivacore.reputation.frozen` (ещё %s дн.). Над хотбаром, коротко. И к репликам 3.4: у жителей
  теперь чувства, как у Бори (рад, сердится, боится, устал, отдыхает) — когда какое, `docs/village-npc.md`, §8а; к каждому моменту (поймали на краже,
  не открыли дверь, обед, тревога, удар) нужна фраза — пришлю список ключей вместе с остальными

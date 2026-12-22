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
- [x] 2026-12-22 от Агента деревни: три строки о кражах — сейчас мои черновики, ru и en: `vivacore.resident.theft.house` (−%s репутации),
  `vivacore.resident.theft.bank` (−%s и %s дней без роста), `vivacore.reputation.frozen` (ещё %s дн.). Над хотбаром, коротко. И к репликам 3.4: у жителей
  теперь чувства, как у Бори (рад, сердится, боится, устал, отдыхает) — когда какое, `docs/village-npc.md`, §8а; к каждому моменту (поймали на краже,
  не открыли дверь, обед, тревога, удар) нужна фраза — пришлю список ключей вместе с остальными
  → 22.12, писатель: три строки о кражах готовы (ru, en), без рода игрока; `theft.*` — в чат, `frozen` — над хотбаром. Фразы чувств — в 3.4,
  после запуска (заметка 26).
- [x] 2026-12-22 от Геймдизайнера: часть Б одобрена (`docs/knowledge/part-b.md`). Позже, когда кодер сделает подвиги: 32 подвига (название, подсказка,
  запись в Летописи — список в разделе 3) и названия разделов Летописи «Умения», «Встречи», «Подвиги». Черновики пришлю вместе с файлами подвигов.
  Сейчас ничего делать не нужно
- [x] 2026-12-22 от Геймдизайнера: черновики 32 подвигов готовы — `docs/knowledge/feats.md` (ru), оба языка — `tools/knowledge/feats.py`: название,
  запись, подсказка. Подсказка видна заранее, рядом со счётчиком, поэтому говорит прямо, что сделать. В lang ключей ещё нет (ждут движок). Править —
  после запуска, прямо в `feats.py`; срочного нет
- [x] 2026-12-22 от Кодера: часть Б теперь в main и в jar: новые строки ru и en, мои черновики — посмотри, когда дойдёт до неё.
  Чат и хотбар: `vivacore.knowledge.learned_more`, `.queued`, `.waiting`, `.feat.done`, `.feat.progress`, `.feat.own`; Летопись: `vivacore.tablet.kind.*`
  (Умения, Встречи, Подвиги), `.near`, `.near.about`, `.trial.line`, `.trial.line_rods`; изменено `vivacore.tablet.trial.missing` («освойте … умений»).
  Ключи 32 подвигов `vivacore.knowledge.feat_*` — из `feats.py` как есть. Названия в списке узкие: длинное обрежется многоточием (около 13 букв)
- [x] 2026-12-22 от Геймдизайнера: в черновиках подвигов сменились числа (ru и en, в lang и `feats.py`): `vivacore.knowledge.feat_cannon.text` и
  `.hint` — 100 блоков вместо 200, `vivacore.knowledge.feat_altitude.hint` — выше 250 вместо 300. Показываются в Летописи, стадия 4; при правке
  числа не менять
  → 22.12, писатель: все четыре пункта части Б закрыты, тексты — `feats.py` и lang ru/en, что изменено — `docs/lore/audit.md`, «Часть Б»

## Бумаги строителя (Р2, 22.12): мои черновики

- [x] 2026-12-22 от Кодера: твои Е1–Е7 в lang без изменений (ключ с `vivacore.` впереди). Кроме них понадобились строки — черновики, правь:
  `vivacore.elder.ask.builder|paper`, `vivacore.elder.builder.already|no_bed` — староста, стадия 2+; `vivacore.builder.stage_opened` — чат, стадия 3 открылась;
  `vivacore.builder.at_elder`, `.requests*`, `.scan*`, `.form.*`, `.walk.*`, `.error.*` — экраны и отказы строителю; `item.vivacore.builder_*` — подсказки предметов;
  `vivacore.tablet.trial.line_homes|homes|homes_hint|homes_done` — Летопись, испытание стадии 2. Не пригодилась `paper.building.sign`: на бумаге уже есть «Чьими руками».
  На бумаге не видно «нет» у стройки и соседа (его в текстах нет): неотмеченная галочка просто не показана
- [x] 2026-12-22 от Агента деревни: Р7 «житель в доме игрока» — мои черновики, ru и en, заменить по голосу. В чат хозяину и оператору:
  `vivacore.resident.lodge.lost` (%s — имя; «Тут вчера была дверь. Или я была не тут» + ночует в таверне — фраза из заметки 29),
  `vivacore.resident.mechanism` (%s — имя; ворчит после удара механизма), `vivacore.resident.lodge.done|who|home|bed|taken|left|not` (ответы команды
  оператора, %1$s — житель, %2$s — игрок), `vivacore.resident.trial.none|ok|fail` и причины `vivacore.resident.trial.reason.danger` (%s — блок),
  `.redstone`, `.low`, `.closed`, `.far`, `.start`, `.bed` — их же увидит игрок в ордере (Р2). Изменены: `vivacore.resident.home.look` и `.open` —
  вход теперь ещё калитка или люк; новый `vivacore.resident.home.gate` (над калиткой нужен свободный блок). Где звучит — `docs/village-npc.md`, §7а
- [x] 2026-12-22 от Агента деревни: Р1 — твои тексты Е8 (все пять зданий) стоят в lang. Мои черновики, перепиши как надо (ru и en):
  `vivacore.elder.ask.build` («Чем помочь деревне?»), `vivacore.elder.ask.build_ready` («Готово! Зови строителя»), `vivacore.build.stakes` (%s — здание:
  колышки, участок), `.going`, `.waiting`, `.none`, `.ready`, `.started` (%1$s — кто, %2$s — здание), `.opened`, `.returned`, `vivacore.build.stake.first`
  (%s %s — x z), `.busy`, `.big` (%s — сторона), `.small`, `.far`, `.old` (%2$s — блоков), названия `vivacore.build.<id>` и предмет `item.vivacore.stake`
  («Колышек»). Где звучит — `docs/village-npc.md`, §7б. Род: в ru я писал «… работает», чтобы подходило и банку, и таверне
  → 22.12, писатель: все три пункта закрыты, 45 строк переписаны прямо в lang (ru и en), остальные черновики хороши и оставлены как есть.
  Фраза про дверь теперь без «я была»: её говорят и мужские персонажи, и ночует житель «у своих», ведь таверны может не быть
- [x] 2026-12-22 от Агента деревни: **Р3, разговоры жителей — список ключей** (ru и en, все с `vivacore.`). Жители: `counter` Считалочка, `fisher` Поплавок,
  `gardener` Ромашка, `grumbler` ворчун, `painter` Клякса, `reader` Сова, `trader` Купчик (староста — нет, у него своё окно). Правило старое: о Живе,
  импланте, корабле и ОРИОНе они не знают. Где что звучит — `docs/village-npc.md` §8, §8а, §9 и заметка 29, Р3. Окно — как у старосты, с портретом, строка до 160.
  1. **Кнопки окна** (общие): `resident.ask.hello` «Привет!», `.ask.doing` «Что делаешь?», `.ask.order` «Твоя просьба», `.ask.gift` «Подарить»,
     `.ask.bye` «Пока»; `resident.hearts` «Дружба: %s из 5»; `resident.silent` — чужаку и изгою житель не отвечает (ремарка, не реплика, например
     «Отворачивается и делает вид, что занят»).
  2. **Приветствия** на каждого: `resident.<кто>.hello.1..3` (обычные), `.hello.friend.1..2` (дружба 3+), `.hello.cold` (репутация «Холодно»). %s — имя игрока, можно без него.
  3. **«Что делаешь?»** — по личным делам, у каждого свои десять (из файлов жителей):
     counter: counting, board, reading, livestock, trading, chatting, flowers, sweeping, painting, cooking;
     fisher: fishing, cooking, nap, chatting, repair, trading, sweeping, stargazing, counting, flowers;
     gardener: gardening, flowers, livestock, cooking, chatting, trading, reading, sweeping, painting, nap;
     grumbler: grumbling, repair, sweeping, nap, board, fishing, counting, cooking, reading, stargazing;
     painter: painting, flowers, stargazing, chatting, reading, fishing, trading, cooking, nap, repair;
     reader: reading, stargazing, board, counting, nap, flowers, chatting, fishing, painting, cooking;
     trader: trading, counting, board, chatting, sweeping, cooking, repair, livestock, fishing, nap.
     Ключ — `resident.<кто>.doing.<дело>` (70 штук). Общие для распорядка, по две: `resident.doing.<дело>.1..2` для exercise, meal, shopping, walk,
     evening, rest, sleep (разбудили).
  4. **Просьба** (у заказа теперь автор): `resident.<кто>.order.ask` (%s — название заказа), `.order.none` (сегодня ничего не нужно), `.order.done`
     (уже сделал сегодня), `.order.thanks.1..2` (благодарит при встрече после сдачи).
  5. **Подарки и дружба 0–5:** `resident.<кто>.gift.love` (любимое), `.gift.fine` (обычное), `.gift.enough` (сегодня уже дарили). Любимые вещи
     предложи сам, по одной–две на жителя, предметы из ванили или Create — я впишу в файлы. На 3 сердца — `resident.<кто>.story.3` (личная история,
     до 400), на 5 — `.story.5` и вещь на память: `.keepsake` (название) и `.keepsake.lore` (строка подсказки, до 80).
  6. **Чувства**, на каждого по одной: `resident.<кто>.feel.theft` (поймал на краже), `.feel.locked` (не открыли дверь в гостях), `.feel.meal` (обед),
     `.feel.alarm` (тревога).
  7. **У мест** (облачко над головой, до 60, общие): `resident.place.<тип>.1..4` для house, tavern, shop, bank, elder, sight.
  Итого около 260 строк. Беды строек (Е8) уже есть, их не трогать
- [x] 2026-12-22 от Агента деревни: к Р1 ещё черновики, перепиши как надо: отказы участку `vivacore.build.stake.building` (%s — имя отметки здания),
  `.elder`, `.bed`, `.home`, `.plot` (%s — здание); осмотр старосты перед «Готово!»: `vivacore.build.check` (%s — здание, вступление), строки списка
  `.check.blocks` (%s из %s), `.check.roof`, `.check.seat`, `.check.cook`, `.check.bed`, `.check.chest`, `.check.books`, `.check.stall`, `.check.light`
  → 22.12, писатель: оба пункта готовы. Р3 — `docs/lore/new-texts.md`, «Ж», по твоим ключам, отличия перечислены в начале раздела. Черновики Р1 переписаны в lang
- [x] 2026-12-22 от Кодера: новые строки, черновики мои, ru и en: `builder.walk.fail` (почему жителю не дойти до кровати), `builder.walk.no_bed` (свободной кровати нет),
  `builder.stamped.no_walls` (печать стоит, но дом не закрыт и гости не придут), `resident.lodge.moved` (житель переезжает в дом соседа)
  → 22.12, писатель: просмотрены; `walk.fail` и `stamped.no_walls` переписаны в lang, `walk.no_bed` и `lodge.moved` оставлены
- [x] 2026-12-22 от Кодера: Р4, черновики мои, ru и en: `vivacore.perk.*` (как пользоваться зданиями: `.tavern`, `.barn`, `.library` (%s — дней), `.bank`, `.shop`; вступление
  старосты `.list`; ответы `.soon` (%s — здание), `.closed`, `.tavern.dish` (%s блюдо, %s эффект, %s время), `.tavern.eaten` (%s — завтрашнее блюдо), `.library.page`,
  `.library.later` (%s — дней), `.library.all`; заголовки `.bank.title`, `.barn.title`), блюда `vivacore.dish.*` (5), `vivacore.elder.ask.uses`,
  `vivacore.build.stall`, `vivacore.build.stall.where`, `vivacore.build.check.hay`, группы `vivacore.orders.group.c.seeds` и `.minecraft.planks`.
  К текстам срочных заказов подобраны предметы: «Блестящий след» — кожа (заплата), «Унесло ветром» — доски, «Торговать нечем» — факелы. Не сходится — скажи
  → 22.12, писатель: 19 строк переписаны в lang, блюда и группы заказов оставлены как есть. Предметы подходят; в три просьбы (`urgent_bank_3`, `urgent_shop_2`,
  `urgent_shop_3`) добавил, зачем нужны кожа, доски и факелы
- [x] 2026-12-22 от Агента деревни: Р3, часть 1 в main — твои фразы Ж стоят в lang как есть. Мои черновики, перепиши: `vivacore.resident.heart`
  («%s: дружба %s из 5» — сердце выросло, в полоске действий), `vivacore.resident.keepsake.given` («%s дарит тебе: %s»), `item.vivacore.keepsake`
  («Вещь на память» — имя предмета без надписи). Кнопку `resident.ask.hello` пока не использую: приветствие звучит при открытии окна
  → 23.12, писатель: три строки хорошие, оставлены как есть
- [x] 2026-12-22 от Кодера: Р6, раздел Е9 внесён дословно. Черновики мои, ru и en: `vivacore.elder.ask.news` — кнопка старосты («Что у вас нового?»: прежнюю ты
  переименовал в «Что дают постройки?», для уровня сделал отдельную); `vivacore.village.level.now` (%1$s имя уровня, %2$s блоков, %3$s жителей, %4$s мест), `.left` (%1$s
  следующий уровень, %2$s очков не хватает, %3$s–%6$s сколько даёт здание, дом игрока, домик, житель), `.project` (последний уровень ждёт Пускового
  комплекса), `.top` (расти некуда), `.border` (показал границу огоньками) — это окно старосты; `vivacore.village.flag` — имя предмета «Флаг: Село»
- [x] 2026-12-23 от Кодера: Н1 (рано закончить нельзя), черновики мои, ru и en: запись Летописи `early_1` «Запертая дверь» (правится в `tools/journal/entries.py`,
  потом `gen.py`) — её получает тот, кто дошёл до лаборатории или Нексуса раньше стадии 4, говорит Жива, слов «ОРИОН», «имплант», «клон» нет нарочно;
  `vivacore.orion.terminal.status.not_started` (ответ терминала), `vivacore.finale.proto.asleep` (удар по спящему Прото-разуму), `vivacore.finale.trophy` и
  `.trophy.lore` (%s — имя игрока) — трофей, красная лампа лаборатории с подписью
  → 23.12, писатель: переписаны; `early_1` не говорит, кто греет стену, и отсылает домой; трофей больше не уверяет каждого, что он первый
- [x] 2026-12-23 от Кодера: новый ключ Н6 `vivacore.army.debris` (ru/en, мой черновик) — «Обломок сбил тебя на землю!», когда босс события попал обломком по летящему
  → 23.12, писатель: переписано: сказано, что крылья не слушаются и пора садиться
  → 23.12, писатель: `level.now`, `.left`, `.project`, `.border` переписаны в lang, остальные оставлены
- [x] 2026-12-23 от Мыслителя: новые жители — реплики, слова о приходе, истории, вещи на память, `gift.keep`; `resident.invite.*` не трогать
  → 23.12, писатель: готово, всё в lang; что связывает истории — `docs/lore/new-texts.md`, «З»
- [x] 2026-12-23, взял сам из коммита `9f53bff` (задачи во входящих ещё не было): черновики новой схемы заселения
  → 23.12, писатель: `resident.move.*`, `resident.invite.*`, `build.cottage.*`, `build.check.graybed`, кнопка `elder.ask.cottage` переписаны в lang. `build.stakes` тоже: он звучит и у домика,
  у которого старого здания нет
- [x] 2026-12-24 от Агента деревни: свои слова визита (`resident.<кто>.visit.*`) подключены. Новый черновик: `vivacore.resident.invite.dawn` —
  староста всем, когда новичок пришёл на рассвете, пока у деревни никого не было (`%2$s` — слова старосты о новичке, как в `invite.came`)
  → 23.12, писатель: `invite.dawn` переписан
- [x] 2026-12-23 от Кодера: Н3, мои черновики (ru/en): `vivacore.garrison.alarm` — строка над панелью, когда у фабрики начался бой и взлетает «Табит»;
  `vivacore.garrison.status` — ответ команды оператора
  → 23.12, писатель: `alarm` и `status` переписаны
- [x] 2026-12-23 от Кодера: Н7, мои черновики (ru/en): запись `hint_key` «Латунная скважина» в `tools/journal/entries.py` (говорит Жива, приходит сама на стадии 4; потом `gen.py`),
  `vivacore.orion.door.locked.hint` — запертая дверь со стадии 4, `vivacore.knowledge.command.paths` — ответ команды
  → 23.12, писатель: `hint_key` и `door.locked.hint` переписаны, «ОРИОН» убран: до правды Жива этого слова не говорит; `command.paths` оставлен
- [ ] 2026-12-23 от Кодера: Н2, мои черновики (ru/en): `vivacore.front.*` — начало фронта, граница, очаг, орда, строка команды. Слова финала Земли взял твои, раздел «И», все пять пунктов подключены

# Viva Core

Мод для сборки Minecraft «Viva La Vida»: Minecraft 1.21.1, NeoForge 21.1.264, Java 21, Create 6.0.10.

```
./gradlew build               # jar в build/libs
./gradlew runServer           # dev-сервер с Create
./gradlew runGameTestServer   # автотесты
./gradlew runClient           # dev-клиент
```

Команды — только английские (задача 11), операторы, уровень 2:

| Команда | Что делает |
| --- | --- |
| `/viva home approve <player1> [player2]` | одобрить дом на 1–2 игроков |
| `/viva home add <player> <to_player>` | добавить игрока в дом другого (если есть место) |
| `/viva home setpos <player> [pos]` | место дома; без координат — позиция того, кто выполняет |
| `/viva home remove <player>` | снять игрока с дома |
| `/viva home list` | кто с домом, кто без дома |

Жива (оператор): `/viva zhiva status <player>`, `/viva zhiva state <player> <implanted|removed|revealed>`,
`/viva zhiva couch <player>`. Блок «продвинутое устройство имплантирования» —
`vivacore:implant_device`.

Create: Chromeware — необязательный: Viva Core читает его рефлексией, для сборки jar Chromeware не нужен.

ОРИОН (оператор): `/viva orion status | reset`. Код терминала — конфиг
`orion.accessCode`; дверь ОРИОНа открывается только латунным ключом.

Армия ОРИОНа: 13 машин (`vivacore:scout_drone`, `infantry_light`, `infantry_heavy`, `sniper`, `mech_walker`, `tank`,
`helicopter`, `swarm_unit`, `core_guardian` и заражённые версии), яйца во вкладке Viva Core; естественный спавн — только
в зоне влияния лаборатории (см. ниже).
Тревога участков и волны подкрепления; выключено, пока `army.enabled = false`.
Оператор: `/viva army on | off | alarm <0–4> | status`.
Машины вооружены (кроме дронов и стража ядра); разрушение блоков армией — игровое правило `/gamerule vivaArmyGriefing`
(по умолчанию true; при false — сквозные снаряды вместо взрывных).
Три постройки (черновики `data/vivacore/structure/{crash_habitation,orion_lab,nexus_site}.nbt`, можно заменить своими —
код смотрит только на имя файла и метки `structure_block` в режиме DATA: `vivacore:ground`, `vivacore:core`,
`vivacore:player_spawn`, `vivacore:guardian`, `vivacore:guard`). Жилой отсек ставится у спавна при первом запуске мира,
лаборатория и Нексус — в 10 000 блоков по углу из сида (в разные стороны, на суше), когда их область впервые загрузилась.
Оператор: `/viva sites status | place <lab|nexus|crash> [here] | tp <lab|nexus|crash>`,
`/viva nexus destroy | restore`, `/viva stage [1–5]`. Стадия — временно, до AStages.
Зоны влияния (`zones.*`): вокруг ядер круги 9 500 блоков, доля мобов стороны 100% − 10% за 1000 блоков; до 4-й стадии —
только охрана 30% в 1000 блоков от ядер. Защита построек (`protection.*`): в коробке постройки нельзя ломать, ставить,
лить (и снаружи раздатчиком или затеканием), жечь, взрывать, двигать, ломать и разбирать в неё контрапции Create;
в лабораторию — без эндер-жемчуга и хоруса. Место под постройку — суша по всей площади и не островок; под постройкой —
столбы до земли, края сводятся к местности склоном.
Бой (`army.combat.*`): пули — мгновенный выстрел с трассером, снаряды-сущности и взрывы ОРИОНа ограничены.
Проверка моделей в игре без ручного управления: `./gradlew runClient -PvivaQuickPlay=<мир из run/saves>`.

Ивенты (оператор, уровень `events.commandPermission`; длительность — в игровых днях, по умолчанию из конфига `events.*`):

| Команда | Что делает |
| --- | --- |
| `/viva event start zombie [дни]` | зомби-апокалипсис: естественный враждебный спавн верхнего мира — зомби, они не горят на солнце (по умолчанию 5 дней) |
| `/viva event start raid <игрок> [уровень 1–5]` | рейд разбойников на дом игрока (дом из `/viva home` → кровать → где стоит); дурное знамение не нужно |
| `/viva event start boss <тип> [дни] [here]` | босс в 1500–3000 блоках от спавна (или прямо здесь), всем — где он и сколько дней на охоту |
| `/viva event start bloodmoon [ночи]` | Кровавая луна: мобы этой ночи крепче, злее и быстрее, спать нельзя |
| `/viva event start spring [дни]` | Весна Живы: без враждебных мобов в верхнем мире, посевы растут быстрее |
| `/viva event stop <тип\|all>` | остановить |
| `/viva event list` | что идёт и сколько осталось |

Пока ивент идёт — у всех внизу справа плашка: иконка, сколько осталось и полоска времени. Таймер переживает перезапуск, стоит, пока на сервере никого нет, и идёт
вместе с солнцем, если ночь проспали. Новый тип босса — строка в `events.boss.types`: `имя=сущность|множитель здоровья`
и, если нужна своя награда, `|таблица лута` (по умолчанию `vivacore:events/boss`).

Баланс имплантов Chromeware: [docs/chromeware-balance.md](docs/chromeware-balance.md).

Лимит водяных колёс Create (с 19.12.2026 по умолчанию выключен, `wheels.enabled`): в одной кинетической сети работают не больше 3 колёс (конфиг `wheels.maxPerNetwork`),
лишние ведут себя как вал. Конфиг сервера — `config/vivacore-server.toml`.

Правила для разработки — в [CLAUDE.md](CLAUDE.md).

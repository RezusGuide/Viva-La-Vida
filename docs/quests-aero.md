# Квесты и крафты Aero SMP 2 — разбор для «Viva La Vida 2» (задача 17)

Разобрано 15.12.2026 по файлам инстанса Aero SMP 2 1.0.7 (`config/ftbquests/quests`, `kubejs`, `datapacks`). Квесты
**не правились** — сначала решение Батыра. Номера теста в «09 Тесты» нет.

## Что важно сразу

- **Лора у Aero в квестах нет.** 753 квеста в 24 главах — это обучение модам: короткая подсказка к предмету, иногда
  шутка («WHO IS THE MUFFIN MAN!?», «DRONE INNIT!», «Its not magic its SCIENCE»). Их «свой лор» — только глава
  WELCOME: участники их SMP со ссылками «подпишись на YouTube» и советы про Starter Structures / Flashback.
  Значит, переписывать под наш лор почти нечего: обучение крафтам оставляем, их сервер убираем.
- **Квесты только на английском** (`lang/en_us.snbt`, русского нет). Перевод 753 квестов — отдельная работа: у ~440
  квестов текста нет вовсе (название берётся из предмета, а предметы переведены самими модами), с текстом — ~310.
- **3 главы — про моды, которых в Aero нет**: MineColonies, NEW AGE, Trading Floor (пустая). Это остатки старых версий
  сборки: в квестах вместо предметов `ftbquests:missing_item`.
- В lang есть названия глав, файлов которых нет (Tetra, Immersive Armors, «awddaw», второй Propulsion) — мусор,
  игрокам не виден.
- Квесты Create и других модов видны с первой минуты — а у нас Create открывается на стадии 3 (знания). Награды
  предметами не обходят запрет: без знания предметом не воспользоваться. Но лучше прятать главы до стадии
  (FTB Quests: зависимость главы или задача-«стадия»; как связать с AStages — проверить отдельно).

## Таблица глав

| Глава (файл) | О чём | Квестов | Их шутки / их лор | Завязано на их лор? | Предложение |
|---|---|---|---|---|---|
| WELCOME (`welcome_chapter`) | Приветствие их SMP, 11 участников со ссылками на YouTube, совет про шейдеры/Voxy, совет выключить Starter Structures | 14 | Их сервер, реклама каналов | Нет (крафтов нет) | **Убрать**, вместо неё — наше приветствие (черновик ниже) |
| Create (`create_58fd…`) | Дерево Create: валы, логистика, поезда, упаковки | 106 | Текстов нет | Нет | Оставить; спрятать до стадии 3 |
| Aeronautics (`aeronautics`) | Simulated / Aeronautics / Offroad: подшипники, сенсоры, пропеллеры, колёса, левитит | 55 | Мелкие шутки («SCIENCE», «MAVRICS») | Нет | Оставить; шутки можно убрать при переводе |
| Aeroworks (`aeroworks`) | Пульты и модули управления | 15 | Нет | Нет | Оставить |
| Flight Control (`flight_control`) | Create Flight Control | 22 | Нет | Нет | Оставить |
| Propulsion (`propulsion`) | Create Propulsion | 17 | Нет | Нет | Оставить |
| Gadgets n' Gizmos (`gadgets_and_gizmos`) | Двигатели-трастеры, гаджеты | 66 | Картинки-заголовки Aero (`kubejs/assets/.../gg_*.png`, «get-this-asap») | Нет | Оставить; картинку «get-this-asap» проверить глазами |
| Deep Seas (`create_deep_seas`) | Подлодки | 22 | Нет | Нет | Оставить |
| BIG CANNONS (`create_big_cannons`) | Пушки, снаряды, CBC: Advanced Technologies | 69 | Нет | Нет | Оставить; сюда же ляжет CBC Cryo-Cannon (против Spore) |
| Diesel Generators (`create_diesel_generators`) | Нефть, дизель | 23 | «P O N D E R», «OIL» | Нет | Оставить |
| Stuff and Additions (`create_stuff_and_additions`) | Огнемёт, дрель, дрон, крюк | 22 | «BURN IT ALL DOWN», «DRONE INNIT!» | Нет | Оставить |
| Crafts and Additions (`crafts_and_additions`) | Электричество Create Crafts & Additions | 9 | Нет | Нет | Оставить |
| Connected (`connected`) | Create Connected | 26 | «a clutch but backwards» | Нет | Оставить |
| Enchantment Industry (`enchantment_industry`) | Жидкий опыт, принтер книг | 14 | Нет | Нет | Оставить |
| Confectionary (`confectionary`) | Сладости Create Confectionery | 30 | «WHO IS THE MUFFIN MAN!?» | Нет | Оставить |
| Farmers Delight (`farmers_delight`) | FD + Rustic Delight + Slice and Dice | 22 | Нет | Нет | Оставить; первый квест — кремнёвый нож, как наш старт стадии 1 |
| Mob Spawners (`mob_spawners`) | Create Mob Spawners | 4 | Нет | Нет | Оставить |
| Sophisticated (`sophisticated_systems`) | Рюкзаки и хранилища Sophisticated | 53 | Нет | Нет | Оставить |
| Handy Stuff! (`handy_stuff`) | Палочки строителя, компасы, гамаки, урны, паксели | 34 | Нет | Нет | Оставить |
| Synaxis (`synaxis`) | Synaxis | 10 | Картинка-заголовок Aero | Нет | Оставить |
| CC:Tweaked (`cc_tweaked`) | Компьютеры и черепахи | 22 | Картинка-шутка `cc_turtle_joke` | Нет | Зависит от решения про CC:Tweaked: убираем мод — убираем главу |
| Minecolonies (`minecolonies`) | Колонии NPC | 66 | Нет | Нет | **Убрать**: мода нет, предметы — `missing_item` |
| NEW AGE (`new_age`) | Create: New Age (магниты, реактор) | 32 | Нет | Нет | **Убрать**, если New Age не переносим; переносим — оставить |
| Trading Floor (`trading_floor`) | — | 0 | — | — | **Убрать**: пустая, мода нет |

Итого: убрать 3–4 главы (WELCOME, Minecolonies, Trading Floor, NEW AGE без New Age; CC:Tweaked — по решению о моде),
остальные 19–20 оставить и перевести. Переписывать под лор нечего, кроме приветствия.

### Черновик нашего приветствия (вместо WELCOME, Батыр правит)

- «Ты очнулся» — ты выбрался из отсека разбитого корабля. В голове — голос Живы, она поможет.
- «Летопись» — нажми O: здесь твои знания и заметки. Без знания вещь не сделать и не надеть.
- «Кот» — у каждого свой кот. Позвать — Alt+R. В космос он не полетит.
- «Производительность» — совет из их WELCOME оставить: шейдеры (K) и Voxy (настройки видео) выключаются, если мало FPS.

## Крафты и данные, которые Aero поменяли

| Что | Где | Что делает | Оставить? |
|---|---|---|---|
| Удалён рецепт `create_ultimate_factory:crushing_netherite` | `kubejs/server_scripts/netherite remove.js` | Нельзя дробить незерит в Create Ultimate Factory (видимо, дюп) | Оставить |
| Дробление призмарина → 4 осколка | `kubejs/data/create/recipe/crushing/prismarine.json` | Новый рецепт | Оставить |
| Дробление багрового гриба → 5 адского нароста + 10 % огненного порошка | `.../crushing/wart.json` | Новый рецепт (адский нарост без Незера) | На решение: упрощает Незер |
| Помол багрового гриба → 2–3 адского нароста | `.../milling/wart.json` | То же, жерновом | На решение, вместе с предыдущим |
| Наполнение известняка водой → выветренный известняк (Design n' Decor) | `.../filling/weathered_limestone.json` | Декор | Оставить |
| Копчение гнилой плоти → кожа | `.../smoking/leather.json` | Новый рецепт (в коптильне) | Оставить |
| Генераторы булыжника: глубинный сланец, булыжный сланец, земля, известняк | `kubejs/data/createcobblestone/generator_types/*` | Типы генератора Create Cobblestone | Оставить; земля из генератора — на решение (бесконечная земля) |
| Давление воздуха в Верхнем мире по высоте | `datapacks/shvairPressure.zip` | Физика Sable/Aeronautics: давление от −64 (1,45) до 460 (0) | Оставить: от него зависит полёт |
| Листва — прочная для физики | `datapacks/sturdy_leaves.zip` | Свойства листвы для Sable | Оставить |
| Пустые примеры KubeJS | `kubejs/*/main.js` | «Hello, World!» | Не важно |

`datapacks/` в корне инстанса сам никто не подхватывает (проверено 15.12: в сборке нет Global Packs / Open Loader / Paxi,
в `config/` нет ссылок на эту папку; глобальная папка Moonlight — `moonlight-global-datapacks/` — пуста). Для одиночной
игры их добавляют при создании мира, на сервере они лежат в `world/datapacks/` (в серверном паке уже там). Если
положить оба zip в `moonlight-global-datapacks/`, Moonlight будет включать их в каждый мир сам — решение Батыра.

## Сделано 15.12 (сверка с планами)

- WELCOME заменена главой `viva_welcome` (тот же id главы): «Ты очнулся», «Летопись», «Кот», «Если мало FPS» —
  тексты в `lang/en_us.snbt` и новом `lang/ru_ru.snbt`. Батыр правит.
- Убраны главы Minecolonies, NEW AGE, Trading Floor и их строки lang; квест «мегафакел» (Torchmaster убран из сборки).
  Копия квестов до правок — `Viva La Vida 2/убрано/config/ftbquests-15.12/`.
- 4 рецепта Create из таблицы выше были в формате 1.20 (`item`, `processingTime`, жидкость без `type`) и не грузились —
  переписаны под Create 6 (`id`, `processing_time`, `neoforge:single`). Старые — `убрано/kubejs-create-recipes-1.20/`.
- Квесты и kubejs одинаковые в клиенте и в папке `сервер`.


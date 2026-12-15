# Еда и техника: старая сборка «Viva La Vida» против Aero SMP 2 1.0.7 (задача 17)

Сравнение по предметам: имена предметов из lang (en_us) всех jar старой сборки сверены с lang всех jar новой базы
(«Viva La Vida 2» = Aero SMP 2 1.0.7 − Axiom − Starter Structure + наши моды). Совпадение — по английскому имени,
поэтому «есть в Aero» значит «есть предмет с таким именем» (мод-источник — в скобках), а не «тот же рецепт».
Скрипт и сырые данные — в рабочей папке агента (`t17/items.py`, `items.json`), в репозиторий не кладутся.

**Ничего из этого в новую базу не перенесено** — по задаче 17 сначала решение Батыра.

## Еда

| Мод старой сборки (jar) | Предметов | Есть в Aero | Что даёт / примеры того, чего в Aero нет |
|---|---|---|---|
| Create Food 3.0.0 | 812 | 29 (шоколад и карамель — Create, основа торта — Create Crafts & Additions) | ~780 блюд, соусов, кремов: Alfredo Sauce, Apple Cheesecake, кремы и кастарды как жидкости |
| Create: Garnished 0.1.7.4 | 193 | 6 (карамель, имбирное тесто — Create; блины — Rustic Delight) | орехи (Almond…), пыльца, «Allows certain mobs to drop extra» — нож-насадка на бактанк |
| Create Cafe 1.4.3 | 196 | 4 (кофе, кофейные зёрна — Rustic Delight) | чаи и молочные чаи из фруктов (Aloe/Apple/Apricot Tea…), вёдра чая |
| Create Winery 2.0.3 | 70 | 0 | вина и сидр: сусло, брожение, Bordeaux, Cabernet, Champagne, Cider |
| Create Factory 0.7b | 54 | 0 | конфеты: карамельные/шоколадные яблоки, рулеты, вафли, банки |
| Mechanical Confection 0.3.0 | 19 | 0 | торты-шестерёнки в формах (Cog Cake), лопатка кондитера |
| Create Chocolate Fountain 1.1.0 | 1 | 0 | шоколадный фонтан |
| Some Assembly Required 5.2.8 | 38 | 0 | бутерброды и бургеры «собери сам» |
| Create Wrapped 1.0.3 | 21 | 8 (подарки — Supplementaries, имбирный пряник — Create) | обёрточная бумага, сосновые шишки, леденцы |
| Create: Integrated Farming 1.4.3 | 21 | 0 | насесты для кур/уток/гусей, рыболовная сеть на контрапции (и в лаве) |
| Mechanical Botany 1.1.3 | 11 | 0 | механический компостер и инсолятор (выращивание растений машиной) |
| Create Central Kitchen 2.6.2b | 0 | — | без своих предметов: связка Create с Farmer's Delight (готовка в машинах) |
| Create: Aquatic Ambitions 2.0.4 | 8 | 0 | призмариновый сплав, клетка проводника, «подозрительный камень» |

**Есть в Aero из еды:** Farmer's Delight, Rustic Delight (кофе, блины), шоколад/карамель/пряник Create, Create Crafts
& Additions (основа торта), Supplementaries.

## Техника и энергия

| Мод старой сборки (jar) | Предметов | Есть в Aero | Что даёт / чего в Aero нет |
|---|---|---|---|
| Create Diesel Generators 1.3.15 | 155 | **155 — весь мод есть** (в Aero 1.3.16) | — |
| Create: New Age 1.2.0 | 59 | 6 (медный провод — Crafts & Additions, корпус реактора — Create Nuclear, магнит — Create, двигатель Стирлинга — DnDesires) | энергайзеры, моторы, солнечные нагревательные пластины, ториевый реактор и катушки |
| Electro Energetics 1.1.4 | 149 | 16 (аккумулятор, конденсатор, коннектор, провод — Crafts & Additions) | генераторы-альтернаторы, щиты, амперметры, электромоторы, предохранители |
| Power Grid 0.6.2 | 183 | 19 (конденсатор, мотор, провод — Crafts & Additions; плата — Spore) | электросеть с лампами-триодами, портативные батареи, инструменты на энергии |
| Petrochem 1.3.3 | 138 | 20 (асфальт, дизельный двигатель — Diesel Generators; бронза — Big Cannons) | перегонка нефти: бутан и газы, «Blaze Candy», кожух бассейна |
| Create Metalwork 3.0.0 | 177 | 6 (жидкая бронза и чугун — Big Cannons) | пыль и дроблёная руда многих металлов, литьё |
| GnKinetics 1.0m | 31 | 4 (шестерня — Create; кривошипы — DnDesires) | шестерни: латунные, промышленные, червячная, планетарная, кольцевая, магнитная |
| Create Optical 0.4.2 | 27 | 1 (оптический датчик — Create) | лучи и линзы: конденсатор луча, фокусёр, модулятор, голограммы |
| Create Generators 1.2.5 | 0 | — | своих предметов в lang нет (генераторы на чужих блоках) |
| Create Blaze Burner Fuels 1.0.2 | 25 | 0 | топливо горелки: брикеты, кокс, «огненный» уголь |
| Create Fantasizing 1.2.1 | 54 | 1 | компактные двигатели, расставлятель блоков, рубка дерева целиком |
| Create Springs 1.2.1 | 89 | 2 | пружинные инструменты, пружинная пушка, портативный вентилятор |

**Есть в Aero из техники:** Create Crafts & Additions (электричество), Create Nuclear, Diesel Generators, DnDesires,
Create Big Cannons, Create Aeronautics + Sable, Create Propulsion, AeroEngine, Create Thrusters, Simulated, Synaxis.

## Транспорт, торговля, остальное

| Мод старой сборки | Есть в Aero | Комментарий |
|---|---|---|
| Immersive Aircraft 1.7.0 (40 предметов) | нет (винт — Create, гироскоп — Aeroworks) | самолёты; в Aero летают на Aeronautics + Sable |
| Create Ornithopter Glider 1.2.1 (34) | нет | планеры-орнитоптеры |
| Create Kart 3.1.0 (100) | нет | карты |
| Create Train Parts 0.5.2 (17), Railways Navigator (44), Bits'n'Tracks (78) | нет | детали поездов, табло, гусеницы-«грузеры» |
| Escalated 1.3.2 (11) | нет | эскалаторы, траволаторы |
| Create Stockmarket 1.1.1, Tradeworks 1.0.7, Trading Floor 3.0.16, Trading Post | нет (полки — Handcrafted) | биржа и торговля с жителями |
| CM Package Couriers 2.3.1 (17) | частично: Portable Stock Ticker — Create Mobile Packages | картонные самолётики-курьеры |
| Drive by Wire 0.3.0 + Typewriter | частично: кабель — Create Propulsion, кусачки — Drive by Sable | хабы контроллеров |
| Backpacked 3.0.5 | рюкзаки — Sophisticated Backpacks | |
| Quark 4.1 (914) | 52 по имени (Chipped, Farmer's Delight, Supplementaries, Create) | вертикальные плиты, сундуки из всех пород, корунд, новые камни, мобы |
| Corpse 1.1.22 | в Aero — ragdoll_corpse (тело-рэгдолл) | |
| Create Framed (569), i_architecture (174), Pipe Organs (76), Create Things & Misc (112) | частично (Create Deco, Supplementaries) | декор, органы, паруса |
| Create: Deep Dark 3.0.2 (26) | нет | эхо-броня, эхо-торт |
| OPAC, Xaero's Minimap/World Map | в Aero — FTB Chunks (приват и карта) | Viva Core работает через события NeoForge — см. задачу 17, проверка 34 |

## Полный список модов старой сборки, которых нет в новой базе (107 jar)

aerocopycats, Aoc_Core, backpacked, BHMenu, bits_n_tracks, blueprint, boatiview, boatload, caelus, chunkactivitytracker,
cmpackagecouriers, configurable, ConfiguredDefaults, continuity, coppersplashing, corpse, CraterLib, create-central-kitchen,
create-integrated-farming, create-new-age, create-stockmarket, create_aquatic_ambitions, create_blaze_burner_fuels,
create_chocolate_fountain, create_deep_dark, create_factory, create_fantasizing, create_generators, create_kart,
create_optical, create_things_and_misc, create_train_parts, create_winery, create_wrapped, createaeronauticscurios,
createcafe, CreateFastSchematicCannon, createfood, createframed, creategarnished, createmechanicalconfection,
createmetalwork, createornithopterglider, createprism, createrailwaysnavigator, createsprings, CutThrough, dragonlib,
drivebywire, drivebywire-typewriter, e4mc, EasyAnvils, EasyMagic, electroenergetics, entityculling, EpheroLib, escalated,
EuphoriaPatcher, extra_create_recipes, framework, ftb-filter-system, ftb-xmod-compat, gallery, GnKinetics, Highlighter,
i_architecture, Iceberg, idas, immersive_aircraft, integrated_stronghold, IrisSearch, JadeAddons, lootintegrations,
mechanical_botany, neruina, netherportalfix, NoChatReports, NoChatRestrictions, nowheel, open-parties-and-claims, Paxi,
personality, petrochem, PickUpNotifier, pipeorgans, powergrid, puzzleslib, Quark, reliable_recipes, reliable_remover,
ResourcePackOverrides, sable_sa_compat, sablexaeromaps, serverbrowser, shtreimel, SimpleRPC, skinlayers3d, smoothchunk,
someassemblyrequired, TerraBlender, tradeworks, trading_floor, TradingPost, VisualWorkbench, xaerominimap, xaeroworldmap,
YungsApi.

Из них библиотеки и служебные (переносить отдельно не нужно — только если понадобится мод, который их требует):
blueprint, configurable, CraterLib, dragonlib, EpheroLib, framework, Iceberg, puzzleslib, YungsApi, TerraBlender, Paxi,
ConfiguredDefaults, ResourcePackOverrides.

# Деревня фелинов, староста и магия (задача 24)

Деревню строит Батыр в мире сервера; шаблона и автопостановки нет.

## Команды (оператор)

| Команда | Что делает |
|---|---|
| `/viva admin village set [x y z]` | точка деревни (и куда смотреть — взгляд оператора) |
| `/viva admin village protect <угол> <угол>` | защитить коробку; `unprotect` — снять |
| `/viva admin village info` | точка, коробка, староста |
| `/viva admin village forget <игроки>` | дорога к деревне начнётся у них заново |
| `/viva admin elder place` / `remove` | староста там, где стоит оператор; он один на сервер |

Игроку: `/viva village` — где деревня. Метка «Деревня» — на первой странице Летописи и в журнале.

## Как устроено

- **Возрождение.** Нет своей кровати (или она сломана) — в деревне, со своей — дома. Спавн мира не меняется (капсула). `village.respawn`.
- **Защита** — та же, что у построек (`SiteProtection`), ровно коробка, без запаса: берите углы с запасом по высоте. `village.protect`;
  работает, только если включено и `protection.enabled`.
- **Дорога.** Раз в секунду и только у тех, кто ещё не был в деревне. Кот форка (`BoryaApi.lead`, с vlv.4) идёт впереди и ждёт отставшего;
  нет кота — остаётся метка. Ближе `village.radius` (24) — дошёл. Кот бросает дорогу через `village.leadMinutes` (20).
- **Староста** — обычный кот с меткой `vivacore_elder`: без ИИ, неуязвим. Заказы открывает те же, что доска (`docs/orders.md`).
  Сказания — записи журнала `tale_1…5` по стадиям сервера.
- **Портреты** — `textures/gui/village/`: `elder.png` и семь жителей (`small/resident_N.png`, рядом с просьбами). Одна картинка на все эмоции.
  Это чужие персонажи (их дал Батыр), а репозиторий открытый, поэтому **в git их нет**: исходники в `art/village/private/`,
  готовит `art/village/make_portraits.ps1`. Jar для игры собирать в `C:\dev\viva-core`. В другой копии у старосты будет наша
  картинка `gui/elder/neutral.png`, а у просьб — ничего.

## Магия: Drawn Magic (`glyphcast` 1.1.0)

Колдуют клавишей, предмет не нужен, поэтому закрыт не только `glyphcast:spell_tome`. Знание `druzhba_eto_magiya` даёт **только староста**:
стадия сервера ≥ `village.magicStage` (2) и `village.magicOrders` (16) выполненных заказов. Страницы, кристаллы и общая выдача его не несут.

| Миксин | Куда | Зачем |
|---|---|---|
| `GlyphCastMixin` | `SpellCaster.handleCast` | без знания сервер не колдует |
| `GlyphSchedulerMixin` | `ServerScheduler.tick` | отложенные части заклинаний тоже считаются магией |
| `GlyphTeleportMixin` | `McServer.teleport` | рывок не заносит снаружи в закрытую лабораторию |
| `GlyphTomeGiftMixin` | `TomeGift.onLogin` | мод не дарит книгу при входе (её даёт староста) |
| `GlyphDrawMixin`, `GlyphTomeMixin` (клиент) | `DrawingController.enter`, `ClientSetup.openTome` | сообщение вместо рисования и книги |

Пока идёт заклинание, `LevelSetBlockMixin` не меняет блоки в защищённых местах. Все миксины необязательные (`@Pseudo`, `require = 0`): после
обновления мода они могут молча перестать работать. Проверка: jar в `run/mods` → `runGameTestServer` (`drawnMagicIsLocked`).
Клавиши — `docs/keys.md`. Перевод — `assets/glyphcast/lang/ru_ru.json`.

Проверка: `VillageGameTests` (номеров в «09 Тесты» нет). Сцена: `-PvivaDevAction=village -PvivaDevShots=90,160,230,290,330`.

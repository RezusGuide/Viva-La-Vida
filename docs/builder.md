# Кот-строитель и его бумаги (заметка 29, Р2)

Пакет `builder/`. Номеров в «09 Тесты» нет — `BuilderGameTests`.

## Роль

- Ники — `builder.nicks` в `vivacore-server.toml` (список, регистр не важен). По умолчанию пусто: имя — Бимбус Старший (выбрал Батыр 22.12), ник `Bimbus_Senior` — предложение, впишем, когда будет аккаунт. Права оператора роль не даёт.
- `Builder.is(Player)` — и на клиенте (список приходит с конфигом сервера); `Builder.is(server, UUID)` — для тех, кто не в сети: офлайн-UUID ника, запомненные ники `HomeData`, кэш имён. Интернет не спрашивает.
- Для игры он не участник. Новое место, где перебираются игроки, должно его пропускать (`Builder.is`, для врагов — `Builder.untouchable`):

| Что | Где исключён |
|---|---|
| испытание стадии и пороги событий | `StageTrial.missing` (через него — процент, стержни, проект, `StoryEvents`) |
| сам ничего не изучает, подвиги и общий счёт машин | `Learning.learns`, `Feats` |
| армия: цель, тревога, волны, след, сейсмодатчики, дроны | `Factions`, `Army`, `Perception`, `Infection`, `Seismic`, `ScoutDrone`, `SpotterDrone` |
| любые мобы | `LivingChangeTargetEvent` в `Builder` |
| события: метеориты, вспышка, «Фабрика заметила», рейды, ракета; таймеры стоят, если в сети только он | `EventWorld.survivors`, `Builder.players` |
| кот, окно с его именем | `EntityJoinLevelEvent` в `Builder`, `VivaClient` |
| записка ОРИОНа, реплики Живы, дорога к деревне, ожидание старосты | `Orion`, `ZhivaStory`, `Village.await`, `Elder.awaited` |
| репутация, список «без дома» | `Reputation.ignored`, `HomeCommands` |

- Имя над головой, в чате и в списке игроков — `vivacore.builder.name`.

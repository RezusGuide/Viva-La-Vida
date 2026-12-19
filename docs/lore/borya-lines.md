# Форк кота: список правок

Сам форк (`C:\dev\borya-fork`) писатель не трогает. Правит кодер, ключи и `%s` не меняются. Остальные строки `borya_local.vlv.*` в голосе.

**Зачем.** Фелины не знают слов «космос», «ракета», «Земля» как планета (`knowledge-matrix.md`). Для кота есть «небо» и «наверху».

| Ключ `borya_local.vlv.` | Что не так | ru | en |
|---|---|---|---|
| `summon.no_cat` | клавиша старая: в сборке колесо общения на Alt+E | У тебя ещё нет кота. Нажми клавишу общения (Alt+E), чтобы познакомиться. | You don't have a cat yet. Press the talk key (Alt+E) to meet one. |
| `summon.space` | «на Земле», «в космос» | %s остался внизу и ждёт тебя. Выше облаков он не полетит. | %s stayed below and is waiting for you. He won't go above the clouds. |
| `space.leave.1` | «космос», «на Земле» | Туда? Нет. Я кот. Коты живут там, где есть крыши. Я подожду дома. | Up there? No. I'm a cat. Cats live where there are roofs. I'll wait at home. |
| `space.leave.3` | «космос» | Я неба не люблю. Совсем. Возвращайся скорее, я буду ждать. | I don't like the sky. At all. Come back soon, I'll be waiting. |
| `space.leave.4` | «ракета», «космос» | Эта штука громкая. А наверху пусто. Я остаюсь. Привези мне что-нибудь. | That thing is loud. And it's empty up there. I'm staying. Bring me something. |
| `space.leave.2` | «лети сам» — род игрока | Там нет травы, нет мышей и дышать нечем. Я посторожу кровать. | No grass, no mice and nothing to breathe up there. I'll guard the bed. |
| `space.back.1` | «космос»; род игрока | Это ты! Небо тебя не съело. Хорошо. | It's you! The sky didn't eat you. Good. |
| `space.back.2` | «звёздами» — оставить можно, но у фелинов звёзды пахнут гарью | Пахнешь гарью и железом. Фу. Но я рад. | You smell of ash and iron. Yuck. But I'm glad. |
| `leave.aircraft.3` | «керосин» — слово людей | Ты пахнешь горелым маслом. Но ты здесь. Хорошо. | You smell of burnt oil. But you're here. Good. |
| `loud.4` | род кота: «прижала» | Опять стреляют! Уши прижал, не обращай внимания. | без изменений |

**Не в lang:** строки занятия кота (`m.activity = "…"` в `Borya.java`, `VlvLead.java`, `VlvShips.java`) зашиты в коде по-русски, в английской игре они останутся русскими. Вынести в lang. Заодно `VlvShips.java:134`: «Иду к тебе на корабль» → «Иду к тебе на палубу» / “On my way to your deck”.

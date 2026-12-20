# Новые тексты, которым нужен код

Тексты готовы, в lang их пока нет: ключ без кода никто не увидит. Кодер заводит ключи, тексты берёт отсюда дословно.
Имена ключей — предложение. Портрет — повод окна Живы. Очередь по важности: А → Б → В → Г.

## А. Жива говорит с первой минуты

Сейчас до первых уровней близости Жива не произносит ни слова, и правда о ней никого не ранит. Нужны реплики до близости.
Канал — `ZhivaVoice.dialog`. Каждая звучит **один раз на игрока**, кроме помеченных «иногда». В состоянии REMOVED молчит.

| Ключ | Когда | ru | en |
|---|---|---|---|
| `zhiva.first.wake` | первый вход, через несколько секунд | Тише. Не вставай рывком. Руки целы? Хорошо. Вон там свет, иди на него. | Easy. Do not stand up too fast. Are your hands all right? Good. There is light over there. Go to it. |
| `zhiva.first.outside` | первый раз под открытым небом | Это трава. Можно потрогать. Я подожду. | That is grass. You can touch it. I will wait. |
| `zhiva.first.name` | через 10 минут игры | Меня зовут Жива. Ты об этом не спрашиваешь, но вдруг захочешь позвать. | My name is Zhiva. You have not asked, but you may want to call me someday. |
| `zhiva.first.night` | первый закат вне дома | Темнеет. Найди стены, хоть чужие. До утра я посчитаю твои вдохи. | It is getting dark. Find walls, even someone else's. I will count your breaths till morning. |
| `zhiva.first.house` | игрок впервые поспал в кровати | Теперь есть куда возвращаться. Запомни это чувство. Я тоже запомню. | Now there is somewhere to come back to. Remember how that feels. I will too. |
| `zhiva.first.death` | первое возрождение | Я считала и сбилась. Не делай так больше. Вещи при тебе. Я тоже. | I was counting and I lost count. Do not do that again. Your things are with you. So am I. |
| `zhiva.first.friend` | рядом впервые другой игрок | Я знаю это дыхание. Неровное, зато смех громче всех. | I know that breath. Uneven, but with the loudest laugh of all. |
| `zhiva.first.village` | первый разговор со старостой | Они приносили вам одеяла. Я помню только тепло и не знала, чьё. | They brought you blankets. I only remember the warmth. I never knew whose it was. |
| `zhiva.back` | вход после 3+ суток отсутствия, иногда | Тебя не было. Я не считала дни. Хорошо, считала. | You were gone. I was not counting the days. All right, I was. |
| `zhiva.long_work` | 2 часа без сна и еды, иногда | Ты давно на ногах. Камень никуда не денется, он терпеливый. | You have been up for a long time. The stone is not going anywhere. It is patient. |
| `zhiva.quiet` | раз в несколько дней, вечер, игрок дома | Послушай, как тихо. Мне раньше тишина не нравилась. | Listen how quiet it is. I used not to like the quiet. |

`first.death` звучит один раз. Дальше Жива о смерти молчит, иначе строка превратится в шутку.

### Стадии (всем, один раз, когда стадия открылась)

| Ключ | ru | en |
|---|---|---|
| `zhiva.stage.2` | Вы больше не спрашиваете, как разжечь огонь. Вы спрашиваете, что на нём сварить. Мне это нравится. | You no longer ask how to light a fire. You ask what to cook on it. I like that. |
| `zhiva.stage.3` | Колесо вертится само, без ваших рук. Запомните, с чего это началось. Потом расскажете мне, не жалко ли. | The wheel turns by itself, without your hands. Remember how it began. Later, tell me if it was worth it. |
| `zhiva.stage.4` | Скоро вы начнёте спрашивать о том, о чём я молчу. Спрашивайте. Только не все сразу. | Soon you will start asking about the things I keep quiet about. Ask. Just not all at once. |
| `zhiva.stage.5` | Небо открыто. Я держала вас за руку, а теперь вижу, что это вы держите мою. | The sky is open. I thought I was holding your hand. Now I see you are the one holding mine. |

## Б. После правды голос другой

`zhiva.event.*` и `zhiva.bond.warn.*` звучат одинаково до и после. Нужно: если состояние REVEALED и есть ключ с `.after`, взять его.

| Ключ | ru | en |
|---|---|---|
| `zhiva.event.nuke.after` | ОРИОН выбрал цель. Я слышу отсчёт, он ровный, как пульс у спящего. Уходите оттуда или введите код. | ORION has picked a target. I hear the countdown, as even as a sleeper's pulse. Get out of there, or enter the code. |
| `zhiva.event.outbreak.after` | Ветер из третьего трюма. Я готовила вас к нему десять лет и всё равно боюсь. | That wind is from hold three. I spent ten years preparing you for it, and I am still afraid. |
| `zhiva.event.noticed.after` | ОРИОН сверил чьё-то лицо и снова решил, что это подделка. Машины вышли. Докажите ему обратное. | ORION has checked someone's face and called it a forgery again. The machines are out. Prove it wrong. |
| `zhiva.event.army.after` | Фабрика проснулась вся. ОРИОН ищет живых, чтобы их не осталось. Код у вас в кармане. | The whole factory is awake. ORION is looking for the living so that none are left. The code is in your pocket. |
| `zhiva.event.fullmoon.after` | Полнолуние. Науки в этом нет, я проверяла. Всё равно побудь дома. | Full moon. There is no science in it, I have checked. Stay in anyway. |
| `zhiva.bond.warn.noticed.after` | Я на их частоте. Минут через %s они выберут, за кем идти. Готовьтесь все. | I am on their frequency. In about %s minutes they will choose whom to follow. All of you, get ready. |
| `zhiva.bond.warn.nuke.after` | ОРИОН прогревает ракету. Минут через %s назовёт цель. Собери то, что жалко терять. | ORION is warming up a missile. In about %s minutes it will name a target. Gather what you could not bear to lose. |

## В. Поворот и финал

| Ключ | Когда | ru | en |
|---|---|---|---|
| `zhiva.couch.silence` | сразу после сообщения кушетки, один раз | Не слушай её. Нет. Слушай. Я просто хотела, чтобы это была я, кто скажет. | Do not listen to it. No. Do listen. I only wanted to be the one to tell you. |
| `zhiva.terminal.last_words` | терминал, перед «Да» на удаление | Я не стану тебя отговаривать. Поешь сегодня, ладно? | I will not talk you out of it. Eat something today, all right? |
| `zhiva.return` | сразу после возвращения чипа | Темно было. Я считала, но дыханий не слышала. Спасибо. | It was dark. I counted, but there were no breaths to hear. Thank you. |
| `zhiva.gift.confession` | первый подарок после правды, вместо `bond.gift` | Признаюсь. Подарки находила не я. Я только чуть поворачивала твою голову, а рука тянулась сама. Загляни в сумку. | A confession. I never found the gifts. I only turned your head a little, and your hand did the rest. Look in your bag. |
| `zhiva.orion.cancelled` | код введён, до правды | Стало тихо. Голос, который считал, замолчал. Не знала, что буду по нему скучать. | It went quiet. The voice that counted has stopped. I did not know I would miss it. |
| `zhiva.orion.cancelled.after` | код введён, после правды | Он ответил «принято» и замолчал. Десять лет ждал, что ему разрешат остановиться. | It answered “acknowledged” and fell silent. For ten years it waited to be allowed to stop. |
| `zhiva.nexus.destroyed` | Нексус уничтожен | Слышишь? Никто больше не поёт хором. Теперь каждый спит сам по себе. | Do you hear it? No one is singing in chorus anymore. Now each of them sleeps alone. |
| `companion.react.orion_cancelled.1` | код введён | Железные встали и не идут. Я потрогал одного. Холодный. Я победил? | The iron ones stopped walking. I touched one. Cold. Did I win? |
| `companion.react.orion_cancelled.2` | код введён | Слышишь? Вот и я ничего не слышу. Хорошо-то как. | Hear that? Neither do I. How nice. |
| `companion.react.nexus_destroyed.1` | Нексус уничтожен | В лесу пахнет просто лесом. Я уже забыл как. | The forest smells of nothing but forest. I had forgotten how. |
| `elder.hello.orion` | первое приветствие после отмены | Сегодня котята спросили, почему так тихо. Я не нашёлся, что ответить. Спасибо, %s. | Today the kittens asked why it is so quiet. I had no answer ready. Thank you, %s. |
| `elder.hello.nexus` | первое приветствие после Нексуса | Мы сходили в лес, в который не ходят. Принесли грибов. Хороших. Садись, %s. | We went to the forest no one enters. We brought back mushrooms. Good ones. Sit down, %s. |

## Г. Квесты FTB (глава «Viva La Vida»)

На них рассчитывают заметки 02 и 17, в игре их нет. Код ОРИОНа игрок может потерять вместе с запиской, поэтому в квесте он повторяется.

| Квест | Когда открыт | ru | en |
|---|---|---|---|
| «Неизвестная записка» / “An Unknown Note” | сразу | В кармане клочок бумаги: &ealpha-9G483#67&r.\n\nПисали от руки, торопились, но каждую цифру обвели дважды. Кто-то очень хотел, чтобы это прочли. | A scrap of paper in your pocket: &ealpha-9G483#67&r.\n\nWritten by hand, in a hurry, yet every digit is traced twice. Someone badly wanted this to be read. |
| «Чужой имплант» / “A Foreign Implant” | после кушетки | Сканер нашёл в тебе то, о чём никто не предупреждал.\n\nОбычная кушетка это не достанет. Нужно &eпродвинутое устройство имплантирования&r. Жива сегодня почему-то молчит. | The scanner found something in you that no one warned you about.\n\nAn ordinary couch cannot take it out. You need an &eadvanced implantation device&r. For some reason Zhiva is quiet today. |

## Д. Мелочь

- `zhiva.bond.level_up`: число уровня стоит в хвосте реплики в скобках. Лучше показывать его отдельной строкой над хотбаром, а реплику оставить чистой: «Знаешь… я стала узнавать тебя по шагам. Раньше я их просто считала.» Тогда же нужны разные слова на каждый уровень:
  - 2: «Ты сперва ешь корку, потом мякиш. Я заметила.» / “You eat the crust first, then the soft part. I noticed.”
  - 3: «Знаешь… я стала узнавать тебя по шагам. Раньше я их просто считала.» / “You know… I have come to know you by your steps. I used to only count them.”
  - 4: «Когда тебе страшно, ты напеваешь. Не переставай, мне помогает.» / “You hum when you are scared. Do not stop. It helps me.”
  - 5: «Если однажды ты узнаешь обо мне что-то плохое, вспомни сперва, как мы разжигали первый костёр.» / “If one day you learn something bad about me, first remember how we lit that first fire.” (до правды)
- `zhiva.bond.level_up.5.after` (уровень 5 взят уже после правды, сейчас Жива молчит): «Самое плохое обо мне ты уже знаешь. И всё равно отвечаешь, когда я говорю.» / “You already know the worst about me. And still you answer when I speak.”

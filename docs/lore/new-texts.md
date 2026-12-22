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
  - 22.12 переписаны: слова звучат сразу после «Новое знание», поэтому каждое — про то, как игрок учится (было про корку хлеба без связи с моментом).
    1: «…когда я подсказываю. Учиться вдвоём легче»; 2: «Ты учишься, как ешь хлеб: сперва корку, потом мякиш»; 3: «Ты учишь мир, а я учу тебя»;
    4: «Когда не выходит, ты напеваешь»; 5: «Чем больше ты знаешь, тем ближе вопросы обо мне…». Полный текст — lang.
- `zhiva.bond.level_up.5.after` (уровень 5 взят уже после правды, сейчас Жива молчит): «Самое плохое обо мне ты уже знаешь. И всё равно отвечаешь, когда я говорю.» / “You already know the worst about me. And still you answer when I speak.”

## Е. Стройки и сертификат (22.12)
Замысел — заметка 29, Р1, Р2, Р4–Р6. Имён ключей в коде ещё нет: ниже предложение, кодер и агент деревни могут взять свои.
`%s` в подписях — имя строителя: Бимбус Старший / Bimbus Senior (выбрал Батыр 22.12). Голос строителя — `voices/builder.md`.
В бумаге на дом нет ни «ты», ни «вы», ни рода: жить там могут и один, и двое.

### Е1. Бумаги: названия
«Свидетельство», «акт» и «ордер» остались рабочими словами для команды. Игрок видит тёплые названия, их утвердил Батыр 22.12.

| Ключ | ru | en |
|---|---|---|
| `paper.home` | Бумага на дом | House Paper |
| `paper.home.title` | Здесь хорошо жить | A Good Place to Live |
| `paper.building` | Бумага на стройку | Building Paper |
| `paper.building.title` | Построено на совесть | Built with Care |
| `paper.move_in` | Бумага для соседа | Paper for a Neighbour |
| `paper.move_in.title` | Дом ждёт соседа | A Home Is Waiting |
| `paper.blank` | Чистый лист с отпечатком лапы | Blank Sheet with a Paw Print |
| `paper.stamp` | Печать строителя | The Builder's Stamp |

### Е2. Бумага на дом (свидетельство)

| Ключ | ru | en |
|---|---|---|
| `paper.home.residents` | Живут здесь | Who lives here |
| `paper.home.name` | Дом называется | This house is called |
| `paper.home.name.none` | имя ещё не придумано | no name yet |
| `paper.home.quality` | Как здесь живётся | Life in this house |
| `paper.home.quality.1` | Тесно | Cramped |
| `paper.home.quality.2` | Жить можно | Livable |
| `paper.home.quality.3` | Уютно | Cozy |
| `paper.home.quality.4` | Уходить не хочется | Hard to leave |
| `paper.note` | Записка от строителя | A note from the builder |
| `paper.home.stamped` | Здесь можно жить. Проверено лапой. | Fit to live in. Tested by paw. |
| `paper.signed` | Всё осмотрел и обнюхал: %s | Looked at it all and sniffed it all: %s |

Галочки. «Да» и «нет» стоят на бумаге с печатью, поэтому «нет» просто описывает дом и ничего не требует. «Доделать» идёт в список на возвращённой бумаге.

| Ключ | ru | en |
|---|---|---|
| `paper.home.check.beds.yes` | Две кровати: хватит и на гостя | Two beds: enough for a guest, too |
| `paper.home.check.beds.no` | Кровать пока одна | Just one bed so far |
| `paper.home.check.beds.todo` | Поставить вторую кровать | Put in a second bed |
| `paper.home.check.workshop.yes` | Шестерни гремят отдельно от подушек | The gears rattle well away from the pillows |
| `paper.home.check.workshop.no` | Подушки и шестерни живут в одной комнате | Pillows and gears share a room |
| `paper.home.check.workshop.todo` | Увести шум от кроватей: за стену, на другой этаж или во двор | Move the noise away from the beds: behind a wall, to another floor or into the yard |
| `paper.home.check.not_a_box.yes` | Это дом, а не коробка | This is a house, not a box |
| `paper.home.check.not_a_box.no` | Пока коробка. Коробки мы, впрочем, любим | Still a box. Then again, we do love boxes |
| `paper.home.check.not_a_box.todo` | Добавить дому характер: крыльцо, выступ, окно, крышу со скатом | Give the house some character: a porch, a nook, a window, a sloped roof |
| `paper.home.check.sturdy.yes` | Стены крепкие, крыша сухая, в углах светло | Sturdy walls, a dry roof, light in the corners |
| `paper.home.check.sturdy.no` | Где-то дует, капает или темно | There is a draught, a drip or a dark spot somewhere |
| `paper.home.check.sturdy.todo` | Заделать щели, проверить крышу, посветить в углы | Close the gaps, check the roof, light up the corners |
| `paper.home.check.machines.yes` | Колёсам есть где крутиться | The wheels have room to turn |
| `paper.home.check.machines.no` | Колёсам тут тесно | The wheels are cramped here |
| `paper.home.check.machines.todo` | Оставить место под механизмы: комнату, подвал или пристройку | Leave room for machines: a room, a cellar or an annex |
| `paper.home.check.neighbour.yes` | Найдётся угол и для соседа | There is a corner for a neighbour, too |
| `paper.home.check.neighbour.no` | Соседа поселить пока некуда | No room for a neighbour yet |
| `paper.home.check.neighbour.todo` | Найти угол для соседа: ещё одна кровать и своя дверь | Find a corner for a neighbour: one more bed and a door of their own |

### Е3. «Доработать»: та же бумага без печати
Не «отказано», а «почти». Строитель уже представил готовое и хочет это увидеть.

| Ключ | ru | en |
|---|---|---|
| `paper.home.almost.title` | Почти дом | Almost a Home |
| `paper.home.almost` | Уже видно, каким он будет. Осталось совсем немного, и строителю самому не терпится посмотреть. | You can already see what it will be. Only a little is left, and the builder can hardly wait to see it. |
| `paper.building.almost.title` | Почти готово | Almost Done |
| `paper.building.almost` | Котята уже заглядывают в окна. Ещё чуть-чуть, и можно будет открывать двери. | The kittens are already peeking through the windows. Just a little more, and the doors can open. |
| `paper.move_in.almost.title` | Почти ждёт соседа | Almost Ready for a Neighbour |
| `paper.move_in.almost` | Сосед ещё в дороге, так что время есть. Пусть, когда придёт, ему захочется остаться. | The neighbour is still on the road, so there is time. Let them want to stay when they arrive. |
| `paper.almost.list` | Что доделать | What is left to do |
| `paper.almost.end` | Печать наготове. Как будет готово, староста пошлёт за строителем. | The stamp is ready. Once it's done, the elder will send for the builder. |

### Е4. Бумага на стройку (акт приёмки)
Галочек в заметке нет, эти пять — предложение писателя.

| Ключ | ru | en |
|---|---|---|
| `paper.building.what` | Что построили | What was built |
| `paper.building.who` | Чьими руками | By whose hands |
| `paper.building.stamped` | Открыто! Лапы вытирать у порога. | Open! Wipe your paws at the door. |
| `paper.building.sign` | Построили: %s | Built by: %s |

| Ключ | ru | en |
|---|---|---|
| `paper.building.check.sturdy.yes` | Стоит крепко, не шатается | Stands firm, doesn't wobble |
| `paper.building.check.sturdy.todo` | Укрепить стены и крышу | Shore up the walls and the roof |
| `paper.building.check.light.yes` | Внутри светло, даже в углах | Bright inside, even in the corners |
| `paper.building.check.light.todo` | Добавить света | Add some light |
| `paper.building.check.room.yes` | Хватит места всем, даже с хвостами | Room for everyone, tails included |
| `paper.building.check.room.todo` | Сделать просторнее: кто-то сидит на чужом хвосте | Make more room: someone is sitting on someone's tail |
| `paper.building.check.purpose.yes` | Всё нужное для дела на месте | Everything the work needs is in place |
| `paper.building.check.purpose.todo` | Поставить то, без чего тут не начать дело | Bring in what the work can't start without |
| `paper.building.check.fits.yes` | Смотрится, будто всегда тут стояло | Looks as if it had always been here |
| `paper.building.check.fits.todo` | Подружить с соседними домами: крышей, цветом или дорожкой | Make friends with the houses nearby: by roof, colour or path |

### Е5. Бумага для соседа (ордер на заселение)
Галочки — предложение писателя.

| Ключ | ru | en |
|---|---|---|
| `paper.move_in.where` | Где | Where |
| `paper.move_in.who` | Кого ждём | Who we expect |
| `paper.move_in.who.secret` | того, кто решится прийти | whoever dares to come |
| `paper.move_in.stamped` | Дом готов. Пора звать! | The house is ready. Time to send word! |

| Ключ | ru | en |
|---|---|---|
| `paper.move_in.check.bed.yes` | Кровать стоит, одеяло тёплое | The bed is in, the blanket is warm |
| `paper.move_in.check.bed.todo` | Поставить кровать | Put in a bed |
| `paper.move_in.check.door.yes` | Своя дверь, и она закрывается | A door of its own, and it shuts |
| `paper.move_in.check.door.todo` | Навесить дверь | Hang a door |
| `paper.move_in.check.light.yes` | Ночью не страшно: есть свет | Not scary at night: there is light |
| `paper.move_in.check.light.todo` | Зажечь свет внутри и у входа | Light it up, inside and by the entrance |
| `paper.move_in.check.work.yes` | Есть где заняться своим делом | There is a place to do one's own work |
| `paper.move_in.check.work.todo` | Оставить уголок для дела | Leave a corner for work |
| `paper.move_in.check.warm.yes` | Чем-то украшено. Значит, ждали | Something pretty on the wall. Someone cared |
| `paper.move_in.check.warm.todo` | Принести что-нибудь просто для красоты | Bring something in just because it is pretty |

### Е6. Готовые записки строителя
20 штук, до 200 знаков. Подходят к любой бумаге, кроме помеченных «дом».

| Ключ | ru | en |
|---|---|---|
| `builder.note.praise.1` | Ходил кругами, искал, к чему придраться. Не нашёл. Пошёл на второй круг, уже просто так. | I walked in circles looking for something to pick on. Found nothing. Went round again, just for fun. |
| `builder.note.praise.2` | Присел на минуту, проснулся к ужину. Лучшей похвалы у меня нет. | Sat down for a minute, woke up at dinner. I have no higher praise. |
| `builder.note.praise.3` | Крыша хорошая. Под такой и небо не страшное. | A good roof. Under this one, even the sky isn't scary. |
| `builder.note.praise.4` | Стена ровная. Гайка на верёвочке висит прямо, играть с ней даже неинтересно. | The wall is straight. The nut on my string hangs true. Not even fun to play with. |
| `builder.note.praise.5` | Приведу сюда котят. Пусть знают, как бывает, когда не торопятся. | I'll bring the kittens here. Let them see what happens when no one hurries. |
| `builder.note.joke.1` | Подоконник узковат для кота. На печать это не влияет, но я запомнил. | The windowsill is a bit narrow for a cat. It won't affect the stamp, but I will remember. |
| `builder.note.joke.2` | Шерсть на кровати моя. Это был осмотр. | The fur on the bed is mine. That was the inspection. |
| `builder.note.joke.3` | Нашёл пустой сундук. Влез. Осмотр немного затянулся. | Found an empty chest. Got in. The inspection took a little longer. |
| `builder.note.joke.4` | На самом краю стола стояла кружка. Больше не стоит. Так бывает. | There was a mug on the very edge of the table. There isn't anymore. These things happen. |
| `builder.note.joke.5` | Дверь открывается и закрывается. Проверял, пока меня не попросили выбрать сторону. | The door opens and closes. I kept testing it until I was asked to pick a side. |
| `builder.note.tip.1` | У входа не хватает фонаря. Мы-то видим в темноте, а гости находят дверь лбом. | The entrance could use a lantern. We see in the dark, but guests find the door with their foreheads. |
| `builder.note.tip.2` | Ковёр у кровати, и любое утро станет добрее. Лапы знают. | A rug by the bed, and every morning gets kinder. Paws know these things. |
| `builder.note.tip.3` | Сундуки лучше подписать. К весне никто не вспомнит, в каком морковь. | Better to label the chests. By spring no one will remember which one has the carrots. |
| `builder.note.tip.4` | Между печкой и деревом хорошо бы камень. Огонь любит ходить в гости без спроса. | Some stone between the furnace and the wood would be nice. Fire likes to visit uninvited. |
| `builder.note.tip.5` | Сюда просится крыльцо. На нём встречают, провожают и сушат рыбу. | This place is asking for a porch. It's where you greet, say goodbye and dry fish. |
| `builder.note.fix.1` | В углу темно. Тёмный угол редко пустует, и соседи оттуда выходят невежливые. | One corner is dark. A dark corner is rarely empty, and those who come out of it have no manners. |
| `builder.note.fix.2` | Где-то капает. Сидел, слушал, не поймал. Крыше нужна ещё пара досок. | Something is dripping. I sat, I listened, I couldn't catch it. The roof needs a few more planks. |
| `builder.note.fix.3` | Колесо крутится прямо над подушкой. Сны под него дёрганые. Нужна стена потолще. | A wheel turns right above the pillow. It makes for jerky dreams. It needs a thicker wall. |
| `builder.note.fix.4` | Одной ступеньки нет. Я узнал об этом носом. Вернуть бы её на место. | One step is missing. My nose found out first. It would be good to have it back. |
| `builder.note.fix.5` | Это пока коробка, но уже хорошая. Окно, выступ, крыльцо, и я возьму печать. | It's still a box, but already a good one. A window, a nook, a porch, and I'll get the stamp. |

Только для дома: `fix.3`, `joke.2`, `tip.2`.

### Е7. Строитель: кнопки и сообщения

| Ключ | ru | en |
|---|---|---|
| `builder.button.stamp` | Поставить печать | Stamp it |
| `builder.button.return` | Почти. Вернуть | Almost. Send back |
| `builder.button.notes` | Готовые записки | Ready-made notes |
| `builder.button.own` | Своими словами | In your own words |

| Ключ | ru | en |
|---|---|---|
| `builder.called` | Староста послал за строителем. %s уже ищет свою шапку. | The elder has sent for the builder. %s is already looking for his hat. |
| `builder.away` | %s за холмом, чинит чужой мост. Печать подождёт, а двери уже открыты. | %s is over the hill, mending someone's bridge. The stamp can wait, but the doors are open. |
| `builder.stamped.home` | У дома «%s» теперь есть печать. Можно вешать бумагу на стену. | The house “%s” has its stamp now. The paper can go up on the wall. |
| `builder.returned` | %s оставил бумагу с запиской. До печати совсем немного. | %s left a paper with a note. The stamp is very close. |
| `builder.again` | Бумага потерялась? Ничего. Дом-то на месте. Вот новая. | Lost the paper? Never mind. The house is still there. Here is a new one. |

### Е8. Беды пяти зданий
Просьба и слова на открытии — староста, окно с портретом (до 160). Заказы: `.1` запасы ещё есть, `.2` кончаются, `.3` кончились; название до 30, текст до 100.
Фразы жителей — до 90, говорит тот, чьё имя в ключе. Платы и чисел в просьбах нет: их покажет кнопка.

**Таверна**

| Ключ | ru | en |
|---|---|---|
| `build.tavern.ask` | Таверна течёт. Летом это даже весело, а зимой суп стынет раньше, чем сядешь. Мы потеснимся у костра, если вы возьмётесь построить новую. | The tavern leaks. In summer it's almost fun, but in winter the soup goes cold before you sit down. We'll squeeze in by the fire if you'll build us a new one. |
| `build.tavern.open` | Сверху не капает, в котле булькает. Сегодня никто не ест стоя. Садитесь к нам, у огня вам оставлено место. | Nothing drips from above, and the pot is bubbling. No one eats standing up today. Sit with us, we saved you a place by the fire. |

| Ключ | ru | en |
|---|---|---|
| `orders.urgent_tavern_1` | Ужин под дождём | Supper in the Rain |
| `orders.urgent_tavern_2` | Дно бочки | The Bottom of the Barrel |
| `orders.urgent_tavern_3` | Пустой котёл | The Empty Pot |

| Ключ | ru | en |
|---|---|---|
| `orders.urgent_tavern_1.text` | Едим у костра, что припасли. В супе теперь дождь, зато супа больше. | We eat by the fire, from what we stored. There is rain in the soup now, but there is more soup. |
| `orders.urgent_tavern_2.text` | Рыбы осталось на один раз. Поплавок обещает самую большую за лето. Второй день обещает. | One meal of fish left. Bobber promises the biggest one this summer. He has been promising for two days. |
| `orders.urgent_tavern_3.text` | Запасы вышли. Котятам говорим, что котёл отдыхает. Они не верят, но кивают. | The stores are gone. We tell the kittens the pot is resting. They don't believe it, but they nod. |

| Ключ | ru | en |
|---|---|---|
| `resident.fisher.build.tavern` | Рыба утром, рыба днём, рыба вечером. Не думал, что скажу это: хватит. | Fish in the morning, fish at noon, fish at night. Never thought I'd say it: enough. |
| `resident.grumbler.build.tavern` | Бревно кривое, дым в глаза, в супе листья. Нет, не жалуюсь. Перечисляю. | Crooked log, smoke in my eyes, leaves in the soup. No, I'm not complaining. I'm listing. |
| `resident.counter.build.tavern` | Мисок было двенадцать. Теперь одиннадцать. Кто-то ест и молчит. | There were twelve bowls. Now there are eleven. Someone is eating and keeping quiet. |
| `resident.gardener.build.tavern` | Сварили суп из одуванчиков. Жалко одуванчики. И нас немножко. | We made dandelion soup. Poor dandelions. And poor us, a little. |

**Амбар и огород**

| Ключ | ru | en |
|---|---|---|
| `build.barn.ask` | Урожай лежит под открытым небом и мокнет. Ромашка накрывает его собой, но она одна, а тыкв много. Нам бы амбар, пока не похолодало. | The harvest lies under the open sky, getting wet. Daisy covers it with herself, but there is one of her and many pumpkins. We could use a barn before the cold. |
| `build.barn.open` | Сухо, и пахнет сеном. Ромашка уже дала имена всем балкам. Теперь накормим и тех, кто ещё только в дороге. | It's dry, and it smells of hay. Daisy has already named every beam. Now we can feed even those still on the road. |

| Ключ | ru | en |
|---|---|---|
| `orders.urgent_barn_1` | Пока дождь не заметил | Before the Rain Notices |
| `orders.urgent_barn_2` | Торопливые семена | Hasty Seeds |
| `orders.urgent_barn_3` | Тихий огород | A Quiet Garden |

| Ключ | ru | en |
|---|---|---|
| `orders.urgent_barn_1.text` | Овощи ещё держатся. Спрятать бы их в бочки, пока дождь занят соседним холмом. | The vegetables are holding on. If only they were in barrels while the rain is busy with the next hill. |
| `orders.urgent_barn_2.text` | Семена проросли прямо в мешке. Ромашка за них рада, но сеять теперь нечего. | The seeds sprouted right in the sack. Daisy is happy for them, but there is nothing left to sow. |
| `orders.urgent_barn_3.text` | Урожай пропал. Ромашка никого не ругает. Просто больше не напевает. | The harvest is lost. Daisy blames no one. She just doesn't hum anymore. |

| Ключ | ru | en |
|---|---|---|
| `resident.gardener.build.barn` | Этого звали Петрушей. Он так и не дождался крыши. | This one was called Parsley. He never got to see a roof. |
| `resident.grumbler.build.barn` | Говорил же: сперва крыша, потом тыквы. Тыквы не слушают. | I said it: first the roof, then the pumpkins. Pumpkins don't listen. |
| `resident.trader.build.barn` | Продаю мокрое зерно как редкое. Никто не верит. И правильно. | I'm selling wet grain as rare grain. No one believes me. Quite right. |
| `resident.counter.build.barn` | Вчера было сорок морковок. Сегодня тоже сорок, но грустных. | Yesterday there were forty carrots. Today there are still forty, but sad ones. |

**Библиотека**

| Ключ | ru | en |
|---|---|---|
| `build.library.ask` | Книги живут у Совы под кроватью, а в дождь под самой Совой. Сказания боятся воды больше, чем мы. Им бы свой дом. | The books live under Owl's bed, and when it rains, under Owl. Tales fear water even more than we do. They need a home of their own. |
| `build.library.open` | Тихо, сухо, пахнет бумагой. Здесь будет лежать всё, что мы помним. И то, что уже забыли, тоже. | Quiet, dry, and it smells of paper. Everything we remember will be kept here. And everything we have forgotten, too. |

| Ключ | ru | en |
|---|---|---|
| `orders.urgent_library_1` | Книги на верёвке | Books on a Line |
| `orders.urgent_library_2` | Чистые листы | Blank Pages |
| `orders.urgent_library_3` | Сказка без конца | A Tale with No End |

| Ключ | ru | en |
|---|---|---|
| `orders.urgent_library_1.text` | Сушим книги на верёвке, как рыбу. Рыбе это больше идёт. | We dry the books on a line, like fish. It suits the fish better. |
| `orders.urgent_library_2.text` | Чернила потекли. Сова переписывает по памяти и кое-где сочиняет. | The ink has run. Owl is copying it all from memory, and making some of it up. |
| `orders.urgent_library_3.text` | Сухих книг не осталось. Рассказываем котятам сказку без конца: конец размок. | No dry books are left. We tell the kittens a tale with no end: the end got soaked. |

| Ключ | ru | en |
|---|---|---|
| `resident.reader.build.library` | В этой книге было одно озеро, на картинке. Теперь их три. | This book had one lake in it, in a picture. Now it has three. |
| `resident.counter.build.library` | Раз, мокрая. Два, мокрая. Дальше считать не хочется. | One, wet. Two, wet. I don't feel like counting any further. |
| `resident.painter.build.library` | Краски потекли, и закат вышел лучше настоящего. Только Сове не говори. | The colours ran, and the sunset came out better than the real one. Just don't tell Owl. |
| `resident.grumbler.build.library` | Достал книгу из лужи. Прочёл. Чушь. Где вторая часть? | Pulled a book out of a puddle. Read it. Rubbish. Where's part two? |

**Банк**

| Ключ | ru | en |
|---|---|---|
| `build.bank.ask` | Все наши монеты лежат в сапоге, хотя сапог мы не носим. Считалочка стережёт его ночами и засыпает на ходу. Нужны стены, которые не спят. | All our coins are in a boot, though we don't wear boots. Tally guards it at night and falls asleep on her feet. We need walls that don't sleep. |
| `build.bank.open` | Дверь тяжёлая, замок щёлкает, а сапог снова просто сапог. Считалочка сегодня спит. Говорите потише. | The door is heavy, the lock clicks, and the boot is just a boot again. Tally is asleep today. Speak softly. |

| Ключ | ru | en |
|---|---|---|
| `orders.urgent_bank_1` | Полный сапог | A Full Boot |
| `orders.urgent_bank_2` | Засов из палки | A Stick for a Bolt |
| `orders.urgent_bank_3` | Блестящий след | A Shiny Trail |

| Ключ | ru | en |
|---|---|---|
| `orders.urgent_bank_1.text` | Сапог полон. Сундук был бы надёжнее, и его никто не наденет по ошибке. | The boot is full. A chest would be safer, and no one would put it on by mistake. |
| `orders.urgent_bank_2.text` | Засов у нас из палки. Котята утащили палку. Железную они не поднимут. | Our bolt is a stick. The kittens made off with it. They couldn't lift an iron one. |
| `orders.urgent_bank_3.text` | В сапоге дыра. По деревне тянется блестящий след, и все очень стараются его не видеть. | The boot has a hole. A shiny trail runs through the village, and everyone tries hard not to see it. |

| Ключ | ru | en |
|---|---|---|
| `resident.counter.build.bank` | Во сне всё сошлось. Теперь боюсь проверять наяву. | It all added up in my dream. Now I'm afraid to check it awake. |
| `resident.trader.build.bank` | Спрятал выручку так хорошо, что ищу её вместе со всеми. | I hid my earnings so well that I'm looking for them with everyone else. |
| `resident.fisher.build.bank` | Спрятал монету в рыбу. Рыбу съели. Кто-то теперь богатый. | I hid a coin in a fish. The fish got eaten. Someone is rich now. |
| `resident.grumbler.build.bank` | Красть у нас нечего. Но пусть хоть будет откуда. | There's nothing here to steal. But at least let there be a place to steal it from. |

**Лавка**

| Ключ | ru | en |
|---|---|---|
| `build.shop.ask` | Купчик торгует с одеяла. Подует ветер, и товар уходит сам, не заплатив. Ему нужен прилавок, а нам покой: причитает он на всю деревню. | Haggle trades off a blanket. The wind blows, and the goods leave without paying. He needs a counter, and we need peace: the whole village hears him wail. |
| `build.shop.open` | Прилавок стоит, ветер остался снаружи. Купчик второй час протирает одну и ту же полку. Зайдите, он очень ждал. | The counter is up, and the wind stayed outside. Haggle has been wiping the same shelf for two hours. Go in, he's been waiting. |

| Ключ | ru | en |
|---|---|---|
| `orders.urgent_shop_1` | Чужое одеяло | Someone's Blanket |
| `orders.urgent_shop_2` | Унесло ветром | Gone with the Wind |
| `orders.urgent_shop_3` | Торговать нечем | Nothing to Sell |

| Ключ | ru | en |
|---|---|---|
| `orders.urgent_shop_1.text` | Товар лежит на одеяле, а его хозяин спит без одеяла. Шерсть выручила бы обоих. | The goods lie on a blanket, and its owner sleeps without one. Some wool would help them both. |
| `orders.urgent_shop_2.text` | Полтовара улетело за ручей. Купчик говорит, что это доставка. | Half the goods flew off across the brook. Haggle says that's delivery. |
| `orders.urgent_shop_3.text` | Товар кончился. Купчик продаёт место, где он раньше лежал. | The goods are gone. Haggle is selling the spot where they used to be. |

| Ключ | ru | en |
|---|---|---|
| `resident.trader.build.shop` | Сегодня дёшево всё, что не унесло. То есть камни. | Everything that didn't blow away is cheap today. So, rocks. |
| `resident.painter.build.shop` | Нарисовали ему вывеску. На одеяле она похожа на пятно. Это и есть пятно. | We painted him a sign. On the blanket it looks like a stain. It is a stain. |
| `resident.counter.build.shop` | Куплено: ничего. Продано: ничего. Впервые всё сошлось. | Bought: nothing. Sold: nothing. For once, it all adds up. |
| `resident.gardener.build.shop` | Он завернул морковь в одеяло. Вместе с собой. Еле развернули. | He wrapped a carrot in the blanket. Along with himself. We barely got him out. |

### Е9. Уровни деревни
Названия утвердил Батыр 22.12. «Посёлок» стал «Селом», «Космопорт» — «Небесной пристанью»: фелины не говорят «космос», а воздушные корабли зовут лодками в небе.

| Ключ | ru | en |
|---|---|---|
| `village.level.1` | Хутор | Homestead |
| `village.level.2` | Деревня | Village |
| `village.level.3` | Село | Large Village |
| `village.level.4` | Городок | Town |
| `village.level.5` | Небесная пристань | Sky Harbor |
| `village.level.up` | Нас стало больше: %s | We have grown: %s |

Объявление — староста, в чат всем (до 200).

| Ключ | ru | en |
|---|---|---|
| `village.level.2.elder` | Когда-то нас звали хутором. Сами мы всегда говорили «деревня», из гордости. Сегодня впервые не соврали. | People used to call us a homestead. We always said “village”, out of pride. Today, for the first time, it wasn't a lie. |
| `village.level.3.elder` | Вчера котёнок заблудился между домами и очень этим гордился. Теперь у нас есть где заблудиться. Мы теперь село. | Yesterday a kitten got lost among the houses and was very proud of it. We have somewhere to get lost now. We are a large village. |
| `village.level.4.elder` | В ночь, когда упала звезда, нам всем хватило одного костра. Вчера зажгли четвёртый. Говорят, это уже городок. Привыкаем. | The night the star fell, one fire was enough for all of us. Yesterday we lit a fourth. They say that makes us a town. We're getting used to it. |
| `village.level.5.elder` | Мы столько лет боялись того, что падает сверху. Теперь у нас есть место, откуда уходят наверх. Свет не гасим, чтобы вы нашли дорогу назад. | For so many years we feared what falls from above. Now we have a place from which you go up. We'll keep the light on, so you can find the way back. |

Фразы жителей (до 90).

| Ключ | ru | en |
|---|---|---|
| `resident.counter.level.2` | Пересчитала крыши. Сбилась. Впервые от радости. | I counted the roofs. Lost count. For once, because I'm happy. |
| `resident.grumbler.level.2` | Больше крыш, больше снега с них сгребать. Лопату я уже взял. | More roofs, more snow to shovel off them. I've already got the shovel. |
| `resident.trader.level.3` | В селе и цены сельские. Шучу. Пока шучу. | Bigger village, bigger prices. I'm joking. For now I'm joking. |
| `resident.gardener.level.3` | Дорожек прибавилось, а цветов вдоль них нет. Ночью исправим. | More paths now, and no flowers along them. We'll fix that tonight. |
| `resident.painter.level.4` | Мы больше не влезаем на один холст. Придётся рисовать на стене. На твоей можно? | We don't fit on one canvas anymore. I'll have to paint on a wall. Is yours free? |
| `resident.reader.level.4` | В книгах у городка есть площадь, а на площади голуби. Жду голубей. С интересом. | In books, a town has a square, and the square has pigeons. I'm waiting for the pigeons. With interest. |
| `resident.fisher.level.5` | Пристань есть, воды нет, лодки уходят вверх. А рыбу где ловить? | There's a harbor but no water, and the boats go up. So where do I fish? |
| `resident.reader.level.5` | Оттуда нас, наверное, видно. Помашу на всякий случай. | They can probably see us from up there. I'll wave, just in case. |

### Е10. Новые жители: кто они и почему приходят
Выбрал Батыр 22.12: первыми лисы и кролики, потом еноты и птицы, и ещё двое людей и двое демонов. Канон — `canon.md`, пп. 32–34. Общее для всех: жили здесь до упавшей звезды,
о Живе, корабле и ОРИОНе не знают, падение помнят по-своему. Никто не беженец, которого жалко: каждый приходит со своим делом и своим характером.

| Кто | Кто они этому миру | Почему приходят | Как уживаются с фелинами | Голос |
|---|---|---|---|---|
| **Лисы, дорожный народ** (торговля, новости) | Всю жизнь в пути. У них примета: дважды на одном месте не ночевать. Звезду видели с трёх разных дорог и до сих пор спорят, куда она летела. | На дорогах теперь железные шаги, и караваны не ходят. Лиса зашла переночевать, осталась на вторую ночь и сделала вид, что не заметила. | С Купчиком торгуются часами ради удовольствия. Рассказы о дальних краях, которыми он хвастает, оказались её рассказами. | говорит быстро, начинает с середины, цену называет последней |
| **Кролики из-под холма** (огород, запасы) | Большие семьи, норы под холмами. Слышат землю лапами: шаги, воду, корни. В ночь падения не видели ничего, зато слышали всё. | Земля в дальних норах стала тёплой и мягкой, и корни там растут не туда. Старшие велели искать землю, которая молчит. | Ромашка счастлива: наконец кто-то тоже здоровается с грядками. Считалочка в панике: кролики не сидят на месте и плохо считаются. | тихо, парами слов; прислушивается посреди фразы |
| **Еноты с Ржавого ручья** (починка, находки) | Моют всё, что нашли, и разбирают всё, что помыли. Первыми полезли в обломки звезды и не боятся железа: оно для них просто грязное. | Железные пришли и унесли их находки до последнего винтика. Еноту не жалко вещей. Ему обидно, что не успел доразобрать. | Фрак ворчит, что он чинит не так, и ходит смотреть каждый день. Засовы от енота прячут, иначе найдут чистыми и по частям. | «а это что?», «а если открутить?», вопросы вместо приветствий |
| **Птицы-почтари** (письма, посылки) | Носили письма между всеми, кто умел писать, и между теми, кто не умел. Небо у них размечено, как у нас тропы. | В небе стало тесно: падают камни, гудят железные птицы. Птица села переждать и увидела, что здесь ждут писем. | Главная шутка деревни: коты и птица. Уговор простой: за обедом друг на друга не смотреть. Поплавок пока держится. | коротко, по-деловому, адресом вперёд; обижается на слово «курица» |

Первые слова у порога (до 90) и слово старосты в день прихода (до 160).

| Ключ | ru | en |
|---|---|---|
| `race.fox.arrive` | Я на одну ночь. Тут всегда так вкусно пахнет? Я на две ночи. | I'm here for one night. Does it always smell this good? I'm here for two nights. |
| `race.rabbit.arrive` | Земля тут спит. Слышите? Нет. Вот именно. Можно мы останемся? | The ground sleeps here. Hear it? No. Exactly. May we stay? |
| `race.raccoon.arrive` | Хороший дом. А почему ручка так прикручена? Уже никак. Сейчас верну. | Nice house. Why is the handle screwed on like that? It isn't now. I'll put it back. |
| `race.bird.arrive` | Письмо для деревни. Там сказано, что почта теперь живёт здесь. Писала я. | A letter for the village. It says the post office lives here now. I wrote it. |

| Ключ | ru | en |
|---|---|---|
| `race.fox.elder` | Пришла лиса. Говорит, проездом. Вещи разложила по полкам. | A fox has come. Just passing through, she says. Her things are already on the shelves. |
| `race.rabbit.elder` | Пришёл кролик. За ним, кажется, ещё трое. Или это был один и тот же. | A rabbit has come. Followed by three more, I think. Or it was the same one. |
| `race.raccoon.elder` | Пришёл енот. Очень вежливый. Проверьте, на месте ли у вас дверные ручки. | A raccoon has come. Very polite. Do check that your door handles are still there. |
| `race.bird.elder` | Прилетела птица. Мы ей рады. Котята, я сказал: рады. | A bird has come. We are glad to have her. Kittens, I said: glad. |

#### Люди и демоны: двое и двое (22.12, просил Батыр)

У этих четверых есть имена: их всего по двое, каждый на виду. Ключи — по английскому имени.

| Кто | Дело | Кто этому миру | Почему приходит | Как уживается | Характер и голос |
|---|---|---|---|---|---|
| **Осока** / Sedge, человек | мельничиха и пекарь: хлеб, котёл таверны | Местная в пятом колене, с мельницы у дальнего ручья. В ночь падения у неё не поднялось тесто, и она до сих пор винит звезду | Выше по ручью встали железные, и вода ушла. Мельница без воды просто дом с камнем внутри | Котята спят на мешках с мукой, и вся деревня ходит в белых следах. С Поплавком спорит, чей пирог: рыба его, тесто её | Быстрая, громкая, командует из доброты. Сначала накормит, потом спросит, кто ты. Часто вспоминает бабушку |
| **Ковыль** / Barley, человек | пастух: шерсть, молоко, сыр | Местный, пас овец ещё его дед. В ночь падения насчитал на небе на одну звезду меньше и решил, что ошибся | На дальних лугах гремят железные шаги. Овцы перестали спать, а с ними и он | Считалочка нашла того, кто тоже всё время считает. Он засыпает на двенадцатой овце, она из вежливости досчитывает | Медленный, мирный, зевает посреди фразы. Истории начинает хорошо, но конца не слышал никто |
| **Зола** / Cinder, демон | истопница: печи, уголь, вязаные вещи | Из красной земли, где все греются от стен. В ночь падения у них сверху посыпались камни, и никто не понял, кто стучит | Из портала, который открыли игроки, потянуло холодом. Она услышала слово «снег» и пришла посмотреть | Всё время мёрзнет и всех кутает. Шерсть у Ковыля берёт мешками, а нитки снимает с собственных рогов | Колючая, бурчит «ужас какой» и остаётся ещё на час. Заботу прячет: «Мне носки малы. Забирай» |
| **Рык** / Growl, демон | ночной сторож и, сам того не желая, нянька | Из красной земли. Много лет сторожил крепость, из которой все давно ушли | Однажды мимо прошли игроки, первые за долгие годы. Он понял, что сторожить надо там, где кто-то есть | Котята греются о него ночью и висят на рогах. Фрак ворчит, что теперь некого пугать темнотой | Голос как обвал, поэтому сначала громко, потом извиняется и шёпотом. Боится кур |

**Люди: чтобы игрок не решил, что нашёл своих**

- Они родились здесь. У них есть бабушки, соседи, шрамы от детских падений, и они об этом говорят. Почерк, капсулы, корабль, сны, «знакомое лицо» — никогда.
- Имена у них травяные: Осока, Ковыль. Имён экипажа и игроков не повторять.
- **Фелины отличают по запаху:** местный пахнет дымом, хлебом и овцами, спящие пахнут звездой. И ещё: местный всегда расскажет про бабушку, а спящие о бабушках молчат.
- Про игроков думают просто: издалека. «Коты говорят, вы из звезды. Коты много чего говорят.» Дальше не спрашивают.
- С мародёрами не дружат: те у них тоже воровали.

**Демоны: чтобы не вышли злодеями**

- Приходят, когда хоть один игрок побывал в Незере. Раньше тексты не сходятся: оба говорят об открытом портале или о прошедших мимо игроках.
- В Летописи и в интерфейсе — «демон», у фелинов — «гость из красной земли». «Адский» не пишем.
- К заражению, ОРИОНу и культу пиглинов отношения не имеют. Огонь для них просто тепло. Фелины боятся огня с неба, а не печки, поэтому уживаются.

Первые слова у порога.

| Ключ | ru | en |
|---|---|---|
| `race.sedge.arrive` | Печь есть? Мука есть? Тогда я уже не в гостях. Кто голодный, в очередь. | Is there an oven? Is there flour? Then I'm no guest anymore. Hungry ones, line up. |
| `race.barley.arrive` | Овец двадцать. Или девятнадцать. Я всегда засыпаю раньше, чем досчи… | Twenty sheep. Or nineteen. I always fall asleep before I finish cou… |
| `race.cinder.arrive` | Холодно. Мокро. Ветер. Какой ужас. А снег когда? Я подожду у печки. | It's cold. It's wet. It's windy. How awful. And when is the snow? I'll wait by the stove. |
| `race.growl.arrive` | НЕ БОЙТЕСЬ. Простите. Не бойтесь. Я сторож. Есть дверь, у которой можно стоять? | DON'T BE AFRAID. Sorry. Don't be afraid. I'm a guard. Is there a door I could stand by? |

Слово старосты в день прихода.

| Ключ | ru | en |
|---|---|---|
| `race.sedge.elder` | Пришла женщина с мешком муки. Местная: пахнет дымом и хлебом, а не звездой. На мешке уже спят котята. | A woman has come with a sack of flour. A local: she smells of smoke and bread, not of the star. The kittens are already asleep on the sack. |
| `race.barley.elder` | Пришёл пастух с овцами. Его дед пас здесь ещё до звезды. Считалочка взялась сосчитать стадо. Теперь спят оба. | A shepherd has come with his sheep. His grandfather grazed them here before the star. Tally offered to count the flock. Now they are both asleep. |
| `race.cinder.elder` | Пришла гостья из красной земли. Рога настоящие, я спросил. Просит шаль. Несите сразу три. | A guest has come from the red land. The horns are real, I asked. She wants a shawl. Better bring three. |
| `race.growl.elder` | Пришёл сторож из красной земли. От его «здравствуйте» упала миска. Котята спрятались. Теперь сидят у него на рогах. | A guard has come from the red land. His “hello” knocked over a bowl. The kittens hid. Now they are sitting on his horns. |

Названия для интерфейса.

| Ключ | ru | en |
|---|---|---|
| `race.fox` | Лиса | Fox |
| `race.rabbit` | Кролик | Rabbit |
| `race.raccoon` | Енот | Raccoon |
| `race.bird` | Птица | Bird |
| `race.human` | Человек | Human |
| `race.demon` | Демон | Demon |
| `resident.sedge.name` | Осока | Sedge |
| `resident.barley.name` | Ковыль | Barley |
| `resident.cinder.name` | Зола | Cinder |
| `resident.growl.name` | Рык | Growl |

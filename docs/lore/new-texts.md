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

## Ж. Жители заговорили (Р3, 22.12)

Окно с портретом и облачко над головой. Восемь голосов, у каждого свои слова на каждый случай. Характеры — `voices/felynes.md`.
Имена ключей — предложение: `resident.<житель>.<случай>.<номер>`, впереди `vivacore.`. Вариант выбирать случайно, но не тот же, что в прошлый раз.
Вставок `%s` в репликах нет.

| Случай | Когда звучит | Вариантов |
|---|---|---|
| `hello` | открыли окно | 3 |
| `hello.friend` | то же, но дружба от 3 сердец или репутация «Друг» | 3 |
| `do.<дело>` | «Что делаешь?», по текущему делу; id как в `Deed`. `rest` берёт слова `evening` | 3 |
| `ask.none` | «Твоя просьба», а её сегодня нет. Есть — показать текст заказа | 3 |
| `thanks` | первая встреча после сданного заказа этого жителя | 3 |
| `gift`, `gift.love` | подарили обычное, подарили любимое | 3 и 3 |
| `theft` | увидел кражу, рассердился | 3 |
| `hit` | его ударили | 3 |
| `alarm` | тревога, бежит домой | 3 |
| `visit.knock`, `.away`, `.enter`, `.chat`, `.leave` | в гостях: стучит, не открыли, вошёл, сидит, уходит. Староста в гости не ходит | по 3 |
| `place.<тип>` | игрок и житель у отмеченного места | 1 у каждого, 8 на место |
| `story.3`, `story.5` | личная история, страницы 1–3 подряд, один раз; потом можно перечитать | 3 страницы |

Длина: реплика до 90, страница истории до 160 (ru). Обед — это `do.meal`. Во время стройки вместо `hello` говорят о беде (`resident.<житель>.build.<здание>`, Е8).
Тайн из `reveal-plan.md` ни в одной строке нет, поэтому стадию проверять не нужно.

### Ж1. Кнопки и служебное

| Ключ | ru | en |
|---|---|---|
| `resident.ask.doing` | Что делаешь? | What are you doing? |
| `resident.ask.request` | Твоя просьба | Your request |
| `resident.ask.gift` | Это тебе | This is for you |
| `resident.ask.story` | Расскажи о себе | Tell me about yourself |
| `resident.ask.bye` | Пока | Bye |
| `resident.heart` | %s улыбается тебе чаще. Сердец дружбы: %s из 5 | %s smiles at you more often. Friendship hearts: %s of 5 |
| `resident.silent.1` | (Смотрит мимо. Там, оказывается, очень интересный забор.) | (Looks past you. There is, it turns out, a very interesting fence there.) |
| `resident.silent.2` | (Молчит. Хвост говорит достаточно.) | (Says nothing. The tail says enough.) |
| `resident.silent.3` | (Делает вид, что здесь никого нет. Получается плохо.) | (Pretends no one is here. Not very well.) |

`silent` — для «Чужака» и «Изгоя»: вместо любых слов, кроме `theft`, `hit` и `alarm`.

### Ж2. Поплавок / Bobber (`fisher`)

| Ключ | ru | en |
|---|---|---|
| `resident.fisher.hello.1` | О, это ты! А я вчера такую упустил. Вот такую. Нет, шире. | Oh, it's you! I lost such a fish yesterday. This big. No, wider. |
| `resident.fisher.hello.2` | Привет! Осторожно, хвост. Не мой, рыбий. | Hi! Mind the tail. Not mine, the fish's. |
| `resident.fisher.hello.3` | Утро клёвое! И день будет клёвый. Это рыбацкая шутка, её можно не смеяться. | They're biting! That's a good morning. Fishing talk, you'll get used to it. |
| `resident.fisher.hello.friend.1` | А вот и ты! Садись, самую большую сегодня посвятим тебе. Когда поймается. | There you are! Sit down, today's biggest is in your honour. Once it's caught. |
| `resident.fisher.hello.friend.2` | Тебя видно издалека. Поплавок дёргается, и я тоже. От радости. | I can spot you from afar. The bobber jumps, and so do I. For joy. |
| `resident.fisher.hello.friend.3` | Старосте рыбу уже отнёс, так что я весь твой. До клёва. | I've taken the elder his fish, so I'm all yours. Till something bites. |
| `resident.fisher.do.fishing.1` | Тсс. Она там. Самая большая за лето. Мы смотрим друг на друга. | Shh. She's in there. The biggest this summer. We're staring at each other. |
| `resident.fisher.do.fishing.2` | Ловлю. Она, правда, думает, что ловит меня. Пока ничья. | Fishing. Though she thinks she's fishing for me. It's a draw so far. |
| `resident.fisher.do.fishing.3` | Стою по колено, глубже не надо. Глубже там… мокро. | Knee-deep is deep enough. Any deeper it gets… wet. |
| `resident.fisher.do.cooking.1` | Уху варю. Рыба была вот такая, просто она в котле ужалась. | Making fish soup. The fish was this big, it just shrank in the pot. |
| `resident.fisher.do.cooking.2` | Помешиваю. Пробую. Помешиваю. Пробую. Надо оставить и другим. | I stir. I taste. I stir. I taste. I should leave some for the others. |
| `resident.fisher.do.cooking.3` | Соли сюда щепотку. Или две. Кто-нибудь помнит, сколько уже было? | A pinch of salt here. Or two. Does anyone remember how many there were? |
| `resident.fisher.do.nap.1` | Не сплю. Слушаю землю брюхом. Очень внимательно. | Not asleep. Listening to the ground with my belly. Very closely. |
| `resident.fisher.do.nap.2` | После обеда рыба спит. Нечестно ловить, пока она спит. Вот и я сплю. | Fish sleep after lunch. It's not fair to catch them asleep. So I sleep too. |
| `resident.fisher.do.nap.3` | Мне снилась самая большая. Она говорила: ложись обратно. | I dreamed of the biggest one. She said: lie back down. |
| `resident.fisher.do.chatting.1` | Рассказываю, как вчера боролся с карасём. Уже дошёл до бури. | Telling them how I fought a carp yesterday. I've got to the storm by now. |
| `resident.fisher.do.chatting.2` | Болтаем. О рыбе. Они думают, что о погоде, но всё равно о рыбе. | We're chatting. About fish. They think it's the weather, but it's fish. |
| `resident.fisher.do.chatting.3` | Лап мне не хватает показать, какая она была. Дай свои подержать. | I don't have enough arms to show how big it was. Lend me yours. |
| `resident.fisher.do.repair.1` | Стул скрипел. Теперь не скрипит. И не стоит. Сейчас, сейчас. | The chair used to creak. It doesn't now. It doesn't stand either. One moment. |
| `resident.fisher.do.repair.2` | Чиню узлом. Рыбацкий узел держит всё. Даже дверь. Закрытой. | Fixing it with a knot. A fisher's knot holds anything. Even a door. Shut. |
| `resident.fisher.do.repair.3` | Забил один гвоздь и две лапы. Гвоздь держится лучше всех. | Hit one nail and two paws. The nail is taking it best. |
| `resident.fisher.do.trading.1` | Меняю двух маленьких на одну большую. Купчик говорит, так не бывает. | I'm swapping two small ones for a big one. Haggle says that's not a thing. |
| `resident.fisher.do.trading.2` | Продал рыбу, купил крючок. Крючком поймаю рыбу. Я богач, если подумать. | Sold a fish, bought a hook. The hook will get me a fish. I'm rich, when you think of it. |
| `resident.fisher.do.trading.3` | Торговаться не умею. Мне говорят цену, а я: ого! И отдаю. | I can't haggle. They name a price, I say wow. And I pay. |
| `resident.fisher.do.sweeping.1` | Мету чешую. Она блестит, котята думают, что это монеты. Не говори им. | Sweeping up scales. They shine, the kittens think they're coins. Don't tell them. |
| `resident.fisher.do.sweeping.2` | Мету. Фрак сказал, это я наследил. Я и правда наследил. | Sweeping. Tux said I made this mess. I did make this mess. |
| `resident.fisher.do.sweeping.3` | Метла как удочка, только без рыбы. Очень грустная удочка. | A broom is like a rod, only with no fish. A very sad rod. |
| `resident.fisher.do.stargazing.1` | Смотрю на облака. Вон то похоже на щуку. И то. Все похожи. | Watching the clouds. That one looks like a pike. That one too. They all do. |
| `resident.fisher.do.stargazing.2` | Жду, пока стемнеет. Ночью вода чёрная, а в ней огоньки. Красиво. С берега. | Waiting for dark. The water goes black, with lights in it. Pretty. From the bank. |
| `resident.fisher.do.stargazing.3` | Говорят, по огонькам раньше водили лодки. Я бы не смог. Там же глубоко. | They say boats once steered by those lights. I couldn't. It's deep out there. |
| `resident.fisher.do.counting.1` | Считаю улов. Один. Но если считать с хвостом, полтора. | Counting the catch. One. But one and a half, if you count the tail. |
| `resident.fisher.do.counting.2` | Крючков было семь. Два на месте, один в шляпе. Остальные найдутся лапой. | I had seven hooks. Two are here, one's in the hat. The rest a paw will find. |
| `resident.fisher.do.counting.3` | Считалочка велела посчитать рыбу. Рыба против: всё время шевелится. | Tally told me to count the fish. The fish object: they keep moving. |
| `resident.fisher.do.flowers.1` | Цветы. Стоят, не клюют. Но компания хорошая. | Flowers. They just stand, they don't bite. Good company, though. |
| `resident.fisher.do.flowers.2` | Нюхаю. Ромашка говорит, пахнет мёдом. По мне, чуть-чуть карасём. | Having a sniff. Daisy says it's honey. To me, it's a little bit carp. |
| `resident.fisher.do.flowers.3` | Выбираю цветок на шляпу. Чтобы рыба видела: пришёл приличный кот. | Picking a flower for my hat. So the fish can see a decent cat has come. |
| `resident.fisher.do.exercise.1` | Раз, два! Забрасываю удочку. Без удочки. Плечо важнее. | One, two! Casting the rod. Without a rod. It's all in the shoulder. |
| `resident.fisher.do.exercise.2` | Прыгаю, чтобы проснуться. Пока проснулись только соседи. | Jumping to wake up. So far only the neighbours are awake. |
| `resident.fisher.do.exercise.3` | Кто рано встаёт, того рыба ещё не ждёт. На это и расчёт. | Get up early, and the fish don't expect you. That's the plan. |
| `resident.fisher.do.meal.1` | Ешь, ешь! Я потом. Мне нравится смотреть, как едят мою рыбу. | Eat, eat! I'll go last. I like to watch people eat my fish. |
| `resident.fisher.do.meal.2` | Знаешь, кто поймал этот обед? Спроси. Ну спроси! | Do you know who caught this lunch? Ask me. Go on, ask! |
| `resident.fisher.do.meal.3` | Мне хвостик. Нет, правда, я люблю хвостики. | The tail's for me. No, really, I like tails. |
| `resident.fisher.do.shopping.1` | Крючок нужен. Прошлый уплыл вместе с рыбой. Она теперь с украшением. | I need a hook. The last one swam off with the fish. She wears it as jewellery now. |
| `resident.fisher.do.shopping.2` | Смотрю сети. Дорого. Смотрю бесплатно. | Looking at nets. Pricey. Looking is free. |
| `resident.fisher.do.shopping.3` | Зашёл за верёвкой, выйду с шестью вещами. И без верёвки, вот увидишь. | Came in for rope, I'll leave with six things. And no rope, you'll see. |
| `resident.fisher.do.walk.1` | Гуляю вдоль ручья. Он туда, я сюда. Встретимся у запруды. | Walking by the brook. It goes that way, I go this way. We'll meet at the dam. |
| `resident.fisher.do.walk.2` | Ищу червяков. Это прогулка с пользой. Для меня, не для червяков. | Looking for worms. It's a useful walk. For me, not for the worms. |
| `resident.fisher.do.walk.3` | Иду, куда ноги несут. Опять к воде. Они у меня упрямые. | I go where my feet take me. To the water again. Stubborn feet. |
| `resident.fisher.do.evening.1` | Распутываю леску. К утру распутаю. Утром опять запутаю. | Untangling the line. It'll be done by morning. Then I'll tangle it again. |
| `resident.fisher.do.evening.2` | Сушу шляпу, штаны и хвост. Рыба сегодня победила. | Drying my hat, my trousers and my tail. The fish won today. |
| `resident.fisher.do.evening.3` | Вечер. Котята просят про щуку. Она с каждым вечером растёт. | Evening. The kittens want the pike story. The pike grows every night. |
| `resident.fisher.ask.none.1` | Мне? Ничего не надо. Разве что хвали рыбу погромче, она стесняется. | Me? I don't need a thing. Just praise the fish louder, she's shy. |
| `resident.fisher.ask.none.2` | Сегодня всё есть: вода, солнце, червяки. Приходи завтра, что-нибудь утоплю. | I've got it all today: water, sun, worms. Come tomorrow, I'll have dropped something in. |
| `resident.fisher.ask.none.3` | Никаких просьб! Просто постой рядом. При тебе лучше клюёт. | No requests! Just stand here. They bite better with you around. |
| `resident.fisher.thanks.1` | Вот это улов! Я про тебя. С меня самая большая. Скоро. | Now that's a catch! I mean you. I owe you the biggest one. Soon. |
| `resident.fisher.thanks.2` | Спасибо! Расскажу всем, как было. С бурей, конечно. | Thank you! I'll tell everyone how it went. With a storm, of course. |
| `resident.fisher.thanks.3` | Помню, помню, что тебе должен! Рыба тоже помнит. Она поэтому и прячется. | I remember I owe you! The fish remember too. That's why they're hiding. |
| `resident.fisher.gift.1` | Мне? Просто так? И рыбу взамен не надо? Ну ты даёшь! | For me? Just like that? You don't want a fish for it? Well, I never! |
| `resident.fisher.gift.2` | Положу в шляпу. Всё хорошее у меня в шляпе. И крючки, осторожно. | It goes in the hat. All my good things do. And the hooks, careful. |
| `resident.fisher.gift.3` | Ого! Что это? А, неважно, уже моё. Спасибо. | Wow! What is it? Never mind, it's mine already. Thank you. |
| `resident.fisher.gift.love.1` | Подожди. Подожди! Это же оно. Я всё лето о таком говорил. Рыбам, но всё равно. | Wait. Wait! This is it. I've talked about it all summer. To the fish, but still. |
| `resident.fisher.gift.love.2` | Больше самой большой! Нет, правда. Первый раз не вру. | Bigger than the biggest! No, really. For once I'm not making it up. |
| `resident.fisher.gift.love.3` | Я даже сяду. Вот. Сижу. Радуюсь. Не уходи пока. | I need to sit down. There. I'm sitting. I'm happy. Don't go yet. |
| `resident.fisher.theft.1` | Эй! Это же из сундука. Попросить не пробовал никто? Я бы отдал. | Hey! That's from the chest. Did nobody think to ask? I'd have given it. |
| `resident.fisher.theft.2` | Я видел. Лучше бы не видел. Теперь и рассказать нечего. | I saw that. I wish I hadn't. It's not even a story I can tell. |
| `resident.fisher.theft.3` | У своих не таскают. Даже я рыбу у цапли прошу. Она не даёт, но я прошу. | You don't take from your own. I even ask the heron for fish. He says no, but I ask. |
| `resident.fisher.hit.1` | Ай! За что? Я же ещё не соврал сегодня. | Ow! What for? I haven't even fibbed yet today. |
| `resident.fisher.hit.2` | Больно! Вот карась дерётся, так он хоть голодный. | That hurt! When a carp fights, at least he's hungry. |
| `resident.fisher.hit.3` | Ну вот. Всю рыбу распугал. И меня. | Well, there. You've scared off all the fish. And me. |
| `resident.fisher.alarm.1` | Все по домам! Я последний, я за шляпой. | Everyone inside! I'm last, I'm getting my hat. |
| `resident.fisher.alarm.2` | Бросаю удочку! Первый раз в жизни бросаю удочку. | I'm dropping the rod! First time in my life I'm dropping the rod. |
| `resident.fisher.alarm.3` | Котят считали? Тогда под крышу, быстро! | Are the kittens counted? Then under a roof, quick! |
| `resident.fisher.visit.knock.1` | Тук-тук! Я с рыбой. Ладно, без рыбы. Но с рассказом о ней. | Knock knock! I've brought fish. All right, no fish. But I've got a story about one. |
| `resident.fisher.visit.knock.2` | Есть кто? Это Поплавок. Мокрый, но ненадолго. | Anyone in? It's Bobber. Wet, but not for long. |
| `resident.fisher.visit.knock.3` | Открывай, новости! Одна новость. Ну, про рыбу. | Open up, I have news! One piece of news. It's about a fish. |
| `resident.fisher.visit.away.1` | Никого. Расскажу двери. Дверь, слушай… | No one. I'll tell the door, then. Listen, door… |
| `resident.fisher.visit.away.2` | Ушли, наверное, на рыбалку. Я бы ушёл. | Gone fishing, I bet. I would have. |
| `resident.fisher.visit.away.3` | Ладно, зайду потом. К тому времени щука ещё подрастёт. | All right, I'll drop by later. The pike will have grown by then. |
| `resident.fisher.visit.enter.1` | Можно? Лапы вытер. Почти все. | May I? I wiped my paws. Most of them. |
| `resident.fisher.visit.enter.2` | О, сухо как! Я на минутку, посижу в сухом. | Oh, how dry it is! Just a minute of sitting in the dry. |
| `resident.fisher.visit.enter.3` | Захожу! Если капает, это с меня, крыша у тебя хорошая. | Coming in! If something drips, that's me, your roof is fine. |
| `resident.fisher.visit.chat.1` | Хороший дом. До воды далековато, но дом не виноват. | Good house. A bit far from the water, but that's not its fault. |
| `resident.fisher.visit.chat.2` | А где ты держишь рыбу? Нигде? Совсем? Бедный дом. | And where do you keep the fish? Nowhere? None at all? Poor house. |
| `resident.fisher.visit.chat.3` | Вон на ту стену просится щука. Нарисованная. Живая не усидит. | That wall is asking for a pike. A painted one. A live one won't stay put. |
| `resident.fisher.visit.leave.1` | Пойду, у меня там удочка одна скучает. Спасибо! | I'm off, my rod is lonely out there. Thank you! |
| `resident.fisher.visit.leave.2` | Ну всё, обсох. Пора обратно мокнуть. | Well, I'm dry. Time to go and get wet again. |
| `resident.fisher.visit.leave.3` | Хорошо посидели! Лужа моя, извини. | That was a nice sit! The puddle's mine, sorry. |
| `resident.fisher.place.house.1` | Здесь спят. Тише. Я вот не умею тише, поэтому пойдём отсюда. | People sleep here. Quiet. I can't do quiet, so let's move along. |
| `resident.fisher.place.tavern.1` | Чуешь? Уха. Моя рыба! Ну, рыба своя собственная, но поймал я. | Smell that? Fish soup. My fish! Well, it was its own fish, but I caught it. |
| `resident.fisher.place.shop.1` | Купчик уверяет, что эти крючки ловят сами. Я купил три. Лежат. | Haggle swears these hooks fish on their own. I bought three. They just lie there. |
| `resident.fisher.place.bank.1` | Тут монеты. Скучные они: не плавают, не клюют. Но Считалочке нравятся. | Coins live here. Dull things: they don't swim, they don't bite. Tally likes them. |
| `resident.fisher.place.elder.1` | Старосте первую рыбу дня. Всегда. Спросишь почему, не скажу. Пока. | The day's first fish goes to the elder. Always. Ask me why, I won't say. Not yet. |
| `resident.fisher.place.sight.1` | Отсюда весь ручей видно. И ни одной волны. Лучшее место на свете. | You can see the whole brook from here. And not one wave. Best spot in the world. |
| `resident.fisher.story.3.1` | Скажу тебе, но ты не смейся. Я боюсь воды. Глубже колена не захожу. Рыбак, а? | I'll tell you something, but don't laugh. I'm scared of water. I never go past my knees. Some fisher, eh? |
| `resident.fisher.story.3.2` | Меня учила Мурка. Она выходила на середину реки и пела. Котёнком я упал с её лодки. Дно видел. Там темно и очень тихо. | Murka taught me. She'd go out to the middle of the river and sing. As a kitten I fell off her boat. I saw the bottom. It's dark there, and very quiet. |
| `resident.fisher.story.3.3` | С тех пор я шумлю. У воды нельзя, рыба уходит, а я всё равно. Чтобы там, внизу, знали: я тут, наверху. | I've been loud ever since. You mustn't by the water, it scares the fish. I do it anyway. So that down there they know: I'm up here. |
| `resident.fisher.story.5.1` | Спрашивали, почему первая рыба старосте? Когда я тонул, на берегу стояли все. А в воду прыгнул он. Старый уже был. И плавать не умел. | Why does the elder get the first fish? When I was drowning, everyone stood on the bank. He was the one who jumped in. Already old. And he couldn't swim. |
| `resident.fisher.story.5.2` | Вытащила нас обоих Мурка, сетью. Он сидел мокрый, дрожал и отдал мне свой ужин. Сказал, что не голоден. Врал. Я тогда понял, как это делается. | Murka pulled us both out, with a net. He sat there wet, shivering, and gave me his supper. Said he wasn't hungry. He was lying. That's when I learned how it's done. |
| `resident.fisher.story.5.3` | Вот я и ем последним. И говорю, что люблю хвостики. Терпеть их не могу. Только тебе говорю. | So I eat last. And say I like the tails. I can't stand tails. You're the only one I've told. |

### Ж3. Считалочка / Tally (`counter`)

| Ключ | ru | en |
|---|---|---|
| `resident.counter.hello.1` | Ты! Хорошо. Одной галочкой больше. Мне сразу легче. | You! Good. That's one more tick. I feel better already. |
| `resident.counter.hello.2` | Не двигайся, я считаю. Всё. Ты на месте. Можно здороваться. | Don't move, I'm counting. Done. You're all here. Now we can say hello. |
| `resident.counter.hello.3` | Семнадцать шагов от дороги до меня. Вчера было восемнадцать. Торопишься? | Seventeen steps from the road to me. Yesterday it was eighteen. In a hurry? |
| `resident.counter.hello.friend.1` | Вот и ты. Я уже дважды выходила на дорогу. Ладно, пять раз. | There you are. I've been out to the road twice already. Fine, five times. |
| `resident.counter.hello.friend.2` | Для тебя у меня отдельный листок. Там только галочки, ни одного пропуска. | I keep a separate sheet for you. Nothing but ticks on it, not one gap. |
| `resident.counter.hello.friend.3` | Сегодня всё сошлось, потому что ты здесь. Проверять не буду. Ну, один раз. | Everything adds up today, because you're here. I won't check. Well, just once. |
| `resident.counter.do.counting.1` | Считаю. Сорок два, сорок три… Здравствуй. Один, два, три… | Counting. Forty-two, forty-three… Hello. One, two, three… |
| `resident.counter.do.counting.2` | Сошлось! Теперь ещё раз, чтобы знать, что не случайно. | It adds up! Now once more, to be sure it wasn't luck. |
| `resident.counter.do.counting.3` | Не хватает одной ложки. Это не страшно. Это совсем не страшно. Где ложка? | One spoon is missing. That's fine. That's perfectly fine. Where is the spoon? |
| `resident.counter.do.board.1` | Проверяю доску. Просьб столько же, сколько гвоздей. Аккуратная доска. | Checking the board. As many requests as there are nails. A tidy board. |
| `resident.counter.do.board.2` | Переписываю, кому что нужно. Вдруг ветер. Или котята. Котята хуже ветра. | Copying down who needs what. In case of wind. Or kittens. Kittens are worse than wind. |
| `resident.counter.do.board.3` | Вешаю листок ровно. Криво висящее как будто не считается. | Hanging the sheet straight. If it hangs crooked, it feels as if it doesn't count. |
| `resident.counter.do.reading.1` | Читаю. Здесь двести страниц. Про что, пока не знаю, я считала страницы. | Reading. There are two hundred pages. I don't know what it's about yet, I was counting pages. |
| `resident.counter.do.reading.2` | Книга хорошая: все, кто был в начале, есть и в конце. Я проверила сразу. | A good book: everyone from the beginning is still there at the end. I checked first. |
| `resident.counter.do.reading.3` | Сова велела читать слова, а не считать их. Стараюсь. Девятое слово красивое. | Owl says to read the words, not count them. I'm trying. The ninth word is lovely. |
| `resident.counter.do.livestock.1` | Куры все. Петух один. Петух говорит, что он за двоих. Не засчитываю. | All the hens are here. One rooster. He says he counts as two. I don't allow it. |
| `resident.counter.do.livestock.2` | Кормлю по одному зёрнышку. Так я точно знаю, кто поел. | Feeding them one grain at a time. That way I know exactly who's eaten. |
| `resident.counter.do.livestock.3` | Стойте смирно! Они не стоят. Никто никогда не стоит смирно. | Stand still! They won't. Nobody ever stands still. |
| `resident.counter.do.trading.1` | Купчик называет цену, я пересчитываю. Он вздыхает. Так и живём. | Haggle names a price, I work it out again. He sighs. That's how we live. |
| `resident.counter.do.trading.2` | Сдача сошлась с первого раза. Подозрительно. | The change came out right the first time. Suspicious. |
| `resident.counter.do.trading.3` | Меняю три на три. Никто не выиграл, никто не проиграл. Чудесная сделка. | Trading three for three. Nobody won, nobody lost. A wonderful deal. |
| `resident.counter.do.chatting.1` | Спрашиваю у всех, все ли на месте. Все говорят «да». Так спокойнее. | I'm asking everyone if everyone's here. They all say yes. It's calming. |
| `resident.counter.do.chatting.2` | Поплавок сказал «рыба с меня ростом». Записала: одна рыба, один Поплавок. | Bobber said “a fish as big as me”. I wrote down: one fish, one Bobber. |
| `resident.counter.do.chatting.3` | Разговариваем. На меня пришлось девять слов, на Купчика двести. | We're talking. I got nine words in, Haggle got two hundred. |
| `resident.counter.do.flowers.1` | Лепестков пять. И тут пять. Цветы очень надёжные. | Five petals. Five here too. Flowers are very reliable. |
| `resident.counter.do.flowers.2` | Нашла с шестью лепестками. Сижу рядом с ним, вдруг ему одиноко. | Found one with six petals. I'm sitting with it, in case it's lonely. |
| `resident.counter.do.flowers.3` | Гадаю на лепестках: все дома, не все дома, все дома. Все дома! | Pulling petals: all home, not all home, all home. All home! |
| `resident.counter.do.sweeping.1` | Мету от угла к углу. Четыре угла. Хорошее число, честное. | Sweeping from corner to corner. Four corners. A good, honest number. |
| `resident.counter.do.sweeping.2` | Девять листьев смела. Десятый упал. Смотрю на дерево. Оно на меня. | Swept up nine leaves. A tenth fell. I'm looking at the tree. It's looking at me. |
| `resident.counter.do.sweeping.3` | Пылинки не считаю. Попробовала один раз. Больше не буду. | I don't count the dust. I tried it once. Never again. |
| `resident.counter.do.painting.1` | Рисую палочки. Клякса говорит, это очень строгая картина. | I'm painting tally marks. Smudge says it's a very strict painting. |
| `resident.counter.do.painting.2` | Семь красок, семь мисочек. Если пролить одну, картина уже другая. | Seven paints, seven bowls. Spill one, and it's a different picture. |
| `resident.counter.do.painting.3` | Рисую всех нас в ряд. Места хватило. Я оставила ещё чуть-чуть, для новых. | Painting all of us in a row. We all fit. I left a bit of room for newcomers. |
| `resident.counter.do.cooking.1` | Четыре луковицы, две рыбы, один Поплавок с ложкой. Его в суп не считаем. | Four onions, two fish, one Bobber with a spoon. He's not part of the soup. |
| `resident.counter.do.cooking.2` | Варю до ста. На девяноста отвлекли. Начну сначала, суп подождёт. | I boil it to a hundred. Got distracted at ninety. I'll start over, the soup can wait. |
| `resident.counter.do.cooking.3` | Мисок ровно по числу едоков. И одна запасная. Вдруг кто-то вернётся. | Exactly as many bowls as eaters. And a spare. In case someone comes back. |
| `resident.counter.do.exercise.1` | И раз, и два, и три. Это лучшая часть дня: все считают вместе со мной! | And one, and two, and three. Best part of the day: everyone counts with me! |
| `resident.counter.do.exercise.2` | Десять прыжков. Фрак прыгнул девять. Я видела. Он знает, что я видела. | Ten jumps. Tux did nine. I saw it. He knows I saw it. |
| `resident.counter.do.exercise.3` | Считаю вслух, чтобы не бояться. То есть чтобы не сбиться. | I count out loud so I won't be scared. I mean, so I won't lose count. |
| `resident.counter.do.meal.1` | Все сели. Вот теперь вкусно. | Everyone's sitting. Now it tastes good. |
| `resident.counter.do.meal.2` | Жую по двадцать раз. На десятом все уже доели. | I chew twenty times. By the tenth everyone else is done. |
| `resident.counter.do.meal.3` | Мисок одиннадцать, ртов десять… А, это ты. Садись, твоя. | Eleven bowls, ten mouths… Oh, it's you. Sit, that one's yours. |
| `resident.counter.do.shopping.1` | Мне шесть. Не «штук шесть», а шесть. | I'd like six. Not “about six”. Six. |
| `resident.counter.do.shopping.2` | Покупаю бумагу. Старая кончилась на вторнике. | Buying paper. The old lot ran out on Tuesday. |
| `resident.counter.do.shopping.3` | Пришла со списком. Купила всё по списку. Лучший день недели. | Came with a list. Bought everything on the list. Best day of the week. |
| `resident.counter.do.walk.1` | Обхожу деревню. Крыши на месте. Заборы на месте. Иду дальше. | Doing my round. The roofs are here. The fences are here. On I go. |
| `resident.counter.do.walk.2` | Гуляю. Триста шагов туда, триста обратно. Если обратно больше, значит, я грустная. | Walking. Three hundred steps out, three hundred back. If it's more on the way back, I'm sad. |
| `resident.counter.do.walk.3` | Столбиков у дороги двадцать. Если пропадёт хоть один, я узнаю первая. | There are twenty posts along the road. If even one goes missing, I'll be first to know. |
| `resident.counter.do.evening.1` | Считаю огоньки в окнах. Зажёгся последний. Теперь можно и мне. | Counting the lights in the windows. The last one's on. Now I can rest too. |
| `resident.counter.do.evening.2` | Котята просят считать овец. Я сосчитала. Теперь не сплю я, а они спят. | The kittens asked me to count sheep. I did. Now they're asleep and I'm not. |
| `resident.counter.do.evening.3` | Подвожу день. Пришли все, кто уходил. Хороший день. | Closing the day. Everyone who left came back. A good day. |
| `resident.counter.ask.none.1` | Просьб ноль. Ноль тоже число. Очень спокойное. | Requests: none. None is a number too. A very calm one. |
| `resident.counter.ask.none.2` | Всё сходится, представляешь? Не трогай ничего, пожалуйста. | It all adds up, can you imagine? Please don't touch anything. |
| `resident.counter.ask.none.3` | Сегодня ничего. Просто вернись вечером. Это можно считать просьбой. | Nothing today. Just come back this evening. You can count that as a request. |
| `resident.counter.thanks.1` | Записала: сделано. И обвела. Обвожу я редко. | I wrote: done. And circled it. I don't often circle things. |
| `resident.counter.thanks.2` | Спасибо. Из-за тебя у меня в списке дыркой меньше. | Thank you. My list has one hole fewer because of you. |
| `resident.counter.thanks.3` | Я помню. Число, день и какая была погода. Спасибо. | I remember. The number, the day and the weather. Thank you. |
| `resident.counter.gift.1` | Мне? Один подарок. Записала. Подчеркнула. Спасибо. | For me? One gift. Written down. Underlined. Thank you. |
| `resident.counter.gift.2` | Ой. А в какой список это? Заведу новый: «Хорошее». | Oh. Which list does this go on? I'll start a new one: “Good things”. |
| `resident.counter.gift.3` | Было ноль, стал один. Это самая большая разница на свете. | It was none, now it's one. That's the biggest difference in the world. |
| `resident.counter.gift.love.1` | Это… Я даже считать перестала. Слышишь, как тихо? Спасибо. | This is… I've even stopped counting. Hear how quiet it is? Thank you. |
| `resident.counter.gift.love.2` | Откуда ты знаешь? Я никому не говорила! Именно это. Ровно это. | How did you know? This one! Exactly this one. |
| `resident.counter.gift.love.3` | Положу под подушку. Буду ночью проверять, что оно есть. Раз десять. | It goes under my pillow. I'll check on it at night. Ten times or so. |
| `resident.counter.theft.1` | Было двенадцать. Стало одиннадцать. И ты стоишь рядом. Не сходится. | There were twelve. Now there are eleven. And you're standing there. It doesn't add up. |
| `resident.counter.theft.2` | Верни, пожалуйста. У меня без этого всё рассыпается. | Please put it back. Everything falls apart without it. |
| `resident.counter.theft.3` | Я запишу «потерялось». Не хочу писать, как было. | I'll write “lost”. I don't want to write what happened. |
| `resident.counter.hit.1` | Раз. Это был один раз. Пусть так и останется один. | One. That was one. Let it stay at one. |
| `resident.counter.hit.2` | Ай! Сбилась. Теперь всё, всё сначала. | Ow! I lost count. Now it's all, all from the start. |
| `resident.counter.hit.3` | За что? У меня нет такой строчки. Я не знаю, куда это записать. | What for? I have no line for that. I don't know where to write it. |
| `resident.counter.alarm.1` | Один, два, три… Где четвёртый? А, вот он! Все в дом. | One, two, three… Where's the fourth? There! Everyone inside. |
| `resident.counter.alarm.2` | Не бегите! Нет, бегите. Только по одному, я считаю. | Don't run! No, do run. But one at a time, I'm counting. |
| `resident.counter.alarm.3` | Двери закрыть! Сколько нас? Сколько нас? | Shut the doors! How many are we? How many are we? |
| `resident.counter.visit.knock.1` | Тук. Тук. Тук. Ровно три, как положено. Это Считалочка. | Knock. Knock. Knock. Exactly three, as it should be. It's Tally. |
| `resident.counter.visit.knock.2` | Можно тебя проверить? То есть навестить? | May I check on you? I mean, visit you? |
| `resident.counter.visit.knock.3` | Это я. Одна. Без списка. Ладно, со списком. | It's me. Just me. No list. All right, with a list. |
| `resident.counter.visit.away.1` | Никого. Не страшно. Люди выходят из дома. Это обычное дело. Да? | No one. That's fine. People leave their homes. It's normal. Isn't it? |
| `resident.counter.visit.away.2` | Подожду до двадцати. Девятнадцать… Девятнадцать с половиной… | I'll wait till twenty. Nineteen… Nineteen and a half… |
| `resident.counter.visit.away.3` | Запишу: «дверь на месте». Уже кое-что. | I'll write: “the door is here”. That's something. |
| `resident.counter.visit.enter.1` | Можно? Я только посмотрю, что ты есть. | May I? I just want to see that you're here. |
| `resident.counter.visit.enter.2` | Вхожу. Одна кошка вошла, одна и выйдет. | Coming in. One cat in, and there'll be one cat out. |
| `resident.counter.visit.enter.3` | Ничего не трону. Только глазами. Глазами можно считать? | I won't touch a thing. Just my eyes. May I count with my eyes? |
| `resident.counter.visit.chat.1` | Углов четыре, крыша одна, хозяин дома. Прекрасный дом. | Four corners, one roof, someone home. A beautiful house. |
| `resident.counter.visit.chat.2` | Сундуков у тебя много. Ты знаешь, сколько в каком? Я просто спросила. | You have a lot of chests. Do you know what's in each? I'm only asking. |
| `resident.counter.visit.chat.3` | Тут тихо. Можно мне посчитать, как тикает тишина? | It's quiet here. May I count the quiet ticking? |
| `resident.counter.visit.leave.1` | Пора. Меня дома ждут числа. Спасибо, что ты есть. | Time to go. My numbers are waiting. Thank you for being here. |
| `resident.counter.visit.leave.2` | До свидания. До моей двери отсюда двести шагов. Напишу, если больше. | Goodbye. It's two hundred steps to my door. I'll let you know if it's more. |
| `resident.counter.visit.leave.3` | Ухожу спокойная. Это редко бывает. | I'm leaving calm. That doesn't happen often. |
| `resident.counter.place.house.1` | Каждый вечер я смотрю, горит ли это окно. Горит, и я ложусь. | Every evening I check if this window is lit. If it is, I go to bed. |
| `resident.counter.place.tavern.1` | Стульев всегда на один больше, чем нас. Это я попросила. | There's always one chair more than there are of us. I asked for that. |
| `resident.counter.place.shop.1` | Купчик хранит сдачу в трёх карманах. Я знаю, сколько в каждом. Он нет. | Haggle keeps his change in three pockets. I know what's in each. He doesn't. |
| `resident.counter.place.bank.1` | Здесь мне хорошо спится. Монеты лежат и никуда не уходят. | I sleep well here. Coins lie still and don't go anywhere. |
| `resident.counter.place.elder.1` | Староста помнит всех по именам. Я записываю. Так надёжнее вдвоём. | The elder remembers everyone by name. I write them down. It's safer with two of us. |
| `resident.counter.place.sight.1` | Отсюда видна вся деревня сразу. Можно сосчитать, не сходя с места. | You can see the whole village at once from here. I can count it without moving. |
| `resident.counter.story.3.1` | Хочешь знать, почему я считаю? В ночь, когда упала звезда, все сидели на крышах и считали котят. И одного не хватало. | Want to know why I count? The night the star fell, everyone sat on the roofs counting kittens. And there was one missing. |
| `resident.counter.story.3.2` | Одного не хватало до самого утра. Звали, искали, трава горела. А он сидел в пустой бочке, слышал и боялся ответить. | One was missing right up till morning. They called and searched, and the grass was burning. And that kitten sat in an empty barrel, heard it all and was too scared to answer. |
| `resident.counter.story.3.3` | Это была я. Голоса у всех были такие… Я не хочу, чтобы кто-нибудь ещё так считал. Поэтому считаю сама. | It was me. Their voices were so… I don't want anyone to have to count like that again. So I do the counting. |
| `resident.counter.story.5.1` | Покажу тебе список. Старый. Тут все, кто живёт в деревне. Видишь пустое место? Один ушёл искать третий кусок звезды и не вернулся. | Let me show you a list. An old one. Everyone in the village is on it. See the gap? One of us went to look for the third piece of the star and never came back. |
| `resident.counter.story.5.2` | Я каждый день ставлю там точку. Не прочерк. Прочерк значит, что всё. А точка значит, что день ещё не кончился. | I put a dot there every day. Not a dash. A dash means it's over. A dot means the day isn't done yet. |
| `resident.counter.story.5.3` | А вот здесь ты. Я вписала тебя между собой и Фраком. Там теплее. И вычёркивать я не умею, так и знай. | And here's you. I put you between me and Tux. It's warmer there. And I don't know how to cross names out, so there. |

### Ж4. Фрак / Tux (`grumbler`)

| Ключ | ru | en |
|---|---|---|
| `resident.grumbler.hello.1` | А, опять. Ну здравствуй. Ноги вытри. | Oh, again. Well, hello. Wipe your feet. |
| `resident.grumbler.hello.2` | Утро. Не доброе, просто утро. | Morning. Not a good one, just a morning. |
| `resident.grumbler.hello.3` | Стоишь на чистом. Я тут мёл. Ладно, стой. | You're standing on the clean bit. I swept that. Fine, stand there. |
| `resident.grumbler.hello.friend.1` | Явился кое-кто. Наконец-то. То есть мне всё равно. | Look who's here. At last. I mean, I don't care. |
| `resident.grumbler.hello.friend.2` | Садись. Табурет не шатается. Случайно починился. | Sit. The stool doesn't wobble. It got fixed by accident. |
| `resident.grumbler.hello.friend.3` | Худо выглядишь. Ешь мало. Там на столе лишнее осталось. Заверни. | You look awful. You don't eat enough. There's some extra on the table. Wrap it up. |
| `resident.grumbler.do.grumbling.1` | Ворчу. Кто-то же должен. Дождь сам на себя не пожалуется. | Grumbling. Somebody has to. The rain won't complain about itself. |
| `resident.grumbler.do.grumbling.2` | Перечисляю, что не так. Дошёл до забора. К вечеру дойду до луны. | Listing what's wrong. I'm at the fence. I'll reach the moon by evening. |
| `resident.grumbler.do.grumbling.3` | Стою. Смотрю. Не нравится. Мог бы не стоять, но тогда кто увидит? | I stand. I look. I don't like it. I could sit, but then who'd notice? |
| `resident.grumbler.do.repair.1` | Опять петля. Не я ломал. Я только чиню. Каждый раз. | That hinge again. I didn't break it. I just fix it. Every time. |
| `resident.grumbler.do.repair.2` | Держи вот тут. Не так. Не так. Ладно, отпусти, само держится. | Hold it here. Not like that. Not like that. Fine, let go, it's holding. |
| `resident.grumbler.do.repair.3` | Криво прибито. Кем? Мной. Давно. Молодой был. | This was nailed on crooked. By whom? By me. Long ago. I was young. |
| `resident.grumbler.do.sweeping.1` | Мету. Через час опять натопчут. Через час опять подмету. | Sweeping. They'll muddy it in an hour. I'll sweep it again in an hour. |
| `resident.grumbler.do.sweeping.2` | Это рыбья чешуя. Я даже спрашивать не буду чья. | Fish scales. I won't even ask whose. |
| `resident.grumbler.do.sweeping.3` | Метла старая, спина старая, листья новые. Каждый год новые листья. | Old broom, old back, new leaves. New leaves every single year. |
| `resident.grumbler.do.nap.1` | Я не сплю. Я отдыхаю от вас всех. | I'm not asleep. I'm having a rest from all of you. |
| `resident.grumbler.do.nap.2` | Лёг на минуту. Ты стоишь на моём солнце. | Lay down for a minute. You're standing in my sun. |
| `resident.grumbler.do.nap.3` | Земля твёрдая, трава колется. Ещё часок, и встану. | The ground's hard, the grass prickles. One more hour and I'm up. |
| `resident.grumbler.do.board.1` | Читаю доску. Все чего-то хотят. Я вот хочу, чтобы писали ровнее. | Reading the board. Everyone wants something. I want neater writing. |
| `resident.grumbler.do.board.2` | Поправил две ошибки и один гвоздь. Не благодарите. Вы и не собирались. | Fixed two spelling mistakes and one nail. Don't thank me. You weren't going to. |
| `resident.grumbler.do.board.3` | Моей просьбы тут нет. У меня просьба одна: потише. | There's no request of mine here. I only have one: keep it down. |
| `resident.grumbler.do.fishing.1` | Сижу, молчу, вода молчит. Наконец-то приличный разговор. | I sit, I'm quiet, the water's quiet. A decent conversation at last. |
| `resident.grumbler.do.fishing.2` | Не клюёт. И правильно. Я бы тоже не клюнул. | Nothing's biting. Quite right. I wouldn't either. |
| `resident.grumbler.do.fishing.3` | Поймал сапог. Левый. Вторую неделю жду правый. | Caught a boot. The left one. Second week I've been waiting for the right. |
| `resident.grumbler.do.counting.1` | Считаю гвозди. Половина гнутых. Гнутые тоже гвозди, выпрямлю. | Counting nails. Half are bent. Bent ones are nails too, I'll straighten them. |
| `resident.grumbler.do.counting.2` | Доски, верёвка, смола. Всего мало. Хватит, но мало. | Planks, rope, pitch. Not enough of anything. It'll do, but it's not enough. |
| `resident.grumbler.do.counting.3` | Проверяю за Считалочкой. Всё верно. Противно даже. | Checking Tally's sums. All correct. It's almost annoying. |
| `resident.grumbler.do.cooking.1` | Суп. Ничего особенного. Добавку в правом котле. | Soup. Nothing special. Seconds are in the right-hand pot. |
| `resident.grumbler.do.cooking.2` | Пересолили без меня, теперь спасаю картошкой. | They oversalted it without me, now I'm saving it with a potato. |
| `resident.grumbler.do.cooking.3` | Варю на всех. Не потому, что хочу. Потому что иначе опять рыба. | Cooking for everyone. Not because I want to. Because otherwise it's fish again. |
| `resident.grumbler.do.reading.1` | Книга дурацкая. Герой не вытирает лапы. Читаю дальше из принципа. | Silly book. The hero never wipes his paws. I'm reading on out of principle. |
| `resident.grumbler.do.reading.2` | Сова посоветовала. Скучно. Не подглядывай, я на интересном месте. | Owl recommended it. It's dull. Stop peeking, I'm at a good part. |
| `resident.grumbler.do.reading.3` | Тут страница вырвана. Вклеил свою. Моя лучше. | A page was torn out here. I put in my own. Mine's better. |
| `resident.grumbler.do.stargazing.1` | Смотрю вверх. Слежу. Пусть только попробуют упасть. | Looking up. Keeping an eye on them. Let them just try and fall. |
| `resident.grumbler.do.stargazing.2` | Красиво, говорят. Дырявое всё, вот что я вижу. Залатать бы. | They say it's pretty. It's full of holes, that's what I see. Needs patching. |
| `resident.grumbler.do.stargazing.3` | Шея болит. Небо могли бы повесить и пониже. | My neck hurts. They could have hung the sky lower. |
| `resident.grumbler.do.exercise.1` | Прыгаю. Не хочу, но прыгаю. Колено против. | Jumping. I don't want to, but I'm jumping. My knee objects. |
| `resident.grumbler.do.exercise.2` | Девять прыжков. Считалочка смотрит. Ладно, вот тебе десятый. | Nine jumps. Tally's watching. Fine, here's the tenth. |
| `resident.grumbler.do.exercise.3` | Кто придумал утро? Нет, правда. Имя скажи. | Who invented mornings? No, really. Give me a name. |
| `resident.grumbler.do.meal.1` | Остыло. Ничего. Не жалуюсь. Просто говорю, что остыло. | It's gone cold. It's fine. I'm not complaining. I'm just saying it's cold. |
| `resident.grumbler.do.meal.2` | Ешь давай. Стынет. На меня не смотри, я не для тебя подвинулся. | Eat up. It's getting cold. Don't look at me, I didn't move over for you. |
| `resident.grumbler.do.meal.3` | Сносно. Можешь передать повару, что сносно. Пусть не зазнаётся. | It'll do. Tell the cook it'll do. No need to let it go to their head. |
| `resident.grumbler.do.shopping.1` | Гвозди. Мне нужны только гвозди. Почему он показывает мне вазу? | Nails. I just need nails. Why is he showing me a vase? |
| `resident.grumbler.do.shopping.2` | Дорого. Дорого. Дорого. Беру. | Too dear. Too dear. Too dear. I'll take it. |
| `resident.grumbler.do.shopping.3` | Купил леденцы. Для кашля. Котята кашляют. Все сразу. Подозрительно. | Bought sweets. For a cough. The kittens have a cough. All at once. Suspicious. |
| `resident.grumbler.do.walk.1` | Обхожу забор. Не гуляю, а проверяю. Это разное. | Checking the fence. It's not a walk, it's an inspection. There's a difference. |
| `resident.grumbler.do.walk.2` | Дышу воздухом. Воздух так себе. | Taking the air. The air's not much. |
| `resident.grumbler.do.walk.3` | Иду и нахожу, что починить. Лучше бы сидел дома и не знал. | I walk, and I find things to mend. I should've stayed in and not known. |
| `resident.grumbler.do.evening.1` | Сижу. Тихо. Никого. Хорошо… Долго ещё никого? | Sitting. Quiet. No one here. Good… How long is no one going to be here? |
| `resident.grumbler.do.evening.2` | Штопаю шапку. Не спрашивай. | Darning my hat. Don't ask. |
| `resident.grumbler.do.evening.3` | Котята залезли на меня и уснули. Теперь сижу. Лапа затекла. Не буди. | The kittens climbed on me and fell asleep. So I'm sitting. My paw's gone numb. Don't wake them. |
| `resident.grumbler.ask.none.1` | Ничего мне не надо. Иди, гуляй, пока дождя нет. | I don't need anything. Go for a walk while it's dry. |
| `resident.grumbler.ask.none.2` | Просьба одна: ничего не ломай до обеда. | One request: don't break anything before lunch. |
| `resident.grumbler.ask.none.3` | Сам справлюсь. Всегда сам. Но если будешь мимо идти, иди медленно. | I'll manage. I always do. But if you happen to pass by, pass slowly. |
| `resident.grumbler.thanks.1` | Хм. Сделано. Ну и хорошо. Не жди, что я буду прыгать. | Hm. It's done. Good, then. Don't expect me to jump about. |
| `resident.grumbler.thanks.2` | Видел, как сделано. Крепко. Больше ничего не скажу. | I saw how it was done. It's solid. That's all I'm saying. |
| `resident.grumbler.thanks.3` | Забор у тебя за домом покосился. Уже не покосился. Мы в расчёте. | The fence behind your place was leaning. It isn't now. We're even. |
| `resident.grumbler.gift.1` | Зачем это? Мне не надо. Дай сюда. | What's this for? I don't need it. Give it here. |
| `resident.grumbler.gift.2` | Куда я это дену? На полку. На видное место. Чтобы не споткнуться. | Where am I to put it? On the shelf. Up front. So no one trips on it. |
| `resident.grumbler.gift.3` | Деньги потратить не на что, да? Хм. Хм. Ладно. | Nothing better to spend on, eh? Hm. Hm. All right. |
| `resident.grumbler.gift.love.1` | … Дым в глаза попал. Нет, костра нет. Всё равно дым. | … I've got smoke in my eyes. No, there's no fire. It's still smoke. |
| `resident.grumbler.gift.love.2` | Это кто тебе сказал? Кто проболтался? Я этому болтуну… Оставлю себе. | Who told you? Who let it slip? When I get hold of them… I'm keeping it. |
| `resident.grumbler.gift.love.3` | Хорошая вещь. Слышишь? Я сказал «хорошая». Второй раз не скажу. | It's a good thing. Did you hear? I said good. I won't say it twice. |
| `resident.grumbler.theft.1` | Положи. Где взято, туда и положи. Я подожду. | Put it back. Right where it came from. I'll wait. |
| `resident.grumbler.theft.2` | Я эту крышку сам делал. Чтобы закрывалась. От мышей, не от соседей. | I made that lid myself. So it'd shut. Against mice, not neighbours. |
| `resident.grumbler.theft.3` | Ворчал я и раньше. А теперь есть из-за чего. | I grumbled before. Now I've got something to grumble about. |
| `resident.grumbler.hit.1` | Вот, значит, как. Запомню. Я всё запоминаю, у меня работа такая. | So that's how it is. I'll remember. I remember everything, it's my job. |
| `resident.grumbler.hit.2` | Легче стало? Мне нет. | Feel better? I don't. |
| `resident.grumbler.hit.3` | Бей забор. Его я хоть починить могу. | Hit the fence. That, at least, I can mend. |
| `resident.grumbler.alarm.1` | Дождались. В дом. Живо. Ругаться буду потом. | Here we go. Inside. Move. I'll scold you later. |
| `resident.grumbler.alarm.2` | Я говорил про забор? Говорил! Внутрь, все. | Did I tell you about the fence? I did! Inside, all of you. |
| `resident.grumbler.alarm.3` | Котята, ко мне под куртку. Не пищать. Я тоже не пищу. | Kittens, under my coat. No squeaking. I'm not squeaking either. |
| `resident.grumbler.visit.knock.1` | Стучу. Ручка у тебя болтается, между прочим. | I'm knocking. Your handle's loose, by the way. |
| `resident.grumbler.visit.knock.2` | Открывай. Я не в гости, я мимо. С пирогом. | Open up. I'm not visiting, I'm passing by. With a pie. |
| `resident.grumbler.visit.knock.3` | Это Фрак. Нет, ничего не случилось. Нельзя, что ли? | It's Tux. No, nothing's wrong. Is that not allowed? |
| `resident.grumbler.visit.away.1` | Никого. И хорошо. Не очень-то и хотелось. Постою ещё. | No one. Good. I didn't want to anyway. I'll stand here a bit. |
| `resident.grumbler.visit.away.2` | Нет дома. Петлю подтянул, раз уж пришёл. | Not in. Tightened the hinge, since I'm here. |
| `resident.grumbler.visit.away.3` | Стучал. Ждал. Замёрз. Так и запишем. | I knocked. I waited. I froze. Let the record show it. |
| `resident.grumbler.visit.enter.1` | Ну, показывай, что тут у тебя шатается. | Well, show me what's wobbling in here. |
| `resident.grumbler.visit.enter.2` | Захожу. Лапы вытер. Учись. | Coming in. I wiped my paws. Take note. |
| `resident.grumbler.visit.enter.3` | На минуту. Сквозняк проверю и уйду. | Just a minute. I'll check for draughts and go. |
| `resident.grumbler.visit.chat.1` | Гвоздь торчит. Уже не торчит. | There's a nail sticking out. Not anymore. |
| `resident.grumbler.visit.chat.2` | Бывает и хуже. Это похвала, если что. | I've seen worse. That's praise, by the way. |
| `resident.grumbler.visit.chat.3` | Стул удобный. Плохо. С такого не встанешь. | Comfortable chair. That's bad. You can't get up from one of these. |
| `resident.grumbler.visit.leave.1` | Пойду. А то привыкнешь. | I'm off. Or you'll get used to me. |
| `resident.grumbler.visit.leave.2` | Всё, насиделся. Полка была кривая. Была. | Right, I've sat enough. Your shelf was crooked. Was. |
| `resident.grumbler.visit.leave.3` | Дверь закрою сам. Ты её хлопаешь. | I'll shut the door myself. You slam it. |
| `resident.grumbler.place.house.1` | Крышу тут перекладывал я. Дважды. Второй раз для себя. | I redid this roof. Twice. The second time was for me. |
| `resident.grumbler.place.tavern.1` | Стол у окна не занимать. Он ничей. Просто я там сижу. | Don't take the table by the window. It's nobody's. I just sit there. |
| `resident.grumbler.place.shop.1` | Тут продают всё, кроме тишины. | They sell everything here except peace and quiet. |
| `resident.grumbler.place.bank.1` | Замок хороший. Я его три дня ругал, теперь закрывается. | Good lock. I scolded it for three days, now it shuts. |
| `resident.grumbler.place.elder.1` | Ступенька у старосты новая. Он не заметил. И не надо ему говорить. | The elder has a new step. He hasn't noticed. Don't you tell him. |
| `resident.grumbler.place.sight.1` | Ну, вид. Ну, красиво. Скамейку бы ровнее. | So it's a view. So it's pretty. The bench could be straighter. |
| `resident.grumbler.story.3.1` | На шапку смотришь? Все смотрят. Заплата не в цвет. Знаю. | Looking at my hat? Everyone does. The patch doesn't match. I know. |
| `resident.grumbler.story.3.2` | Дыру прожгло в ту ночь, искрой. Я выбросил. Утром лежит на пороге, зашитая. Криво. Нитками четырёх цветов. | A spark burned the hole, that night. I threw the hat out. In the morning it's on my doorstep, sewn up. Crooked. Thread in four colours. |
| `resident.grumbler.story.3.3` | Котята шили. Лапы у всех исколотые, молчат, смотрят в сторону. Ну я и ношу. Летом жарко. Всё равно ношу. | The kittens did it. Paws all pricked, not a word, looking the other way. So I wear it. It's hot in summer. I wear it anyway. |
| `resident.grumbler.story.5.1` | Был у нас совет. Про вас. Дать спящим проводников или пусть сами. Знаешь, кто громче всех кричал «пусть сами»? | We had a council once. About you lot. Give the sleepers guides, or let them manage. Know who shouted “let them manage” the loudest? |
| `resident.grumbler.story.5.2` | Я. Говорил, проснутся, всё сломают, уйдут. А сам каждую зиму ходил ночью поправлять вам одеяла. Чтобы никто не видел. Сползали. | Me. I said they'll wake, break everything and leave. And every winter I went out at night to fix your blankets. So no one would see. They kept slipping. |
| `resident.grumbler.story.5.3` | Кое-что вы и правда сломали. Но не ушли. Я редко ошибаюсь. Терпеть этого не могу. Тут… ладно. Тут можно. | You did break a few things. But you didn't leave. I'm rarely wrong. I hate being wrong. This once… fine. This once I'll allow it. |

### Ж5. Ромашка / Daisy (`gardener`)

| Ключ | ru | en |
|---|---|---|
| `resident.gardener.hello.1` | Ой, здравствуй! Не наступи на Василия. Он только взошёл. | Oh, hello! Don't step on Basil. He's only just come up. |
| `resident.gardener.hello.2` | Доброе утро! Морковь тебе кланяется. Это ветер, но всё равно приятно. | Good morning! The carrots are bowing to you. It's the wind, but still, it's nice. |
| `resident.gardener.hello.3` | Привет! У меня земля на носу? Не вытирай, ей там хорошо. | Hi! Is there soil on my nose? Leave it, it's happy there. |
| `resident.gardener.hello.friend.1` | Пришли! То есть ты. Я тыквам про тебя рассказывала, а они не верили. | You came! I told the pumpkins about you, and they didn't believe me. |
| `resident.gardener.hello.friend.2` | Я назвала в твою честь редиску. Самую бойкую! | I named a radish after you. The liveliest one! |
| `resident.gardener.hello.friend.3` | Смотри, как всё тянется! Это они не к солнцу, это к тебе. | See how they're all reaching! That's not for the sun, that's for you. |
| `resident.gardener.do.gardening.1` | Знакомлю грядки. Это Лук, это Чеснок. Они уже сердятся друг на друга. | Introducing the beds. This is Onion, this is Garlic. They're cross with each other already. |
| `resident.gardener.do.gardening.2` | Рыхлю. Под землёй тоже хочется дышать. | Loosening the soil. It wants to breathe down there too. |
| `resident.gardener.do.gardening.3` | Полю сорняки. Прошу прощения у каждого. Поэтому так долго. | Weeding. I say sorry to each one. That's why it takes so long. |
| `resident.gardener.do.flowers.1` | Пробую вот этот. Тьфу. Не он. Но красивый! | Trying this one. Pfft. Not it. Pretty, though! |
| `resident.gardener.do.flowers.2` | Слушаю, как растут. Приложи ухо. Не шуршит? Значит, стесняется. | Listening to them grow. Put your ear here. No rustling? It's just shy. |
| `resident.gardener.do.flowers.3` | Этот вчера был закрыт. А сегодня открылся! Сам. Никто не просил. | This one was closed yesterday. And today it opened! By itself. Nobody asked. |
| `resident.gardener.do.livestock.1` | Кормлю кур. Они едят мою рассаду, но у них такие честные глаза. | Feeding the hens. They eat my seedlings, but they have such honest eyes. |
| `resident.gardener.do.livestock.2` | Чешу корову за ухом. Она мне рассказывает. Я не всё понимаю. | Scratching the cow behind the ear. She's telling me things. I don't catch it all. |
| `resident.gardener.do.livestock.3` | Эту овцу зовут Облако. И ту. Они сами так решили. | This sheep is called Cloud. So is that one. They decided it themselves. |
| `resident.gardener.do.cooking.1` | Варю овощной суп. Со всеми попрощалась. | Making vegetable soup. I've said goodbye to everyone in it. |
| `resident.gardener.do.cooking.2` | Кладу укроп. Много укропа. Укроп не обижается, он весёлый. | In goes the dill. Lots of dill. Dill doesn't mind, it's a cheerful one. |
| `resident.gardener.do.cooking.3` | Пеку пирог с тыквой. Это была Глафира. Она сама хотела. | Baking a pumpkin pie. This was Gertrude. She wanted it this way. |
| `resident.gardener.do.chatting.1` | Рассказываю, что взошла фасоль! Все уже знают. Я и сначала рассказывала. | Telling everyone the beans came up! They all know. I told them earlier too. |
| `resident.gardener.do.chatting.2` | Смеёмся. Не помню над чем. Но хорошо смеёмся! | We're laughing. I forget at what. But it's a good laugh! |
| `resident.gardener.do.chatting.3` | Уговариваю Фрака понюхать мяту. Он нюхает и ворчит. Но нюхает! | Talking Tux into smelling the mint. He sniffs and grumbles. But he sniffs! |
| `resident.gardener.do.trading.1` | Меняю кабачок на семена. Из семян будут кабачки. Очень честно! | Swapping a marrow for seeds. The seeds will be marrows. Very fair! |
| `resident.gardener.do.trading.2` | Продаю морковь. Только в добрые лапы. Ты не грызёшь её на бегу? | Selling carrots. To kind paws only. You don't munch them on the run, do you? |
| `resident.gardener.do.trading.3` | Купчик просит пучок подешевле. А я ему ещё пучок сверху. Он расстроился. | Haggle wants a bunch for less. So I gave him an extra bunch. It upset him. |
| `resident.gardener.do.reading.1` | Читаю своим росткам сказку. Они выросли на полкогтя. От страшного места! | Reading a story to my sprouts. They grew half a claw. At the scary part! |
| `resident.gardener.do.reading.2` | Книга про розы. Одни картинки. Нюхаю картинки. | A book about roses. It's all pictures. I'm sniffing the pictures. |
| `resident.gardener.do.reading.3` | Тут пишут, что с растениями не говорят. Растениям я это читать не буду. | It says here people don't talk to plants. I won't read them that bit. |
| `resident.gardener.do.sweeping.1` | Мету лепестки. Смела в кучу, и получился цветок. Жалко выбрасывать. | Sweeping petals. I swept them into a heap and it made a flower. I can't throw it out. |
| `resident.gardener.do.sweeping.2` | Мету землю. С земли. Да, я поняла. | I'm sweeping the soil. Off the soil. Yes, I see it now. |
| `resident.gardener.do.sweeping.3` | Жук шёл по делам, я его обмела кругом. Пусть идёт. | A beetle was off on business, so I swept around it. Let it go by. |
| `resident.gardener.do.painting.1` | Рисую морковь. Она позирует лучше Поплавка. | Painting a carrot. It sits stiller than Bobber. |
| `resident.gardener.do.painting.2` | Клякса дал краски. Зелёной уже нет. Всю на листья! | Smudge lent me his paints. The green's gone. It all went on leaves! |
| `resident.gardener.do.painting.3` | Рисую таблички грядкам. Чтобы знали, как кого зовут. | Painting signs for the beds. So they all know each other's names. |
| `resident.gardener.do.nap.1` | Лежу, чтобы одуванчикам не было страшно. Они же низенькие. | I'm lying down so the dandelions won't be scared. They're so little. |
| `resident.gardener.do.nap.2` | Солнце греет, пчёлы поют. Я тоже цвету. Не мешай. | The sun is warm, the bees are singing. I'm in bloom too. Don't disturb me. |
| `resident.gardener.do.nap.3` | Задремала. Проснулась, а на мне уже вьюнок. | I nodded off. Woke up with bindweed on me. |
| `resident.gardener.do.exercise.1` | Тянемся к солнышку! Выше. Ещё. Кто-то сейчас зацветёт. | Reach for the sun! Higher. More. Someone's about to bloom. |
| `resident.gardener.do.exercise.2` | Наклон, и сорняк. Наклон, и сорняк. Две пользы сразу! | Bend down, pull a weed. Bend down, pull a weed. Two good things at once! |
| `resident.gardener.do.exercise.3` | Прыгаю как горох. Горох прыгает лучше, но я стараюсь. | I'm jumping like a pea. Peas do it better, but I'm trying. |
| `resident.gardener.do.meal.1` | Это мой салат! И это. И вон то. Угадай, что из этого цветок. | That's my salad! And that. And that one. Guess which bit's a flower. |
| `resident.gardener.do.meal.2` | Спасибо, картошка. Спасибо, лук. Ну всё, теперь можно есть. | Thank you, potato. Thank you, onion. There, now we can eat. |
| `resident.gardener.do.meal.3` | Ешь побольше, ты растёшь! Все растут. Даже Фрак, только вбок. | Eat up, you're growing! Everyone grows. Even Tux, just sideways. |
| `resident.gardener.do.shopping.1` | Покупаю лейку. Старая плачет не тем концом. | Buying a watering can. The old one weeps from the wrong end. |
| `resident.gardener.do.shopping.2` | Есть семечко, но никто не знает чьё. Беру! Познакомимся. | There's a seed and no one knows what it is. I'll take it! We'll get acquainted. |
| `resident.gardener.do.shopping.3` | Ищу ленточку. Подсолнух у меня стал совсем взрослый. | Looking for a ribbon. My sunflower's all grown up. |
| `resident.gardener.do.walk.1` | Иду здороваться с дубом. Он не отвечает, но ветки поднимает. | Off to say hello to the oak. He doesn't answer, but he lifts his branches. |
| `resident.gardener.do.walk.2` | Рассыпаю семена по обочине. Пусть будет сюрприз. | Scattering seeds along the roadside. Let it be a surprise. |
| `resident.gardener.do.walk.3` | Смотрю, кто где вырос сам. Лучшие соседи приходят без приглашения. | Seeing who's come up on their own. The best neighbours turn up uninvited. |
| `resident.gardener.do.evening.1` | Полью подоконник, и спать. Пожелай доброй ночи герани. Ну, вслух. | I'll water the windowsill, then bed. Say goodnight to the geranium. Out loud. |
| `resident.gardener.do.evening.2` | Лапы гудят, как улей. Хороший был день! | My paws are buzzing like a hive. It was a good day! |
| `resident.gardener.do.evening.3` | Перебираю семена. Эти на весну. Эти на совсем-совсем потом. | Sorting seeds. These are for spring. These are for much, much later. |
| `resident.gardener.ask.none.1` | Всё политое, все довольные! Посиди с нами. С нами, с грядками. | Everything's watered, everyone's happy! Sit with us. Us, me and the beds. |
| `resident.gardener.ask.none.2` | Ничего не нужно! Хотя, если пойдёт дождик, скажи ему спасибо. | Nothing at all! Though if it rains, say thank you to it. |
| `resident.gardener.ask.none.3` | Сегодня мы просто растём. Присоединяйся! | Today we're just growing. Join in! |
| `resident.gardener.thanks.1` | Спасибо! Я уже рассказала тыквам. Они покраснели. Это помидоры, но всё равно. | Thank you! I've told the pumpkins. They blushed. Those were tomatoes, but still. |
| `resident.gardener.thanks.2` | Ты как дождик. В хорошем смысле! В самом нужном смысле. | You're like rain. In a good way! In the very best way. |
| `resident.gardener.thanks.3` | Ой, как хорошо! За это назову кого-нибудь твоим именем. Кого-нибудь крепкого. | Oh, how lovely! I'll name someone after you for this. Someone sturdy. |
| `resident.gardener.gift.1` | Это мне? А его надо поливать? Нет? Полью на всякий случай. | Is it for me? Does it need watering? No? I'll water it just in case. |
| `resident.gardener.gift.2` | Какая прелесть! Как его зовут? Никак? Сейчас придумаю. | How lovely! What's its name? It hasn't got one? I'll think of one. |
| `resident.gardener.gift.3` | Спасибо! Поставлю у грядки, пусть все смотрят. | Thank you! I'll put it by the beds so everyone can see. |
| `resident.gardener.gift.love.1` | Ой. Ой! Ой-ой-ой. Можно я тебя обниму? Я в земле. Всё равно обниму. | Oh. Oh! Oh, oh, oh. Can I hug you? I'm covered in soil. I'll hug you anyway. |
| `resident.gardener.gift.love.2` | Я сейчас зацвету. Честное слово. Прямо здесь. | I'm going to bloom. I promise you. Right here. |
| `resident.gardener.gift.love.3` | Это самое-самое! Самее не бывает. Такого слова нет, но теперь есть. | This is the very bestest! There's no such word, but there is now. |
| `resident.gardener.theft.1` | Это же было на зиму… Мы бы поделились. Мы всегда делимся. | That was for the winter… We'd have shared. We always share. |
| `resident.gardener.theft.2` | Я не сержусь. Я расстроилась. Это хуже, правда? | I'm not angry. I'm upset. That's worse, isn't it? |
| `resident.gardener.theft.3` | Даже куры сначала смотрят мне в глаза. А потом уже берут. | Even the hens look me in the eye first. And then they take. |
| `resident.gardener.hit.1` | Ай! Ты чего? Я же с лейкой, не с палкой. | Ow! What was that for? I've got a watering can, not a stick. |
| `resident.gardener.hit.2` | Больно. И ростки видели. Как я им теперь объясню? | It hurts. And the sprouts saw it. How will I explain it to them? |
| `resident.gardener.hit.3` | Не надо так. Извинись. Можешь перед редиской, она передаст. | Don't do that. Say sorry. You can tell the radish, she'll pass it on. |
| `resident.gardener.alarm.1` | В дом, в дом! Держитесь корнями, милые, я вернусь. | Inside, inside! Hold on by your roots, my dears, I'll be back. |
| `resident.gardener.alarm.2` | Бегу! Только не по грядкам. Даже сейчас не по грядкам. | Running! But not across the beds. Not even now, not across the beds. |
| `resident.gardener.alarm.3` | Прячьтесь! Горшок со мной, горшок я не брошу. | Hide! The flowerpot's with me, I'm not leaving the pot. |
| `resident.gardener.visit.knock.1` | Тук-тук! Я с рассадой. Ей очень хотелось посмотреть на твой дом. | Knock knock! I've brought a seedling. It really wanted to see your house. |
| `resident.gardener.visit.knock.2` | Это Ромашка! Которая с хвостом, не которая у забора. | It's Daisy! The one with a tail, not the one by the fence. |
| `resident.gardener.visit.knock.3` | Ты дома? У тебя у порога кто-то вырос, я только поздороваться! | Are you in? Someone's sprouted by your doorstep, I came to say hello! |
| `resident.gardener.visit.away.1` | Никого… Подорожник, скажи, что я приходила. | No one… Plantain, tell them I came by. |
| `resident.gardener.visit.away.2` | Не открывают. Наверное, спят. Росткам тоже нужен сон. | No answer. Asleep, I expect. Sprouts need their sleep too. |
| `resident.gardener.visit.away.3` | Ничего, зайду ещё! Полью тут что-нибудь и пойду. | Never mind, I'll come again! I'll just water something and go. |
| `resident.gardener.visit.enter.1` | Можно? Ой, а у тебя солнце в окно! Повезло дому. | May I? Oh, you get sun through the window! Lucky house. |
| `resident.gardener.visit.enter.2` | Захожу на цыпочках. Вдруг у тебя пол только посеян. | Coming in on tiptoe. In case your floor's freshly sown. |
| `resident.gardener.visit.enter.3` | Я ненадолго! Только посмотрю, где у тебя поместится фикус. | I won't stay long! I'll just see where you could fit a rubber plant. |
| `resident.gardener.visit.chat.1` | Вот этот угол скучает. Ему бы горшочек. С кем-нибудь живым. | That corner's lonely. It could do with a pot. With someone alive in it. |
| `resident.gardener.visit.chat.2` | У тебя пахнет домом. Это лучше, чем розой. Только розам не говори. | It smells of home here. That's better than roses. Just don't tell the roses. |
| `resident.gardener.visit.chat.3` | А ты со стенами разговариваешь? Попробуй! Они любят, когда вслух. | Do you talk to your walls? Try it! They like it out loud. |
| `resident.gardener.visit.leave.1` | Побегу, у меня помидоры без присмотра. Спасибо! | I must run, my tomatoes are all alone. Thank you! |
| `resident.gardener.visit.leave.2` | Расти большой! То есть до свидания. | Grow big and strong! I mean, goodbye. |
| `resident.gardener.visit.leave.3` | Ухожу! Если что взойдёт на коврике, это я уронила семечко. | I'm off! If something comes up on the rug, I dropped a seed. |
| `resident.gardener.place.house.1` | У этого дома под окном растёт мята. Сама пришла. Теперь соседка. | There's mint growing under this window. It came by itself. Now it's a neighbour. |
| `resident.gardener.place.tavern.1` | Половина этого супа выросла у меня на глазах. Привет, половина! | Half of that soup grew up before my eyes. Hello, half! |
| `resident.gardener.place.shop.1` | Купчик поливает искусственный цветок. Я не решаюсь сказать. | Haggle waters a fake flower. I don't have the heart to tell him. |
| `resident.gardener.place.bank.1` | Я однажды посадила монету. Не взошла. Считалочка очень переживала. | I planted a coin once. It didn't come up. Tally took it very hard. |
| `resident.gardener.place.elder.1` | Под окном у старосты мак. Он говорит, что не поливает. А лейка мокрая! | There's a poppy under the elder's window. He says he doesn't water it. But the can is wet! |
| `resident.gardener.place.sight.1` | Тише… Слышишь? Это трава. Она тут поёт, когда никто не топчет. | Hush… Hear that? It's the grass. It sings here when no one tramples it. |
| `resident.gardener.story.3.1` | Знаешь, откуда у меня имя? В ту ночь горела вся трава. Утром было чёрное поле. До самого леса, чёрное. | Do you know where my name comes from? All the grass burned that night. In the morning the field was black. Black all the way to the forest. |
| `resident.gardener.story.3.2` | Я была вот такая. Ходила туда каждый день и поливала. Все говорили: там нечего поливать. А я говорила: пока нечего. | I was this small. I went there every day and watered it. Everyone said there was nothing to water. And I said: not yet. |
| `resident.gardener.story.3.3` | И весной вышла одна ромашка. Одна на всё поле! Меня позвали смотреть. Так и стали звать: Ромашка, иди, твоя взошла. | And in spring one daisy came up. One in the whole field! They called me to look. And the name stuck: Daisy, come, yours is up. |
| `resident.gardener.story.5.1` | Ты думаешь, я цветы жую, потому что глупенькая? Немножко да. Но не только. Рассказать? | You think I chew flowers because I'm silly? A little, yes. But not only that. Shall I tell you? |
| `resident.gardener.story.5.2` | После той ночи была голодная зима. Котята плакали. Я сказала им: весной найду цветок, который можно есть. Сладкий. На всех хватит. | After that night came a hungry winter. The kittens cried. I told them: in spring I'll find a flower you can eat. A sweet one. Enough for everyone. |
| `resident.gardener.story.5.3` | Они давно выросли и забыли. А я обещала. Вот и пробую. Вдруг опять зима. Пусть у меня тогда уже будет ответ. | They've long grown up and forgotten. But I promised. So I keep tasting. What if there's another winter? I want to have the answer by then. |

### Ж6. Клякса / Smudge (`painter`)

| Ключ | ru | en |
|---|---|---|
| `resident.painter.hello.1` | А… здравствуй. Постой так. У тебя тень сегодня синяя. | Ah… hello. Stay like that. Your shadow is blue today. |
| `resident.painter.hello.2` | Привет. Осторожно, я весь ещё не высох. | Hi. Careful, I haven't dried yet. |
| `resident.painter.hello.3` | Вы с ветром пришли вместе. Или он за тобой увязался. Красиво вышло. | You came with the wind. Or it came with you. It looked nice. |
| `resident.painter.hello.friend.1` | Я узнал твои шаги. Они тёплые, рыжеватые. Садись. | I knew your steps. They're warm, a little ginger. Sit down. |
| `resident.painter.hello.friend.2` | Вот и ты. А я как раз думал, чего не хватает справа. | There you are. I was just wondering what was missing on the right. |
| `resident.painter.hello.friend.3` | С тобой день на полтона светлее. Я проверял по краскам. | The day is half a shade lighter with you. I checked it against my paints. |
| `resident.painter.do.painting.1` | Рисую звезду. Вчера была красная. Сегодня, кажется, зелёная. | Painting the star. Yesterday it was red. Today I think it's green. |
| `resident.painter.do.painting.2` | Не смотри пока. Там только небо. Звезда ещё не упала. | Don't look yet. There's only sky. The star hasn't fallen yet. |
| `resident.painter.do.painting.3` | Почти. Осталось одно пятнышко. Оно и есть картина, остальное вокруг. | Nearly. One spot left. That spot is the picture, the rest just surrounds it. |
| `resident.painter.do.flowers.1` | Этот жёлтый не жёлтый. Наклонись. Видишь? Он врёт. | This yellow isn't yellow. Lean in. See? It's lying. |
| `resident.painter.do.flowers.2` | Смотрю, как мак теряет лепесток. Уже час. Он не торопится. | Watching a poppy drop a petal. An hour now. It's in no hurry. |
| `resident.painter.do.flowers.3` | Собираю цвета. Сами цветы пусть стоят. | I'm collecting colours. The flowers themselves can stay. |
| `resident.painter.do.stargazing.1` | Сейчас будет минута, когда небо никакого цвета. Я её каждый раз пропускаю. | There's a minute coming when the sky has no colour. I miss it every time. |
| `resident.painter.do.stargazing.2` | Все смотрят под ноги. А я сюда. Кому-то же надо помнить, какое оно. | Everyone looks at their feet. I look here. Someone should remember what it's like. |
| `resident.painter.do.stargazing.3` | Облако дописывает само себя. Мне бы так. | That cloud is finishing itself. I wish I could. |
| `resident.painter.do.chatting.1` | Говорим. Я слушаю, каким цветом они смеются. | We're talking. I'm listening to the colour of their laughs. |
| `resident.painter.do.chatting.2` | Поплавок рассказывает о рыбе. Я вижу её лучше, чем он. | Bobber's telling us about a fish. I can see it better than he can. |
| `resident.painter.do.chatting.3` | Меня спросили про обед. Я ответил «охра». Кажется, невпопад. | They asked me about lunch. I said “ochre”. I don't think that was the answer. |
| `resident.painter.do.reading.1` | Читаю на полях. Там кто-то рисовал лодочки. Давно. | Reading the margins. Someone drew little boats there. Long ago. |
| `resident.painter.do.reading.2` | В этой книге нет картинок. Приходится самому. | This book has no pictures. I have to do them myself. |
| `resident.painter.do.reading.3` | Одно слово так красиво написано, что я дальше не пошёл. | One word is written so beautifully that I haven't got past it. |
| `resident.painter.do.fishing.1` | Ловлю отражение. Рыба иногда мешает. | I'm fishing for the reflection. The fish get in the way sometimes. |
| `resident.painter.do.fishing.2` | Кажется, клюнуло. Не буду дёргать, круги красивые. | I think something bit. I won't pull, the ripples are pretty. |
| `resident.painter.do.fishing.3` | Поплавок дал удочку и сказал «смотри на поплавок». На который? | Bobber gave me a rod and said “watch the bobber”. Which one? |
| `resident.painter.do.trading.1` | Меняю закат на луковицу. Закат большой, луковица честная. | Swapping a sunset for an onion. It's a big sunset and an honest onion. |
| `resident.painter.do.trading.2` | Ищу синий. Настоящий. Купчик принёс уже шесть, и все серые. | Looking for blue. Real blue. Haggle has brought six so far, all grey. |
| `resident.painter.do.trading.3` | Он спросил, сколько стоит картина. Я сказал, что она грустная. | He asked how much the picture was. I told him it was sad. |
| `resident.painter.do.cooking.1` | Суп вышел лиловый. По вкусу тоже лиловый. | The soup came out purple. It tastes purple too. |
| `resident.painter.do.cooking.2` | Кладу морковь по краю, свёклу в середину. Не мешайте, прошу. | Carrots round the edge, beetroot in the middle. Please, don't stir. |
| `resident.painter.do.cooking.3` | Кажется, я помыл кисть в бульоне. Или бульон в кисти. | I think I rinsed my brush in the broth. Or the broth in my brush. |
| `resident.painter.do.nap.1` | Лежу и смотрю сквозь веки. Там оранжевое. | Lying here, looking through my eyelids. It's orange in there. |
| `resident.painter.do.nap.2` | Мне снился цвет. Проснулся, а названия нет. | I dreamed of a colour. I woke up and it had no name. |
| `resident.painter.do.nap.3` | Тише. Тень от листа доползла до моей лапы. Ждём, что дальше. | Hush. A leaf's shadow has crept up to my paw. Let's see what it does next. |
| `resident.painter.do.repair.1` | Доска треснула. Трещина похожа на реку. Чиню вокруг неё. | The board's cracked. The crack looks like a river. I'm mending around it. |
| `resident.painter.do.repair.2` | Покрасил вместо того, чтобы прибить. Держится на красоте. | I painted it instead of nailing it. It's held up by beauty. |
| `resident.painter.do.repair.3` | Фрак сказал: подержи. Держу. Он ушёл час назад. | Tux said: hold this. I'm holding it. He left an hour ago. |
| `resident.painter.do.exercise.1` | Поднимаю лапы. Роса на них. Опускаю медленно, чтобы не стряхнуть. | I lift my paws. There's dew on them. I lower them slowly, not to shake it off. |
| `resident.painter.do.exercise.2` | Все прыгают. Я смотрю, как прыгают их тени. Им легче. | Everyone's jumping. I'm watching their shadows jump. They have it easier. |
| `resident.painter.do.exercise.3` | Утро сегодня розовое снизу. Прыгни, увидишь верх. | The morning's pink underneath. Jump and you'll see the top. |
| `resident.painter.do.meal.1` | Обед? Уже? Мне казалось, я завтракал. Или рисовал завтрак. | Lunch? Already? I thought I'd had breakfast. Or painted breakfast. |
| `resident.painter.do.meal.2` | Жалко есть. Посмотри, как лежит свет на рыбе. | It seems a shame to eat it. Look how the light sits on the fish. |
| `resident.painter.do.meal.3` | Ем. Меня Ромашка привела. За рукав. | I'm eating. Daisy brought me. By the sleeve. |
| `resident.painter.do.shopping.1` | Мне бы кисть. Моя облысела. От волнения. | I need a brush. Mine's gone bald. From nerves. |
| `resident.painter.do.shopping.2` | Смотрю на полку. Банки стоят как семья. Одну купить нельзя. | I'm looking at the shelf. The jars look like a family. I can't buy just one. |
| `resident.painter.do.shopping.3` | Пришёл за белым. Белого не бывает, но вдруг. | I came for white. There's no such thing, but you never know. |
| `resident.painter.do.walk.1` | Иду за светом. Он сегодня быстро ходит. | I'm following the light. It walks fast today. |
| `resident.painter.do.walk.2` | Гуляю. Кажется, уже был здесь. Нет, это был другой вечер. | Out for a walk. I think I've been here. No, that was another evening. |
| `resident.painter.do.walk.3` | Смотри, лужа. В ней деревня вверх ногами. Там, наверное, тоже гуляют. | Look, a puddle. The village is upside down in it. I suppose they're out walking too. |
| `resident.painter.do.evening.1` | Отмываю нос. Синий не отмывается. Он привык. | Washing my nose. The blue won't come off. It's settled in. |
| `resident.painter.do.evening.2` | Свеча рисует по стене лучше меня. Учусь. | The candle draws on the wall better than I do. I'm learning. |
| `resident.painter.do.evening.3` | Перебираю старые картины. На всех одно и то же. И ни одной одинаковой. | Going through my old pictures. They're all of the same thing. No two are alike. |
| `resident.painter.ask.none.1` | Ничего не нужно. Хотя… нет. Такого цвета ни у кого нет. | I don't need anything. Though… no. No one has that colour. |
| `resident.painter.ask.none.2` | Просто постой на фоне холма. Спасибо. Это всё. | Just stand against the hill. Thank you. That's all. |
| `resident.painter.ask.none.3` | Сегодня у меня есть всё, кроме слов. | Today I have everything but words. |
| `resident.painter.thanks.1` | Спасибо. Я нарисовал тебе в углу картины солнце. Маленькое. | Thank you. I painted a sun for you in the corner. A small one. |
| `resident.painter.thanks.2` | От твоей помощи у дня появился передний план. | Your help gave the day a foreground. |
| `resident.painter.thanks.3` | Я помню. Правда. Обед забываю, а это помню. | I remember. Truly. I forget lunch, but not this. |
| `resident.painter.gift.1` | Мне? Подожди, посмотрю на свет. Да. Оно хорошее. | For me? Wait, let me hold it to the light. Yes. It's a good one. |
| `resident.painter.gift.2` | Спасибо. Поставлю на окно, там оно будет каждый час разным. | Thank you. I'll put it on the windowsill, it'll be different every hour. |
| `resident.painter.gift.3` | Никто не спрашивал, а ты приносишь. Это такой цвет. Тёплый. | No one asked, and you brought it. That's a colour, you know. A warm one. |
| `resident.painter.gift.love.1` | Не говори ничего. Дай посмотреть. … Вот. Теперь говори. | Don't say anything. Let me look. … There. Now you can talk. |
| `resident.painter.gift.love.2` | Я искал это во всех баночках. А оно было у тебя в сумке. | I looked for this in every jar. And it was in your bag. |
| `resident.painter.gift.love.3` | Сегодня рисовать не буду. Сегодня уже есть. | I won't paint today. Today is already done. |
| `resident.painter.theft.1` | Там было светлое место. Теперь там пусто и серо. | There was a bright spot there. Now it's empty and grey. |
| `resident.painter.theft.2` | Я отвернусь. Не потому, что не видел. | I'll look away. Not because I didn't see. |
| `resident.painter.theft.3` | Взято не то. В сундуке осталось то, что дороже. | What you've taken isn't it. The thing worth more is still in the chest. |
| `resident.painter.hit.1` | Ой. Я выронил синий. Теперь трава синяя. | Oh. I dropped the blue. Now the grass is blue. |
| `resident.painter.hit.2` | Вот так это и выглядит, да? Не хочу запоминать. | So that's what it looks like. I don't want to remember it. |
| `resident.painter.hit.3` | Мне не больно. Мне непонятно. | It doesn't hurt. I just don't understand. |
| `resident.painter.alarm.1` | Небо стало не того цвета. Все в дом. Пожалуйста. | The sky's gone the wrong colour. Everyone inside. Please. |
| `resident.painter.alarm.2` | Бегу. Картина останется. Пусть сторожит. | I'm running. The picture stays. Let it stand guard. |
| `resident.painter.alarm.3` | Не смотрите вверх. Я посмотрел. Не надо. | Don't look up. I did. Don't. |
| `resident.painter.visit.knock.1` | Тук… Я не помню, зачем шёл. Но шёл к тебе. | Knock… I don't remember why I came. But I was coming to you. |
| `resident.painter.visit.knock.2` | Это Клякса. У тебя дверь красивого цвета. Можно с другой стороны посмотреть? | It's Smudge. Your door's a lovely colour. May I see the other side? |
| `resident.painter.visit.knock.3` | Ты дома? Я принёс тебе облако. На бумаге. | Are you home? I've brought you a cloud. On paper. |
| `resident.painter.visit.away.1` | Тихо. Дом без тебя как рама. | Quiet. Without you the house is like a frame. |
| `resident.painter.visit.away.2` | Никого. Я посидел на пороге. Хороший порог. | No one. I sat on the step for a while. It's a good step. |
| `resident.painter.visit.away.3` | Пойду. Оставил отпечаток лапы. Нечаянно. Зелёный. | I'll go. I left a paw print. By accident. Green. |
| `resident.painter.visit.enter.1` | Можно? Я только посмотрю, как у тебя падает свет. | May I? I just want to see how the light falls in here. |
| `resident.painter.visit.enter.2` | Захожу. Ни к чему не прислонюсь. Постараюсь. | Coming in. I won't lean on anything. I'll try. |
| `resident.painter.visit.enter.3` | Здесь теплее, чем снаружи нарисовано. | It's warmer in here than it's painted outside. |
| `resident.painter.visit.chat.1` | Эта стена ждёт. Не знаю чего. Но терпеливо. | That wall is waiting. I don't know for what. But patiently. |
| `resident.painter.visit.chat.2` | Тени у тебя мягкие. В них можно спать. | Your shadows are soft. You could sleep in them. |
| `resident.painter.visit.chat.3` | Я бы нарисовал тебя здесь. Со спины, у окна. Чтобы было видно, куда смотришь. | I'd paint you here. From behind, by the window. So we could see what you're looking at. |
| `resident.painter.visit.leave.1` | Пойду, пока помню, как всё это выглядело. | I'll go while I still remember what it all looked like. |
| `resident.painter.visit.leave.2` | Спасибо. Я забрал немного света, ты не заметишь. | Thank you. I took a little of the light, you won't miss it. |
| `resident.painter.visit.leave.3` | До свидания. На стуле пятно. Оно похоже на птицу. | Goodbye. There's a stain on the chair. It looks like a bird. |
| `resident.painter.place.house.1` | У этого дома крыша утром розовая, а вечером усталая. | This house has a pink roof in the morning and a tired one in the evening. |
| `resident.painter.place.tavern.1` | Тут окна жёлтые. Самый тёплый жёлтый в деревне. | The windows are yellow here. The warmest yellow in the village. |
| `resident.painter.place.shop.1` | Купчик просил вывеску «чтобы блестело». Я нарисовал сороку. | Haggle wanted a sign “that shines”. I painted him a magpie. |
| `resident.painter.place.bank.1` | Внутри темно и блестит. Как в пруду ночью. | It's dark in there, and it glitters. Like a pond at night. |
| `resident.painter.place.elder.1` | Староста просил не рисовать его. Я нарисовал его тень. Похоже. | The elder asked me not to paint him. I painted his shadow. It's a good likeness. |
| `resident.painter.place.sight.1` | Здесь я ставлю лист и ничего не делаю. Лучшее за неделю. | I set up my paper here and do nothing. It's my best work all week. |
| `resident.painter.story.3.1` | Ты спрашиваешь, почему всегда звезда. Я был котёнком и не спал. Я увидел её первым. Раньше, чем стало громко. | You wonder why it's always the star. I was a kitten, and I wasn't asleep. I saw it first. Before it got loud. |
| `resident.painter.story.3.2` | Она летела совсем тихо. И была такая… Я сел и смотрел. Не позвал никого. Надо было кричать, а я смотрел. | It flew without a sound. And it was so… I sat and watched. I didn't call anyone. I should have shouted, and I just watched. |
| `resident.painter.story.3.3` | Потом все плакали, горела трава. А я думал: красиво. Мне до сих пор стыдно. Поэтому и рисую. Может, получится попросить прощения. | Then everyone was crying and the grass was on fire. And I thought: beautiful. I'm still ashamed. That's why I paint it. Maybe one day it'll come out as sorry. |
| `resident.painter.story.5.1` | Я нашёл цвет. Тот самый. Десять лет искал, а он не в звезде. | I've found the colour. That one. Ten years I looked for it, and it isn't in the star at all. |
| `resident.painter.story.5.2` | Помнишь утро, когда вы проснулись? Я сидел на холме. Вы вышли на траву, щурились, и свет был такой… будто его только что придумали. | Remember the morning you woke? I was sitting on the hill. You came out onto the grass, squinting, and the light was… as if someone had just thought of it. |
| `resident.painter.story.5.3` | Вот он, в этой баночке. Я не рисую им. Просто открываю, когда грустно. Раз из неё вышли вы, значит, мне можно было смотреть. | Here it is, in this little jar. I don't paint with it. I just open it when I'm sad. If you came out of that star, then it was all right to watch. |

### Ж7. Сова / Owl (`reader`)

| Ключ | ru | en |
|---|---|---|
| `resident.reader.hello.1` | Доброе… который час? Уже день? Тогда просто доброе. | Good… what time is it? Day already? Then just good. |
| `resident.reader.hello.2` | Приветствую. Прости, я читала до рассвета. Рассвет был лишним. | Greetings. Forgive me, I read until dawn. The dawn was unnecessary. |
| `resident.reader.hello.3` | А, это ты. Рада тебя лицезреть. Это значит видеть, я проверила. | Ah, it's you. I am glad to behold you. It means to see, I looked it up. |
| `resident.reader.hello.friend.1` | Садись рядом. Я оставила закладку на месте, которое тебе понравится. | Sit by me. I put a bookmark in a part you'll like. |
| `resident.reader.hello.friend.2` | Ты вовремя! Мне как раз нужен собеседник. Книги не перебивают, это скучно. | Just in time! I need someone to talk to. Books never interrupt, it's dull. |
| `resident.reader.hello.friend.3` | Моё почтение. И моё печенье. Второе важнее. | My compliments. And my biscuits. The second matters more. |
| `resident.reader.do.reading.1` | Читаю. Ещё одну главу. Я говорила это четыре главы назад. | Reading. Just one more chapter. I said that four chapters ago. |
| `resident.reader.do.reading.2` | Тут герой в большой опасности. Говори тише, вдруг услышат. | The hero is in great danger here. Speak softly, or they'll hear. |
| `resident.reader.do.reading.3` | Перечитываю. Во второй раз они ошибаются так же. Удивительное постоянство. | Rereading. They make the same mistakes the second time. Remarkable consistency. |
| `resident.reader.do.stargazing.1` | Наблюдаю небесный свод. Свод это потолок, только без дома. | I'm observing the vault of heaven. A vault is a ceiling, only with no house. |
| `resident.reader.do.stargazing.2` | Ещё светло, но первая сейчас проклюнется. Вон там. Я её жду. | It's still light, but the first will hatch any moment. Over there. I'm waiting for her. |
| `resident.reader.do.stargazing.3` | Смотрю вверх. Исключительно ради науки. Не говори старосте. | I'm looking up. Purely for the sake of science. Don't tell the elder. |
| `resident.reader.do.board.1` | Исправляю ошибки на доске. Кто-то написал «рыпа». Поплавок, разумеется. | Correcting mistakes on the board. Someone wrote “fich”. Bobber, naturally. |
| `resident.reader.do.board.2` | Составляю объявление. Уже две страницы. Надо добавить вступление. | I'm composing a notice. Two pages so far. It needs an introduction. |
| `resident.reader.do.board.3` | Изучаю просьбы. По ним можно писать летопись. Очень рыбную. | I'm studying the requests. One could write a chronicle from them. A very fishy one. |
| `resident.reader.do.counting.1` | Провожу ревизию книг. Ревизия это когда считаешь и чихаешь. | I'm conducting an audit of the books. An audit is when you count and sneeze. |
| `resident.reader.do.counting.2` | Одной книги нет на месте. А, я на ней сижу. | One book is missing. Ah, I'm sitting on it. |
| `resident.reader.do.counting.3` | Считаю сказания. Их больше, чем помнит староста. Я не стану его огорчать. | Counting the tales. There are more than the elder remembers. I won't upset him. |
| `resident.reader.do.nap.1` | Я не сплю, я обдумываю. С закрытыми глазами мысль крупнее. | I'm not asleep, I'm contemplating. Thoughts are larger with your eyes closed. |
| `resident.reader.do.nap.2` | Ночью я бодрствую. Днём, следовательно, наоборот. Следовательно, не буди. | At night I am awake. By day, consequently, the reverse. Consequently, let me be. |
| `resident.reader.do.nap.3` | Книга на лице для удобства. Так буквы ближе. | The book's on my face for convenience. It brings the letters closer. |
| `resident.reader.do.flowers.1` | Это, если не ошибаюсь, гортензия. Или гортань. Одно из двух. | This, unless I'm mistaken, is a hydrangea. Or a hydrant. One of the two. |
| `resident.reader.do.flowers.2` | Засушиваю цветок для закладки. Он будет помнить лето за меня. | I'm pressing a flower for a bookmark. It'll remember the summer for me. |
| `resident.reader.do.flowers.3` | Сверяю с книгой. В книге он плоский. Книга неточна. | I'm checking it against the book. In the book it's flat. The book is inaccurate. |
| `resident.reader.do.chatting.1` | Дискутируем. Это как спорить, только в очках. | We're having a discourse. It's like arguing, but with glasses on. |
| `resident.reader.do.chatting.2` | Рассказала притчу. Все молчат. Либо глубоко, либо забыла конец. | I told a parable. Everyone's silent. It was either deep or I forgot the end. |
| `resident.reader.do.chatting.3` | Купчик описывает море. Я читала о море. Не буду мешать, у него лучше. | Haggle's describing the sea. I've read about the sea. I won't correct him, his is better. |
| `resident.reader.do.fishing.1` | Ужу. Это глагол. Не путать с ужом, он вон там. | I'm angling. It's a verb. Not to be confused with an angle, there isn't one. |
| `resident.reader.do.fishing.2` | Читала, что рыбу надо обмануть. Не могу. Она так доверчиво смотрит. | I've read that you must deceive the fish. I can't. It looks so trusting. |
| `resident.reader.do.fishing.3` | Удочка в одной лапе, книга в другой. Рыба дочитывает со мной. | A rod in one paw, a book in the other. The fish is reading along. |
| `resident.reader.do.painting.1` | Делаю иллюстрацию. Это дракон. Нет, это задумывалось как староста. | I'm doing an illustration. It's a dragon. No, it was meant to be the elder. |
| `resident.reader.do.painting.2` | Рисую карту неба. Названия спросила у старосты. Половину он помнит. | I'm drawing a map of the sky. I asked the elder for the names. He remembers half. |
| `resident.reader.do.painting.3` | Клякса хвалит мои буквы. Говорит, они похожи на птиц. | Smudge praises my lettering. He says it looks like birds. |
| `resident.reader.do.cooking.1` | Готовлю по книге. Написано «щепотка». Чья щепотка? Кого щипать? | Cooking by the book. It says “a pinch”. Whose? Pinch whom? |
| `resident.reader.do.cooking.2` | Довести до кипения. Я рассказала супу про Фрака, скоро закипит. | “Bring to the boil.” I told the soup about Tux, it won't be long now. |
| `resident.reader.do.cooking.3` | Рецепт на странице сорок. На ней же пятно от прошлого раза. Рецепт верный. | The recipe's on page forty. So is the stain from last time. It must be right. |
| `resident.reader.do.exercise.1` | Упражняю тело. Дух упражнялся всю ночь и просит его не трогать. | I'm exercising the body. The mind exercised all night and asks to be left alone. |
| `resident.reader.do.exercise.2` | Подпрыгиваю. Согласно книге, это полезно. Книга не прыгала. | I'm hopping. According to the book it's healthy. The book has never hopped. |
| `resident.reader.do.exercise.3` | Прыгаю повыше. Чуть-чуть повыше. Просто так. | I'm jumping higher. Just a little higher. No reason. |
| `resident.reader.do.meal.1` | Трапезничаю. То же, что есть, но дольше. | I'm dining. It's the same as eating, but longer. |
| `resident.reader.do.meal.2` | Превосходно. Изумительно. Это суп или второе? Я зачиталась. | Excellent. Exquisite. Is this soup or the main course? I was reading. |
| `resident.reader.do.meal.3` | Не ставь миску на книгу. Ставь книгу на миску, так теплее читать. | Don't put the bowl on the book. Put the book on the bowl, it's warmer to read. |
| `resident.reader.do.shopping.1` | Мне чернил. И свечу. И побольше ночи, если есть. | Some ink, please. And a candle. And a bit more night, if you have any. |
| `resident.reader.do.shopping.2` | Выбираю тетрадь. Пахнет обещаниями. | Choosing a notebook. It smells of promises. |
| `resident.reader.do.shopping.3` | Купчик продал мне лупу. Теперь я вижу, как меня обманули. | Haggle sold me a magnifying glass. Now I can see how I was cheated. |
| `resident.reader.do.walk.1` | Совершаю променад. Это прогулка, но с выпрямленной спиной. | I'm taking a promenade. It's a walk, but with your back straight. |
| `resident.reader.do.walk.2` | Выбираю дорогу повыше. С холма лучше думается. | I'm taking the higher road. One thinks better on a hill. |
| `resident.reader.do.walk.3` | Гуляю днём ради здоровья. Очень ярко. Как вы тут живёте? | A daytime walk, for my health. It's very bright. How do you all live like this? |
| `resident.reader.do.evening.1` | Вот теперь утро. Моё. Можно начинать. | Now it's morning. Mine. I can begin. |
| `resident.reader.do.evening.2` | Зажигаю свечу. Сейчас придут котята: одна сказка, потом ещё одна последняя. | Lighting the candle. The kittens will come soon: one story, then one last one. |
| `resident.reader.do.evening.3` | Протираю очки. Мир стал чётче и грязнее. | I'm wiping my glasses. The world's got sharper. And dirtier. |
| `resident.reader.ask.none.1` | Мне ничего не требуется. Разве что тишина и ещё одна жизнь на чтение. | I require nothing. Except silence, and one more lifetime for reading. |
| `resident.reader.ask.none.2` | Просьб не имею. Имею вопросы, но это до утра. | I have no requests. I do have questions, but those would take till morning. |
| `resident.reader.ask.none.3` | Пока всё в наличии. Наличие это когда есть. | Everything is in stock at present. In stock means there is some. |
| `resident.reader.thanks.1` | Моя признательность безгранична. Граница есть, но очень далеко. | My gratitude is boundless. There is a boundary, but it's very far off. |
| `resident.reader.thanks.2` | Я вписала это в сказание. Мелко, зато навсегда. | I've written it into a tale. In small letters, but for good. |
| `resident.reader.thanks.3` | Благодарствую. Это старое слово. Для хорошего дела нужно старое. | I am much obliged. It's an old phrase. A good deed calls for an old one. |
| `resident.reader.gift.1` | Мне? Какая неожиданность. Неожиданность это когда я без очков. | For me? What a surprise. A surprise is when I haven't got my glasses on. |
| `resident.reader.gift.2` | Благодарю. Будет закладкой. Всё хорошее у меня становится закладкой. | Thank you. It shall be a bookmark. All good things end up as my bookmarks. |
| `resident.reader.gift.3` | Очень предупредительно с твоей стороны. Или предусмотрительно? Мило, в общем. | How considerate of you. Or is it considerable? How kind, anyway. |
| `resident.reader.gift.love.1` | У меня нет слов. У меня! Нет. Слов. | I have no words. Me! No words. |
| `resident.reader.gift.love.2` | Я читала о таком. На странице, которую перечитываю чаще всех. | I've read about this. On the page I reread most of all. |
| `resident.reader.gift.love.3` | Можно я сниму очки? В них сейчас всё равно ничего не видно. | May I take off my glasses? I can't see a thing through them now anyway. |
| `resident.reader.theft.1` | В книгах это называется дурным словом. Я его пропущу. | Books have a bad word for this. I shall skip it. |
| `resident.reader.theft.2` | Прискорбно. Это как жалко, только со стыдом. | Lamentable. It's like sad, but with shame in it. |
| `resident.reader.theft.3` | Верни, и я вычеркну эту главу. Никто не узнает, что она была. | Put it back, and I'll strike out this chapter. No one will know it was there. |
| `resident.reader.hit.1` | Очки! Мои… целы. Ты понимаешь, что у меня одни глаза? | My glasses! They're… not broken. You do realise I only have one pair of eyes? |
| `resident.reader.hit.2` | Насилие есть отсутствие аргумента. И ещё это больно. | Violence is the absence of an argument. It also hurts. |
| `resident.reader.hit.3` | Не ожидала. А я, между прочим, читаю концы заранее. | I didn't expect that. And I always read the endings first, mind you. |
| `resident.reader.alarm.1` | Эвакуация! Это значит бегом. | Evacuate! That means run. |
| `resident.reader.alarm.2` | Книгу взяла. Котят взяла. Очки… очки на мне. В дом! | I have the book. I have the kittens. My glasses… are on me. Inside! |
| `resident.reader.alarm.3` | В сказаниях здесь закрывают двери. Закрываем! | In the tales, this is where they shut the doors. Shut them! |
| `resident.reader.visit.knock.1` | Тук-тук. Это Сова. Прошу аудиенции. Аудиенция это впусти, пожалуйста. | Knock knock. It's Owl. I request an audience. That means let me in, please. |
| `resident.reader.visit.knock.2` | Добрый день. Для меня почти ночь, но я пришла. | Good afternoon. It's nearly night for me, but I came. |
| `resident.reader.visit.knock.3` | Ты дома? Я дочитала. Мне надо кому-то рассказать. | Are you home? I've finished the book. I have to tell someone. |
| `resident.reader.visit.away.1` | Отсутствие. Самое тихое слово. | Absence. The quietest word there is. |
| `resident.reader.visit.away.2` | Никого. Оставлю мысль под дверью. Она небольшая. | No one. I'll leave a thought under the door. It's only a small one. |
| `resident.reader.visit.away.3` | Не застала. В романах тут пишут письмо. Я забыла чернила. | Not in. In novels, one writes a letter here. I forgot my ink. |
| `resident.reader.visit.enter.1` | Вхожу с почтением и книгой. | I enter with respect and a book. |
| `resident.reader.visit.enter.2` | Разреши? Я не задержусь. Глава, не больше. | May I? I won't stay long. A chapter at most. |
| `resident.reader.visit.enter.3` | Какой интерьер! Это то, что внутри. А внутри хорошо. | What an interior! That means the inside. And the inside is nice. |
| `resident.reader.visit.chat.1` | Где у тебя полка с книгами? Не торопись с ответом. Подумай, прежде чем огорчить меня. | Where is your bookshelf? Don't rush to answer. Think before you break my heart. |
| `resident.reader.visit.chat.2` | Высоко ли у тебя крыша? Я просто так спрашиваю. Туда можно вылезти? | How high is your roof? I'm only asking. Can one climb out onto it? |
| `resident.reader.visit.chat.3` | Здесь хорошо было бы болеть. Лежать, читать и чтобы носили суп. | This would be a good place to be ill. Lie down, read and be brought soup. |
| `resident.reader.visit.leave.1` | Откланиваюсь. Вот так. Очки упали. До свидания. | I take my bow. Like so. My glasses fell off. Goodbye. |
| `resident.reader.visit.leave.2` | Мне пора, у меня герой висит над пропастью. | I must go, I've left my hero hanging off a cliff. |
| `resident.reader.visit.leave.3` | Благодарю за гостеприимство. Длинное слово, но ты его заслуживаешь. | Thank you for your hospitality. It's a long word, but you deserve it. |
| `resident.reader.place.house.1` | О каждом доме здесь можно написать книгу. Об этом толстую. | You could write a book about every house here. A thick one about this. |
| `resident.reader.place.tavern.1` | Лучшие сказания начинаются со слов «сидим мы как-то в таверне». | The best tales begin with “so there we were, in the tavern”. |
| `resident.reader.place.shop.1` | Купчик говорит, эта карта ведёт к сокровищам. Она ведёт к его второй лавке. Её нет. | Haggle says this map leads to treasure. It leads to his second shop. There isn't one. |
| `resident.reader.place.bank.1` | Монеты похожи на слова. Чем чаще отдаёшь, тем лучше их помнят. | Coins are like words. The more you give away, the better they're remembered. |
| `resident.reader.place.elder.1` | Здесь живёт наше самое старое сказание. Оно ворчит, если его поправлять. | Our oldest tale lives here. It gets cross when you correct it. |
| `resident.reader.place.sight.1` | Отсюда до неба ближе всего. На четыре моих роста. Я не мерила. | This is the closest spot to the sky. By four times my height. I haven't measured. |
| `resident.reader.story.3.1` | Сознаюсь тебе в легкомыслии. Котёнком я залезла на самую высокую сосну. Хотела узнать, что там, где кончаются ветки. | I'll confess a folly to you. As a kitten I climbed the tallest pine. I wanted to know what there is where the branches end. |
| `resident.reader.story.3.2` | Там был ветер. И больше ничего, и всё сразу. Я просидела два дня. Все думали, что я не могу слезть. | There was wind. And nothing else, and everything at once. I sat there for two days. Everyone thought I couldn't get down. |
| `resident.reader.story.3.3` | Я могла. Я не хотела. Сняли меня вместе с веткой, и с тех пор зовут Совой. Настоящая причина теперь известна двоим. | I could. I didn't want to. They took me down, branch and all, and I've been Owl ever since. Now two of us know the real reason. |
| `resident.reader.story.5.1` | Ты слышишь, как я поправляю старосту? «Не весной, а осенью». Все думают, я умничаю. А я проверяю. | You've heard me correct the elder? “Not in spring, in autumn.” Everyone thinks I'm showing off. I'm checking. |
| `resident.reader.story.5.2` | Осенью он назвал звезду чужим именем. И не заметил. Я не стала поправлять. Ночью записала все имена, какие он ещё помнит. Плакала в чернила. | This autumn he called a star by the wrong name. He didn't notice. I didn't correct him. That night I wrote down every name he still remembers. I wept into the ink. |
| `resident.reader.story.5.3` | Я смотрю вверх, чтобы сверить. Мы не полетим, мы боимся. Но если кто-нибудь туда соберётся, у меня есть список. И место, где писать ответ. | I look up to check them. We won't fly, we're too afraid. But if someone ever goes up there, I have a list. And a space for the answer. |

### Ж8. Купчик / Haggle (`trader`)

| Ключ | ru | en |
|---|---|---|
| `resident.trader.hello.1` | Кого я вижу! Для тебя сегодня улыбка бесплатно. Завтра подорожает. | Look who's here! For you, today's smile is free. Tomorrow the price goes up. |
| `resident.trader.hello.2` | Проходи, проходи! Новость слышишь? Ещё нет? Сейчас сочиню. То есть вспомню. | Come in, come in! Heard the news? Not yet? I'll make it up. I mean, recall it. |
| `resident.trader.hello.3` | Привет самому выгодному знакомству в этой деревне! | Greetings to the most profitable acquaintance in the village! |
| `resident.trader.hello.friend.1` | Другу первая цена! Она же последняя. Она же просто цена. | First price for a friend! It's also the last price. It's also just the price. |
| `resident.trader.hello.friend.2` | Тебя-то я и ждал! Без тебя торговаться не с кем: все сразу соглашаются. | Just who I was waiting for! No one else will haggle with me: they all agree at once. |
| `resident.trader.hello.friend.3` | Садись, расскажу, что говорят в портах. Да, до портов далеко. Тем интереснее! | Sit, I'll tell you what they say in the ports. Yes, the ports are far. All the better! |
| `resident.trader.do.trading.1` | Торгую! Этот камень был в лапах у трёх королей. Четвёртым буду я. | I'm trading! This stone has been held by three kings. I'll be the fourth. |
| `resident.trader.do.trading.2` | Продаю дождь. В кувшине. Свежий, утренний. Берёшь? | I'm selling rain. In a jug. Fresh, this morning's. Interested? |
| `resident.trader.do.trading.3` | Покупатель ушёл подумать. Я тоже думаю: куда он ушёл? | My customer went off to think it over. I'm thinking too: off where? |
| `resident.trader.do.counting.1` | Считаю прибыль. Это не долго. Поэтому считаю медленно. | Counting my profits. It doesn't take long. So I count slowly. |
| `resident.trader.do.counting.2` | Изумруд, ещё изумруд… Этот просто зелёное стекло. Но как блестит! | An emerald, another emerald… This one's just green glass. But how it shines! |
| `resident.trader.do.counting.3` | Монеты любят счёт. А я люблю звук. Вот этот: дзынь. | Coins love to be counted. I love the sound. This one: clink. |
| `resident.trader.do.board.1` | Вешаю объявление: «Почти даром!» Слово «почти» мелко. | Putting up a notice: “Almost free!” The “almost” is in small letters. |
| `resident.trader.do.board.2` | Читаю, кому что нужно. Это не любопытство, это изучение рынка. | Reading who needs what. It's not nosiness, it's market research. |
| `resident.trader.do.board.3` | Узнаю новости первым. К обеду их не узнает даже тот, с кем они случились. | I get the news first. By lunch even those it happened to won't know it. |
| `resident.trader.do.chatting.1` | Рассказываю про город, где мостовые из сыра. Мыши там платят налог. | I'm telling them about a city paved with cheese. The mice pay taxes there. |
| `resident.trader.do.chatting.2` | Обмениваемся новостями. Я в прибыли: дал одну, получил две. | We're trading news. I'm ahead: gave one, got two. |
| `resident.trader.do.chatting.3` | Говорят, за холмом видели… Подойди ближе, это дорогая новость. | They say that over the hill someone saw… Come closer, this one's expensive. |
| `resident.trader.do.sweeping.1` | Мету у прилавка. Нашёл пуговицу. День окупился! | Sweeping by the counter. Found a button. The day's paid for itself! |
| `resident.trader.do.sweeping.2` | Чистый порог продаёт лучше меня. Обидно, но мету. | A clean doorstep sells better than I do. It hurts, but I sweep. |
| `resident.trader.do.sweeping.3` | Смотри, какая пыль. Дорожная! Из дальних краёв. Продать, что ли. | Look at this dust. Road dust! From faraway lands. Maybe I should sell it. |
| `resident.trader.do.cooking.1` | Готовлю блюдо дальних стран. Секрет в том, что это картошка. | I'm cooking a dish from distant lands. The secret is that it's potatoes. |
| `resident.trader.do.cooking.2` | Перец! Щепотка этого перца стоит… чихания. Апчхи. Вот, уже плачу. | Pepper! A pinch of this pepper costs… a sneeze. Achoo. There, paid. |
| `resident.trader.do.cooking.3` | Меняю полпорции на честное мнение. Два честных уже выгнал. | I'll trade half a portion for an honest opinion. I've thrown out two honest ones already. |
| `resident.trader.do.repair.1` | Чиню весы. Нет, они не врут. Они приукрашивают. | Mending the scales. No, they don't lie. They embellish. |
| `resident.trader.do.repair.2` | Клею вазу. Была одна старинная, стало сорок старинных. | Gluing a vase. There was one antique, now there are forty. |
| `resident.trader.do.repair.3` | Подбиваю вывеску. Упадёт на покупателя, а он и не заплатит. | Fixing the sign. If it falls on a customer, he won't pay. |
| `resident.trader.do.livestock.1` | Торгуюсь с козой. Она начала с капусты и не уступает. Уважаю. | I'm bargaining with the goat. She opened with cabbage and won't budge. I respect that. |
| `resident.trader.do.livestock.2` | Кормлю кур. Это вложение! Проценты будут яйцами. | Feeding the hens. It's an investment! The interest comes in eggs. |
| `resident.trader.do.livestock.3` | Эта овца ходила с караваном. Ладно, она видела караван. Ладно, облако. | This sheep travelled with a caravan. Fine, she saw a caravan. Fine, a cloud. |
| `resident.trader.do.fishing.1` | Предлагаю рыбе червяка по выгодной цене. Она изучает предложение. | I'm offering the fish a worm at a very good price. She's studying the offer. |
| `resident.trader.do.fishing.2` | Рыбалка это торговля. Только покупатель потом в ведре. | Fishing is trading. Only the customer ends up in a bucket. |
| `resident.trader.do.fishing.3` | Поплавок просил не рассказывать, что я поймал больше. Рассказываю. | Bobber asked me not to say I caught a bigger one. So I'm saying it. |
| `resident.trader.do.nap.1` | Закрыто на обед. Обед лежачий. | Closed for lunch. It's a lying-down lunch. |
| `resident.trader.do.nap.2` | Сплю вполглаза. Второй глаз следит за товаром. Он тоже спит. | Sleeping with one eye. The other's watching the goods. It's asleep too. |
| `resident.trader.do.nap.3` | Мне снилось, что всё купили. Проснулся в ужасе: чем торговать? | I dreamed it all got sold. Woke up in horror: what would I sell? |
| `resident.trader.do.exercise.1` | Прыг! Скок. Монеты звенят, вот и музыка. | Hop! Skip. The coins jingle, there's your music. |
| `resident.trader.do.exercise.2` | За зарядку никто не платит. И всё же я здесь. Цени! | No one pays for morning exercise. And yet here I am. Appreciate it! |
| `resident.trader.do.exercise.3` | В дальних краях прыгают дважды в день! Кто сказал? Я сказал. | In faraway lands they jump twice a day! Who says? I say. |
| `resident.trader.do.meal.1` | Меняю морковь на твою корочку. Две моркови! Три, и по лапам. | I'll swap my carrot for your crust. Two carrots! Three, and it's a deal. |
| `resident.trader.do.meal.2` | В заморских тавернах за такой суп дерутся. А тут всем наливают. Чудеса! | In foreign taverns they fight over soup like this. Here everyone gets some. Marvellous! |
| `resident.trader.do.meal.3` | Ем и считаю: обед бесплатный, компания бесплатная. Разорите вы меня. | I eat and I reckon: free lunch, free company. You'll ruin me. |
| `resident.trader.do.shopping.1` | Покупаю у самого себя. Торгуюсь жёстко. | I'm buying from myself. I drive a hard bargain. |
| `resident.trader.do.shopping.2` | Хожу, прицениваюсь. Надо же знать, почём тут я. | Browsing, checking prices. I should know what I'm worth here. |
| `resident.trader.do.shopping.3` | Всё это я уже видел. Это же мой товар. А хорош! | I've seen all this before. It's my own stock. Looks good, though! |
| `resident.trader.do.walk.1` | Гуляю до холма и обратно. Дальше… дальше дела не пускают. | I'm walking to the hill and back. Further than that… business won't let me. |
| `resident.trader.do.walk.2` | Смотрю на дорогу. Вдруг караван. Караванов давно не было, но вдруг. | I'm watching the road. There might be a caravan. There hasn't been for ages, but there might. |
| `resident.trader.do.walk.3` | Ищу блестящее. Сорока опять меня опередила. Опытная. | Looking for shiny things. The magpie beat me to it again. A professional. |
| `resident.trader.do.evening.1` | Котята играют со мной на орехи. Проиграл всё. Опять! Вот не везёт. | The kittens play me for nuts. I've lost them all. Again! What rotten luck. |
| `resident.trader.do.evening.2` | Протираю изумруды. Каждому говорю «спокойной ночи». Товар любит ласку. | Polishing my emeralds. I say goodnight to each one. Goods like affection. |
| `resident.trader.do.evening.3` | Закрываю лавку, открываю окно. Самое вкусное слышно вечером. | I shut the shop and open the window. The best gossip comes in the evening. |
| `resident.trader.ask.none.1` | Сегодня ничего не прошу! Запомни этот день, он редкий. Почти товар. | I'm not asking for anything today! Remember this day, it's rare. I could sell it. |
| `resident.trader.ask.none.2` | Всё есть! Кроме покупателей. Но это не просьба, это намёк. | I've got everything! Except customers. That's not a request, it's a hint. |
| `resident.trader.ask.none.3` | Мне нужен только хороший слушатель. Есть полчаса? | All I need is a good listener. Got half an hour? |
| `resident.trader.thanks.1` | Вот это сделка! Ты мне помощь, я тебе вечную славу. До ручья точно. | What a deal! You give me help, I give you eternal fame. As far as the brook, at least. |
| `resident.trader.thanks.2` | Я всем рассказал, как трудно тебе пришлось! Там теперь есть дракон. | I've told everyone how hard it was for you! There was a dragon in it. |
| `resident.trader.thanks.3` | Долг записал на видном месте. На сердце. Не смейся, там место хорошее! | I've written my debt in a prominent place. On my heart. Don't laugh, it's a good spot! |
| `resident.trader.gift.1` | Даром? Совсем? Погоди, я такой цены не знаю. | For nothing? At all? Hold on, I don't know that price. |
| `resident.trader.gift.2` | Беру! То есть спасибо. Привычка. | Sold! I mean, thank you. Force of habit. |
| `resident.trader.gift.3` | Это я продавать не буду. Ну, сегодня точно не буду. | This one I won't sell. Well, definitely not today. |
| `resident.trader.gift.love.1` | Знаешь, сколько это стоит? Нисколько. Такое не продают. Я всю жизнь торгую, я знаю. | Know what this is worth? Nothing. You can't sell a thing like this. I've traded all my life, I'd know. |
| `resident.trader.gift.love.2` | Стой. Не торгуйся. Дай просто порадуюсь. | Stop. No haggling. Let me just be happy. |
| `resident.trader.gift.love.3` | Самый выгодный день в моей жизни! И я ничего не продал. | The best day's trading of my life! And I haven't sold a thing. |
| `resident.trader.theft.1` | Э, нет! Так дела не делают. Даже я так не делаю. | Oh no! That's not how business is done. Not even by me. |
| `resident.trader.theft.2` | Без торга? Без «здравствуйте»? Просто взять? Это же неинтересно! | No haggling? No hello? You just took it? Where's the fun in that? |
| `resident.trader.theft.3` | Верни, и сделаем вид, что это был показ товара. | Put it back, and we'll pretend you were just browsing. |
| `resident.trader.hit.1` | Ай! Возврату не подлежит. Но хочется вернуть. | Ow! No returns on that. But I'd like to return it. |
| `resident.trader.hit.2` | За это дают сдачу. Но у меня сегодня только мелкая. | You get change for that. But all I have today is small change. |
| `resident.trader.hit.3` | Подорожало! Для тебя теперь всё подорожало. | Prices are up! For you, all my prices are up. |
| `resident.trader.alarm.1` | Закрыто! Закрыто. Всё закрыто, и я закрыт. | Closed! Closed. It's all closed, and so am I. |
| `resident.trader.alarm.2` | Бросай товар! Не верю, что я это сказал. Бегом. | Leave the goods! I can't believe I said that. Run. |
| `resident.trader.alarm.3` | Котята вперёд! Изумруды потом. Котята вперёд, говорю. | Kittens first! Emeralds later. Kittens first, I say. |
| `resident.trader.visit.knock.1` | Открывай, счастье пришло! С доставкой на дом. | Open up, good fortune's here! Home delivery. |
| `resident.trader.visit.knock.2` | Тук-тук! Я ничего не продаю. Почти. | Knock knock! I'm not selling anything. Almost. |
| `resident.trader.visit.knock.3` | Это Купчик! У меня новость, она портится, открывай скорее. | It's Haggle! I have news and it's going off, open quick. |
| `resident.trader.visit.away.1` | Никого? Такой покупатель пропал. Ладно, дверь тоже послушает. | Nobody? What a customer to lose. Oh well, I'll tell the door. |
| `resident.trader.visit.away.2` | Зайду позже. Новость подорожает, предупреждаю! | I'll be back later. The news will cost more by then, I warn you! |
| `resident.trader.visit.away.3` | Дома нет, а коврик хороший. Почём, интересно, коврик? | Not home, but the doormat's nice. How much, I wonder, for the doormat? |
| `resident.trader.visit.enter.1` | О! Вот это я понимаю, дом. Почём? Шучу. А почём? | Oh! Now that's what I call a house. How much? Only joking. But how much? |
| `resident.trader.visit.enter.2` | Захожу! Лапы в карманах, чтобы всем было спокойнее. | Coming in! Paws in my pockets, so nobody worries. |
| `resident.trader.visit.enter.3` | Мне только взглянуть. С этого всегда начинается. | I'm just looking. That's how it always starts. |
| `resident.trader.visit.chat.1` | Вот за эту полку в дальних краях дали бы верблюда. Маленького. | For that shelf, in faraway lands, they'd give you a camel. A small one. |
| `resident.trader.visit.chat.2` | Ничего не продаёшь? Совсем? Как ты вечера коротаешь? | You're not selling anything? At all? How do you pass the evenings? |
| `resident.trader.visit.chat.3` | Что это там блестит? Где? Вон там! А, это окно. Хорошее окно. | What's that shining? Where? There! Oh, it's the window. Nice window. |
| `resident.trader.visit.leave.1` | Пойду, а то прилавок без меня честный слишком. | I'd better go, the counter's far too honest without me. |
| `resident.trader.visit.leave.2` | С тобой приятно не иметь дел! Заходи и ты. | A pleasure not doing business with you! Come and see me too. |
| `resident.trader.visit.leave.3` | Ухожу с пустыми карманами. Можешь проверить. Хотя нет, верь на слово. | I'm leaving with empty pockets. You can check. Actually, just trust me. |
| `resident.trader.place.house.1` | Отличный дом! Крыша, стены, вид на меня. | A splendid house! A roof, walls, a view of me. |
| `resident.trader.place.tavern.1` | Говорят, эту похлёбку варила сама королева. Говорю пока только я. | They say the queen herself made this stew. So far only I say it. |
| `resident.trader.place.shop.1` | Моё! Гляди, трогай, спрашивай. Дышать на товар бесплатно. | Mine! Look, touch, ask. Breathing on the goods is free. |
| `resident.trader.place.bank.1` | Мои изумруды живут тут. Я хожу к ним по выходным. | My emeralds live here. I visit them on days off. |
| `resident.trader.place.elder.1` | Старосте я продать ничего не смог. Он слушает, кивает и угощает чаем. | I've never managed to sell the elder a thing. He listens, nods and gives me tea. |
| `resident.trader.place.sight.1` | За такой вид надо брать монету. Но я пока не придумал с кого. | A view like this should cost a coin. I just haven't worked out who to charge. |
| `resident.trader.story.3.1` | Скажу тебе то, что портит торговлю. Я не был в дальних краях. Самое далёкое место, где я был, вон тот холм. | I'll tell you something that's bad for trade. I've never been to faraway lands. The furthest I've ever been is that hill. |
| `resident.trader.story.3.2` | Один раз собрался. Уложил мешок, дошёл доверху. Обернулся, а деревня такая маленькая. Дунет ветер, и нету. И я пошёл назад. | I set off once. Packed a sack, got to the top. I looked back, and the village was so small. One gust and it'd be gone. So I went home. |
| `resident.trader.story.3.3` | Котята спросили, что я видел. Ждут, глаза круглые. Ну не мог же я сказать «холм». Сказал: город из сыра. | The kittens asked what I'd seen. Waiting, eyes like saucers. Well, I couldn't just say “a hill”. I said: a city made of cheese. |
| `resident.trader.story.5.1` | У меня был брат. Есть. Он и правда ушёл далеко, искать третий кусок звезды. Обещал рассказать, что там. | I had a brother. Have. He really did go far, to look for the third piece of the star. He promised to tell me what was there. |
| `resident.trader.story.5.2` | Первую зиму котята спрашивали, где он. Я сказал: письмо прислал! Пишет про город, про верблюдов. И читал им с пустого листка. | That first winter the kittens kept asking where he was. I said: he's sent a letter! He writes about a city, and camels. And I read to them off a blank page. |
| `resident.trader.story.5.3` | Так и читаю до сих пор. Пока я рассказываю, он в пути. Замолчу, и дорога кончится. Теперь ты знаешь самую дорогую мою вещь. | I'm still reading it. As long as I keep telling, he's on his way. If I stop, the road ends. Now you know the most precious thing I own. |

### Ж9. Староста / Elder (`elder`)

| Ключ | ru | en |
|---|---|---|
| `resident.elder.hello.1` | Здравствуй. Вода сегодня тихая. Значит, и нам спешить некуда. | Hello. The water is still today. So we have no need to hurry either. |
| `resident.elder.hello.2` | Вижу тебя, и на душе ровнее. Рассказывай или помолчим, как хочешь. | I see you, and my heart is steadier. Tell me your news or let's be quiet, as you like. |
| `resident.elder.hello.3` | Ты рано. Или я поздно. В мои годы это одно и то же. | You are early. Or I am late. At my age it's the same thing. |
| `resident.elder.hello.friend.1` | Вот и свои пришли. Садись к теплу, чужих тут нет. | Here comes one of our own. Sit by the warmth, there are no strangers here. |
| `resident.elder.hello.friend.2` | Я оставил тебе место. Котята хотели занять, я не дал. | I saved you a seat. The kittens wanted it, I said no. |
| `resident.elder.hello.friend.3` | Когда ты приходишь, я забываю, что у меня болит спина. Потом вспоминаю, но поздно. | When you come, I forget that my back aches. Then I remember, but too late. |
| `resident.elder.do.chatting.1` | Слушаю. Все говорят, а кто-то должен и слушать. | Listening. Everyone talks, and someone ought to listen. |
| `resident.elder.do.chatting.2` | Мирю Поплавка с Фраком. Они не ссорились, но пусть будет в запас. | Making peace between Bobber and Tux. They haven't quarrelled, but let's have some in store. |
| `resident.elder.do.chatting.3` | Рассказывал про старую мельницу. Сова поправила дважды. Значит, слушала. | I was telling them about the old mill. Owl corrected me twice. So she was listening. |
| `resident.elder.do.board.1` | Смотрю, кому сегодня трудно. Не все пишут об этом сами. | I'm seeing who is having a hard day. Not everyone writes it down themselves. |
| `resident.elder.do.board.2` | Прикрепляю листок. Раньше хватало крикнуть с крыльца. Нас стало больше. | Pinning up a sheet. Once it was enough to shout from the porch. There are more of us now. |
| `resident.elder.do.board.3` | Читаю просьбы. Чем больше просят, тем больше верят, что помогут. | I'm reading the requests. The more they ask, the more they trust someone will help. |
| `resident.elder.do.reading.1` | Читаю собственные рассказы. Сова записала. Оказывается, я мудрый. | Reading my own stories. Owl wrote them down. It turns out I'm wise. |
| `resident.elder.do.reading.2` | Буквы стали мельче. Раньше писали крупнее, я помню. | The letters have got smaller. They used to write them bigger, I remember. |
| `resident.elder.do.reading.3` | Держу книгу. Читать не обязательно, она и так греет. | I'm holding a book. I needn't read it, it's warm enough as it is. |
| `resident.elder.do.flowers.1` | Этот мак моложе меня на семьдесят вёсен, а стоит прямее. | This poppy is seventy springs younger than I am, and stands straighter. |
| `resident.elder.do.flowers.2` | Не поливаю. Просто лейка оказалась рядом. И в ней вода. | I'm not watering it. The can just happened to be here. And there was water in it. |
| `resident.elder.do.flowers.3` | Цветы не помнят прошлого года и всё равно приходят. Хороший пример. | Flowers don't remember last year, and they come back anyway. A good example. |
| `resident.elder.do.nap.1` | Прикрыл глаза. Деревню я и так слышу всю. | I've closed my eyes. I can hear the whole village anyway. |
| `resident.elder.do.nap.2` | Старому коту положено спать днём. Я стараюсь соответствовать. | An old cat is supposed to sleep by day. I do my best to live up to it. |
| `resident.elder.do.nap.3` | Мне снилась лодка. Большая, под парусом. Мы ещё не боялись. | I dreamed of a boat. A big one, under sail. We weren't afraid yet. |
| `resident.elder.do.trading.1` | Купчик предлагает мне сапог. Один. Говорит, второй в пути. | Haggle is offering me a boot. One boot. He says the other is on its way. |
| `resident.elder.do.trading.2` | Обменял яблоко на разговор. Яблоко было кислое, разговор хороший. | I traded an apple for a chat. The apple was sour, the chat was good. |
| `resident.elder.do.trading.3` | Покупаю то, что не нужно. Ему приятно, а мне не тяжело. | I'm buying what I don't need. It pleases him, and it's no burden to me. |
| `resident.elder.do.livestock.1` | Овцы меня слушаются. Они одни. | The sheep do as I say. Only the sheep. |
| `resident.elder.do.livestock.2` | Кормлю с лапы. Так они знают, что ты никуда не торопишься. | I feed them from my paw. That way they know you're not in a hurry. |
| `resident.elder.do.livestock.3` | Эта коза упрямее Фрака. Они потому и дружат. | This goat is more stubborn than Tux. That's why they're friends. |
| `resident.elder.do.cooking.1` | Варю, как варила бабушка. Она говорила: рыбу жалеть нельзя, соль нужно. | I'm cooking the way my grandmother did. She used to say: never spare the fish, always spare the salt. |
| `resident.elder.do.cooking.2` | Суп должен молчать. Если кричит, огонь велик. | Soup should be quiet. If it shouts, the fire's too high. |
| `resident.elder.do.cooking.3` | Пробую на вкус. Не хватает кого-нибудь за столом. | I'm tasting it. What's missing is someone at the table. |
| `resident.elder.do.stargazing.1` | Смотрю вверх недолго. Проверяю, все ли на месте, и сразу вниз. | I look up, but not for long. I check that they're all in place, and look down again. |
| `resident.elder.do.stargazing.2` | Вон та появится первой. Бабушка звала её по имени. Я тоже. Шёпотом. | That one will come out first. My grandmother called her by name. So do I. In a whisper. |
| `resident.elder.do.stargazing.3` | Боюсь его, а всё равно смотрю. Старая привычка сильнее. | I'm afraid of it, and still I look. The old habit is stronger. |
| `resident.elder.do.gardening.1` | Копаю понемногу. Земле всё равно, сколько тебе лет. | I dig a little at a time. The earth doesn't care how old you are. |
| `resident.elder.do.gardening.2` | Сажаю дерево. Тень будет не мне. Так и должно быть. | I'm planting a tree. The shade won't be mine. That's how it should be. |
| `resident.elder.do.gardening.3` | Ромашка велела полоть, а не гладить. Я старый, мне можно и гладить. | Daisy told me to weed them, not stroke them. I'm old, I'm allowed to stroke them. |
| `resident.elder.do.wait.1` | Стою на своём месте. Кто идёт в деревню, должен кого-то встретить. | I'm standing in my place. Whoever comes to the village should find someone waiting. |
| `resident.elder.do.wait.2` | Жду. Не знаю кого, но кто-нибудь всегда приходит. | I'm waiting. I don't know for whom, but someone always comes. |
| `resident.elder.do.wait.3` | Смотрю на дорогу. Дорога любит, когда на неё смотрят. | I'm watching the road. A road likes to be watched. |
| `resident.elder.do.exercise.1` | Поднимаю лапу. Теперь другую. На сегодня достаточно. | I raise one paw. Now the other. That will do for today. |
| `resident.elder.do.exercise.2` | Котята прыгают, я дышу за всех. | The kittens jump, and I do the breathing for everyone. |
| `resident.elder.do.exercise.3` | Я тоже прыгаю. Внутри. | I'm jumping too. On the inside. |
| `resident.elder.do.meal.1` | Пока едим вместе, всё поправимо. | As long as we eat together, nothing is past mending. |
| `resident.elder.do.meal.2` | Поплавок опять принёс мне первую рыбу. Я опять сделал вид, что удивился. | Bobber brought me the first fish again. I pretended to be surprised again. |
| `resident.elder.do.meal.3` | Садись. Разговоры после, рыба сейчас. | Sit. Talk comes later, fish comes now. |
| `resident.elder.do.shopping.1` | Мне чаю. Того, что пахнет дымом. | Some tea for me. The kind that smells of smoke. |
| `resident.elder.do.shopping.2` | Беру леденцов. Себе. Котята, которые идут за мной, тут ни при чём. | I'm getting some sweets. For myself. The kittens following me have nothing to do with it. |
| `resident.elder.do.shopping.3` | Я здесь ради скамейки у входа. Но зайти надо из вежливости. | I come for the bench by the door. But it's polite to step inside. |
| `resident.elder.do.walk.1` | Обхожу деревню. Раньше хватало двадцати шагов. Хорошо, что теперь не хватает. | I'm walking round the village. Twenty steps used to be enough. I'm glad they aren't now. |
| `resident.elder.do.walk.2` | Иду медленно. Быстро я уже везде был. | I walk slowly. I've already been everywhere fast. |
| `resident.elder.do.walk.3` | Здороваюсь с заборами. С некоторыми мы ровесники. | I say hello to the fences. Some of them are my age. |
| `resident.elder.do.evening.1` | Зажигаю фонарь у окна. Кому-то ещё возвращаться. | I'm lighting the lantern by the window. Someone still has to come home. |
| `resident.elder.do.evening.2` | Вечером вспоминается лучше. Утром лучше забывается. | Remembering comes easier in the evening. Forgetting, in the morning. |
| `resident.elder.do.evening.3` | Слушаю, как засыпает деревня. Последним всегда Фрак, хотя говорит, что первым. | I'm listening to the village fall asleep. Tux is always last, though he says he's first. |
| `resident.elder.ask.none.1` | Сегодня справились сами. Посиди с нами просто так. | We managed on our own today. Just sit with us a while. |
| `resident.elder.ask.none.2` | Просьб нет. Это и есть хороший день, запомни его. | No requests. That's what a good day is, remember it. |
| `resident.elder.ask.none.3` | Нам ничего не нужно. Но дорогу к нам не забывай. | We need nothing. But don't forget the way here. |
| `resident.elder.thanks.1` | Хорошо сделано. Спасибо. | It was well done. Thank you. |
| `resident.elder.thanks.2` | Деревня запомнит. А если забудет, я напомню. | The village will remember. And if it forgets, I'll remind it. |
| `resident.elder.thanks.3` | Не стану долго благодарить. Рыба на столе, она скажет за меня. | I won't make a speech. There's fish on the table, it will speak for me. |
| `resident.elder.gift.1` | Мне давно не дарили. Дай рассмотрю, не торопи. | It's been a long time since I had a present. Let me look, don't rush me. |
| `resident.elder.gift.2` | Спасибо. Поставлю у окна, где чашка. Там всё важное. | Thank you. I'll put it by the window, next to my cup. That's where the important things go. |
| `resident.elder.gift.3` | У вас принято дарить без повода? Хороший обычай. Оставим. | Is it your custom to give for no reason? It's a good custom. We'll keep it. |
| `resident.elder.gift.love.1` | Вот оно как… Я думал, таких уже не осталось. | So that's how it is… I thought there were none of these left. |
| `resident.elder.gift.love.2` | Точно такое было у моей бабушки. Нет, не такое. Но пахнет так же. | My grandmother had one just like it. No, not just like it. But it smells the same. |
| `resident.elder.gift.love.3` | Посиди со мной. От радости у меня подкашиваются лапы. | Sit with me. Joy makes my legs weak. |
| `resident.elder.theft.1` | Мы никогда не запирали сундуки. Не заставляй нас учиться. | We have never locked our chests. Don't make us learn. |
| `resident.elder.theft.2` | Если нужно, скажи. Если стыдно сказать, оставь записку. Но не так. | If you need something, say so. If you're ashamed to, leave a note. But not like this. |
| `resident.elder.theft.3` | Положи обратно. Я посмотрю на воду, а потом поздороваемся заново. | Put it back. I'll look at the water for a while, and then we'll say hello again. |
| `resident.elder.hit.1` | Я стар и видел похуже. Но не от своих. | I'm old, and I've seen worse. But not from our own. |
| `resident.elder.hit.2` | Лапа у тебя тяжёлая. Лучше подними ею что-нибудь. | You have a heavy hand. Better to lift something with it. |
| `resident.elder.hit.3` | Отойду в сторону. И ты отойди. Поговорим, когда остынет. | I'll step aside. You step aside too. We'll talk when it cools. |
| `resident.elder.alarm.1` | Все в дом. Спокойно. Я закрою последним. | Everyone inside. Calmly. I'll be the last to shut the door. |
| `resident.elder.alarm.2` | Котят вперёд. Мы это умеем. К сожалению. | Kittens first. We know how to do this. Unfortunately. |
| `resident.elder.alarm.3` | Не оглядывайся. Внутрь. Рассмотрим потом, если захочется. | Don't look back. Inside. We'll take a look later, if we want to. |
| `resident.elder.place.house.1` | Этот дом помнит трёх хозяев и всех пустил с дождя. | This house remembers three owners, and it took each of them in from the rain. |
| `resident.elder.place.tavern.1` | Если в таверне шумно, в деревне всё хорошо. | If the tavern is noisy, all is well in the village. |
| `resident.elder.place.shop.1` | У Купчика можно купить всё, кроме правды. За ней ко мне. | You can buy anything from Haggle except the truth. For that, come to me. |
| `resident.elder.place.bank.1` | Раньше у нас нечего было хранить. Теперь есть что. Не знаю, что спокойнее. | We used to have nothing to keep. Now we do. I'm not sure which was more restful. |
| `resident.elder.place.elder.1` | Мой дом. Дверь скрипит нарочно: так я знаю, что пришли. | My home. The door creaks on purpose: it tells me someone's come. |
| `resident.elder.place.sight.1` | Сюда хорошо приходить вдвоём и молчать. | This is a good place to come together and be quiet. |
| `resident.elder.story.3.1` | Фонарь у моего окна не мой. Он старшей, той, что в ночь звезды сказала: кому-то внутри больно. И пошла первой. | The lantern by my window isn't mine. It belonged to the old one, who said on the night of the star: someone inside is hurting. And went first. |
| `resident.elder.story.3.2` | Я шёл за ней последним. Нёс запасное масло и надеялся, что фонарь погаснет и мы вернёмся. Он не погас. | I walked behind her, last of all. I carried the spare oil and hoped the lantern would go out and we'd turn back. It didn't go out. |
| `resident.elder.story.3.3` | Потом она отдала его мне. Почему трусливому, спрашиваю. А она говорит: ты один взял масло. | Later she gave it to me. Why give it to the coward, I asked. And she said: you were the only one who brought oil. |
| `resident.elder.story.5.1` | Мы всем говорим, что присматриваем за вами. Это правда. Но есть половина правды, её я берегу. Возьми и её. | We tell everyone that we look after you. It's true. But there's another half of the truth, and I've been keeping it. Take that too. |
| `resident.elder.story.5.2` | Десять вёсен мы чистили крышки и рассказывали вам новости. Я приходил один, когда все уснут. И жаловался. На зиму, на крыши, на страх. | For ten springs we cleaned the lids and told you our news. I used to come alone, when everyone was asleep. And complain. About the winter, the roofs, the fear. |
| `resident.elder.story.5.3` | Ответа не было, а мне становилось легче. Мы ждали, когда вы проснётесь, не только ради вас. Нам тоже был кто-то нужен. | You heard nothing, and still it helped. We were waiting for you to wake, and not only for your sake. We needed someone too. |

### Ж10. Чья просьба

Предложение для `orders` в файлах жителей: у каждого заказа один автор. Если текст называет жителя по имени, автор другой.

| Житель | Заказы |
|---|---|
| Поплавок (`fisher`) | `fish`, `spiders`, `andesite`, `witches`, `gift_big_bell`, `urgent_library_1`, `urgent_bank_3` |
| Считалочка (`counter`) | `bread`, `wool`, `zombies`, `phantoms`, `machines`, `gift_bed`, `urgent_tavern_2`, `urgent_barn_2`, `urgent_library_3` |
| Фрак (`grumbler`) | `logs`, `iron`, `lanterns`, `shafts`, `steel`, `gift_chest`, `urgent_tavern_1`, `urgent_barn_3`, `urgent_bank_2` |
| Ромашка (`gardener`) | `honey`, `flour`, `endermen`, `sick`, `sick_many`, `urgent_tavern_3`, `urgent_shop_1` |
| Клякса (`painter`) | `creepers`, `tubes`, `gift_lamp`, `gift_flowers`, `urgent_library_2`, `urgent_shop_2` |
| Сова (`reader`) | `wither_bones`, `gift_shelf`, `gift_clock`, `urgent_shop_3` |
| Купчик (`trader`) | `skeletons`, `pillagers`, `fish_far`, `gift_bell`, `urgent_barn_1`, `urgent_bank_1` |
| Староста (`elder`) | `coal`, `bowl`, `blanket`, `brass`, `apples`, `machines_many`, `gift_telescope`, `gift_moon` |

### Ж11. Вещь к истории и любимый подарок

Предложение, решает геймдизайнер: какая вещь, как выдаётся, что любят. Истории звучат и без вещи. Слова `gift.love` не называют предмет, поэтому любимое можно сменить.

| Ключ | ru | en |
|---|---|---|
| `resident.fisher.keepsake.3` | Гнутый крючок | Bent Hook |
| `resident.fisher.keepsake.3.text` | Им Поплавок поймал первую рыбу. И себя, но об этом он молчит. | Bobber caught his first fish with it. And himself, but he keeps quiet about that. |
| `resident.fisher.keepsake.5` | Сеть Мурки | Murka's Net |
| `resident.fisher.keepsake.5.text` | Старая, вся в узлах. Однажды удержала двоих. | Old and full of knots. It once held two. |
| `resident.counter.keepsake.3` | Листок с галочками | Sheet of Ticks |
| `resident.counter.keepsake.3.text` | Одни галочки, ни одного пропуска. Весь листок про тебя. | Nothing but ticks, not one gap. The whole sheet is about you. |
| `resident.counter.keepsake.5` | Запасная ложка | Spare Spoon |
| `resident.counter.keepsake.5.text` | Та самая, пропавшая. Теперь в таверне есть твоё место. | The one that went missing. Now there's a place for you at the tavern. |
| `resident.grumbler.keepsake.3` | Кривая заплата | Crooked Patch |
| `resident.grumbler.keepsake.3.text` | Нитки четырёх цветов. Фрак сказал, что лишняя. Лишнего он не хранит. | Thread in four colours. Tux said it was a spare. He doesn't keep spares. |
| `resident.grumbler.keepsake.5` | Старое одеяло | Old Blanket |
| `resident.grumbler.keepsake.5.text` | Пахнет дымом и сундуком. Один край до сих пор подоткнут. | It smells of smoke and an old chest. One edge is still tucked in. |
| `resident.gardener.keepsake.3` | Засушенная ромашка | Pressed Daisy |
| `resident.gardener.keepsake.3.text` | Та самая? Нет, её внучка. Но характер тот же. | The very one? No, her granddaughter. Same character, though. |
| `resident.gardener.keepsake.5` | Мешочек на случай зимы | Pouch for a Hard Winter |
| `resident.gardener.keepsake.5.text` | Подписано лапой: «Сладкое. Наверное». | Labelled by paw: “Sweet. Probably.” |
| `resident.painter.keepsake.3` | Набросок звезды | Sketch of the Star |
| `resident.painter.keepsake.3.text` | На обороте мелко: «Простите. Было красиво». | On the back, in small letters: “Sorry. It was beautiful.” |
| `resident.painter.keepsake.5` | Баночка утра | Jar of Morning |
| `resident.painter.keepsake.5.text` | Открывать, когда грустно. Не кончается. | Open when sad. It doesn't run out. |
| `resident.reader.keepsake.3` | Сосновая ветка | Pine Branch |
| `resident.reader.keepsake.3.text` | С самой верхушки. Вместе с ней когда-то сняли Сову. | From the very top. Owl was once taken down along with it. |
| `resident.reader.keepsake.5` | Список имён | List of Names |
| `resident.reader.keepsake.5.text` | Имена звёзд в столбик. Второй столбик пустой: для ответа. | Star names in a column. The second column is empty: for the answer. |
| `resident.trader.keepsake.3` | Зелёное стёклышко | Green Glass |
| `resident.trader.keepsake.3.text` | Всем Купчик говорит, что это изумруд. Тебе сказал, что стекло. | Haggle tells everyone it's an emerald. He told you it's glass. |
| `resident.trader.keepsake.5` | Пустое письмо | Blank Letter |
| `resident.trader.keepsake.5.text` | Ни одного слова. Читать вслух, с выражением. | Not a single word. To be read aloud, with feeling. |
| `resident.elder.keepsake.3` | Склянка масла | Flask of Oil |
| `resident.elder.keepsake.3.text` | Для фонаря. Вдруг снова придётся куда-то идти. | For the lantern. In case there's somewhere to go again. |
| `resident.elder.keepsake.5` | Вторая чашка | Second Cup |
| `resident.elder.keepsake.5.text` | Первая стоит у окна старосты. Эта всегда стояла рядом, пустая. | The first stands by the elder's window. This one always stood beside it, empty. |

| Житель | Любимый подарок |
|---|---|
| Поплавок | раковина наутилуса |
| Считалочка | часы |
| Фрак | музыкальная пластинка (любая) |
| Ромашка | факелоцвет |
| Клякса | лазурит |
| Сова | подзорная труба |
| Купчик | книга, подписанная игроком |
| Староста | свеча |

### Ж12. Что связывает истории

- **Ушедший** из просьбы «Рыба для ушедшего» — брат Купчика. Купчик читает котятам его письма с пустого листка, Считалочка каждый день ставит точку против его имени. Друг другу они об этом
  не говорят. Жив он или нет, тексты не решают.
- Мурка из сказания о железных зверях учила Поплавка рыбачить и вытащила его и старосту из реки.
- Фрак на совете был против проводников, а зимой по ночам поправлял спящим одеяла.
- Клякса первым увидел звезду и никого не позвал. Считалочка в ту ночь пряталась в бочке. Ромашка поливала чёрное поле. Это одна ночь, увиденная тремя котятами.
- Сова записывает имена звёзд, потому что староста начал их забывать. Он не знает, что она заметила.

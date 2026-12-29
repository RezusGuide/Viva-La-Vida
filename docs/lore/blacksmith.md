# Кузнец

Тексты квеста по заметкам 36 и 37, 30.12.2026. В lang и код не внесены. Ключи с приставкой `vivacore.` — предложение.

**Ход:** слух у старосты → встреча → просьба о кузне → стройка → приёмка → лист с идеей → «ещё не готово» → когда-нибудь «забирай».

## 1. Кто он

**Енот с Ржавого ручья.** Еноты в каноне уже есть (п. 32): моют всё, что нашли, разбирают всё, что помыли, железа не боятся, «оно просто грязное». Он первый из них, кто дошёл до деревни.

- **Почему пришёл.** Железные звери забрали с ручья всё до последнего винтика, и наковальню тоже. Остался молоток: на нём он спал. Шёл на дым, туда, где едят и что-нибудь сломано.
- **Хочет:** место, где можно стучать и никто не прогонит. **Боится:** сделать вещь, которая окажется сильнее хозяина. **Скрывает:** что однажды уже сделал (раздел 8).
- **Правило:** «Сильнее рук не кую». Это не скромность. У него был топор, который мог всё, и хозяин с ним не вернулся.
- **Говорит** коротко и о деле. Смотрит сперва на руки, потом в лицо. Сам себя перебивает словом «Так». О железе говорит как о ком-то живом и упрямом.
- **Смешное:** моет всё подряд, даже гвозди, и держится из последних сил, чтобы не помыть листы с заказами.
- **Знает** не больше фелинов: о Живе, корабле и ОРИОНе не слышал, машины зовёт железными.
- **Никогда:** срок, сила, числа, «легендарный», «могучий», «герой», похвала себе.

### Имя, на выбор

| ru | en | почему |
|---|---|---|
| **Полоскун** | Rinse | мой выбор: енот-полоскун, сразу и порода, и привычка, и улыбка |
| Кремень | Flint | твёрже и серьёзнее, легко запомнить; но так же зовётся предмет в игре |
| Звон | Clink | по звуку молотка; коротко, но в середине фразы путается со словом «звон» |

Все три мужского рода, фразы переделывать не придётся. Имя стоит только в трёх ключах: `resident.smith.name`, `smith.meet` и `resident.cinder.smith`.

## 2. Как о нём узнают и встреча

Окно разговора, как у старосты. Кнопки до 25 знаков.

| ключ | кто, когда | ru | en |
|---|---|---|---|
| `resident.smith.name` | над головой и в окне | Полоскун | Rinse |
| `smith.rumour` | староста, ответ на `elder.ask.smith`, пока кузнеца не нашли | За деревней сидит енот с молотком. Третий вечер. Ничего не крадёт, только стучит по пеньку. И вздыхает. | A raccoon with a hammer is sitting outside the village. Third evening now. He steals nothing, just taps on a stump. And sighs. |
| `smith.rumour.where` | следом: сторона света, расстояние | Иди на %s. Шагов отсюда: %s. | Go %s. Steps from here: %s. |
| `elder.ask.smith` | кнопка у старосты | Кто стучит за деревней? | Who is hammering? |
| `smith.meet` | первая фраза | Стой. Покажи руки. Мозоль от кирки, мозоль от меча, на пальце ожог. Хорошие руки, инструмент им достался хуже. Я Полоскун. Кузнец. Кузни нет, так что пока просто енот с молотком. | Wait. Show me your hands. A callus from a pickaxe, a callus from a sword, a burn on one finger. Good hands. They deserve better tools. I'm Rinse. A smith. I have no smithy, so for now I'm just a raccoon with a hammer. |
| `smith.opt.from` | кнопка | Откуда ты? | Where are you from? |
| `smith.from` | ответ | С Ржавого ручья. Мы там мыли железо, что падало с неба, и разбирали до винтика. Потом пришли железные и унесли всё. Даже наковальню. Молоток остался, я на нём спал. | From Rusty Brook. We washed the iron that fell from the sky and took it apart to the last screw. Then the iron ones came and carried it all off. Even the anvil. The hammer is still here. I was asleep on it. |
| `smith.opt.why` | кнопка | Почему сюда? | Why here? |
| `smith.why` | ответ | Шёл на дым. Где дым, там едят. Где едят, там что-нибудь сломано. У вас петли скрипят, топоры тупые, коты вежливые. Остался бы. | I followed the smoke. Where there's smoke, people eat. Where people eat, something is broken. Your hinges squeak, your axes are blunt, your cats are polite. I'd stay. |
| `smith.opt.help` | кнопка | Чем тебе помочь? | How can I help? |
| `smith.ask` | просьба о кузне | Поставьте мне кузню в деревне. Крыша, свет, наковальня, печь, сундук. И светло-серая кровать, внутри или рядом. На молотке я уже выспался. | Build me a smithy in the village. A roof, light, an anvil, a furnace, a chest. And a light grey bed, inside or close by. I've had enough of sleeping on a hammer. |
| `smith.ask.pay` | следом | Монет у меня нет, есть руки. Встанет кузня, сделаю каждому из вас по одной вещи. Своей, не с полки. | I have no coins, I have hands. Once the smithy stands, I'll make one thing for each of you. Your own, not off a shelf. |
| `smith.ask.where` | следом, отдаёт два колышка | Вот два колышка. Вбей их в углы места, наискосок, кузня встанет между ними. Староста сказал: «Поглядим». Это у вас значит «да»? | Here are two stakes. Drive them into opposite corners of the spot, and the smithy will stand between them. The elder said: “We'll see.” Does that mean yes around here? |
| `smith.joined` | всем в чат: после первого разговора он перебрался к костру | Енот с молотком перебрался к костру деревни. Дверные ручки пока на месте. | The raccoon with the hammer has moved to the village campfire. The door handles are still in place, so far. |
| `smith.opt.bye` | кнопка | Удачи тебе | Good luck |
| `smith.opt.next` | кнопка | Дальше | Go on |
| `smith.opt.ready` | кнопка | Кузня готова | The smithy is ready |
| `smith.opt.cancel` | кнопка | Уберём колышки | Let's pull the stakes |
| `smith.opt.rewrite` | кнопка | Хочу исправить лист | I want to fix my sheet |

## 3. Стройка

Колышки даёт сам кузнец. Для приёмки нужны крыша, свет, наковальня, печь любого вида, сундук и светло-серая кровать внутри или рядом. Строки проверок рядом с остальными `build.*`.

| ключ | кто, когда | ru | en |
|---|---|---|---|
| `build.smithy` | название | Кузня | Smithy |
| `build.smithy.ask` | староста, запасная: просит сам кузнец | Енот с молотком просит угол под кузню. Мы огня побаиваемся, а он с ним говорит, как с котёнком. Нужны крыша, свет, наковальня, печь, сундук и светло-серая кровать. | The raccoon with the hammer asks for a corner. Fire scares us, and he talks to it like a kitten. He needs a roof, light, an anvil, a furnace, a chest and a light grey bed. |
| `build.smithy.open` | староста, приёмка, всем | Дым идёт прямо, молоток стучит ровно. Котята сели в ряд и смотрят на искры. Заходите, только хвосты берегите. | The smoke goes straight up, the hammer keeps time. The kittens sit in a row and watch the sparks. Come in, but mind your tails. |
| `build.check.anvil` | староста, чего не хватает | ковать не на чем: нужна наковальня | nothing to forge on: it needs an anvil |
| `build.check.furnace` |  | железо греть негде: нужна печь | nowhere to heat the iron: it needs a furnace |
| `build.check.smithbed` |  | кузнецу спать негде: нужна светло-серая кровать, внутри или рядом | the smith has nowhere to sleep: he needs a light grey bed, inside or close by |
| `smith.build.wait` | кузнец, колышки отданы, но не вбиты | Колышки пока не в земле. Я не тороплю. Стучу по пеньку, чтобы рука не забыла. | The stakes aren't in the ground yet. I'm not rushing you. I tap on a stump so my hand won't forget. |
| `smith.build.1` | кузнец, стройка идёт, по кругу | Стена ровная. Я приложил ухо. Не спрашивай зачем, так надо. | The wall is straight. I put my ear to it. Don't ask why, it's how it's done. |
| `smith.build.2` | | Наковальню ставьте на камень. Доски от неё плачут. | Set the anvil on stone. It makes floorboards cry. |
| `smith.build.3` | | Я помыл гвозди. Все. Лежат теперь, правда, в другом порядке. | I washed the nails. All of them. They're in a different order now, though. |
| `smith.build.4` | | Дверь бы пошире. Железо входит боком, а котята все сразу. | A wider door would be nice. Iron comes in sideways, and kittens all at once. |
| `smith.build.5` | | Фрак сказал, что угол кривой. Я проверил. Угол прямой, это Фрак стоял на склоне. | Tux said the corner was crooked. I checked. The corner is fine, Tux was standing on a slope. |
| `smith.build.6` | | Ночевал между ваших стен. Дует. Зато уже почти моё. | I slept between your walls last night. Draughty. But it's almost mine already. |
| `smith.build.stalled` | кузнец, стройка стоит | Давно не стучат. Ничего, ждать я умею, железо научило. | No hammering for a while now. That's all right. I know how to wait, iron taught me. |
| `smith.done` | кузнец, первый разговор после приёмки | Горн тянет. Наковальня звенит чисто. Кровать мягче молотка. Я всё потрогал дважды. Спасибо. Дальше моя работа. | The fire draws well. The anvil rings clean. The bed is softer than the hammer. I touched everything twice. Thank you. The rest is my job. |

## 4. Просьба об идее

Каждому игроку свой лист. Строки идут одна за другой, по кнопке «Дальше».

| ключ | когда | ru | en |
|---|---|---|---|
| `smith.idea.ask` | после `smith.done` | Обещал каждому по вещи. Чужую я повторю за вечер, а какая твоя, знаешь только ты. Вот лист. Напиши, какая она. | I promised each of you a thing. I can copy anyone's in an evening, but only you know what yours is like. Here's a sheet. Write it down. |
| `smith.idea.rule` | следом | Правило одно: сильнее рук не кую. Был у меня топор, который мог всё. Хозяин перестал смотреть по сторонам. Назад принесли один топор. | I have one rule: I make nothing stronger than the hands that hold it. I once made an axe that could do anything. Its owner stopped looking around. Only the axe was brought back. |
| `smith.idea.flaw` | следом | И слабость напиши. У хорошей вещи она есть всегда. Без неё это не вещь, а хвастовство. | Write down a weakness too. A good thing always has one. Without it, it isn't a thing, it's bragging. |
| `smith.opt.when` | кнопка | Когда будет готово? | When will it be ready? |
| `smith.when` | ответ | Не скажу. Назову день, начну торопиться. Начну торопиться, выйдет то, что и так лежит в любой лавке. | I won't say. If I name a day, I'll start to hurry. If I hurry, you'll get what any shop already has. |
| `smith.opt.strong` | кнопка | А посильнее можно? | Could it be stronger? |
| `smith.strong` | ответ | Можно. Но тогда она будет ходить с тобой, а не ты с ней. Напиши лучше, какая она. | It could. But then it would be taking you along, not the other way round. Better write what it is like. |

## 5. Лист

Годится и для предмета в игре, и для бумаги. В предмете первую строку игра заполняет сама.

| ключ | что это | ru | en |
|---|---|---|---|
| `smith.sheet` | предмет или заголовок | Лист для кузнеца | Sheet for the Smith |
| `smith.sheet.lore` | подпись | Семь вопросов и одно мокрое пятно. | Seven questions and one wet spot. |
| `smith.sheet.1` | вопрос | Чья это будет вещь? | Whose will it be? |
| `smith.sheet.1.hint` | серым под вопросом | Ник в игре. | Your in-game name. |
| `smith.sheet.2` | вопрос | Что это? | What is it? |
| `smith.sheet.2.hint` | | Меч, топор, лук, молот, посох или своё. | A sword, an axe, a bow, a hammer, a staff, or something of your own. |
| `smith.sheet.3` | вопрос | Как её зовут? | What is its name? |
| `smith.sheet.3.hint` | | Коротко. Чтобы можно было крикнуть. | Keep it short. Something you could shout. |
| `smith.sheet.4` | вопрос | Как она выглядит? | What does it look like? |
| `smith.sheet.4.hint` | | Форма, цвета, из чего сделана. Чем проще слова, тем точнее выйдет. | Shape, colours, what it is made of. The plainer the words, the closer I'll get. |
| `smith.sheet.5` | вопрос | Что она умеет? | What can it do? |
| `smith.sheet.5.hint` | | Одно. Если выходит два, оставь то, которое жальче. | One thing. If you have two, keep the one you'd miss more. |
| `smith.sheet.6` | вопрос | Чем она за это платит? | What does it pay for that? |
| `smith.sheet.6.hint` | | Слабость. Тяжёлая, медленная, боится воды, не любит спешки. | A weakness. Heavy, slow, afraid of water, hates to be rushed. |
| `smith.sheet.7` | вопрос | Что на ней выбить? | What should I engrave on it? |
| `smith.sheet.7.hint` | | Одна фраза. Её будешь читать чаще всего остального. | One phrase. You'll read it more often than anything else here. |
| `smith.sheet.end` | внизу | Сильнее рук не кую. Чего не пойму, спрошу. Пятна на листе мои. | I make nothing stronger than the hands. If I don't understand, I'll ask. The spots on the sheet are mine. |
| `smith.sheet.give` | кнопка | Отдать лист | Hand it in |
| `smith.sheet.later` | кнопка | Ещё подумаю | Let me think |
| `smith.sheet.empty` | над хотбаром, есть пустые строки | На листе остались пустые строки: %s | Lines still empty on the sheet: %s |
| `smith.sheet.far` | над хотбаром: дописан, а кузнеца рядом нет | Лист дописан. Осталось отнести его кузнецу. | The sheet is finished. Now take it to the smith. |
| `smith.sheet.saved` | над хотбаром: закрыт, но не отдан | Записанное сохранилось. Допишешь, когда захочешь. | Your notes are saved. Finish the sheet whenever you like. |

**Для бумаги**, одним куском:

> **ЛИСТ ДЛЯ КУЗНЕЦА**
> 1. Чья это будет вещь? (ник в игре)
> 2. Что это? (меч, топор, лук, молот, посох или своё)
> 3. Как её зовут?
> 4. Как она выглядит? (форма, цвета, из чего сделана)
> 5. Что она умеет? (одно)
> 6. Чем она за это платит? (слабость)
> 7. Что на ней выбить? (одна фраза)
>
> *Сильнее рук не кую. Чего не пойму, спрошу. Пятна на листе мои.*

## 6. Лист сдан, и пока работа идёт

| ключ | когда | ru | en |
|---|---|---|---|
| `smith.idea.taken.1` | лист отдан, случайная из трёх | Прочёл. Два раза. Руки уже думают. Лист повешу повыше, чтобы не помыть. | Read it. Twice. My hands are already thinking. I'll hang the sheet up high, so I don't wash it. |
| `smith.idea.taken.2` | | Так. Так… Да. Такого у меня ещё не просили. Иди, мне надо постучать. | Right. Right… Yes. No one has asked me for that before. Off you go, I need to hammer a bit. |
| `smith.idea.taken.3` | | Почерк торопится, а мысль нет. Хорошо. Наоборот было бы хуже. | The writing is in a hurry, but the thought isn't. Good. The other way round would be worse. |
| `smith.idea.changed` | лист исправлен до начала работы | Переписываешь? Правильно. Лучше сейчас, чем когда железо уже красное. | Rewriting it? Good. Better now than when the iron is already red. |
| `smith.idea.locked` | хочет исправить, а работа началась | Поздно, я уже начал. Теперь вещь сама решает, какой ей быть. Я только стучу. | Too late, I've started. Now it decides for itself what to be. I only do the hammering. |
| `smith.idea.closed` | приём листов закрыт, а игрок своего не сдал | Новых листов пока не беру: руки заняты. Твоё место никто не займёт. Думай, это самая трудная часть. | No new sheets for now, my hands are full. No one will take your place. Keep thinking, that's the hardest part. |
| `smith.sheet.lost` | лист потерян | Потерялся лист? Бывает. Вот другой. Этот я ещё не мыл. | Lost the sheet? It happens. Here's another. I haven't washed this one yet. |
| `smith.remind.1` | листа ещё нет, по кругу | Лист ещё у тебя? Я не тороплю. Но гвоздь под него уже вбит. | Do you still have the sheet? No rush. But the nail for it is already in the wall. |
| `smith.remind.2` | | Можно криво. Можно с ошибками. Я по листу кую, а не по буквам. | It can be messy. It can have mistakes. I forge from the idea, not from the spelling. |
| `smith.remind.3` | | Не знаешь, что писать? Вспомни, чего тебе не хватило в тот раз. У всех был тот раз. | Don't know what to write? Think of what you were missing that one time. Everyone has had that one time. |

### «Ещё не готово»

Сначала по порядку, с 1 по 12: видно, как работа идёт. Потом по кругу 8–12, они верны в любой день. Новую строку давать не чаще раза в игровой день, до этого повторять последнюю: тогда десятый разговор не превращается в перебор. О железе в них сказано так, чтобы подошло и луку, и посоху.

| ключ | ru | en |
|---|---|---|
| `smith.not_yet.1` | Ещё не готово. Пока читаю твой лист вслух. Наковальня слушает. | Not ready yet. So far I'm reading your sheet aloud. The anvil is listening. |
| `smith.not_yet.2` | Не готово. Выбрал, из чего делать. Помыл. Выбрал другое. | Not ready. I chose what to make it from. Washed it. Chose something else. |
| `smith.not_yet.3` | Рано. Слепил первую из глины, подержал и сломал. Зато знаю, за что её держать. | Too early. I made the first one out of clay, held it and broke it. But now I know where to hold it. |
| `smith.not_yet.4` | Пока нет. Проверял вес: полдня носил по деревне камень. Купчик спросил, почём. | Not yet. I was testing the weight: carried a stone around the village half the day. Haggle asked how much. |
| `smith.not_yet.5` | Не готово. Одну испортил. Хорошо испортил, с пользой: так больше не сделаю. | Not ready. I ruined one. Ruined it well, too: I won't make that mistake again. |
| `smith.not_yet.6` | Ещё нет. Но у неё уже есть середина. | Not yet. But it already has a middle. |
| `smith.not_yet.7` | Не сегодня. Покажи ладонь. Так. Ошибся на полпальца, пойду переделаю. | Not today. Show me your palm. Right. I was off by half a finger. I'll go and redo it. |
| `smith.not_yet.8` | Не готово. Спорю с твоим листом. Пока он ведёт. | Not ready. I'm arguing with your sheet. So far it's winning. |
| `smith.not_yet.9` | Рано. Твою фразу выбиваю пока на дощечке. Буквам надо привыкнуть друг к другу. | Too early. I'm practising your phrase on a board. The letters need to get used to each other. |
| `smith.not_yet.10` | Пока нет. Она лежит, я смотрю. Полежит и сама покажет, где я соврал. | Not yet. It's lying there, and I'm looking. Give it time, and it will show me where I lied. |
| `smith.not_yet.11` | Нет ещё. Котята просили показать. Показал. Теперь молчат и важничают. | Not yet. The kittens begged to see it. I showed them. Now they keep quiet and look important. |
| `smith.not_yet.12` | Не готово. Накрыл тряпкой, чтобы не смотреть каждую минуту. Не помогает. | Not ready. I covered it with a cloth so I wouldn't look every minute. It isn't helping. |

### На будущее: заказ готов

Включать вместе с модом оружия, не раньше.

| ключ | когда | ru | en |
|---|---|---|---|
| `smith.ready.call` | чат, игроку | В кузне стало тихо. Кузнец вытер руки и ждёт тебя. | The smithy has gone quiet. The smith has wiped his hands and is waiting for you. |
| `smith.ready` | разговор | Готово. Забирай. Сначала просто подержи. Если рука не спросит, чья это вещь, значит, я угадал. | It's ready. Take it. Just hold it first. If your hand doesn't ask whose it is, I got it right. |
| `smith.ready.given` | вещь отдана | Всё, больше не трогаю. Мыть, беречь и ругать её теперь тебе. | That's it, I'm not touching it any more. Washing it, minding it and scolding it is up to you now. |

## 7. Что говорят о нём

| ключ | кто, когда | ru | en |
|---|---|---|---|
| `resident.grumbler.smith` | Фрак, кузня работает | Починил мне метлу. Неправильно. Который день не ломается, жду. | He mended my broom. Did it wrong. It hasn't broken for days, and I'm waiting. |
| `resident.trader.smith` | Купчик, кузня работает | Прошу у него хоть один ножик на продажу. Говорит, без имени не куёт. Имя! Ножику! | I keep asking him for just one little knife to sell. He won't forge without a name, he says. A name! For a knife! |
| `resident.cinder.smith` | Зола, кузня работает | У Полоскуна горн. Настоящий. Зашла на минутку. Утром. Уже вечер? Ужас какой. | Rinse has a forge. A real one. I dropped in for a minute. In the morning. It's evening already? How awful. |
| `elder.smith` | староста, кузня работает | Мы столько лет прячем блестящее. А он всё чернит сажей, чтобы не блестело. Я не просил. Сам догадался. | We have been hiding shiny things for years. And he blackens everything with soot, so it won't shine. I never asked. He worked it out himself. |
| `zhiva.smith.met` | Жива, после встречи | Он сначала посмотрел на твои руки, а потом на тебя. Я бы сделала так же. | He looked at your hands first, and then at you. I would have done the same. |
| `zhiva.smith.met.after` | | Он назвал каждую мозоль на твоих руках. Я веду им счёт с первого дня и одну пропустила. | He named every callus on your hands. I have kept count of them since the first day, and I missed one. |
| `zhiva.smith.idea` | Жива, лист получен; верна до правды и после | Не пиши самое сильное. Напиши то, что захочется взять с собой, если взять можно только одно. | Do not write the strongest thing. Write the one you would want to take along if you could take only one. |

## 8. Летопись

### `smith_1` — раздел деревни, открывается каждому, кто услышал правило кузнеца

**Топор, который мог всё**

> Рассказал кузнец, пока остывал горн.
>
> «Жил у нас на ручье лесоруб. Попросил топор, который рубит всё. Я был молодой, мне стало интересно. Сковал.
>
> Дерево падало с одного удара. Потом и камень. Потом он перестал смотреть, что рубит. Потом перестал смотреть по сторонам.
>
> Топор нашли весной. Целый, ни зазубрины. С тех пор я оставляю хозяину работу. Немного, но чтобы была».

**The axe that could do anything**

> The smith told this while the forge was cooling.
>
> “A woodcutter lived by our brook. He asked for an axe that cuts anything. I was young, and I got curious. I made it.
>
> Trees fell at one blow. Then stones did. Then he stopped looking at what he was cutting. Then he stopped looking around.
>
> They found the axe in spring. Whole, not a single nick. Since then I leave the owner some work to do. Not much, but some.”

## 9. Что решить

1. **Имя** (раздел 1). Мой выбор — Полоскун.
2. **Енот.** Нужна модель. Если делать енота некому, он может быть лисом или местным человеком, но тогда придётся переписать встречу, привычку мыть и Ржавый ручей.
3. **Обещание «каждому по одной вещи»** (`smith.ask.pay`) звучит до стройки. Это решение Батыра. Кто придёт на сервер позже, тоже вправе ждать свою.
4. **Котёл с водой.** Агент деревни в проверку его не берёт, Мыслитель 30.12 писал, что добавляет. Сейчас строки о котле молчат. Если он нужен, в `smith.ask` и `build.smithy.ask` после «сундук» дописать «котёл с водой» / “a water cauldron”
   и вернуть проверку `build.check.water`: «железо остудить негде: нужен котёл с водой» / “nowhere to cool the iron: it needs a cauldron of water”.
5. **Исправить лист** можно, пока работа не началась. Для `smith.idea.locked` нужен переключатель у оператора: взяли листы, правки закрыты.
6. **«Навсегда, даже в следующих сборках»** в тексты не вошло: оружия ещё нет, обещать рано. Когда мод будет, добавлю одну строку к `smith.ready`.
7. **Он не обычный житель.** Просьб, подарков и дел на день у него здесь нет. Захотите сделать его шестнадцатым соседом, понадобится ещё много строк: у Тропки их 58.

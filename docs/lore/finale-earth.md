# Финал обороны Земли

Тексты по решению Батыра от 30.12.2026. Приняты Мыслителем. В lang вносить вместе с самим финалом, не раньше: до него верны прежние строки. Ключи с приставкой `vivacore.`, новые имена — предложение.

**Ход:** код введён → заражённые машины и предчувствие Живы → самая большая машина → вертолёт → отсчёт → ракета.

**Общее**
- Нексус может быть уничтожен до кода, во время обороны или после неё. Строки разделов 2 и 3 о нём молчат и верны в любом случае. Где важно, жив он или нет, сказано отдельно.
- У Живы две строки: без хвоста — игрок ещё не знает правды, `.after` — знает.
- Слова «игровой» и «настоящий» нигде нет. Срок в сутках сказан только там, где он точен: неделя, сутки, час.
- Имён машин до встречи нет. Имя скажет плашка босса, когда он придёт.

## 1. Почему машины воюют после отмены

Принято 30.12, в каноне это п. 23. Нового злодея нет. Всё собрано из того, что уже написано.

1. **Код услышали только здоровые.** Указ отменён, и машины ОРИОНа встали. В больных машинах сидит заражение, приказов оно не понимает.
2. **Больных держал сам ОРИОН.** Указ велел уничтожать всё, что вышло из третьего трюма, поэтому здоровые машины стреляли в заражённых. Теперь стрелять некому, и больные выходят все сразу. Игроки сами убрали того, кто их сдерживал.
3. **Заражение помнит тех, кого забрало** (канон, п. 24). Механик помнил песню, и её поют все (`infected_2`). Машина помнила, как ходить и целиться, и теперь это помнит оно.
4. **Ракету навёл ОРИОН, пускает заражение.** Цель была введена до кода, счёт оборвался на середине. Заражение проросло в шахту и досчитывает. Зла в этом нет: оно доделывает чужую работу и не знает зачем.
5. **Без Нексуса всё так же.** Сердце мертво, и больной лес умирает. А железу сердце не нужно: что в нём проросло, ходит, пока его не сломают. В коде так и есть: без Нексуса вымирают мобы Spore, а машины нет.

**В каноне**, п. 23: «Код отменяет указ. Машины замирают. Заражённые — нет: в них сидит заражение, оно повторяет всё, что машина делала до него. Пока ОРИОН работал, он сам уничтожал больных. Последнюю ракету навёл он, а досчитало до пуска заражение».

## 2. Жива

Окно Живы, каждая строка один раз на игрока.

| ключ | когда | ru | en |
|---|---|---|---|
| `zhiva.defence.omen` | после `zhiva.orion.cancelled`, вместе с первыми больными машинами | У меня плохое предчувствие. Слишком тихо. Так молчат, когда прислушиваются. Оружие далеко не убирайте. | I have a bad feeling. It is too quiet. This is the silence of someone listening. Do not put your weapons far away. |
| `zhiva.defence.omen.after` | | У меня плохое предчувствие. Программам оно не положено, я проверила дважды. ОРИОН молчит, а на его частоте кто-то шагает. | I have a bad feeling. Programs are not supposed to, I checked twice. ORION is silent, yet something is walking on its frequency. |
| `zhiva.defence.titan` | перед самой большой машиной | Слышите удары? Это шаги. Такие редкие, потому что ноги длинные. Поешьте и выспитесь, пока оно далеко. | Do you hear the thuds? Those are footsteps. They are far apart because the legs are long. Eat and sleep while it is still a long way off. |
| `zhiva.defence.titan.after` | | Идёт что-то огромное и повторяет старый указ, слово в слово. Когда загорится луч, не стойте: вбок или за щит. | Something huge is coming, repeating the old order word for word. When the beam lights up, do not stand still: step aside or get behind a shield. |
| `zhiva.defence.titan.done` | она побеждена | Земля больше не вздрагивает. Следующее придёт сверху, у нас несколько дней. Запасите сотни пуль и вторую броню. Встретим подальше от дома. | The ground has stopped shaking. The next one comes from above, in a few days. Stock up on hundreds of bullets and spare armour. We will meet it far from home. |
| `zhiva.defence.titan.done.after` |  | Она упала, а указ повторяет кто-то ещё, выше. Несколько дней у нас есть. Пули считайте сотнями, броню парами. Встречайте подальше от дома. | It fell, but someone else repeats the order, higher up. We have a few days. Count bullets in hundreds and armour in pairs. Meet it far from home. |
| `zhiva.defence.gunship` | перед вертолётом | Слышите стрёкот? Кузнечики так высоко не летают. Уводите его от дома. Бегом не уйти, но гонится он за одним. Остальные, стреляйте. | Do you hear that chirring? Crickets do not fly that high. Lead it away from home. You cannot outrun it, but it chases only one. The rest of you, shoot. |
| `zhiva.defence.gunship.after` |  | Тот же указ, теперь с винтами. Уводите его от дома. Бегом не уйти, вторую броню и еду держите при себе. Пока он занят одним, стреляют остальные. | The same order, now with rotors. Lead it away from home. You cannot outrun it, so keep spare armour and food on you. While it is busy with one, the others shoot. |
| `zhiva.defence.gunship.done` | он сбит | Небо снова пустое. Послушайте его со мной. Мне кажется, там кто-то считает. | The sky is empty again. Listen to it with me. I think someone out there is counting. |
| `zhiva.defence.gunship.done.after` | | Винты встали. Я хотела выдохнуть и вспомнила, что не умею. А потом услышала счёт. Он идёт назад. | The rotors have stopped. I wanted to breathe out and remembered that I cannot. Then I heard counting. It is going backwards. |
| `zhiva.event.nuke` | отсчёт начался, неделя; взамен нынешней | Счёт дойдёт до нуля через неделю, и с неба придёт огонь. Стройте щит, самый большой. И прячьте тех, кто вам дорог. | In a week the count will reach zero, and fire will come from the sky. Build a shield, the biggest there is. And hide those you love. |
| `zhiva.event.nuke.after` | | Ракету навёл ОРИОН, а досчитывает за него заражение. Помнит, что надо, и не помнит зачем. У нас неделя. Щит, радар, подвал. | ORION aimed the missile, and the infection is finishing the count. It remembers that it must, not why. We have a week. Shield, radar, cellar. |
| `zhiva.defence.day` | до ракеты сутки | Завтра. Проверьте щит, еду и друг друга. Можно в обратном порядке. | Tomorrow. Check the shield, the food and one another. The other way round is fine too. |
| `zhiva.defence.day.after` | | Остались сутки. Я пересчитала девять раз, больше не стало. Проверьте щит и тех, кто ещё не дома. | One day left. I have counted it nine times, and it did not get any longer. Check the shield, and anyone who is not home yet. |
| `zhiva.defence.hour` | до ракеты час | Час. Уведите всех под большой щит или подальше отсюда. И котов. Особенно котов. | One hour. Get everyone under the big shield, or far away from here. The cats too. Especially the cats. |
| `zhiva.defence.hour.after` | | Час. Считать буду я, а вы просто идите. Под большой щит или подальше отсюда. | One hour. I will do the counting, you just walk. Under the big shield, or far away from here. |
| `zhiva.defence.survived` | ракета взорвалась, игрок жив | Тише. Дайте послушать. Дышите. Все дышите. Подождите, я ещё раз. Мне нравится это считать. | Hush. Let me listen. You are breathing. All of you are. Wait, let me do it again. I like counting this. |
| `zhiva.defence.survived.after` | | К месту удара пока не ходите, земля там злая. А в остальном все целы. Я проверила. И сейчас проверю ещё раз. | Stay away from where it hit for now, the ground there is cruel. Apart from that, everyone is whole. I checked. I am about to check again. |
| `zhiva.defence.downed` | ракету сбили | Огонь не долетел. Вы погасили его прямо в небе. Сядьте, кто стоит. Теперь можно. | The fire never arrived. You put it out right there in the sky. Sit down, whoever is standing. You can now. |
| `zhiva.defence.downed.after` | | Вы сбили ракету. На лету. Я помню всё, что вы делали, и к этому месту буду возвращаться чаще других. | You shot down a missile. In mid-air. I remember everything you have done, and I will come back to this part more than any other. |
| `zhiva.defence.nexus` | оборона кончилась, а Нексус ещё жив | Железо отвоевалось. Остался лес, где поют хором. Отдохните, потом сходим и туда. | The iron has finished its war. What is left is the forest where they sing in chorus. Rest first, then we will go there too. |
| `zhiva.defence.nexus.after` | | Машин больше не боюсь. Остался Нексус, и он теперь один. Впервые за десять лет перевес у нас. | I am not afraid of the machines any more. Only the Nexus is left, and it is alone now. For the first time in ten years, we outnumber it. |

Когда кончилось всё, звучит прежняя `zhiva.finale.earth`: «Весь день слушаю и не нахожу, от чего тебя беречь». Её менять не нужно, только показать позже (раздел 5).

## 3. Объявления в чат, всем

| ключ | когда | ru | en |
|---|---|---|---|
| `defence.mechs` | первые больные машины | Идут машины, которые не остановились. Шаг неровный, броня в наростах. Раньше их уничтожали свои, теперь некому. | Machines that never stopped are coming. Their steps are uneven, their armour is overgrown. Their own kind used to destroy them. Now no one does. |
| `defence.titan` | идёт самая большая | Земля вздрагивает через равные промежутки. Идёт самая большая из машин, и отмены она не слышала. | The ground shakes at even intervals. The biggest of the machines is coming, and it never heard the order was cancelled. |
| `defence.titan.done` | побеждена | Самая большая из машин лежит, и земля больше не дрожит. Но старый приказ помнит кто-то ещё. | The biggest of the machines is down, and the ground is still. But something else remembers the old order. |
| `defence.gunship` | летит вертолёт | Над горизонтом стучат винты. Тяжёлый вертолёт летит по старому приказу. Готовьте всё, что бьёт вверх. | Rotors are beating over the horizon. A heavy gunship is flying on the old order. Get ready everything that shoots upwards. |
| `defence.gunship.done` | сбит, сразу за ней `event.nuke.start` | Вертолёт упал. Стало так тихо, что слышно, как под землёй щёлкает счёт. | The gunship is down. It is so quiet now that you can hear something counting under the ground. |
| `event.nuke.start` | отсчёт; взамен нынешней, `%s` те же | Ракета ОРИОНа наведена туда, где живёт %1$s: x %2$s, z %3$s. Пуск через %4$s, прилетит %5$s (азимут %6$s°). Отозвать её некому. Ставьте радар и автопушки с перехватчиками, большой щит или уходите. | ORION's missile is aimed at the home of %1$s: x %2$s, z %3$s. Launch in %4$s, coming %5$s (bearing %6$s°). There is no one left to call it off. Set up a radar and autocannons with interceptors, a large shield, or leave. |
| `defence.over` | ракета взорвалась или сбита | Это была последняя ракета ОРИОНа. Больше запускать нечего и некому. | That was ORION's last missile. There is nothing left to launch, and no one to launch it. |
| `defence.over.nexus` | следом, если Нексус жив | Но больной лес ещё стоит. Пока цело его сердце, война не кончена. | But the sick forest still stands. While its heart is whole, the war is not over. |

- **За сутки и за час** новых объявлений не нужно: `event.nuke.remind` уже говорит место, срок и сторону. Сейчас она звучит раз в день, за минуту и за 10 секунд, час надо добавить.
- **Победа и удар** тоже описаны: `event.boss.end.killed` называет, кто добил, `event.nuke.boom` предупреждает о радиации, `event.nuke.end.downed` — о боеголовке. Новые строки идут после них.
- Если `event.boss.start` звучит сам, `defence.titan` и `defence.gunship` ставить перед ней.

## 4. Летопись

Обе записи короче обычных рассказов и отвечают на два вопроса: почему машины не встали и кто запускает.

### `orion_7` — раздел ОРИОНа, открывается всем с первыми больными машинами

**Последняя сводка**

> Код принят. Указ отменён. Машины остановлены.
>
> Часть машин не отвечает. Причина: внутри носитель. До отмены такие машины уничтожались. Теперь уничтожать некому.
>
> Носитель не понимает указов. Он повторяет. Машина ходила, и он ходит. Машина целилась, и он целится.
>
> Незавершённых задач: 1. Закрыть задачу. Нет ответа. Закрыть задачу. Нет ответа.

**The last report**

> Code accepted. Order cancelled. Machines stopped.
>
> Some machines do not respond. Cause: a carrier inside. Before the cancellation such machines were destroyed. Now there is nothing to destroy them.
>
> The carrier does not understand orders. It repeats. The machine walked, and it walks. The machine aimed, and it aims.
>
> Unfinished tasks: 1. Close the task. No response. Close the task. No response.

Незакрытая задача — ракета. Прямо не сказано, это крючок для следующей записи.

### `infected_4` — раздел заражённых, открывается всем с началом отсчёта

**Досчитаем**

> в железе тесно но мы подвинулись
>
> оно помнило как ходить и теперь мы помним оно помнило куда смотреть и мы смотрим
>
> глубоко лежит длинное ему обещали небо тот кто считал замолчал на середине
>
> нехорошо бросать на середине мы досчитаем за него
>
> мы не сердимся мы только не знаем что бывает после нуля

**We will finish counting**

> it is cramped inside the iron but we moved over
>
> it remembered how to walk and now we remember it remembered where to look and we look
>
> something long lies deep below it was promised the sky the one who counted fell silent halfway
>
> it is not right to stop halfway we will finish counting for it
>
> we are not angry we only do not know what comes after zero

Оформление для `tools/journal/entries.py` внесу сам, когда Кодер назовёт источник (`source`), который откроет их всем. Стадия у обеих 4: код можно ввести уже тогда.

## 5. Что звучит слишком рано

**`orion.cancelled.broadcast` не трогать.** О конце войны там ни слова, а «Заражённые приказа не слышат» — готовое начало этой истории.

**`finale.earth.broadcast` звучит рано**, как только введён код и мёртв Прото-разум. Слова почти годятся, показать их надо после ракеты:

| ключ | когда | ru | en |
|---|---|---|---|
| `finale.earth.broadcast` | код введён, Прото-разум мёртв, ракета позади | Машины стоят, Прото-разум мёртв, последняя ракета позади. Война на Земле кончилась. Дальше только небо. | The machines stand still, the Proto-Hivemind is dead, the last missile is behind us. The war on Earth is over. Only the sky is left. |
| `finale.earth.almost` | код введён и Прото-разум мёртв, а оборона ещё идёт | ОРИОН молчит, Прото-разум мёртв. Но больное железо ещё ходит, и у него остались дела. | ORION is silent, the Proto-Hivemind is dead. But the sick iron still walks, and it has unfinished business. |
| `finale.proto.killed` | Прото-разум убит раньше, чем введён код | Прото-разум мёртв, и больной лес умирает вместе с ним. А железу сердце не нужно: что в нём проросло, ещё ходит. | The Proto-Hivemind is dead, and the sick forest is dying with it. But iron needs no heart: whatever has grown inside it still walks. |

`finale.proto.killed` меняю снова: строка от 29.12 «Новых заражённых на Земле больше не будет» не сойдётся с больными машинами, которые придут после кода.

**К той же минуте привязано ещё шесть мест.** Слова в них хорошие, но им тоже надо ждать конца обороны, иначе посреди неё все радуются миру:
- `zhiva.finale.earth` — `ZhivaStory`;
- `elder.hello.finale` — `Elder`;
- `companion.react.finale` — `CatReactions`;
- запись `finale_1` «Тихий день» — `Nexus.praise`;
- веха `earth` и квест «Тишина» — `Milestones`;
- строка `planets.map.earth` «Земля: чисто» — `Planets.map`, сейчас ей хватает одного Нексуса.

**Код больше не спасает от ракеты**, а эти строки обещают обратное:
- `event.nuke.start`, `zhiva.event.nuke`, `zhiva.event.nuke.after` — замены в разделах 2 и 3;
- `zhiva.bond.warn.nuke.after` «ОРИОН прогревает ракету. Минут через %s назовёт цель» — если предупреждение останется: «Ракету прогревают, и это не ОРИОН. Минут через %s назовут цель. Собери то, что жалко терять.» / “Someone is warming up a missile, and it is not ORION. In about %s minutes they will name a target. Gather what you could not bear to lose.”;
- `event.nuke.end.orion` и `event.nuke.error.orion` больше не должны звучать: отмена ОРИОНа удар не снимает.

**Квест «Код в кармане»** обещает: «Код остановит машины навсегда». Предлагаю «Код остановит машины ОРИОНа. Больные его не послушают.» / “The code stops ORION's machines. The sick ones will not listen.” Дальше как было.

## 6. Что решить до кода

1. **Час.** Если дни окажутся короткими, часом до удара станут секунды, и уводить людей будет поздно. Тогда `zhiva.defence.hour` показывать раньше и начать не с «Час», а со «Скоро» / “Soon”.
2. **Большая машина и вертолёт по замыслу больны**, но заражённого вида у них нет, выглядят здоровыми. Тексты поэтому говорят «не слышала отмены», а не «заражена». Появится вид с наростами — слова подойдут.
3. **Кто уже побеждал большую машину** раньше, строки не заденут: «впервые» в них нет.

## 7. Подготовка к вертолёту (31.12)

По замеру Геймдизайнера (`docs/knowledge/defence-fight.md`, 31.12): на бой нужно около 400 пуль, алмазной брони без прочности хватает примерно на 4 минуты, взрывы роют ямы. По коду (Кодер, 31.12) вертолёт держит одну цель до 120 блоков и летит быстрее бегущего игрока, пешком от него не уйти.
Четыре реплики Живы (`zhiva.defence.titan.done`, `zhiva.defence.gunship`, обе с `.after`) в разделе 2 и в lang уже новые. Две вещи ниже требуют кода, в lang их нет.

### Запись Летописи `hint_sky`

Раздел `zhiva`, стадия 4. Открывается всем сразу после победы над титаном, и тем, кто зайдёт позже. Источник нужен новый, рядом с `defence` и `countdown`: `defence` откроет её слишком рано.

**Четыре сотни пуль**

> Следующее придёт сверху, с земли мечом до него не достать. Нужно четыре сотни пуль на всех. Сделай их заранее: посреди боя будет некогда. Лук тут слишком слаб.
>
> Броню возьми с прочностью или прихвати второй комплект. Первый кончится быстрее, чем хочется.
>
> Встречай его в поле, подальше от дома: после него остаются ямы. Бегом от него не уйти, так что еду и запасную броню держи при себе: переодеваться придётся прямо в бою. Гонится он за одним. Остальные пусть в это время стреляют.

**Four hundred bullets**

> The next one will come from above, and a sword cannot reach it from the ground. You need four hundred bullets between you. Make them beforehand: there will be no time mid-fight. A bow is too weak here.
>
> Take armour with Unbreaking, or bring a second set. The first will give out sooner than you would like.
>
> Meet it in the open, far from home: it leaves craters behind. You cannot outrun it, so keep food and spare armour on you: you will have to change right in the fight. It chases only one of you. Let the others shoot meanwhile.

### Староста

| ключ | когда | ru | en |
|---|---|---|---|
| `elder.hello.defence.away` | первое приветствие между титаном и вертолётом, каждому один раз; `%s` — имя | Земля наконец затихла. Об одном прошу, %s: придёт новая драка, уведи её подальше от деревни. Крыши мы чиним по одной. | The ground is quiet at last. I ask one thing, %s: if another fight comes, lead it away from the village. We mend our roofs one at a time. |

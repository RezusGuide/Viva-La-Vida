# Последняя стадия: Луна и Эфир

Тексты к заметке 35 (К4, К5, К6), 29.12.2026. В lang не внесено: заражение ставит кодер, Эфир — агент деревни.
Ключи с приставкой `vivacore.`, имена — предложение. Где говорят с одним игроком — «ты», где со всеми — «вы».

**Общее**
- «Пуск» можно нажать раньше, чем убит Прото-разум и введён код. Ни одна строка ниже не считает, что Земля уже спасена.
- У Живы по две строки: без хвоста — игрок ещё не знает правды, `.after` — знает. `ZhivaVoice.dialog` берёт `.after` сам.
- Следующие планеты до их открытия по имени не называем (Батыр, 23.12): на карте они «???». Эфир тоже не называем, пока туда нет дороги.
- Заражён ли Эфир, Батыр не решил. Эти строки об этом молчат и подойдут к любому решению.
- `%%` — знак процента. В строках с числом `%s` или `%2$s` — заражение, целое.

## 1. После кнопки «Пуск»

Сразу после пуска уже звучат `project.zhiva.start` и `zhiva.stage.5`. Новые три идут после них по одной, с перерывом в несколько минут, каждая один раз за игру.

| ключ | где и когда | ru | en |
|---|---|---|---|
| `space.signal` | чат, всем, один раз: открыта последняя стадия | С неба идёт сигнал, ровный, как пульс. Луна больна, и давно. Теперь туда есть дорога. | A signal is coming from the sky, steady as a pulse. The Moon is sick, and has been for a long time. Now there is a way up there. |
| `zhiva.space.signal` | окно Живы, 1-я | Тише. Наверху поют, все разом. Так же поют споры в больном лесу. Только этот хор больше. | Hush. Someone is singing up there, all at once. The spores in the sick forest sing the same way. But this chorus is bigger. |
| `zhiva.space.signal.after` | | Антенна фабрики ловила сигнал с планет. Теперь я слышу его сама. Он бьётся, как пульс, и с каждым днём ближе. | The factory's antenna used to catch a signal from the planets. Now I can hear it myself. It beats like a pulse, and it is closer every day. |
| `zhiva.space.why` | окно Живы, 2-я | То, от чего болеет лес, пришло оттуда. Там оно с самого начала. Если вы не подниметесь к нему, оно спустится к вам. | What makes the forest sick came from up there. It has been there from the very beginning. If you do not go up to it, it will come down to you. |
| `zhiva.space.why.after` | | Экипаж привёз заражение с тех планет, оно там с самого начала. Пока оно живо наверху, внизу покоя не будет. | The crew brought the infection from those planets. It has been there from the very beginning. While it lives up there, there will be no peace down here. |
| `zhiva.space.moon` | окно Живы, 3-я | Начните с Луны, она ближе всех. Проверьте, хватит ли воздуха. Потом ещё раз. Я буду рядом. | Start with the Moon, it is the closest. Check that you have enough air. Then check again. I will be with you. |
| `zhiva.space.moon.after` | | Сначала Луна, она ближе всех. Дышать там нечем, проверь баллон дважды. Вдохи я посчитаю сама. | The Moon first, it is the closest. There is nothing to breathe there, so check your tank twice. I will count the breaths myself. |

## 2. Луна

### Прилёт и заражение

| ключ | где и когда | ru | en |
|---|---|---|---|
| `planets.moon` | имя планеты: полоса, карта, строки ниже | Луна | The Moon |
| `planets.bar` | полоса вверху экрана: имя, процент | %1$s: заражение %2$s %% | %1$s: %2$s%% infected |
| `planets.bar.clean` | полоса, когда 0 %; если её не убирать | %s: чисто | %s: clean |
| `planets.moon.arrive` | чат, игроку, первый прилёт | Луна. Здесь никто не должен ходить, а следов полно. Заражение добралось сюда раньше вас. | The Moon. No one should be walking here, yet there are tracks everywhere. The infection got here before you. |
| `planets.moon.goal` | чат, сразу следом, один раз | Каждый убитый заражённый убавляет болезнь Луны, крупный убавляет больше. Сколько осталось: /viva map | Every infected you kill makes the Moon's sickness weaker, and the big ones count for more. To see how much is left: /viva map |
| `planets.moon.75` | чат, всем, один раз | Заражение Луны упало до 75 %%. Чужих следов в пыли стало меньше. | The Moon's infection is down to 75%%. There are fewer strange tracks in the dust. |
| `planets.moon.50` | чат, всем, один раз | Половина Луны чистая. Вторая половина это заметила. | Half of the Moon is clean. The other half has noticed. |
| `planets.moon.25` | чат, всем, один раз | Заражение Луны: 25 %%. Хор сбился, теперь слышно каждого по отдельности. | The Moon's infection: 25%%. The chorus has lost its rhythm, and you can hear each voice apart. |
| `planets.moon.clean` | чат, всем, 0 % | Луна чистая. В пыли остались только ваши следы. Сюда болезнь уже не вернётся. | The Moon is clean. The only tracks left in the dust are yours. The sickness will not come back here. |
| `planets.moon.grows` | чат, всем: там пусто, и болезнь растёт | На Луне никого из вас нет, и болезнь возвращается: уже %s %%. | None of you are on the Moon, and the sickness is coming back: %s%% already. |
| `planets.moon.holds` | над хотбаром: прилетел первый, рост встал | Вы на Луне. Болезнь больше не растёт. | You are on the Moon. The sickness has stopped growing. |

- `.75`, `.50`, `.25` — только когда заражение падает. Поднялось и упало снова — не повторять.
- `planets.moon.grows` — один раз, когда стало заметно (например, плюс 5 %), и дальше не чаще раза в день. Растёт медленно, часто писать незачем.

### Жива на Луне

| ключ | когда, по разу | ru | en |
|---|---|---|---|
| `zhiva.moon.arrive` | первый прилёт | Вдох. Выдох. Вот так. Если у меня дрожит голос, то это не от страха. Почти. | Breathe in. Breathe out. Just like that. If my voice is shaking, it is not from fear. Almost not. |
| `zhiva.moon.arrive.after` | | Пульс у тебя сто двадцать. У меня был бы такой же, будь он у меня. Дыши ровно, я послушаю остальное. | Your pulse is a hundred and twenty. Mine would be too, if I had one. Breathe evenly, I will listen to everything else. |
| `zhiva.moon.clean` | Луна очищена, всем | Слышите? Одним хором меньше. Сегодня Луна просто светит. | Do you hear? One chorus fewer. Tonight the Moon is simply shining. |
| `zhiva.moon.clean.after` | | Луна молчит. Другие ещё поют, я их слышу. Но это завтра. Сегодня отдыхайте. | The Moon is silent. The others are still singing, I can hear them. But that is for tomorrow. Today, rest. |
| `zhiva.moon.home` | первое возвращение на Землю | Вот и трава под ногами. Постой на ней просто так. Небо никуда не денется. | There, grass under your feet. Just stand on it for a while. The sky is not going anywhere. |
| `zhiva.moon.home.after` | | Я считала твои вдохи до самой посадки. Сбилась два раза. Никому не говори. | I counted your breaths all the way to the landing. I lost count twice. Do not tell anyone. |

## 3. Команда `/viva map`

| ключ | строка | ru | en |
|---|---|---|---|
| `planets.map.title` | заголовок | Карта неба | Sky map |
| `planets.map.earth` | Земля, Прото-разум убит | Земля: чисто | Earth: clean |
| `planets.map.earth.sick` | Земля, ещё жив | Земля: болезнь ещё держится | Earth: the sickness still holds |
| `planets.map.row` | планета с заражением | %1$s: заражение %2$s %% | %1$s: %2$s%% infected |
| `planets.map.row.grows` | там никого, болезнь растёт | %1$s: заражение %2$s %%, растёт | %1$s: %2$s%% infected, growing |
| `planets.map.row.clean` | очищена | %s: чисто | %s: clean |
| `planets.map.unknown` | ещё не открыта | ???: дороги пока нет | ???: no way there yet |
| `planets.map.here` | приписка к строке, где стоит игрок | (ты здесь) | (you are here) |
| `planets.map.hint` | внизу, серым | Пока кто-то из вас на планете, болезнь там не растёт. | While any of you is on a planet, the sickness there does not grow. |
| `planets.map.locked` | вместо карты до последней стадии | Карта пока пустая: дороги наверх ещё нет. | The map is still empty: there is no way up yet. |

## 4. Эфир

В Летописи это место уже называется «Эфир» (Aether), поэтому и здесь так. «Рай» — слово Батыра; решит назвать так в игре, поменяем и здесь, и в знаниях.

| ключ | где и когда | ru | en |
|---|---|---|---|
| `aether.road` | чат, всем, один раз: место появилось в атласе | В атласе новое место: Эфир, острова на облаках. Врата внизу закрыты, туда только лететь. | There is a new place in the atlas: the Aether, islands resting on clouds. The gate below is shut, so the only way is to fly. |
| `zhiva.aether.road` | окно Живы, следом | Есть место, где земля лежит на облаках. Я слышу оттуда ветер и воду. Хочу, чтобы вы это увидели. | There is a place where the land lies on clouds. I can hear wind and water from there. I want you to see it. |
| `zhiva.aether.road.after` | | Я нашла место, где земля лежит на облаках. Проверила трижды. Приборы не шутят, у нас шучу я. | I have found a place where the land lies on clouds. I checked three times. Instruments do not joke. Around here, that is my job. |
| `aether.closed` | над хотбаром, у врат; взамен нынешней, когда дорога появится | Врата молчат. В Эфир теперь только лететь. | The gate is silent. The only way to the Aether now is to fly. |
| `aether.arrive` | чат, игроку, первый прилёт | Эфир. Трава здесь растёт прямо на облаках, а под краем острова ничего нет. | The Aether. Grass grows right on the clouds here, and there is nothing below the island's edge. |
| `aether.edge` | чат, следом; только если падение и правда возвращает на Землю без ракеты | Кто сорвётся с края, упадёт домой. А ракета останется здесь. | Fall off the edge and you fall home. Your rocket stays here. |
| `zhiva.aether.arrive` | окно Живы, первый прилёт | Здесь даже ветер ходит на цыпочках. Побудь минуту без дела. Я никому не скажу. | Even the wind walks on tiptoe here. Do nothing for a minute. I will not tell anyone. |
| `zhiva.aether.arrive.after` | | Пульс ровный, впервые за всю дорогу. Давай запомним, как это бывает. | Your pulse is even, for the first time on the whole way. Let us remember what that is like. |
| `zhiva.aether.home` | первое возвращение | Обычная трава, обычный ветер. Оказывается, я по ним скучала. | Ordinary grass, ordinary wind. It turns out I missed them. |
| `zhiva.aether.home.after` | | Там красиво. А здесь тебя ждут. Я сравнила: здесь лучше. | It is beautiful there. But here someone is waiting for you. I compared the two. Here is better. |

## 5. Кот

Кот остаётся внизу и слов «космос», «ракета», «планета» не говорит. Пузырь, до 90 знаков.
Число вариантов внести в `CatReactions.LINES`: `space.leave` 3, `space.back` 3, `aether.back` 2.

- `space.leave` — пока кот ещё рядом: до вылета. Если вылет застал врасплох, можно вдогонку в чат, слова подходят.
- `space.back` — первая встреча с котом после возвращения. `aether.back` — то же после Эфира.

| ключ `companion.react.` | ru | en |
|---|---|---|
| `space.leave.1` | Я не полечу. Мне не страшно. У меня просто дела. | I'm not flying. I'm not scared. I just have things to do. |
| `space.leave.2` | Ты ненадолго? Я посижу тут. Прямо тут. Никуда не подвинусь. | You won't be long? I'll sit here. Right here. I won't budge. |
| `space.leave.3` | Если там есть рыба, запомни где. Если нет, возвращайся быстрее. | If there's fish up there, remember where. If there isn't, come back faster. |
| `space.back.1` | Пахнешь холодным камнем. Ничего. Сейчас будешь пахнуть мной. | You smell of cold stone. Never mind. Soon you'll smell of me. |
| `space.back.2` | Ты здесь! Я вверх не смотрел. Ну, только когда не спал. | You're here! I didn't look up. Well, only when I wasn't asleep. |
| `space.back.3` | Лапы на месте? Нос на месте? Тогда пойдём есть. | Paws still there? Nose still there? Then let's go and eat. |
| `aether.back.1` | Пахнешь ветром и травой. Там наверху что, тоже трава? | You smell of wind and grass. Is there grass up there too? |
| `aether.back.2` | У тебя на плече пух. Чей? Я просто спрашиваю. | There's fluff on your shoulder. Whose? Just asking. |

## 6. Жители

По одной строке на отлёт и на возвращение, вместо обычного приветствия, один раз на каждого игрока.
`leave` — игрок зашёл в деревню на последней стадии до первого вылета. `back` — первый разговор после возвращения.
У старосты на отлёт уже есть `elder.hello.5.1` и `.5.2`, новых не нужно.

| ключ | кто | ru | en |
|---|---|---|---|
| `elder.hello.space.back` | Староста | Лапы целы? Тогда садись. И скажи мне одно: звёзды на месте? | Paws all whole? Then sit down. And tell me just one thing: are the stars still in their places? |
| `elder.hello.aether.back` | Староста, после Эфира | Острова на облаках? Бабушка о таких рассказывала. Я думал, это чтобы мы скорее уснули. | Islands on clouds? My grandmother told us about those. I thought it was only to get us to sleep. |
| `resident.fisher.space.leave` | Поплавок | Говорят, там и воды нет. Возьми мою удочку. Вдруг врут! | They say there's no water up there. Take my rod. They might be lying! |
| `resident.fisher.space.back` | | Ну что, клевало? Нет? Так и знал. Это место такое, не твоя вина. | Well, any bites? No? I knew it. It's the spot, not you. |
| `resident.counter.space.leave` | Считалочка | Я буду каждый вечер ставить точку. Точка значит, что ты в пути. | I'll draw a dot every evening. A dot means you're on your way. |
| `resident.counter.space.back` | | Раз, два, ты. Всё сошлось. Я даже пересчитывать не буду. | One, two, you. It all adds up. I won't even count again. |
| `resident.grumbler.space.leave` | Фрак | Шапку надень. Там дует. Я отсюда вижу. | Put a hat on. It's windy up there. I can see it from here. |
| `resident.grumbler.space.back` | | Серым натоптано. Это с тебя. Стой, не трогай метлу. Я сам. | Grey footprints everywhere. Those are yours. No, leave the broom. I'll do it. |
| `resident.gardener.space.leave` | Ромашка | Вот семечко. Если там есть земля, ей, наверное, очень скучно. | Here's a seed. If there's any soil up there, it must be terribly bored. |
| `resident.gardener.space.back` | | Лук без тебя вытянулся! Всё вверх смотрел. Я ему говорила, что скоро. | The onions grew tall without you! They kept looking up. I told them it wouldn't be long. |
| `resident.painter.space.leave` | Клякса | Посмотри, какого цвета там темнота. Мне отсюда не разобрать. | Look what colour the dark is up there. I can't make it out from here. |
| `resident.painter.space.back` | | Расскажи только цвета. Серый? Какой серый? Их же сорок. | Just tell me the colours. Grey? Which grey? There are forty of them. |
| `resident.reader.space.leave` | Сова | Вот имена звёзд, все, какие удалось собрать. Кивни им от меня. Неофициально. | Here are the names of the stars, all I could gather. Give them a nod from me. Unofficially. |
| `resident.reader.space.back` | | Я махала. Тебе, наверное, было не видно. Но я махала. | I waved. You probably couldn't see it. But I waved. |
| `resident.trader.space.leave` | Купчик | Привези камешек! Скажу, что с неба, и впервые в жизни не совру. | Bring me a pebble! I'll say it's from the sky, and for once in my life it'll be true. |
| `resident.trader.space.back` | | Почём там наверху? Никто не торгует? Совсем? Ох. Какое место пропадает! | What are the prices like up there? No one's selling? At all? Oh. What a spot going to waste! |
| `resident.sedge.space.leave` | Осока | Пирог сюда, второй сюда. Не спорь. Бабушка голодным никого не отпускала. | One pie in here, another in there. Don't argue. My grandmother never let anyone leave hungry. |
| `resident.sedge.space.back` | | Кожа да кости! Садись. Ешь. Рассказывать потом. | Skin and bones! Sit down. Eat. The stories can wait. |
| `resident.barley.space.leave` | Ковыль | Дед говорил: кто далеко уходит, тот… Забыл. Но хорошо говорил. | Grandpa used to say: whoever goes far away… I forgot. But he said it well. |
| `resident.barley.space.back` | | А, это ты. Тебя тут искали. Овцы. Или я… Кто-то искал. | Ah, it's you. Someone was looking for you. The sheep. Or me… Someone was. |
| `resident.cinder.space.leave` | Зола | Там холодно, ужас какой. На, грелка. Лишняя завалялась. | It's cold up there, how awful. Here, a warmer. It was just lying around. |
| `resident.cinder.space.back` | | Нос ледяной. Ужас какой. К печке, живо. Я всё равно топила. | Your nose is like ice. How awful. To the stove, quick. It was lit anyway. |
| `resident.growl.space.leave` | Рык | ВОЗВРАЩАЙСЯ! …Прости. Возвращайся. Я постерегу. | COME BACK! …Sorry. Come back. I'll keep watch. |
| `resident.growl.space.back` | | КТО ИДЁТ? …Прости. Это ты. Хорошо, что это ты. | WHO GOES THERE? …Sorry. It's you. I'm glad it's you. |
| `resident.trail.space.leave` | Тропка | И ни одной тропы, представляешь? Сама бы пошла. Но я тут проездом. | And not a single trail, can you imagine? I'd go myself. But I'm only passing through. |
| `resident.trail.space.back` | | Нарисуешь мне дорогу? У меня на карте сверху пусто. За носки. За две пары! | Will you draw me the way? The top of my map is empty. For socks. For two pairs! |
| `resident.dawn.space.leave` | Зорька | Стой, пуговица! Готово. Шарф. И карман новый, положишь туда что-нибудь. | Wait, your button! Done. Scarf. And a new pocket, so put something in it. |
| `resident.dawn.space.back` | | Рукав порван, в кармане пыль, и ты дома. Рукав зашью. Пыль на полку. | Torn sleeve, dust in your pocket, and you're home. I'll mend the sleeve. The dust goes on the shelf. |
| `resident.clover.space.leave` | Клевер | Высоко. Не услышу. Вернёшься, топни. | High. Won't hear you. Stamp when you're back. |
| `resident.clover.space.back` | | Топот. Твой. Слышу. | Footsteps. Yours. I hear them. |

## 7. Что спорит с уже написанным

Прежние строки не менял, это предложения.

1. **`finale.proto.killed`:** «Новых заражённых больше не будет». На Луне они есть. 29.12 исправлено в lang: «Новых заражённых на Земле больше не будет» / “There will be no new infected on Earth”.
2. **`knowledge.aether_portal`** обещает: рамка, ведро воды, и откроются острова. Врата остаются закрыты. Когда появится дорога ракетой, нужны другие слова, иначе игроки соберут рамку зря (Мыслитель принял, включать вместе с дорогой):
   - `.text` — Острова на облаках: кора золотая, а свет не гаснет. Врата из светокамня молчат, попасть сюда можно только по небу. / Islands on clouds: golden bark and a light that never goes out. The glowstone gate is silent, and the only way here is through the sky.
   - `.hint` — Где-то выше неба облака держат на себе землю. / Somewhere above the sky, clouds hold up the land.
   - Правится в `tools/knowledge`, стадию этого знания и остальных об Эфире (сейчас 3) решает геймдизайнер.
3. **`knowledge.northstar_planets.text`, `feat_planets`** называют Луну, Марс, Венеру и Меркурий. Если Батыр выберет пять своих планет, их придётся переписать.
4. **`zhiva.nexus.destroyed`:** «Никто больше не поёт хором». Спора нет: это о лесе. Поэтому `zhiva.space.signal` и говорит о другом хоре, наверху.
5. **Не спорит, а перекликается:** `orion_6` (сигнал с планет, как пульс), `crew_7` (образцы), `tale_5` и рассказ Совы (имена звёзд), `village.level.5.elder` (свет не гасим), заказ `gift_moon` (камень оттуда).

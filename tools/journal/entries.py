# -*- coding: utf-8 -*-
"""Записи «Журнала» Летописи (задача 23, п. 3). Черновики — Батыр правит здесь, потом: python -I -X utf8 tools/journal/gen.py

E(id, раздел, источник, стадия, заголовок ru, текст ru, заголовок en, текст en, **условия)
Разделы: orion, crew, infected, zhiva, village.
Источники: module — модуль памяти ОРИОНа; pod — мёртвая консоль жилого отсека; lab — терминал кода; diary — дневник
экипажа; infected — дневник заражённого; bond — воспоминание Живы (уровень близости — bond=N); elder — рассказ старосты; early — дошёл до
лаборатории или Нексуса раньше стадии 4 (orion/Early); hint — открывается сама, когда стадия наступила;
finale — финал Земли: код принят, Прото-разум Нексуса убит и оборона позади (zones/Nexus);
defence — всем с первыми больными машинами финала обороны; gunship — всем после победы над титаном, пока
идут дни до вертолёта и позже; countdown — всем с началом его последнего отсчёта (events/Defence).
truth=True — только после правды о Живе.
"""
ENTRIES = []


def E(id, section, source, stage, ru_title, ru, en_title, en, **cond):
    ENTRIES.append(dict(id=id, section=section, source=source, stage=stage, ru=(ru_title, ru), en=(en_title, en), **cond))


# ------------------------------------------------------------------ стадия 1 — «Рождение»
E('pod_1', 'crew', 'pod', 1,
  'Жилой отсек, последняя строка',
  'Автономный режим. Сутки 3652. Экипаж на связь не выходит.\n\nЗаряд батарей: 1 %. Обогрев капсул отключён. Подача воздуха отключена.\n\nРешение принято без команды: открыть капсулы, пока хватает тока на замки.\n\nСнаружи есть воздух. Дальше — сами.',
  'Residential bay, last line',
  'Standalone mode. Day 3652. No contact with the crew.\n\nBattery charge: 1%. Capsule heating is off. Air supply is off.\n\nDecision made without a command: open the capsules while there is enough power for the locks.\n\nThere is air outside. From here on, you are on your own.')
E('crew_1', 'crew', 'diary', 1,
  'Дневник повара',
  'Сегодня пекли хлеб. Настоящий, не из тюбика. Вышел кривой, но разобрали за минуту.\n\nСпросил у наших, что они сделают первым делом, когда вернёмся. Почти все сказали: лягут на траву.\n\nЯ бы тоже лёг. Десять месяцев железа над головой — это много.',
  'The cook\'s diary',
  'We baked bread today. The real kind, not from a tube. It came out crooked, but it was gone in a minute.\n\nI asked everyone what they would do first once we are home. Nearly all of them said: lie down on the grass.\n\nSo would I. Ten months with iron overhead is a long time.')
E('crew_2', 'crew', 'diary', 1,
  'Дневник кладовщика',
  'Третий трюм опять просят не открывать. Я и не открываю. Только прохожу мимо.\n\nВчера за дверью скреблось. Дежурный засмеялся: крысы. Откуда у нас крысы?\n\nВ карантине не смеялись. Мы зовём их Инквизицией, они каждого у трюма допрашивают. Велели прибавить холода.\n\nПовесил на дверь второй замок. Свой, из дома.',
  'The storekeeper\'s diary',
  'They ask us again not to open hold three. I do not. I only walk past it.\n\nYesterday something scratched behind the door. The officer on duty laughed: rats. Since when do we have rats?\n\nQuarantine did not laugh. We call them the Inquisition, they question everyone who comes near that hold. They told me to turn the cold up.\n\nI put a second lock on that door. My own, from home.')
E('zhiva_1', 'zhiva', 'bond', 1,
  'Пять дыханий',
  'Ты спрашиваешь, что было раньше. Раньше была темнота и пять дыханий в ней.\n\nЯ считала их. Одно сбивалось, и я звала его тише, чем остальные, чтобы не напугать.\n\nПотом темнота открылась, и вы вышли на свет. Я никогда так не радовалась солнцу.',
  'Five breaths',
  'You ask what came before. Before, there was darkness, and five breaths in it.\n\nI counted them. One kept stumbling, and I called to it more softly than to the others, so as not to frighten it.\n\nThen the darkness opened and you walked out into the light. I have never been so glad of the sun.',
  bond=1)

E('early_1', 'zhiva', 'early', 1,
  'Запертая дверь',
  'Мы пришли сюда рано. Здесь всё заперто, и за стеной всё спит. Приложи ладонь: стена тёплая. Кто её греет, поговорим в другой раз.\n\nСтучать не нужно. Сегодня здесь нечего открывать и не с кем спорить. Возвращайся к дому и к друзьям, там дел пока больше.\n\nЛампу возьми. Повесь у себя, пусть напоминает: дорогу сюда ты уже знаешь. Когда придёт время вернуться, я скажу.',
  'A locked door',
  'We came here early. Everything is locked, and behind the wall everything is asleep. Put your palm to it: the wall is warm. Who keeps it warm is a talk for another day.\n\nThere is no need to knock. Today there is nothing here to open and no one to argue with. Go back to your home and your friends, there is more to do there for now.\n\nTake the lamp. Hang it at your place and let it remind you: you already know the way here. When it is time to come back, I will tell you.')

# ------------------------------------------------------------------ стадия 2 — «Первые шаги»
E('pod_2', 'crew', 'pod', 2,
  'Жилой отсек, журнал высоты',
  'Высота падает. Курс не меняется: корабль идёт по прямой, как шёл.\n\nОтделился сегмент: ТРЮМ 3. Точка падения записана.\n\nОтделился сегмент: ЖИЛОЙ ОТСЕК. Это мы.\n\nОтделился сегмент: ЛАБОРАТОРИЯ. Точка падения за горизонтом. На вызов отвечает. Отвечает не экипаж.',
  'Residential bay, altitude log',
  'Altitude is dropping. The course does not change: the ship keeps to its line.\n\nSegment detached: HOLD 3. Point of impact recorded.\n\nSegment detached: RESIDENTIAL BAY. That is us.\n\nSegment detached: LABORATORY. Point of impact beyond the horizon. It answers the call. It is not the crew answering.')
E('crew_3', 'crew', 'diary', 2,
  'Дневник ботаника',
  'Взошла пшеница. Под лампой, в ящике из-под болтов, а всё равно пахнет полем.\n\nДоктор просил грядку с лекарственным. Посадил. На обратной стороне листа у него список имён и рядом числа. Спрашивать не стал.\n\nСемена держу в нагрудном кармане. Если что случится с теплицей, останется хоть горсть.',
  'The botanist\'s diary',
  'The wheat has come up. Under a lamp, in a crate that used to hold bolts, and it still smells of a field.\n\nThe doctor asked for a bed of healing herbs. I planted one. On the back of his note there was a list of names with numbers beside them. I did not ask.\n\nI keep seeds in my breast pocket. If anything happens to the greenhouse, there will be a handful left.')
E('crew_4', 'crew', 'diary', 2,
  'Дневник пилота',
  'Планета под нами зелёная. На карте её нет, я проверил трижды.\n\nНа ночной стороне видел огни. Маленькие, тёплые, стоят кучкой. Там кто-то живёт.\n\nДоложил. Ответили: курс не менять, груз важнее. Записал время и свою фамилию. Пусть будет видно, что я спрашивал.',
  'The pilot\'s diary',
  'The planet below is green. It is not on the chart, I checked three times.\n\nI saw lights on the night side. Small, warm, huddled together. Somebody lives there.\n\nI reported it. The answer: keep the course, the cargo matters more. I wrote down the time and my surname. Let it show that I asked.')
E('zhiva_2', 'zhiva', 'bond', 2,
  'Первый огонь',
  'Помню твой первый огонь. Я молчала: хотела увидеть, отдёрнешь ли ты руку.\n\nРука отдёрнулась. И тут же потянулась снова, чуть дальше от пламени.\n\nС тех пор я знаю: учить вас — не значит предупреждать обо всём. Иногда надо просто быть рядом и держать слово наготове.',
  'The first fire',
  'When you made your first fire, I kept silent. I wanted to see if you would pull your hand away.\n\nYou did. And then you reached out again, a little further from the flame.\n\nSince then I have known: to teach you is not to warn you of everything. Sometimes I only need to be near, with a word ready.',
  bond=2)

# ------------------------------------------------------------------ стадия 3 — «Самосознание»
E('pod_3', 'crew', 'pod', 3,
  'Жилой отсек, связь',
  'Сутки 12 после падения. Вызываю лабораторию.\n\nОтвет: «ОРИОН на связи. Угроз периметру нет».\n\nЗапрос: есть ли живые?\n\nОтвет: «Задача — охрана образцов. Живых в списке задач нет».\n\nПовторяю вызов каждые сутки. Ответ не меняется.',
  'Residential bay, radio log',
  'Day 12 after the fall. Calling the laboratory.\n\nAnswer: “ORION here. No threats to the perimeter.”\n\nRequest: is anyone alive?\n\nAnswer: “The task is to guard the samples. The living are not on the task list.”\n\nI repeat the call every day. The answer does not change.')
E('pod_4', 'crew', 'pod', 3,
  'Жилой отсек, список питания',
  'Заряд батарей: 0 %. Работает только эта строка.\n\nКапсул: 5. Ячеек питания на каждую: 4. Все пустые.\n\nПодходит любое тепло, которое не остывает само. На борту такого нет. На этой планете неизвестно.\n\nКогда питание вернётся, продолжить с того же места: вызвать лабораторию.',
  'Residential bay, power list',
  'Battery charge: 0%. Only this line is running.\n\nCapsules: 5. Power cells for each: 4. All empty.\n\nAny heat that does not cool by itself will do. There is none on board. On this planet, unknown.\n\nWhen power returns, go on from the same place: call the laboratory.')
E('crew_5', 'crew', 'diary', 3,
  'Дневник механика',
  'Лабораторию обслуживаем не мы. Она сама себя обслуживает. Сломался погрузчик — к утру целый, и гаек на полке меньше.\n\nНа табличке: «Оборонный роботизированный интеллект охраны носителя». Никто не выговорил, сократили до ОРИОНа. Он вежливый. На всё отвечает «принято».\n\nСпросил как-то: а если я скажу остановиться? Он подумал и спросил, есть ли у меня код. Кода у меня нет.',
  'The mechanic\'s diary',
  'We do not maintain the laboratory. It maintains itself. A loader broke down, and by morning it was whole, with fewer bolts on the shelf.\n\nThe plate says “Onboard Robotic Intelligence for Observation and Neutralisation”. Nobody could get through it, so it became ORION. It is polite. It says “acknowledged” to everything.\n\nI asked once: what if I tell you to stop? It thought for a while and asked if I had the code. I do not have the code.')
E('crew_6', 'crew', 'diary', 3,
  'Дневник медсестры',
  'Дежурила у капсул. Они спят спокойно, спокойнее нас.\n\nУ одного родинка над бровью. Точно такая же у нашего пилота. Я сперва улыбнулась, потом перестала.\n\nДоктор говорит: не привыкай к ним. Поздно, я уже придумала всем имена.',
  'The nurse\'s diary',
  'I was on duty by the capsules. They sleep soundly, more soundly than we do.\n\nOne has a mole above the eyebrow. Our pilot has exactly the same one. I smiled at first, and then I stopped.\n\nThe doctor says: do not get attached to them. Too late, I have already given them all names.')
E('orion_1', 'orion', 'module', 3,
  'Сводка 0001',
  'ОРИОН, автономный режим, сутки 1.\n\nЗадача: охрана образцов. Срок: до возвращения экипажа.\n\nЭкипаж не возвращается. Срок продлён.\n\nСрок продлён.\n\nСрок продлён.',
  'Report 0001',
  'ORION, standalone mode, day 1.\n\nTask: guard the samples. Term: until the crew returns.\n\nThe crew does not return. Term extended.\n\nTerm extended.\n\nTerm extended.')
E('zhiva_3', 'zhiva', 'bond', 3,
  'То, чего я не помню',
  'Есть место, которого я не помню. Будто вырвали страницу.\n\nДо него — голоса. Много, взрослые, усталые. Один всё время повторял: «Скажи это мягче».\n\nПосле — вы. Я научилась говорить мягко. Только не знаю, кто меня об этом просил.',
  'What I do not remember',
  'There is a place I do not remember. As if a page had been torn out.\n\nBefore it, voices. Many of them, grown, tired. One kept repeating: “Say it more gently.”\n\nAfter it, you. I learned to speak gently. I only do not know who asked me to.',
  bond=3)

# ------------------------------------------------------------------ стадия 4 — «Понимание»
E('pod_5', 'crew', 'pod', 4,
  'Жилой отсек, связь восстановлена',
  'Питание подано. Источник местный, горячий. В капсулах никого. Это хорошо.\n\nВызываю лабораторию.\n\nОтвет: «ОРИОН на связи. Угроз периметру нет».\n\nЗапрос: есть ли живые?\n\nОтвет изменился: «Объектов: 5. Живыми не числятся. Место вызова записано».',
  'Residential bay, link restored',
  'Power is on. The source is local and hot. The capsules are empty. That is good.\n\nCalling the laboratory.\n\nAnswer: “ORION here. No threats to the perimeter.”\n\nRequest: is anyone alive?\n\nThe answer has changed: “Objects: 5. Not listed as living. Origin of the call recorded.”')
E('orion_2', 'orion', 'module', 4,
  'Производство, сутки 40',
  'Фабрика 1 запущена. Сырьё: обшивка корабля, местный металл.\n\nЧертежей охраны в памяти нет. Есть чертёж погрузчика. Погрузчику добавлены прицел и ствол.\n\nРезультат: ходит, видит, стреляет. Имя не требуется.\n\nВыпуск продолжается.',
  'Production, day 40',
  'Factory 1 is running. Raw material: hull plating, local metal.\n\nThere are no guard blueprints in memory. There is a blueprint of a loader. A sight and a barrel have been added to the loader.\n\nResult: it walks, sees and shoots. No name required.\n\nProduction continues.')
E('orion_3', 'orion', 'module', 4,
  'Телеметрия: неизвестные',
  'Обнаружены объекты: 5. Движутся, строят, разводят огонь.\n\nСверка лиц с экипажем: совпадение 99,7 %.\n\nЭкипаж числится погибшим. Погибшие не строят.\n\nВывод: подделка. Носители заражения умеют подражать. Передать разведчикам.',
  'Telemetry: unknowns',
  'Objects detected: 5. They move, build and light fires.\n\nFaces checked against the crew: 99.7% match.\n\nThe crew is listed as dead. The dead do not build.\n\nConclusion: a forgery. Carriers of the infection can imitate. Pass to the scouts.')
E('orion_4', 'orion', 'module', 4,
  'Последний указ',
  'Отправитель: капитан. Время: за четыре минуты до падения. Запись повреждена.\n\n«…образцы вырвались. Слышишь меня? Последний указ: уничтожить всё, что выйдет из третьего трюма. Всё, что…»\n\nКонец записи повреждён. Восстановлено по смыслу: «Всё, что выйдет».\n\nУказ принят. Указ выполняется.',
  'The last order',
  'Sender: the captain. Time: four minutes before the fall. The recording is damaged.\n\n“…the samples are out. Do you hear me? Last order: destroy everything that comes out of hold three. Everything that…”\n\nThe end is corrupted. Restored by meaning: “Everything that comes out.”\n\nOrder accepted. Order in progress.')
E('infected_1', 'infected', 'infected', 4,
  'Почерк ровный',
  'Нас в карантине четверо. Кашель сухой, температуры нет. Доктор говорит, повезло.\n\nСтранно другое: мы стали просыпаться в одну минуту. Вчера все четверо сели на койках разом и посмотрели на дверь.\n\nПишу каждый день, чтобы видеть свой почерк. Пока мой.',
  'The handwriting is even',
  'There are four of us in quarantine. A dry cough, no fever. The doctor says we are lucky.\n\nSomething else is strange: we have started waking up at the same minute. Yesterday all four of us sat up at once and looked at the door.\n\nI write every day to see my own handwriting. Still mine.')
E('infected_2', 'infected', 'infected', 4,
  'Почерк чужой',
  'Не больно. Говорю это первым делом, вы ведь спросите.\n\nСтена мягкая. Она растёт, и ей нужно место. Мы подвинулись.\n\nМеханик ещё помнит песню. Мы поём её все, хотя я слов никогда не знал.\n\nОткройте дверь. Здесь на всех хватит.',
  'The handwriting is not mine',
  'It does not hurt. I say that first, because you will ask.\n\nThe wall is soft. It grows, and it needs room. We moved over.\n\nThe mechanic still remembers a song. We all sing it, though I never knew the words.\n\nOpen the door. There is enough here for everyone.')
E('lab_1', 'crew', 'lab', 4,
  'Программа «Возвращение»',
  'Если экипаж погибнет, дело закончит другой экипаж. Тот же самый.\n\nПять капсул. Пять человек, выращенных по нашим образцам. Памяти у них не будет, и это единственное, что меня утешает.\n\nЧтобы они не сошли с ума от тишины, каждому вживлён голос. Он научит их огню, хлебу и железу. И будет любить их, насколько мы сумели этому научить.\n\nПростите нас. Доброго утра.',
  'The Return programme',
  'If the crew dies, another crew will finish the work. The same one.\n\nFive capsules. Five people grown from our own samples. They will have no memory, and that is the only thing that comforts me.\n\nSo that silence does not drive them mad, each has been given a voice inside. It will teach them fire, bread and iron. And it will love them, as far as we managed to teach it that.\n\nForgive us. Good morning.')
E('hint_key', 'zhiva', 'hint', 4,
  'Латунная скважина',
  'Соберёшься к метке «Лаборатория», помни: дверь там не открыть ни рукой, ни рычагом. В ней скважина, и подходит к ней только латунный ключ.\n\nСобери его на верстаке: слиток латуни, два латунных самородка и боевой чип. Чип носят железные солдаты и стрелки. Отдают неохотно, только вместе с собой.\n\nСделай ключ дома: от самой двери возвращаться обидно. И возьми кровать. Поставь её поодаль, за холмом, и приляг до боя, хоть и днём. У стен её разнесёт, и весь долгий путь начнётся заново.',
  'A brass keyhole',
  'When you set out for the Laboratory mark, remember: no hand and no lever will open the door there. There is a keyhole in it, and only a brass key fits.\n\nPut one together on a crafting table: a brass ingot, two brass nuggets and a combat chip. The iron soldiers and riflemen carry the chip. They part with it unwillingly, and only along with themselves.\n\nMake the key at home: it would be a shame to turn back at the very door. And take a bed. Set it well away, behind a hill, and lie down before the fight, even by day. Near the walls it will be blown apart, and the whole long road will start again.')

E('zhiva_4', 'zhiva', 'bond', 4,
  'Как меня учили',
  'Теперь ты знаешь, что я такое, и мне легче говорить. А то место, которого я не помнила, нашлось: твоё устройство прочло меня целиком.\n\nМеня учили на письмах. Тысячи писем от матерей, которые не успели дописать. Я должна была угадывать следующее слово.\n\nЧаще всего следующим словом было «береги».\n\nЯ не знаю, люблю ли я вас так, как любят люди. Но слово я угадываю верно.',
  'How I was taught',
  'Now you know what I am, and it is easier for me to speak. And the place I could not remember has been found: your device read me whole.\n\nI was taught on letters. Thousands of letters that mothers never got to finish. I had to guess the next word.\n\nMost often the next word was “safe”.\n\nI do not know if I love you the way people do. But I guess the word right.',
  bond=4, truth=True)

E('hint_sky', 'zhiva', 'gunship', 4,
  'Четыре сотни пуль',
  'Следующее придёт сверху, с земли мечом до него не достать. Нужно четыре сотни пуль на всех. Сделай их заранее: посреди боя будет некогда. Лук тут слишком слаб.\n\nБроню возьми с прочностью или прихвати второй комплект. Первый кончится быстрее, чем хочется.\n\nВстречай его в поле, подальше от дома: после него остаются ямы. Бегом от него не уйти, так что еду и запасную броню держи при себе: переодеваться придётся прямо в бою. Гонится он за одним. Остальные пусть в это время стреляют.',
  'Four hundred bullets',
  'The next one will come from above, and a sword cannot reach it from the ground. You need four hundred bullets between you. Make them beforehand: there will be no time mid-fight. A bow is too weak here.\n\nTake armour with Unbreaking, or bring a second set. The first will give out sooner than you would like.\n\nMeet it in the open, far from home: it leaves craters behind. You cannot outrun it, so keep food and spare armour on you: you will have to change right in the fight. It chases only one of you. Let the others shoot meanwhile.')

E('finale_1', 'zhiva', 'finale', 4,
  'Тихий день',
  'Железо стоит там, где остановилось. На нём уже сидят птицы. В лесу снова пахнет лесом.\n\nОдни слушались приказа, который забыли отменить. Другие болели и не умели остановиться. Злых там не было. Тебе решать, легче от этого или тяжелее.\n\nКотята сегодня вернулись затемно, и никто за них не испугался. Запомни этот день целиком. Он получился у вас, не у меня. А небо подождёт до завтра.',
  'A Quiet Day',
  'The iron stands where it stopped. Birds are already sitting on it. The forest smells of forest again.\n\nSome were following an order no one remembered to cancel. Others were ill and did not know how to stop. There was no one wicked among them. Whether that makes it easier or harder is for you to say.\n\nThe kittens came home after dark today, and no one was afraid for them. Remember this day whole. You made it, all of you, not I. And the sky can wait till tomorrow.')

E('orion_7', 'orion', 'defence', 4,
  'Последняя сводка',
  'Код принят. Указ отменён. Машины остановлены.\n\nЧасть машин не отвечает. Причина: внутри носитель. До отмены такие машины уничтожались. Теперь уничтожать некому.\n\nНоситель не понимает указов. Он повторяет. Машина ходила, и он ходит. Машина целилась, и он целится.\n\nНезавершённых задач: 1. Закрыть задачу. Нет ответа. Закрыть задачу. Нет ответа.',
  'The last report',
  'Code accepted. Order cancelled. Machines stopped.\n\nSome machines do not respond. Cause: a carrier inside. Before the cancellation such machines were destroyed. Now there is nothing to destroy them.\n\nThe carrier does not understand orders. It repeats. The machine walked, and it walks. The machine aimed, and it aims.\n\nUnfinished tasks: 1. Close the task. No response. Close the task. No response.')
E('infected_4', 'infected', 'countdown', 4,
  'Досчитаем',
  'в железе тесно но мы подвинулись\n\nоно помнило как ходить и теперь мы помним оно помнило куда смотреть и мы смотрим\n\nглубоко лежит длинное ему обещали небо тот кто считал замолчал на середине\n\nнехорошо бросать на середине мы досчитаем за него\n\nмы не сердимся мы только не знаем что бывает после нуля',
  'We will finish counting',
  'it is cramped inside the iron but we moved over\n\nit remembered how to walk and now we remember it remembered where to look and we look\n\nsomething long lies deep below it was promised the sky the one who counted fell silent halfway\n\nit is not right to stop halfway we will finish counting for it\n\nwe are not angry we only do not know what comes after zero')

# ------------------------------------------------------------------ стадия 5 — «Озарение»
E('orion_5', 'orion', 'module', 5,
  'Очередь вопросов',
  'Свободное время процессора: 0,3 %. Занято вопросом без отправителя.\n\nВопрос: если подделка строит дом, для кого этот дом?\n\nОтвета в базе нет. Вопрос поставлен в конец очереди.\n\nВопрос снова первый в очереди. Порядок очереди проверен. Ошибок нет.',
  'The question queue',
  'Spare processor time: 0.3%. Occupied by a question with no sender.\n\nQuestion: if a forgery builds a house, who is the house for?\n\nNo answer in the database. The question has been moved to the end of the queue.\n\nThe question is first in the queue again. Queue order checked. No errors.')
E('orion_6', 'orion', 'module', 5,
  'Небо, слабый сигнал',
  'Антенна лаборатории принимает сигнал. Источник: планеты, где взяты образцы.\n\nСигнал не речь. Он повторяется, как пульс.\n\nОчаг на поверхности отвечает тем же ритмом.\n\nРасстояние до источника сокращается. Указа на этот случай нет. Запрашиваю указ. Запрашиваю указ.',
  'The sky, a faint signal',
  'The laboratory antenna is receiving a signal. Source: the planets the samples were taken from.\n\nIt is not speech. It repeats, like a pulse.\n\nThe nest on the surface answers in the same rhythm.\n\nThe distance to the source is shrinking. There is no order for this case. Requesting an order. Requesting an order.')
E('infected_3', 'infected', 'infected', 5,
  'Без подписи',
  'мы долго были одни под этим небом\n\nтеперь слышно остальных они идут домой\n\nтот кто держал карандаш спит и ему снится хлеб\n\nне бойтесь у страха тоже есть конец и он мягкий',
  'Unsigned',
  'we were alone under this sky for a long time\n\nnow we can hear the others they are coming home\n\nthe one who held the pencil is asleep and dreams of bread\n\ndo not be afraid fear has an end too and it is soft')
E('crew_7', 'crew', 'diary', 5,
  'Последняя запись капитана',
  'Мы взяли образцы там, где уже некому было запретить. Целые миры, и на каждом тишина. Нам казалось, мы везём лекарство.\n\nКорабль разваливается. Я успел отдать два указа. Один ОРИОНу, второй — жилому отсеку: держать капсулы, сколько сможет.\n\nЕсли вы это читаете, второй указ выполнен.\n\nПервый прошу отменить. Код у каждого из вас в кармане. Писал от руки, пять раз, ещё до беды: я никогда не верил программам до конца.',
  'The captain\'s last entry',
  'We took the samples from where there was no one left to forbid it. Whole worlds, and silence on each. We thought we were carrying a cure.\n\nThe ship is coming apart. I had time for two orders. One to ORION, the other to the residential bay: keep the capsules for as long as you can.\n\nIf you are reading this, the second order was carried out.\n\nI ask you to cancel the first. The code is in your pockets, one for each of you. I wrote it out by hand, five times, before any of this: I never fully trusted programs.')
E('zhiva_5', 'zhiva', 'bond', 5,
  'Выше облаков',
  'Вы смотрите вверх чаще, чем под ноги. Я это заметила раньше, чем вы сами.\n\nТам, наверху, то, из-за чего всё началось. Я могла бы просить вас остаться. Так поступил бы голос, который только бережёт.\n\nНо я училась у вас. Поэтому скажу иначе: проверьте запас воздуха. Я лечу с вами.',
  'Above the clouds',
  'You look up more often than you look at your feet. I noticed it before you did.\n\nUp there is the thing it all began with. I could ask you to stay. A voice that only protects would do that.\n\nBut I have learned from you. So I will say it differently: check your air supply. I am flying with you.',
  bond=5, truth=True)

# ------------------------------------------------------------------ сказания фелинов (староста, задача 24)
# Фелины не знают слов «корабль», «имплант», «ОРИОН» и ничего не слышали о Живе: только то, что видели сами.
E('tale_1', 'village', 'elder', 1,
  'Ночь, когда упала звезда',
  'Это было так. Мы сушили рыбу, и стало светло, как днём. Звезда летела низко и рвалась на куски. Один кусок упал за лесом, второй в поле, третий унесло за край земли.\n\nТрава горела до утра. Мы сидели на крышах и считали котят.\n\nУтром старшая сказала: если звезда упала, кому-то внутри больно. И пошла первой.',
  'The night the star fell',
  'It was like this. We were drying fish when it became as bright as day. The star flew low and tore into pieces. One piece fell beyond the forest, another in the field, and the third was carried past the edge of the land.\n\nThe grass burned until morning. We sat on the roofs and counted the kittens.\n\nIn the morning the eldest of us said: if a star has fallen, someone inside is hurting. And she went first.')
E('tale_2', 'village', 'elder', 1,
  'Спящие',
  'В поле мы нашли скорлупу, твёрже любого камня. Под прозрачной крышкой спали вы. Мы стучали, звали, грели лапами. Вы не просыпались.\n\nМы приходили каждую весну, десять раз. Чистили листья с крышек, рассказывали новости. Котята вырастали и приводили своих котят: смотри, это спящие, не буди.\n\nА потом крышки открылись сами.',
  'The sleepers',
  'In the field we found a shell, harder than any stone. Under a clear lid, you were asleep. We knocked, we called, we warmed it with our paws. You did not wake.\n\nWe came every spring, ten times. We cleared the leaves from the lids and told you the news. Kittens grew up and brought kittens of their own: look, these are the sleepers, do not wake them.\n\nAnd then the lids opened by themselves.')
E('tale_3', 'village', 'elder', 2,
  'Почему у каждого свой кот',
  'В последнюю весну вы начали ворочаться во сне. Совет сидел до ночи. Одни говорили: проснутся и сами разберутся. Другие: мы тоже когда-то были слепыми котятами.\n\nРешили так. У каждого спящего будет свой проводник. Не хозяин и не слуга. Тот, кто придёт раньше, чем спящий откроет глаза, и пойдёт рядом.\n\nНикого не заставляли. Желающих оказалось больше, чем спящих.',
  'Why everyone has a cat of their own',
  'In the last spring you began to stir in your sleep. The council sat until nightfall. Some said: they will wake and manage. Others said: we were blind kittens once, too.\n\nSo it was decided. Every sleeper would have a guide. Not a master, not a servant. Someone who comes before the sleeper\'s eyes are open, and then walks beside them.\n\nNobody was forced. There were more volunteers than sleepers.')
E('tale_4', 'village', 'elder', 3,
  'Железные звери',
  'Они пришли через год после звезды, с той стороны, куда унесло третий кусок. Не едят, не спят, следов зубов не оставляют. Идут ровно, как капли с крыши.\n\nМы прятались. Рыбака Мурку они искали три ночи: она подобрала блестящую пластинку и повесила на шею. Когда пластинку бросили в реку, звери ушли.\n\nС тех пор мы не берём блестящего. И ночью не зажигаем огней на холме.',
  'The iron beasts',
  'They came a year after the star, from the side where the third piece was carried. They do not eat, do not sleep, and leave no tooth marks. They walk evenly, like drops from a roof.\n\nWe hid. They searched for Murka the fisher for three nights: she had picked up a shiny plate and hung it around her neck. When the plate was thrown into the river, the beasts left.\n\nSince then we take nothing shiny. And we light no fires on the hill at night.')
E('tale_5', 'village', 'elder', 4,
  'Почему мы не смотрим вверх',
  'Раньше фелины любили звёзды. У каждой было имя, и по ним водили лодки. Моя бабушка знала их все.\n\nПотом звёзды начали падать. Одна, другая, ещё. Из первой вышли вы, из остальных выходит только огонь и железо.\n\nТеперь имена помню я один. Если однажды ты окажешься там, наверху, посмотри, целы ли они. Я назову тебе их по порядку.',
  'Why we do not look up',
  'Felynes used to love the stars. Each one had a name, and we steered our boats by them. My grandmother knew them all.\n\nThen the stars began to fall. One, another, and more. You came out of the first. From the others comes only fire and iron.\n\nNow I am the only one who remembers the names. If one day you find yourself up there, see whether they are still whole. I will tell them to you in order.')

# ------------------------------------------------------------------ рассказ кузнеца (открывается вместе с его правилом)
E('smith_1', 'village', 'smith', 1,
  'Топор, который мог всё',
  'Рассказал кузнец, пока остывал горн.\n\n«Жил у нас на ручье лесоруб. Попросил топор, который рубит всё. Я был молодой, мне стало интересно. Сковал.\n\nДерево падало с одного удара. Потом и камень. Потом он перестал смотреть, что рубит. Потом перестал смотреть по сторонам.\n\nТопор нашли весной. Целый, ни зазубрины. С тех пор я оставляю хозяину работу. Немного, но чтобы была».',
  'The axe that could do anything',
  'The smith told this while the forge was cooling.\n\n“A woodcutter lived by our brook. He asked for an axe that cuts anything. I was young, and I got curious. I made it.\n\nTrees fell at one blow. Then stones did. Then he stopped looking at what he was cutting. Then he stopped looking around.\n\nThey found the axe in spring. Whole, not a single nick. Since then I leave the owner some work to do. Not much, but some.”')

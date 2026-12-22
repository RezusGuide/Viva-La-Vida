"""Черновики реплик лис и кролика (Р5) и их файлы жителей. Тексты — писателю на правку."""
import json, collections

T = {}


def add(who, key, ru, en):
    T.setdefault(who, []).append((key, ru, en))


# ---------------------------------------------------------------- Тропка, рыжая лиса: дороги, новости, торговля; говорит быстро, с середины, цена последней
w = 'trail'
add(w, 'name', 'Тропка', 'Trail')
add(w, 'hello.1', '…и вот тогда мост и рухнул. А, привет! Ты про мост не слышал? Садись, расскажу. Недорого.',
    '…and that\'s when the bridge fell. Oh, hi! You haven\'t heard about the bridge? Sit down, I\'ll tell you. Cheap.')
add(w, 'hello.2', 'Новости! Свежие! С трёх дорог! Одна, правда, вчерашняя.', 'News! Fresh! From three roads! One of them is yesterday\'s, mind.')
add(w, 'hello.3', 'Я тут проездом. Уже который день проездом. Тебе что-нибудь нужно? Всё есть. Почти.',
    'Just passing through. Have been for days now. Need anything? I have everything. Nearly.')
add(w, 'hello.friend.1', 'Тебе — новости бесплатно. Ну почти. Ладно, бесплатно. Только никому.',
    'For you the news is free. Well, nearly. Fine, free. Just don\'t tell anyone.')
add(w, 'hello.cold.1', 'Новостей нет. Для тебя нет. Для других полно.', 'No news. Not for you. Plenty for everyone else.')
add(w, 'order.none.1', 'Мне ничего не надо, у меня всё с собой. Всегда всё с собой — так спокойнее.',
    'I don\'t need a thing, I carry it all. Always carry it all. It\'s calmer that way.')
add(w, 'gift.love.1', '…а вот это я возьму, и не торгуясь! Ты понял? Я. Не торгуюсь. Запомни этот день.',
    '…and this I\'ll take without haggling! Get it? Me. Not haggling. Remember this day.')
add(w, 'gift.fine.1', 'Пригодится в дороге. В дороге всё пригодится. Спасибо.', 'Handy on the road. Everything\'s handy on the road. Thanks.')
add(w, 'gift.enough.1', 'Мешок уже полный. Ещё одну вещь — и я никуда не уйду. Хотя я и так не ухожу.',
    'My bag is full. One more thing and I won\'t be able to leave. Not that I\'m leaving.')
add(w, 'feel.meal.1', 'Горячее! За столом! Как дома! То есть как в гостях. Я везде в гостях.',
    'Hot food! At a table! Like home! I mean like visiting. I\'m always visiting.')
add(w, 'feel.hit.1', 'Ай! За такое на дороге берут втрое. Цену скажу потом.', 'Ow! On the road that costs triple. I\'ll name the price later.')
add(w, 'feel.theft.1', 'Кто-то роется в чужих мешках. Я знаю, как это выглядит. Я так не делаю. Уже.',
    'Someone\'s rummaging in other people\'s bags. I know what that looks like. I don\'t do it. Anymore.')
add(w, 'feel.alarm.1', 'Железные шаги! Я их с дороги знаю! Все в дом, мешки потом!',
    'Iron footsteps! I know them from the road! Everyone inside, bags later!')
add(w, 'feel.locked.1', 'Закрыто? Ничего, я на крыльце. Я и под мостом спала.', 'Locked? Fine, I\'ll take the porch. I\'ve slept under bridges.')
add(w, 'doing.trading.1', 'Купчик просит пять, я даю два, сойдёмся на трёх к ужину. Это лучшая часть дня.',
    'Haggle asks five, I offer two, we\'ll meet at three by supper. Best part of the day.')
add(w, 'doing.chatting.1', '…и тогда она говорит: «Звезда летела на север!» А я видела — на юг. С трёх дорог видела!',
    '…and then she says, "The star flew north!" But I saw it go south. From three roads I saw it!')
add(w, 'doing.board.1', 'Вешаю новости. Свежие сверху, мои — тоже сверху.', 'Pinning up the news. Fresh ones on top. Mine on top too.')
add(w, 'doing.reading.1', 'Читаю старую карту. Дорог на ней больше, чем сейчас. Или меньше. Тут кто-то дорисовал.',
    'Reading an old map. More roads on it than there are now. Or fewer. Somebody drew on it.')
add(w, 'doing.counting.1', 'Считаю, сколько ночей я здесь. Не считается. Значит, одна.', 'Counting my nights here. It won\'t add up. So, one.')
add(w, 'doing.stargazing.1', 'Вон там дорога на восток. По звёздам видно. А звезды той, большой, нет.',
    'That way is the road east. You can tell by the stars. But that big one is gone.')
add(w, 'doing.nap.1', 'Не сплю. Слушаю, не идёт ли караван. Не идёт. Тогда сплю.', 'Not sleeping. Listening for a caravan. None coming. Then I\'m sleeping.')
add(w, 'doing.sweeping.1', 'Мету крыльцо. Где мету, там и живу. Это не примета, это я сама придумала.',
    'Sweeping the porch. Where I sweep, I live. That\'s not an omen, I made it up.')
add(w, 'doing.exercise.1', 'Ноги разминаю. Вдруг завтра в путь. Не завтра. Но вдруг.', 'Stretching my legs. In case I leave tomorrow. Not tomorrow. But in case.')
add(w, 'doing.shopping.1', 'Смотрю, что почём. Не покупаю. Смотреть — тоже торговля.', 'Checking prices. Not buying. Looking is trading too.')
add(w, 'doing.walk.1', 'Обхожу деревню. Дважды одной дорогой не хожу. Это примета.', 'Walking round the village. Never the same path twice. That one is an omen.')
add(w, 'doing.evening.1', 'Вечер. Раньше в это время я уже искала ночлег. Теперь не ищу. Странно.',
    'Evening. I used to be looking for a bed by now. Now I\'m not. Strange.')
add(w, 'doing.sleep.1', 'Сплю на одном месте вторую ночь. Только никому.', 'Second night in the same spot. Don\'t tell anyone.')

# ---------------------------------------------------------------- Зорька, розовая лиса: чинит дорожное, рассказывает; тоже быстро и с середины
w = 'dawn'
add(w, 'name', 'Зорька', 'Dawn')
add(w, 'hello.1', '…а пуговицу пришьём. Ой, это я не тебе. Привет! Пуговица есть?', '…and we\'ll sew the button on. Oh, that wasn\'t to you. Hi! Got a button?')
add(w, 'hello.2', 'Ты откуда идёшь? Неважно, по сапогам вижу. Подошву подклеить?', 'Where are you coming from? Never mind, I can tell by your boots. Glue that sole?')
add(w, 'hello.3', 'Привет-привет. Я Зорька. Встаю рано, говорю быстро, шью ещё быстрее.',
    'Hi, hi. I\'m Dawn. I get up early, talk fast and sew even faster.')
add(w, 'hello.friend.1', 'Тебе заплатку бесплатно. Ну, за новость. Новость есть? Тогда бесплатно так.',
    'A patch for you, free. Well, for a bit of news. Got any? Then just free.')
add(w, 'hello.cold.1', 'Иголка занята. И я занята. До вечера. До завтра.', 'My needle\'s busy. So am I. Till evening. Till tomorrow.')
add(w, 'order.none.1', 'Мне ничего не нужно, правда. Только нитки. И пуговицы. Но это потом.', 'I don\'t need anything, honest. Just thread. And buttons. But later.')
add(w, 'gift.love.1', '…ой. Это мне? Это же как раз! Всё, сошью тебе что-нибудь. Не спорь.', '…oh. For me? It\'s just right! That\'s it, I\'m sewing you something. Don\'t argue.')
add(w, 'gift.fine.1', 'Спасибо! Положу на полку. У меня уже есть полка. Своя.', 'Thank you! I\'ll put it on the shelf. I have a shelf now. My own.')
add(w, 'gift.enough.1', 'Полка кончилась. Придётся вторую. А со второй полкой уже не уйдёшь.', 'The shelf is full. I\'ll need a second. With two shelves you can\'t leave.')
add(w, 'feel.meal.1', 'Все за стол! Я принесла ложки. Свои. Дорожные. Помойте только.', 'Everyone to the table! I brought spoons. My own. Road ones. Just wash them.')
add(w, 'feel.hit.1', 'Ай! Я же с иголкой! Хорошо, что не в тебя.', 'Ow! I\'m holding a needle! Lucky it wasn\'t in you.')
add(w, 'feel.theft.1', 'Кто трогал мои нитки? Они были по цвету! Теперь просто нитки.', 'Who touched my threads? They were sorted by colour! Now they\'re just threads.')
add(w, 'feel.alarm.1', 'Все внутрь! Котята — ко мне под плащ, там места много!', 'Everyone inside! Kittens under my cloak, there\'s plenty of room!')
add(w, 'feel.locked.1', 'Закрыто. Ладно, посижу, заштопаю что-нибудь. Всегда есть что заштопать.', 'Locked. Fine, I\'ll sit and darn something. There\'s always something to darn.')
add(w, 'doing.repair.1', 'Латаю мешок Тропки. Третий раз. Она в него камни носит, я знаю.', 'Patching Trail\'s bag. Third time. She carries stones in it, I know she does.')
add(w, 'doing.chatting.1', '…и вот в той деревне все ходили задом наперёд. Да! Я сама видела. Ну, почти.',
    '…and in that village everyone walked backwards. Yes! I saw it myself. Well, nearly.')
add(w, 'doing.flowers.1', 'Цветы для красок. Красная нитка из мака — самая стойкая.', 'Flowers for dye. Poppy-red thread holds the best.')
add(w, 'doing.painting.1', 'Рисую узор для вышивки. Клякса говорит, криво. Это не криво, это дорога.',
    'Drawing a pattern for embroidery. Smudge says it\'s crooked. It\'s not crooked, it\'s a road.')
add(w, 'doing.reading.1', 'Читаю, как вязать пятку. Не понимаю. Свяжу как поняла.', 'Reading how to knit a heel. Don\'t get it. I\'ll knit it how I got it.')
add(w, 'doing.board.1', 'Повесила объявление: «Чиню всё, кроме сердец». Сердца — это к Ромашке.',
    'Put up a notice: "I mend everything but hearts." Hearts are Daisy\'s department.')
add(w, 'doing.nap.1', 'Не сплю. Глаза отдыхают от мелкой работы. А уши слушают.', 'Not asleep. My eyes are resting from fine work. My ears are listening.')
add(w, 'doing.sweeping.1', 'Мету. Нашла пуговицу. Не мою. Теперь мою.', 'Sweeping. Found a button. Not mine. Mine now.')
add(w, 'doing.exercise.1', 'Пальцы разминаю. Шить — это как бегать, только руками.', 'Stretching my fingers. Sewing is like running, only with your hands.')
add(w, 'doing.shopping.1', 'Ищу синие нитки. Синих нигде нет. Всегда так перед праздником.', 'Looking for blue thread. None anywhere. Always the way before a holiday.')
add(w, 'doing.walk.1', 'Гуляю и смотрю, у кого что порвалось. Работы много. Это хорошо.', 'Walking and looking for what\'s torn. Lots of work. That\'s good.')
add(w, 'doing.evening.1', 'Вечер. На дороге сейчас бы костёр. Тут лампа. Лампа тоже ничего.', 'Evening. On the road there\'d be a campfire now. Here, a lamp. A lamp is all right too.')
add(w, 'doing.sleep.1', 'Сплю. Утром встану первая. Я всегда первая.', 'Sleeping. I\'ll be up first. I\'m always first.')

# ---------------------------------------------------------------- Клевер, кролик: огород, запасы; тихо, парами слов, прислушивается посреди фразы
w = 'clover'
add(w, 'name', 'Клевер', 'Clover')
add(w, 'hello.1', 'Привет. Тихо. …Слышишь? Нет? Хорошо.', 'Hello. Quiet. …Hear that? No? Good.')
add(w, 'hello.2', 'Здравствуй. Земля сегодня… довольная.', 'Hello. The ground today is… pleased.')
add(w, 'hello.3', 'Ты пришёл. Шаги лёгкие. Хорошие шаги.', 'You came. Light steps. Good steps.')
add(w, 'hello.friend.1', 'Тебе морковку. Самую ровную. Остальные… кривые, но вкусные.', 'A carrot for you. The straightest one. The rest are… crooked, but tasty.')
add(w, 'hello.cold.1', 'Ты топаешь. Земля… обижается. Я тоже.', 'You stomp. The ground… takes offence. So do I.')
add(w, 'order.none.1', 'Ничего не надо. Всё растёт. Само.', 'Nothing needed. Everything grows. By itself.')
add(w, 'gift.love.1', 'Это… в землю. Весной. Спасибо. Очень.', 'This… goes in the ground. In spring. Thank you. Very.')
add(w, 'gift.fine.1', 'Спасибо. Положу в погреб. Там… порядок.', 'Thanks. Into the cellar. It\'s… tidy there.')
add(w, 'gift.enough.1', 'Погреб полный. Совсем. Даже мне… тесно.', 'The cellar\'s full. Completely. Even I feel… squeezed.')
add(w, 'feel.meal.1', 'Суп. Из нашего. Всё… наше.', 'Soup. From our garden. All of it… ours.')
add(w, 'feel.hit.1', 'Ай. За что. …Не надо.', 'Ow. Why. …Don\'t.')
add(w, 'feel.theft.1', 'Кто-то в погребе. Слышу. Не наш.', 'Someone\'s in the cellar. I hear them. Not one of ours.')
add(w, 'feel.alarm.1', 'Земля дрожит. Все вниз. В нору. В дом.', 'The ground is shaking. Everyone down. Burrow. House.')
add(w, 'feel.locked.1', 'Закрыто. Ладно. Посижу… у грядки.', 'Locked. All right. I\'ll sit… by the beds.')
add(w, 'doing.gardening.1', 'Сажаю. Ромашка здоровается с грядками. Я… слушаю, что отвечают.', 'Planting. Daisy says hello to the beds. I… listen to what they say back.')
add(w, 'doing.gardening.2', 'Корни растут вниз. Правильно. Тут… правильно.', 'The roots grow down. As they should. Here it\'s… right.')
add(w, 'doing.counting.1', 'Считаю запасы. Считалочка считает меня. Сбивается. Я… не сижу.', 'Counting stores. Tally counts me. Loses count. I don\'t… sit still.')
add(w, 'doing.livestock.1', 'Кормлю кур. Куры шумные. Но… честные.', 'Feeding the hens. Noisy hens. But… honest.')
add(w, 'doing.cooking.1', 'Тушу морковь. С морковью. И… с морковью.', 'Stewing carrots. With carrots. And… carrots.')
add(w, 'doing.sweeping.1', 'Мету погреб. Пыль… тоже запас.', 'Sweeping the cellar. Dust is… stores too.')
add(w, 'doing.flowers.1', 'Клевер сажаю. Это я. То есть… тоже я.', 'Planting clover. That\'s me. I mean… also me.')
add(w, 'doing.nap.1', 'Лежу. Ухо на земле. Она… спит. Я тоже.', 'Lying down. Ear to the ground. It\'s… asleep. Me too.')
add(w, 'doing.chatting.1', 'Говорю с Ромашкой. Она… много. Я… мало. Хорошо выходит.', 'Talking with Daisy. She talks… a lot. Me… a little. It works.')
add(w, 'doing.exercise.1', 'Прыгаю. Немного. Лапы… помнят.', 'Hopping. A bit. My feet… remember.')
add(w, 'doing.shopping.1', 'Семена смотрю. Эти… молчат. Хорошо.', 'Looking at seeds. These are… quiet. Good.')
add(w, 'doing.walk.1', 'Гуляю. Слушаю. Тут… тихо. Наконец.', 'Walking. Listening. It\'s… quiet here. Finally.')
add(w, 'doing.evening.1', 'Вечер. Дома сейчас… все вместе. Тут тоже… почти.', 'Evening. Back home everyone\'s… together now. Here too… nearly.')
add(w, 'doing.sleep.1', 'Сплю. Земля тёплая. Не слишком.', 'Sleeping. The ground is warm. Not too warm.')

FILES = {
    'trail': {'look': {'coat': 'skin:trail', 'body': 'fox', 'slim': True, 'iris': '#6b3b16', 'size': 0.94, 'hand': 'minecraft:map', 'eyes': 4},
              'invited': True, 'race': 'fox', 'shift': -20,
              'personal': [('trading', 5), ('chatting', 3), ('board', 2), ('reading', 1), ('counting', 1), ('stargazing', 1), ('nap', 1), ('sweeping', 1)],
              'gifts': ['minecraft:paper', 'minecraft:map', 'minecraft:compass']},
    'dawn': {'look': {'coat': 'skin:dawn', 'body': 'fox', 'slim': True, 'iris': '#6a3a8a', 'size': 0.92, 'hand': 'minecraft:string', 'eyes': 4},
             'invited': True, 'race': 'fox', 'shift': 20,
             'personal': [('repair', 4), ('chatting', 3), ('flowers', 2), ('painting', 1), ('reading', 1), ('board', 1), ('nap', 1), ('sweeping', 1)],
             'gifts': ['minecraft:string', 'minecraft:white_wool', 'minecraft:sweet_berries']},
    'clover': {'look': {'coat': 'skin:clover', 'body': 'rabbit', 'slim': True, 'iris': '#7a2030', 'size': 0.88, 'hand': 'minecraft:carrot', 'eyes': 4},
               'invited': True, 'race': 'rabbit', 'shift': -45,
               'personal': [('gardening', 6), ('counting', 2), ('livestock', 1), ('cooking', 1), ('sweeping', 1), ('flowers', 1), ('nap', 1), ('chatting', 1)],
               'gifts': ['minecraft:carrot', 'minecraft:beetroot', 'minecraft:wheat_seeds']},
}

if __name__ == '__main__':
    import sys
    root = sys.argv[1]
    for who, d in FILES.items():
        out = collections.OrderedDict(look=d['look'], invited=d['invited'], race=d['race'], shift=d['shift'])
        hours = {'nap': (13, 16), 'stargazing': (15, 20)}  # сон днём и звёзды — только в свои часы
        out['personal'] = [dict({'do': do, 'weight': wt}, **({'from': hours[do][0], 'to': hours[do][1]} if do in hours else {})) for do, wt in d['personal']]
        out['gifts'] = d['gifts']
        open(f'{root}/src/main/resources/data/vivacore/village/residents/{who}.json', 'w', encoding='utf8', newline='\n').write(json.dumps(out, ensure_ascii=False, indent=2) + '\n')
    for lang, idx in (('ru_ru', 1), ('en_us', 2)):
        p = f'{root}/src/main/resources/assets/vivacore/lang/{lang}.json'
        data = json.load(open(p, encoding='utf8'), object_pairs_hook=collections.OrderedDict)
        for who, rows in T.items():
            for row in rows: data[f'vivacore.resident.{who}.{row[0]}'] = row[idx]
        open(p, 'w', encoding='utf8', newline='\n').write(json.dumps(data, ensure_ascii=False, indent=2) + '\n')
    print({w: len(r) for w, r in T.items()})

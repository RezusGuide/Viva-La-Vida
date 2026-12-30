# Когда мир уже объявили, а машины пришли снова

Тексты для сервера, где ОРИОН отключён и Прото-разум убит ещё до обновы, 30.12.2026. Игра уже сказала «Война на Земле кончилась», а теперь начнётся оборона.
В lang и код не внесены. Все ключи с приставкой `vivacore.`. Титан, вертолёт и ракета здесь не названы.

## 1. Начало: мир объявили рано

| ключ | когда | ru | en |
|---|---|---|---|
| `zhiva.defence.omen.again` | вместо `zhiva.defence.omen` | Я поторопилась с миром. Послушала тишину и поверила. А теперь у меня плохое предчувствие. Так молчат, когда прислушиваются. Оружие верните поближе. | I was too quick to call it peace. I heard silence and believed it. Now I have a bad feeling. This is the silence of someone listening. Keep your weapons close. |
| `zhiva.defence.omen.again.after` | то же, после правды | Я поторопилась с миром, простите. У меня плохое предчувствие: ОРИОН молчит, а на его частоте кто-то шагает. Снова считаю ваши вдохи. | I was too quick to call it peace. Forgive me. I have a bad feeling: ORION is silent, yet something walks on its frequency. I am counting your breaths again. |
| `elder.hello.defence` | первое приветствие, пока оборона идёт; `%s` — имя | Я говорил, что мы перестали бояться. Рано сказал. За ручьём опять железные шаги, только кривые. Котят зовём домой засветло, %s. | I said we had stopped being afraid. I said it too soon. Iron steps beyond the brook again, only crooked ones. We call the kittens home before dark, %s. |

**Кому.** Только тем, кто уже слышал, что всё кончилось (раздел 4). Остальным обычная `defence.omen`, а староста молчит. Строка старосты звучит один раз, на любом шаге обороны после прихода первых машин.

## 2. Конец: второй раз

| ключ | когда | ru | en |
|---|---|---|---|
| `finale.earth.broadcast` | **замена**, для первого и второго раза | Машины стоят, Прото-разум мёртв, последняя ракета позади. Вот теперь война на Земле кончилась. Дальше только небо. | The machines stand still, the Proto-Hivemind is dead, the last missile is behind us. Now the war on Earth is truly over. Only the sky is left. |
| `zhiva.finale.earth.again` | вместо `zhiva.finale.earth` | Опять слушаю и опять не нахожу, от чего тебя беречь. В прошлый раз я поверила слишком быстро. Теперь послушаю подольше. А ты отдыхай. | I am listening again, and again I find nothing to protect you from. Last time I believed it too soon. This time I will listen longer. You rest. |
| `zhiva.finale.earth.again.after` | то же, после правды | Второй раз говорю тебе, что всё кончилось. Теперь я проверила всё, что умею проверять. И опять сбилась на твоих вдохах. | This is the second time I tell you it is over. Now I have checked everything I know how to check. And I lost count of your breaths again. |
| `elder.hello.finale.again` | вместо `elder.hello.finale`; `%s` — имя | Котята опять играют за ручьём дотемна. Сначала я обошёл ручей сам. Дважды. Теперь говорю точно: можно не бояться. Спасибо, %s. | The kittens play beyond the brook till dark again. I walked round it myself first. Twice. Now I can say for certain: no need to be afraid. Thank you, %s. |

## 3. Проверка остальных слов конца

| слова | второй раз |
|---|---|
| `defence.over`, «Это была последняя ракета ОРИОНа» | хорошо, звучит один раз |
| `zhiva.defence.survived`, `zhiva.defence.downed` | хорошо, звучат один раз |
| кот, `companion.react.finale.1` и `.2` | хорошо, это про сегодняшний день |
| запись «Тихий день» (`finale_1`) | уже открыта, второй раз открывать не нужно, в ней всё остаётся правдой |
| запись «Последняя сводка» (`orion_7`) | хорошо: объясняет, откуда машины после отмены |
| `finale.earth.almost` | не прозвучит: Прото-разум убит раньше. Ничего не теряется |

## 4. Для кода

Предложение, решает кодер.

1. **Без правки кода во второй раз промолчат Жива и староста.** У игрока уже стоят отметки `finale.earth` и `elder.finale`, `ZhivaStory.next` и `Elder` их пропустят.
2. Пока оборона идёт (шаг от MECHS до NUKE), у игрока с отметкой `finale.earth` снять её и поставить `peace.early`. С `elder.finale` так же, своя отметка. Это и есть признак «мир объявили рано».
   Тогда обычный конец сработает сам, а варианты `.again` нужны только тем, у кого стоит `peace.early`.
3. Сказав `defence.omen.again`, отметить и `defence.omen`, иначе следом прозвучит обычное предчувствие.
4. На новом сервере и у тех, кто пришёл позже, отметки `peace.early` нет, и они слышат обычные слова.
5. Лица: `defence.omen.again` — `worried`, `finale.earth.again` — `warm`.

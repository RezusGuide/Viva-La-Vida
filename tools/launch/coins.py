# Шпоры: сколько приходит за игровой день и за вечер и сколько стоит всё, что лавка продаёт на каждой стадии (23.12).
#   python tools/launch/coins.py        вечер = 11 игровых дней (3 ч 40 мин)
import os
import re
import sys

sys.stdout.reconfigure(encoding="utf-8")
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import check_texts as ct  # noqa: E402

DAYS = 11
w = ct.world()


def stage(i):
    """Первая стадия, на которой лавка продаст предмет (Shop.open): самое раннее знание о нём, а нет знаний — сразу."""
    ks = [k["stage"] for k in w.know.values() if i in k["items"]]
    return None if i not in w.items else min(ks, default=1)


def ints(key):
    src = open(os.path.join(ct.JAVA, "dev", "rezus", "vivacore", "VivaConfig.java"), encoding="utf-8").read()
    return [int(x) for x in re.search(rf'"{key}", List\.of\(([\d, ]+)\)', src)[1].split(",")]


src = open(os.path.join(ct.JAVA, "dev", "rezus", "vivacore", "village", "npc", "ResidentConfig.java"), encoding="utf-8").read()
shop = [("лавка", x) for x in ct.config_list("entries") if x.startswith("sell|")] \
    + [("новая лавка", x) for x in re.findall(r'"(sell\|[^"]+)"', src[src.index('"shopMore"'):src.index("BUILD_STORES")])]
rows = []
for where, line in shop:
    _, item, n, price, limit = line.split("|")
    rows.append((stage(item) or 9, where, item, int(n), int(price), int(limit)))
for s, where, item, n, price, limit in sorted(rows):
    print(f"{s if s < 9 else '?'} | {where} | {item} ×{n} | {price} шп. | {limit} в день | за день {price * limit}")
for s, cap in enumerate(ints("dailyCoins"), 1):
    new = sum(p * m for st, _, _, _, p, m in rows if st == s)
    total = sum(p * m for st, _, _, _, p, m in rows if st <= s)
    print(f"стадия {s}: лимит {cap} в день, до {cap * DAYS} за вечер; всё в лавке за день {total}, из них новое на этой стадии {new}")

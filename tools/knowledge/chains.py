# Часть Б: очередь цепочек. Сколько знаний приходит разом и сколько ждёт по 30 секунд (knowledge.chainDelaySeconds).
#
#   python -I tools/knowledge/chains.py [секунд, по умолчанию 30]
#
# Маршрут — routes.py, «обычная игра». Правила — Learning.release: без requires — сразу, с requires — по одному, когда всё из списка изучено.
# «Разом» — знания без цепочки в один миг, «в очереди» — все, кто дождётся своих «сначала» в этом же шаге. Нужен run/tmp-task18/pack.json.
import importlib.util
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location("coverage", os.path.join(HERE, "coverage.py"))
cov = importlib.util.module_from_spec(spec)
spec.loader.exec_module(cov)


def main():
    delay = int(sys.argv[1]) if len(sys.argv) > 1 else 30
    pack = cov.Pack()
    know = cov.load(pack)
    seen, looked, learned = set(), set(), set()
    for stage, steps in cov.routes().items():
        print(f"\n== стадия {stage}: шаг | разом | в очереди | минут")
        for tier, title, text in [("must", "СТАДИЯ ОТКРЫЛАСЬ", "")] + [s for s in steps if s[0] in ("must", "usual")]:
            s, l = cov.parse(text, pack, [])
            seen |= s
            looked |= l
            ready = [k for k in know.values() if k.stage <= stage and k.id not in learned and k.how(seen, looked)]
            now = [k.id for k in ready if not k.requires]
            learned |= set(now)
            queue = []
            while True:
                nxt = next((k.id for k in ready if k.id not in learned and k.requires <= learned), None)
                if nxt is None:
                    break
                queue.append(nxt)
                learned.add(nxt)
            stuck = [k.id for k in ready if k.id not in learned]
            if now or queue or stuck:
                print(f"  {title} | {len(now)} | {len(queue)} | {len(queue) * delay / 60:.1f}"
                      + (f" | {' '.join(queue)}" if len(queue) > 3 else "") + (f" | ждут прошлых: {' '.join(stuck)}" if stuck else ""))


if __name__ == "__main__":
    main()

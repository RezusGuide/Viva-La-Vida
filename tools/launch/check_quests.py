# Сверка квестов FTB с игрой (23.12): предметы есть, выполнимы и на какой стадии, зависимости живые, названия переведены.
#   python tools/launch/check_quests.py [папка config/ftbquests] [--list]
# Файлы только читает. Предметы и стадии — как у check_texts.py.
import collections
import glob
import os
import re
import sys

sys.stdout.reconfigure(encoding="utf-8")
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import check_texts as ct  # noqa: E402

DEFAULT = os.path.join(os.environ.get("APPDATA", ""), "PrismLauncher", "instances", "Viva La Vida", "сервер", "config", "ftbquests")
TOKEN = re.compile(r'\s*(?:([{}\[\]:,;])|"((?:[^"\\]|\\.)*)"|\'((?:[^\'\\]|\\.)*)\'|([^\s{}\[\]:,;"]+))')


def snbt(text):
    toks = [(m[1], next((x for x in m.groups()[1:] if x is not None), None)) for m in TOKEN.finditer(text)]
    i = 0

    def value():
        nonlocal i
        p, v = toks[i]
        i += 1
        if p == "{":
            out = {}
            while toks[i][0] != "}":
                if toks[i][0] == ",":
                    i += 1
                    continue
                k = toks[i][1]
                i += 2
                out[k] = value()
            i += 1
            return out
        if p == "[":
            out = []
            if toks[i + 1][0] == ";":
                i += 2
            while toks[i][0] != "]":
                if toks[i][0] == ",":
                    i += 1
                    continue
                out.append(value())
            i += 1
            return out
        return v

    return value()


def load(p):
    with open(p, encoding="utf-8") as f:
        return snbt(f.read())


def main():
    dirs = [a for a in sys.argv[1:] if not a.startswith("--")]
    q = os.path.join(dirs[0] if dirs else DEFAULT, "quests")
    ru, en = load(os.path.join(q, "lang", "ru_ru.snbt")), load(os.path.join(q, "lang", "en_us.snbt"))
    w = ct.world()
    have = {s: w.solve(s)[0] for s in range(1, 6)}

    def first(ids):
        return min((s for s in have for i in ids if i in have[s]), default=None)

    chapters = [load(p) for p in glob.glob(os.path.join(q, "chapters", "*.snbt"))]
    quests = {x["id"]: (c, x) for c in chapters for x in c.get("quests", ())}
    every = set(quests) | {t["id"] for _, x in quests.values() for t in x.get("tasks", ())} | {c["id"] for c in chapters}
    stage = {}
    types, bad = collections.Counter(), []
    for id_, (c, x) in quests.items():
        name = f"{c['filename']} {id_} «{ru.get(f'quest.{id_}.title') or en.get(f'quest.{id_}.title') or '—'}»"
        need = 1
        for t in x.get("tasks", ()):
            types[t["type"]] += 1
            if t["type"] != "item":
                continue
            it = t.get("item", {})
            it = it if isinstance(it, dict) else {"id": it}
            iid = it.get("id", "?")
            if iid.startswith("ftbfiltersystem:"):
                f = str(it.get("components", it))
                ids = set(re.findall(r"item\(([a-z0-9_:./-]+)\)", f))
                for tag in re.findall(r"item_tag\(([a-z0-9_:./-]+)\)", f):
                    ids |= w.members(tag)
            else:
                ids = {iid}
            if not ids & w.items:
                bad.append(f"НЕТ ПРЕДМЕТА: {name}: {iid} {sorted(ids)[:4]}")
                continue
            s = first(ids)
            if s is None:
                bad.append(f"НЕ ДОСТАТЬ: {name}: {sorted(ids)[:4]}")
                s = 9
            need = max(need, s) if x.get("tasks") else need
        stage[id_] = need
        for r in x.get("rewards", ()):
            types["награда " + r["type"]] += 1
            if r["type"] == "item":
                rid = r["item"].get("id") if isinstance(r["item"], dict) else r["item"]
                if rid not in w.items:
                    bad.append(f"НЕТ НАГРАДЫ: {name}: {rid}")
                else:
                    ks = [k["stage"] for k in w.know.values() if rid in k["items"] and k["kind"] != "encounter"]
                    rs = min(ks) if ks else w.stage(rid)
                    if rs > need:
                        bad.append(f"НАГРАДА РАНЬШЕ СТАДИИ: {name} (стадия {need}): {rid} — стадия {rs}")
        for d in x.get("dependencies", ()):
            if d not in every:
                bad.append(f"НЕТ ЗАВИСИМОСТИ: {name}: {d}")

    def chain(id_, seen=()):
        """Стадия с учётом того, что нужно выполнить до него."""
        if id_ not in quests or id_ in seen:
            return 1
        return max([stage[id_]] + [chain(d, (*seen, id_)) for d in quests[id_][1].get("dependencies", ())])

    print("задач:", dict(types))
    for c in sorted(chapters, key=lambda c: (c.get("group", ""), int(c["order_index"]))):
        ids = [x["id"] for x in c.get("quests", ())]
        by = collections.Counter(chain(i) for i in ids)
        root = min((chain(i) for i in ids if not quests[i][1].get("dependencies")), default=None)
        locked = sum(1 for i in ids if chain(i) > stage[i])
        no = sum(1 for i in ids if f"quest.{i}.title" in en and f"quest.{i}.title" not in ru)
        print(f"{c['filename']} «{ru.get('chapter.' + c['id'] + '.title') or en.get('chapter.' + c['id'] + '.title')}»: {len(ids)}, начало со стадии {root}, "
              f"по стадиям {dict(sorted(by.items()))}, ждут чужую стадию {locked}, без русского названия {no}")
        if "--list" in sys.argv:
            for i in ids:
                print(f"    [{stage[i]}→{chain(i)}] {i} {ru.get(f'quest.{i}.title') or en.get(f'quest.{i}.title') or '—'}")
    print(f"== находок {len(bad)}")
    print("\n".join(sorted(bad)))


if __name__ == "__main__":
    main()

# -*- coding: utf-8 -*-
"""Журнал Летописи: data/vivacore/journal/*.json, тексты в lang и docs/journal-table.md из entries.py.

Запуск: python -I -X utf8 tools/journal/gen.py. Руками json и строки lang «vivacore.journal.entry.*» не править.
"""
import glob, importlib.util, json, os

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, '..', '..')
RES = os.path.join(ROOT, 'src', 'main', 'resources')
spec = importlib.util.spec_from_file_location('entries', os.path.join(HERE, 'entries.py'))
mod = importlib.util.module_from_spec(spec)
spec.loader.exec_module(mod)

SECTIONS = ['orion', 'crew', 'infected', 'zhiva', 'village']
SOURCES = {'module': 'модуль памяти ОРИОНа', 'pod': 'мёртвая консоль отсека', 'lab': 'терминал кода', 'diary': 'дневник экипажа',
           'infected': 'дневник заражённого', 'bond': 'близость с Живой', 'elder': 'рассказ старосты', 'early': 'ранний поход', 'hint': 'сама, с наступлением стадии', 'finale': 'финал Земли', 'smith': 'рассказ кузнеца',
           'defence': 'первые больные машины', 'gunship': 'после титана', 'countdown': 'последний отсчёт'}
out = os.path.join(RES, 'data', 'vivacore', 'journal')
os.makedirs(out, exist_ok=True)
for f in glob.glob(os.path.join(out, '*.json')):
    os.remove(f)

ids = set()
for i, e in enumerate(mod.ENTRIES):
    assert e['id'] not in ids, e['id']
    ids.add(e['id'])
    assert e['section'] in SECTIONS and e['source'] in SOURCES and 1 <= e['stage'] <= 5, e['id']
    d = {'section': e['section'], 'source': e['source'], 'stage': e['stage'], 'order': i}
    if 'bond' in e:
        d['bond'] = e['bond']
    if e.get('truth'):
        d['truth'] = True
    with open(os.path.join(out, e['id'] + '.json'), 'w', encoding='utf-8', newline='\n') as f:
        json.dump(d, f, ensure_ascii=False, indent=2)

for name, key in (('ru_ru', 'ru'), ('en_us', 'en')):
    p = os.path.join(RES, 'assets', 'vivacore', 'lang', name + '.json')
    raw = open(p, encoding='utf-8').read()
    lang = {k: v for k, v in json.loads(raw).items() if not k.startswith('vivacore.journal.entry.')}
    for e in mod.ENTRIES:
        lang['vivacore.journal.entry.%s' % e['id']] = e[key][0]
        lang['vivacore.journal.entry.%s.text' % e['id']] = e[key][1].replace('%', '%%')
    with open(p, 'w', encoding='utf-8', newline='\n') as f:
        f.write(json.dumps(lang, ensure_ascii=False, indent=2) + ('\n' if raw.endswith('\n') else ''))

with open(os.path.join(ROOT, 'docs', 'journal-table.md'), 'w', encoding='utf-8', newline='\n') as f:
    f.write('# Записи журнала (создаёт tools/journal/gen.py)\n\nПравить — `tools/journal/entries.py`, потом запустить генератор.\n\n'
            '| Стадия | Раздел | Откуда | id | Заголовок |\n|---|---|---|---|---|\n')
    for e in sorted(mod.ENTRIES, key=lambda e: e['stage']):
        how = SOURCES[e['source']] + (', уровень %d' % e['bond'] if 'bond' in e else '') + (', после правды' if e.get('truth') else '')
        f.write('| %d | %s | %s | `%s` | %s |\n' % (e['stage'], e['section'], how, e['id'], e['ru'][0]))
count = {}
for e in mod.ENTRIES:
    count[e['stage']] = count.get(e['stage'], 0) + 1
print('записей:', len(mod.ENTRIES), count)

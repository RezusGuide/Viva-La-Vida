# Грубая стадия по рецептам сборки без игры: минимум по рецептам из максимума по ингредиентам (как RecipeStages
# в моде, но по сырым JSON рецептов из pack.json; таблиц добычи здесь нет). Нужна gen.py для поиска тупиков заранее —
# точная проверка в игре: /viva knowledge audit.
import collections
import json

d = None
tags = {}


def load(path):
    global d, tags
    with open(path, encoding='utf-8') as f:
        d = json.load(f)
    tags = d['tags']


def members(t, seen=None):
    seen = seen or set()
    if t in seen: return set()
    seen.add(t); out=set()
    for x in tags.get(t, ()):
        out |= members(x[1:], seen) if x.startswith('#') else {x}
    return out
RES = {'result','results','output','outputs'}
def ids(node, out):
    if isinstance(node, dict):
        if 'item' in node and isinstance(node['item'], str): out.append([node['item']]); return
        if 'tag' in node and isinstance(node['tag'], str): out.append(sorted(members(node['tag'])) or ['#'+node['tag']]); return
        if 'id' in node and isinstance(node['id'], str) and len(node)<=3: out.append([node['id']]); return
        for k,v in node.items():
            if k in RES or k in ('type','_id','_jar','conditions','neoforge:conditions','processingTime','category','group','pattern'): continue
            ids(v, out)
    elif isinstance(node, list):
        for v in node: ids(v, out)
def results(r):
    out=[]
    for k in RES:
        v=r.get(k)
        if v is None: continue
        for e in (v if isinstance(v,list) else [v]):
            if isinstance(e,str): out.append(e)
            elif isinstance(e,dict):
                x=e.get('id') or e.get('item')
                if isinstance(x,str): out.append(x)
    return out
def run(base, fixed, typestage, natural=()):
    """base(item)->config stage; fixed: dict item->stage (knowledge); typestage(ns)->stage;
    natural — предметы из таблиц добычи: стадия из конфига, рецепт её не поднимает (LootItems)."""
    fixed = dict(fixed)
    for i in natural:
        fixed.setdefault(i, base(i))
    plans=collections.defaultdict(list)
    for r in d['recipes']:
        t=r.get('type','');  ns=t.split(':')[0] if ':' in t else 'minecraft'
        need=[]; ids(r, need)
        need=[o for o in need if o]
        # нагрев чаши Create — горелка ифрита как неявный ингредиент (как RecipeHeat в моде)
        if str(r.get('heat_requirement', r.get('heatRequirement', ''))).lower() in ('heated', 'superheated'):
            need.append(['create:blaze_burner'])
        for res in results(r):
            if res in need and len(need)==1: continue
            plans[res].append((typestage(ns), need, r.get('_id')))
    st={}
    allitems=set(plans)|{x for ps in plans.values() for p in ps for o in p[1] for x in o}
    for i in allitems:
        st[i]= fixed.get(i, base(i) if i not in plans else 99)
    for _ in range(64):
        ch=False
        for i,ps in plans.items():
            if i in fixed: continue
            best=99; src=None
            for ts,need,rid in ps:
                v=ts
                for opts in need:
                    v=max(v, min((st.get(o, base(o)) for o in opts), default=99))
                if v<best: best,src=v,rid
            nv=max(base(i), best)
            if nv<st[i]: st[i]=nv; ch=True
        if not ch: break
    return st, plans

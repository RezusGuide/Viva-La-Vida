ServerEvents.loaded(event => {
  const REG = Java.loadClass('net.minecraft.core.registries.BuiltInRegistries')
  const server = event.server
  const out = { recipes: [], options: [], natural: [], entities: [], blocks: [], errors: [] }
  const dict = {}
  const id = i => String(REG.ITEM.getKey(i))
  let n = 0
  var v, res, need, ings, g, opts, names, key, it, st
  var all = server.getRecipeManager().getRecipes().iterator()
  while (all.hasNext()) {
    let h = all.next()
    n++
    try {
      v = h.value()
      res = v.getResultItem(server.registryAccess())
      if (res == null || res.isEmpty()) continue
      need = []
      ings = v.getIngredients().iterator()
      while (ings.hasNext()) {
        g = ings.next()
        names = []
        opts = g.getStackArray()
        for (let q of opts) names.push(id(q.getItem()))
        if (!names.length) { need.push(-1); continue }
        names.sort()
        key = names.join('|')
        if (dict[key] === undefined) { dict[key] = out.options.length; out.options.push(key) }
        need.push(dict[key])
      }
      out.recipes.push([String(h.id()), String(REG.RECIPE_TYPE.getKey(v.getType())), id(res.getItem()), need])
    } catch (e) { if (out.errors.length < 20) out.errors.push(String(h.id()) + ' ' + e) }
  }
  try { Java.loadClass('dev.rezus.vivacore.knowledge.LootItems').collect(server).forEach(i => { out.natural.push(id(i)) }) } catch (e) { out.errors.push('loot ' + e) }
  REG.ENTITY_TYPE.keySet().forEach(k => { out.entities.push(String(k)) })
  REG.BLOCK.keySet().forEach(k => { out.blocks.push(String(k)) })
  JsonIO.write('kubejs/viva_dump.json', out)
  console.info('VIVA DUMP ' + n + ' recipes, ' + out.recipes.length + ' kept, natural ' + out.natural.length + ', errors ' + out.errors.length + ' ' + out.errors.join(' ; '))
})

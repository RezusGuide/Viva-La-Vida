package dev.rezus.vivacore.client.compat;

import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/**
 * Jade: вместо неизвестного блока, моба или лежащего предмета — «???». Класс грузит сам Jade, без него не нужен.
 * Jade загружает плагины и на выделенном сервере — клиентских классов здесь быть не должно, всё в {@link JadeKnowledgeTooltip}.
 */
@WailaPlugin
public final class JadeKnowledgePlugin implements IWailaPlugin {
    /** Поздний порядок — после строк, которые добавили остальные моды. */
    private static final int LAST = 100_000;

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.addTooltipCollectedCallback(LAST, JadeKnowledgeTooltip::hideUnknown);
    }
}

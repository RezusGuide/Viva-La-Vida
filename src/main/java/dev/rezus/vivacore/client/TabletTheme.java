package dev.rezus.vivacore.client;

import dev.rezus.vivacore.VivaCore;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * Два вида планшета. Имена спрайтов одинаковые, отличаются папка и цвета текста. Картинки рисует
 * art/tablet/make_tablet.py → textures/gui/sprites/tablet/{warm,tech}.
 */
enum TabletTheme {
    WARM("warm", 0xFFF0C860, 0xFFEFE6CB, 0xFFA3B08F, 0xFFB4F07A),
    TECH("tech", 0xFF8FF5EC, 0xFFC9F2EF, 0xFF5FA8A8, 0xFF41E0D8);

    final int title, text, dim, accent;
    private final String folder;
    private final Map<String, ResourceLocation> sprites = new HashMap<>();

    TabletTheme(String folder, int title, int text, int dim, int accent) {
        this.folder = folder;
        this.title = title;
        this.text = text;
        this.dim = dim;
        this.accent = accent;
    }

    void draw(GuiGraphics g, String sprite, int x, int y, int w, int h) {
        g.blitSprite(sprites.computeIfAbsent(sprite,
                s -> ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "tablet/" + folder + "/" + s)), x, y, w, h);
    }
}

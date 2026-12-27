package de.dropschutz;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;

/** Gemeinsames Design aller Menüs. */
public class Ui {
    private static final int[] ACCENTS = {0xFF3DDC84, 0xFF4DA6FF, 0xFFFF5C5C, 0xFFB57BFF, 0xFFFFB02E};

    public static int accent() {
        return ACCENTS[Math.floorMod(Config.INSTANCE.color, ACCENTS.length)];
    }

    /** Rechteck mit abgerundeten Ecken. */
    public static void box(DrawContext c, int x1, int y1, int x2, int y2, int color) {
        c.fill(x1 + 2, y1, x2 - 2, y1 + 1, color);
        c.fill(x1 + 1, y1 + 1, x2 - 1, y1 + 2, color);
        c.fill(x1, y1 + 2, x2, y2 - 2, color);
        c.fill(x1 + 1, y2 - 2, x2 - 1, y2 - 1, color);
        c.fill(x1 + 2, y2 - 1, x2 - 2, y2, color);
    }

    public static void background(DrawContext c, int width, int height) {
        c.fillGradient(0, 0, width, height, 0xE8120F1C, 0xE826163A);
    }

    /** Übermalt die grauen Standardknöpfe. Inaktiv = gewählter Reiter. */
    public static void buttons(Screen screen, DrawContext c) {
        var font = MinecraftClient.getInstance().textRenderer;
        for (Element element : screen.children()) {
            if (!(element instanceof ButtonWidget b)) continue;
            int x = b.getX(), y = b.getY(), w = b.getWidth(), h = b.getHeight();
            int border = !b.active || b.isHovered() ? accent() : 0xFF3A3350;
            box(c, x, y, x + w, y + h, border);
            box(c, x + 1, y + 1, x + w - 1, y + h - 1, b.isHovered() ? 0xFF332A4A : 0xFF1D1829);
            if (!b.active) c.fill(x + 4, y + h - 3, x + w - 4, y + h - 1, accent());
            c.drawCenteredTextWithShadow(font, b.getMessage(), x + w / 2, y + (h - 8) / 2, 0xFFF2EEFF);
        }
    }
}

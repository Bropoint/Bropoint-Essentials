package de.dropschutz;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import java.util.function.Consumer;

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

    // ---- Gemeinsames Querformat-Fenster, gleiche Maße wie bei den Items ----

    public static int winW(int width) { return Math.min(width - 12, 600); }
    public static int winH(int height) { return Math.min(height - 10, 340); }
    public static int x0(int width) { return (width - winW(width)) / 2; }
    public static int y0(int height) { return (height - winH(height)) / 2; }

    /** Fensterrahmen mit Trennlinie zur Seitenleiste. */
    public static void frame(DrawContext c, int width, int height, String title) {
        int x = x0(width), y = y0(height), right = x + winW(width), bottom = y + winH(height);
        c.fill(0, 0, width, height, 0x90000000);
        box(c, x - 1, y - 1, right + 1, bottom + 1, 0xFF4A3F66);
        box(c, x, y, right, bottom, 0xF5120F1C);
        c.fillGradient(x + 84, y + 2, right - 2, bottom - 2, 0x00000000, accent() & 0x30FFFFFF);
        c.fill(x + 83, y + 6, x + 84, bottom - 6, 0xFF2E2745);
        var font = MinecraftClient.getInstance().textRenderer;
        c.drawTextWithShadow(font, "§lBROPOINT", x + 10, y + 10, accent());
        c.drawTextWithShadow(font, "Essentials", x + 10, bottom - 14, 0xFF6F6888);
        c.drawTextWithShadow(font, "§l" + title, x + 92, y + 10, 0xFFFFFFFF);
    }

    /** Reiter links. active: 1 = Anti-Drop, 2 = Pop Chams. */
    public static void sidebar(int width, int height, int active, Consumer<ButtonWidget> add) {
        String[] names = {"Items", "Anti-Drop", "Pop Chams"};
        for (int i = 0; i < names.length; i++) {
            int n = i;
            ButtonWidget b = ButtonWidget.builder(Text.literal(names[i]), k -> MinecraftClient.getInstance()
                    .setScreen(n == 0 ? new StyleScreen() : n == 1 ? new MenuScreen() : new ChamsScreen()))
                    .dimensions(x0(width) + 6, y0(height) + 28 + i * 20, 72, 16).build();
            b.active = i != active;
            add.accept(b);
        }
    }
}

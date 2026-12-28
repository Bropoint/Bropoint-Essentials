package de.dropschutz;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.util.Identifier;
import java.util.function.Consumer;

/** Gemeinsames Design aller Menüs. */
public class Ui {
    private static final java.util.Map<String, float[]> ANIM = new java.util.HashMap<>();
    private static long lastDraw, openedAt;

    /** Gleitet weich zum Zielwert, unabhängig von den FPS. */
    public static float ease(String key, float target) {
        long now = System.nanoTime();
        float[] v = ANIM.computeIfAbsent(key, k -> new float[]{target, 0f});
        float seconds = v[1] == 0f ? 0f : Math.min(0.1f, (now / 1_000_000 % 1_000_000 - v[1]) / 1000f);
        v[1] = now / 1_000_000 % 1_000_000;
        v[0] += (target - v[0]) * (1f - (float) Math.exp(-14f * Math.max(0f, seconds)));
        return v[0];
    }

    /** Mischt zwei ARGB-Farben. */
    public static int mix(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int out = 0;
        for (int bit = 0; bit <= 24; bit += 8) {
            out |= (int) ((a >>> bit & 255) * (1 - t) + (b >>> bit & 255) * t) << bit;
        }
        return out;
    }

    private static final Identifier LOGO = Identifier.of("dropschutz", "icon.png");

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
            boolean chosen = !b.active;
            float h2 = ease("button" + x + "," + y, b.isHovered() ? 1f : 0f);
            float glow = chosen ? 1f : h2;
            box(c, x - 2, y - 2, x + w + 2, y + h + 2, mix(accent() & 0x00FFFFFF, accent() & 0x40FFFFFF, glow));
            box(c, x, y, x + w, y + h, mix(0xFF3A3350, accent(), glow));
            box(c, x + 1, y + 1, x + w - 1, y + h - 1, 0xFF1D1829);
            c.fillGradient(x + 2, y + 2, x + w - 2, y + h - 2,
                    chosen ? accent() & 0xC0FFFFFF : mix(0xFF2A2340, 0xFF453870, h2),
                    chosen ? accent() & 0x60FFFFFF : 0xFF1D1829);
            // Unterstrich wächst beim Darüberfahren aus der Mitte
            int line = (int) ((w / 2 - 6) * glow);
            if (line > 0) c.fill(x + w / 2 - line, y + h - 2, x + w / 2 + line, y + h - 1, accent());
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
        long now = System.currentTimeMillis();
        if (now - lastDraw > 250) openedAt = now; // Menü wurde neu geöffnet
        lastDraw = now;
        float left = 1f - Math.min(1f, (now - openedAt) / 260f);
        c.fill(0, 0, width, height, mix(0xA0000000, 0x00000000, left));
        // Sanft schwebende Lichtpunkte im Hintergrund
        for (int i = 0; i < 36; i++) {
            double t = now / 1000.0 * (0.15 + i % 5 * 0.04) + i * 1.7;
            int px = (int) ((i * 97 % 101) / 101.0 * width + Math.sin(t) * 14);
            int py = (int) (height - (now / 90 * (1 + i % 3) / 2 + i * 53) % (height + 20));
            box(c, px, py, px + 4, py + 4, mix(accent() & 0x00FFFFFF, accent() & 0x70FFFFFF, (float) Math.abs(Math.sin(t * 2))));
        }
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(0f, left * left * left * 24f);
        for (int i = 6; i > 1; i -= 2) box(c, x - i, y - i + 2, right + i, bottom + i + 2, 0x28000000);
        box(c, x - 1, y - 1, right + 1, bottom + 1, accent() & 0xA0FFFFFF);
        box(c, x, y, right, bottom, 0xF5120F1C);
        c.fillGradient(x + 84, y + 2, right - 2, bottom - 2, 0x00000000, accent() & 0x30FFFFFF);
        c.fillGradient(x + 2, y + 2, right - 2, y + 26, accent() & 0x38FFFFFF, 0x00000000);
        c.fill(x + 6, y, right - 6, y + 1, accent());
        c.fill(x + 83, y + 6, x + 84, bottom - 6, 0xFF2E2745);
        var font = MinecraftClient.getInstance().textRenderer;
        c.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO, x + 6, y + 6, 0f, 0f, 16, 16, 128, 128, 128, 128);
        c.drawTextWithShadow(font, "§lBROPOINT", x + 25, y + 10, accent());
        c.drawTextWithShadow(font, "Essentials", x + 10, bottom - 14, 0xFF6F6888);
        c.drawTextWithShadow(font, "§l" + title, x + 92, y + 10, 0xFFFFFFFF);
    }

    /** Beendet die Einblend-Bewegung, immer am Ende von render aufrufen. */
    public static void end(DrawContext c) {
        c.getMatrices().popMatrix();
    }

    /** Reiter links. active: 1 = Anti-Drop, 2 = Pop Chams. */
    public static void sidebar(int width, int height, int active, Consumer<ButtonWidget> add) {
        String[] names = {"Items", "Anti-Drop", "Pop Chams", "Scroll"};
        for (int i = 0; i < names.length; i++) {
            int n = i;
            ButtonWidget b = ButtonWidget.builder(Text.literal(names[i]), k -> MinecraftClient.getInstance()
                    .setScreen(n == 0 ? new StyleScreen() : n == 1 ? new MenuScreen() : n == 2 ? new ChamsScreen() : new HotbarScreen()))
                    .dimensions(x0(width) + 6, y0(height) + 28 + i * 20, 72, 16).build();
            b.active = i != active;
            add.accept(b);
        }
    }
}

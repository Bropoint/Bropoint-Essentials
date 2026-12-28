package de.dropschutz;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class ChamsScreen extends Screen {
    private final Config c = Config.INSTANCE;

    public ChamsScreen() {
        super(Text.literal("Totem Pop Chams"));
    }

    @Override
    protected void init() {
        row(0, "Chams: " + (c.chams ? "AN" : "AUS"), () -> c.chams = !c.chams);
        row(1, "Auch bei mir: " + (c.chamsSelf ? "Ja" : "Nein"), () -> c.chamsSelf = !c.chamsSelf);
        row(2, "Farbe: " + PopChams.COLOR_NAMES[Math.floorMod(c.chamsColor, 8)], () -> c.chamsColor = (c.chamsColor + 1) % 8);
        row(3, "Liniendicke: " + new String[]{"Dünn", "Mittel", "Dick"}[c.chamsSize % 3], () -> c.chamsSize = (c.chamsSize + 1) % 3);
        row(4, "Dauer: " + new String[]{"0,5 s", "1,5 s", "3 s"}[c.chamsTime % 3], () -> c.chamsTime = (c.chamsTime + 1) % 3);
        row(5, "Aufsteigen: " + new String[]{"Aus", "Langsam", "Schnell"}[c.chamsRise % 3], () -> c.chamsRise = (c.chamsRise + 1) % 3);
        row(6, "Auf Standard", () -> {
            c.chams = c.chamsSelf = true;
            c.chamsColor = 0;
            c.chamsSize = c.chamsTime = c.chamsRise = 1;
        });
        addDrawableChild(ButtonWidget.builder(Text.literal("§aTesten"), b -> {
            PopChams.test();
            close();
        }).dimensions(center() - 100, Ui.y0(height) + 28 + 7 * 21, 200, 20).build());
        Ui.sidebar(width, height, 2, this::addDrawableChild);
    }

    private int center() {
        return Ui.x0(width) + 84 + (Ui.winW(width) - 84) / 2;
    }

    private void row(int i, String label, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> {
            action.run();
            c.save();
            clearAndInit();
        }).dimensions(center() - 100, Ui.y0(height) + 28 + i * 21, 200, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        Ui.frame(context, width, height, "Pop Chams");
        super.render(context, mouseX, mouseY, delta);
        Ui.buttons(this, context);
        Ui.end(context);
    }
}

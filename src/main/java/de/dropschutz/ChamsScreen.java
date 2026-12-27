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
        row(3, "Partikelgröße: " + new String[]{"Klein", "Mittel", "Groß"}[c.chamsSize % 3], () -> c.chamsSize = (c.chamsSize + 1) % 3);
        row(4, "Dauer: " + new String[]{"0,5 s", "1,5 s", "3 s"}[c.chamsTime % 3], () -> c.chamsTime = (c.chamsTime + 1) % 3);
        row(5, "Aufsteigen: " + new String[]{"Aus", "Langsam", "Schnell"}[c.chamsRise % 3], () -> c.chamsRise = (c.chamsRise + 1) % 3);
        row(6, "Art: " + PopChams.TYPE_NAMES[Math.floorMod(c.chamsType, 3)], () -> c.chamsType = (c.chamsType + 1) % 3);
        row(7, "Auf Standard", () -> {
            c.chamsType = 0;
            c.chams = c.chamsSelf = true;
            c.chamsColor = 0;
            c.chamsSize = c.chamsTime = c.chamsRise = 1;
        });
        addDrawableChild(ButtonWidget.builder(Text.literal("§aTesten"), b -> {
            PopChams.test();
            close();
        }).dimensions(width / 2 - 100, 40 + 8 * 21, 200, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Anti-Drop"), b -> client.setScreen(new MenuScreen()))
                .dimensions(width / 2 - 100, 8, 98, 16).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Bropoint Essentials"), b -> client.setScreen(new StyleScreen()))
                .dimensions(width / 2 + 2, 8, 118, 16).build());
    }

    private void row(int i, String label, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> {
            action.run();
            c.save();
            clearAndInit();
        }).dimensions(width / 2 - 100, 40 + i * 21, 200, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        Ui.background(context, width, height);
        Ui.box(context, width / 2 - 131, 2, width / 2 + 131, 231, 0xFF3A3350);
        Ui.box(context, width / 2 - 130, 3, width / 2 + 130, 230, 0xFF15111F);
        context.fill(width / 2 - 100, 38, width / 2 + 100, 39, Ui.accent());
        super.render(context, mouseX, mouseY, delta);
        Ui.buttons(this, context);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 28, Ui.accent());
    }
}

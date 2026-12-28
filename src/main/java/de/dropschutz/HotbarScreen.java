package de.dropschutz;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class HotbarScreen extends Screen {
    private static final String[] SPEEDS = {"Langsam", "Mittel", "Schnell"};
    private final Config c = Config.INSTANCE;

    public HotbarScreen() {
        super(Text.literal("Hotbar"));
    }

    @Override
    protected void init() {
        row(0, "Hotbar: " + (c.smoothScroll ? "§aAN" : "§cAUS"), () -> c.smoothScroll = !c.smoothScroll);
        row(1, "Chat: " + (c.smoothChat ? "§aAN" : "§cAUS"), () -> c.smoothChat = !c.smoothChat);
        row(2, "Bropoint-Menü: " + (c.smoothMenu ? "§aAN" : "§cAUS"), () -> c.smoothMenu = !c.smoothMenu);
        row(3, "Tempo: " + SPEEDS[Math.floorMod(c.smoothSpeed, 3)], () -> c.smoothSpeed = (c.smoothSpeed + 1) % 3);
        Ui.sidebar(width, height, 3, this::addDrawableChild);
    }

    private void row(int i, String label, Runnable action) {
        int center = Ui.x0(width) + 84 + (Ui.winW(width) - 84) / 2;
        addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> {
            action.run();
            c.save();
            clearAndInit();
        }).dimensions(center - 100, Ui.y0(height) + 34 + i * 23, 200, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        Ui.frame(context, width, height, "Smooth Scroll");
        super.render(context, mouseX, mouseY, delta);
        Ui.buttons(this, context);
        Ui.end(context);
    }
}

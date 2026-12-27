package de.dropschutz;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import java.util.*;

public class MenuScreen extends Screen {
    private static final int[] COLORS = {0xFF3DDC84, 0xFF4DA6FF, 0xFFFF5C5C, 0xFFB57BFF, 0xFFFFB02E};
    private static final String[] COLOR_NAMES = {"Grün", "Blau", "Rot", "Lila", "Orange"};
    private static final int[] SIZES = {18, 22, 28};
    private static final String[] SIZE_NAMES = {"Klein", "Mittel", "Groß"};
    private static final int WIDTH = 260, TOP = 100;

    private final Config config = Config.INSTANCE;
    private final List<Item> shown = new ArrayList<>();
    private String query = "";
    private int scroll;

    public MenuScreen() {
        super(Text.literal("Bropoint Essentials"));
    }

    @Override
    protected void init() {
        int x = (width - WIDTH) / 2;
        button(x, 24, "Schutz: " + (config.enabled ? "§aAN" : "§cAUS"), () -> config.enabled = !config.enabled);
        button(x + 132, 24, "Doppel-Q: " + (config.doubleQ ? "§aAN" : "§cAUS"), () -> config.doubleQ = !config.doubleQ);
        button(x, 48, "Farbe: " + COLOR_NAMES[color()], () -> config.color = (color() + 1) % COLORS.length);
        button(x + 132, 48, "Größe: " + SIZE_NAMES[size()], () -> config.size = (size() + 1) % SIZES.length);

        TextFieldWidget search = new TextFieldWidget(textRenderer, x, 74, WIDTH, 18, Text.literal("Suche"));
        search.setPlaceholder(Text.literal("Item suchen..."));
        search.setText(query);
        search.setChangedListener(s -> { query = s; scroll = 0; filter(); });
        addDrawableChild(search);
        ButtonWidget antiDrop = ButtonWidget.builder(Text.literal("Anti-Drop"), b -> {})
                .dimensions(x, 6, 70, 16).build();
        antiDrop.active = false;
        addDrawableChild(antiDrop);
        addDrawableChild(ButtonWidget.builder(Text.literal("§6Bropoint Essentials"),
                b -> client.setScreen(new StyleScreen())).dimensions(x + 72, 6, 116, 16).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Pop Chams"),
                b -> client.setScreen(new ChamsScreen())).dimensions(x + 190, 6, 70, 16).build());
        filter();
    }

    private int color() { return Math.floorMod(config.color, COLORS.length); }
    private int size() { return Math.floorMod(config.size, SIZES.length); }
    private int cell() { return SIZES[size()]; }
    private int columns() { return WIDTH / cell(); }
    private int rows() { return Math.max(1, (height - TOP - 20) / cell()); }
    private int left() { return (width - columns() * cell()) / 2; }

    private void button(int x, int y, String label, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> {
            action.run();
            config.save();
            clearAndInit();
        }).dimensions(x, y, 128, 20).build());
    }

    private static String id(Item item) {
        return Registries.ITEM.getId(item).toString();
    }

    private void filter() {
        shown.clear();
        String q = query.toLowerCase(Locale.ROOT);
        for (Item item : Registries.ITEM) {
            if (item == Items.AIR) continue;
            if (id(item).contains(q) || new ItemStack(item).getName().getString().toLowerCase(Locale.ROOT).contains(q))
                shown.add(item);
        }
        // Geschützte zuerst, dann Items aus dem eigenen Inventar
        shown.sort(Comparator.comparingInt(item -> config.items.contains(id(item)) ? 0 : owned(item) ? 1 : 2));
    }

    private boolean owned(Item item) {
        if (client == null || client.player == null) return false;
        var inv = client.player.getInventory();
        for (int i = 0; i < inv.size(); i++) if (inv.getStack(i).isOf(item)) return true;
        return false;
    }

    private Item itemAt(double mx, double my) {
        if (mx < left() || my < TOP) return null;
        int col = (int) ((mx - left()) / cell()), row = (int) ((my - TOP) / cell());
        if (col >= columns() || row >= rows()) return null;
        int i = (row + scroll) * columns() + col;
        return i < shown.size() ? shown.get(i) : null;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        int x = (width - WIDTH) / 2, accent = COLORS[color()], cell = cell();
        Ui.background(context, width, height);
        Ui.box(context, x - 9, 1, x + WIDTH + 9, height - 3, 0xFF3A3350);
        Ui.box(context, x - 8, 2, x + WIDTH + 8, height - 4, 0xFF15111F);
        context.fill(x - 8, 2, x + WIDTH + 8, 4, accent);
        super.render(context, mouseX, mouseY, delta);
        Ui.buttons(this, context);

        for (int n = 0; n < rows() * columns(); n++) {
            int i = scroll * columns() + n;
            if (i >= shown.size()) break;
            Item item = shown.get(i);
            int cx = left() + n % columns() * cell, cy = TOP + n / columns() * cell;
            context.fill(cx, cy, cx + cell - 1, cy + cell - 1, config.items.contains(id(item)) ? accent : 0x40FFFFFF);
            var matrices = context.getMatrices();
            matrices.pushMatrix();
            matrices.translate(cx + 1, cy + 1);
            matrices.scale((cell - 3) / 16f, (cell - 3) / 16f);
            context.drawItem(new ItemStack(item), 0, 0);
            matrices.popMatrix();
        }
        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal(config.items.size() + " geschützt · Klick zum Auswählen"), width / 2, height - 15, 0xFFAAAAAA);
        Item hovered = itemAt(mouseX, mouseY);
        if (hovered != null) context.drawTooltip(textRenderer, new ItemStack(hovered).getName(), mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        Item item = itemAt(click.x(), click.y());
        if (item != null && click.button() == 0) {
            if (!config.items.remove(id(item))) config.items.add(id(item));
            config.save();
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        int max = Math.max(0, (shown.size() + columns() - 1) / columns() - rows());
        scroll = Math.max(0, Math.min(max, scroll - (int) Math.signum(vertical)));
        return true;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}

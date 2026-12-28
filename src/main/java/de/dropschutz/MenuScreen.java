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

    private final Config config = Config.INSTANCE;
    private final List<Item> shown = new ArrayList<>();
    private String query = "";
    private int scroll;

    public MenuScreen() {
        super(Text.literal("Bropoint Essentials"));
    }

    @Override
    protected void init() {
        Ui.sidebar(width, height, 1, this::addDrawableChild);
        int x = areaX(), w = areaW() / 4, y = Ui.y0(height) + 28;
        button(x, y, w, "Schutz: " + (config.enabled ? "§aAN" : "§cAUS"), () -> config.enabled = !config.enabled);
        button(x + w, y, w, "Doppel-Q: " + (config.doubleQ ? "§aAN" : "§cAUS"), () -> config.doubleQ = !config.doubleQ);
        button(x + 2 * w, y, w, "Farbe: " + COLOR_NAMES[color()], () -> config.color = (color() + 1) % COLORS.length);
        button(x + 3 * w, y, w, "Größe: " + SIZE_NAMES[size()], () -> config.size = (size() + 1) % SIZES.length);

        TextFieldWidget search = new TextFieldWidget(textRenderer, x, y + 22, areaW() - 2, 16, Text.literal("Suche"));
        search.setPlaceholder(Text.literal("Item suchen..."));
        search.setText(query);
        search.setChangedListener(t -> { query = t; scroll = 0; filter(); });
        addDrawableChild(search);
        filter();
    }

    private int color() { return Math.floorMod(config.color, COLORS.length); }
    private int size() { return Math.floorMod(config.size, SIZES.length); }
    private int cell() { return SIZES[size()]; }
    private int areaX() { return Ui.x0(width) + 92; }
    private int areaW() { return Ui.winW(width) - 100; }
    private int top() { return Ui.y0(height) + 72; }
    private int columns() { return Math.max(1, areaW() / cell()); }
    private int rows() { return Math.max(1, (Ui.y0(height) + Ui.winH(height) - 20 - top()) / cell()); }
    private int left() { return areaX() + (areaW() - columns() * cell()) / 2; }

    private void button(int x, int y, int w, String label, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> {
            action.run();
            config.save();
            clearAndInit();
        }).dimensions(x, y, w - 2, 16).build());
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
        if (mx < left() || my < top()) return null;
        int col = (int) ((mx - left()) / cell()), row = (int) ((my - top()) / cell());
        if (col >= columns() || row >= rows()) return null;
        int i = (row + scroll) * columns() + col;
        return i < shown.size() ? shown.get(i) : null;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        int accent = COLORS[color()], cell = cell();
        Ui.frame(context, width, height, "Anti-Drop");
        super.render(context, mouseX, mouseY, delta);
        Ui.buttons(this, context);

        for (int n = 0; n < rows() * columns(); n++) {
            int i = scroll * columns() + n;
            if (i >= shown.size()) break;
            Item item = shown.get(i);
            int cx = left() + n % columns() * cell, cy = top() + n / columns() * cell;
            context.fill(cx, cy, cx + cell - 1, cy + cell - 1, config.items.contains(id(item)) ? accent : 0x40FFFFFF);
            var matrices = context.getMatrices();
            matrices.pushMatrix();
            matrices.translate(cx + 1, cy + 1);
            matrices.scale((cell - 3) / 16f, (cell - 3) / 16f);
            context.drawItem(new ItemStack(item), 0, 0);
            matrices.popMatrix();
        }
        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal(config.items.size() + " geschützt · Klick zum Auswählen"), areaX() + areaW() / 2, Ui.y0(height) + Ui.winH(height) - 14, 0xFFAAAAAA);
        Item hovered = itemAt(mouseX, mouseY);
        if (hovered != null) context.drawTooltip(textRenderer, new ItemStack(hovered).getName(), mouseX, mouseY);
        Ui.end(context);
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

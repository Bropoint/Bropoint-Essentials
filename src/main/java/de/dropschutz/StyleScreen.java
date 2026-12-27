package de.dropschutz;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.resource.ResourcePackManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Bropoint Essentials: Texturen aus den eigenen Packs pro Kategorie mischen. */
public class StyleScreen extends Screen {
    private static final String OUTPUT = "Bropoint-Mix";
    private static final int CARD_W = 40, CARD_H = 42;

    // Eigene Farbstile: werden aus den Originaltexturen erzeugt
    private static final String COLOR = "farbe:";
    private static final Map<String, Integer> TINTS = new LinkedHashMap<>();
    static {
        String[] names = {"Weiß", "Silber", "Grau", "Schwarz", "Rot", "Koralle", "Orange", "Pfirsich", "Gelb", "Beige",
                "Braun", "Grün", "Dunkelgrün", "Mint", "Türkis", "Himmelblau", "Blau", "Dunkelblau", "Lavendel",
                "Lila", "Violett", "Magenta", "Pink", "Altrosa", "Wein"};
        int[] rgb = {0xFFFFFF, 0xC0C8D0, 0x808080, 0x303030, 0xE53935, 0xFF7F66, 0xFF8C1A, 0xFFC19E, 0xFFE433, 0xE8D8B0,
                0x8D5A34, 0x43C443, 0x1F6B35, 0x7DFFC4, 0x22D3C5, 0x7CCBFF, 0x3366FF, 0x23308F, 0xB9A3FF,
                0x9B4DCA, 0x7A2BFF, 0xE733C8, 0xFF8AD0, 0xC88A95, 0x8E1B3A};
        for (int i = 0; i < names.length; i++) TINTS.put(names[i], rgb[i]);
    }

    private record Category(String group, String sub, Item icon, String preview, Pattern pattern) {
        String name() { return sub.isEmpty() ? group : group + " " + sub; }
    }
    private record Preview(Identifier id, int w, int h, int fullHeight) {}

    private static final List<Category> CATEGORIES = new ArrayList<>();
    private static final List<String> GROUPS = new ArrayList<>();
    static {
        cat("XP-Flaschen", "", Items.EXPERIENCE_BOTTLE, "item/experience_bottle", "item/experience_bottle");
        cat("Goldäpfel", "", Items.GOLDEN_APPLE, "item/golden_apple", "item/(enchanted_)?golden_apple");
        String[] mats = {"Netherite", "Diamant", "Eisen", "Gold", "Kupfer", "Stein", "Holz"};
        String[] ids = {"netherite", "diamond", "iron", "golden", "copper", "stone", "wooden"};
        String[][] tools = {{"Schwerter", "sword"}, {"Spitzhacken", "pickaxe"}, {"Äxte", "axe"}, {"Schaufeln", "shovel"}, {"Hacken", "hoe"}};
        Item[] toolIcons = {Items.DIAMOND_SWORD, Items.DIAMOND_PICKAXE, Items.DIAMOND_AXE, Items.DIAMOND_SHOVEL, Items.DIAMOND_HOE};
        for (int t = 0; t < tools.length; t++) {
            for (int m = 0; m < mats.length; m++) {
                String file = "item/" + ids[m] + "_" + tools[t][1];
                cat(tools[t][0], mats[m], toolIcons[t], file, file);
            }
        }
        String[][] armor = {{"Netherite", "netherite", "netherite"}, {"Diamant", "diamond", "diamond"}, {"Eisen", "iron", "iron"},
                {"Gold", "golden", "gold"}, {"Kupfer", "copper", "copper"}, {"Kette", "chainmail", "chainmail"}, {"Leder", "leather", "leather"}};
        for (String[] m : armor) {
            cat("Rüstung", m[0], Items.DIAMOND_CHESTPLATE, "item/" + m[1] + "_chestplate",
                    "(item/" + m[1] + "_(helmet|chestplate|leggings|boots)|entity/equipment/humanoid(_leggings)?/" + m[2] + "(_overlay)?)");
        }
        cat("Bogen", "", Items.BOW, "item/bow", "item/bow(_pulling_.)?");
        cat("Armbrust", "", Items.CROSSBOW, "item/crossbow_standby", "item/crossbow_.*");
        cat("Schild", "", Items.SHIELD, "entity/shield_base_nopattern", "entity/shield_base(_nopattern)?");
        cat("Totems", "", Items.TOTEM_OF_UNDYING, "item/totem_of_undying", "item/totem_of_undying");
        cat("Enderperlen", "", Items.ENDER_PEARL, "item/ender_pearl", "item/ender_pearl");
        cat("Endkristalle", "", Items.END_CRYSTAL, "item/end_crystal", "(item/end_crystal|entity/end_crystal/.*)");
        cat("Anker", "", Items.RESPAWN_ANCHOR, "block/respawn_anchor_side4", "block/respawn_anchor.*");
        cat("Obsidian", "", Items.OBSIDIAN, "block/obsidian", "block/(crying_)?obsidian");
        cat("Glowstone", "", Items.GLOWSTONE, "block/glowstone", "block/glowstone");
        cat("Elytra", "", Items.ELYTRA, "item/elytra", "(item/elytra|entity/equipment/wings/elytra)");
        cat("Herzen", "", Items.RED_DYE, "gui/sprites/hud/heart/full", "gui/sprites/hud/heart/(hardcore_)?(full|half)(_blinking)?");
        cat("Hotbar & GUI", "", Items.CHEST, "gui/sprites/hud/hotbar", "gui/.*");
        cat("Grasblock", "", Items.GRASS_BLOCK, "block/grass_block_side", "block/grass_block_(side|side_overlay|top)");
    }

    private static void cat(String group, String sub, Item icon, String preview, String regex) {
        CATEGORIES.add(new Category(group, sub, icon, preview + ".png", Pattern.compile(regex + "\\.png(\\.mcmeta)?")));
        if (!GROUPS.contains(group)) GROUPS.add(group);
    }

    private static int currentSub;
    private static int current;
    private final Map<Category, List<String>> options = new HashMap<>();
    private final Map<String, Preview> previews = new HashMap<>();
    private String query = "";
    private boolean onlyFavorites, dirty;
    private int scroll, imageCounter;

    public StyleScreen() {
        super(Text.literal("Bropoint Essentials"));
        scan();
    }

    private static Path packDir() {
        return FabricLoader.getInstance().getGameDir().resolve("resourcepacks");
    }

    private interface PackAction {
        void run(Path textures) throws IOException;
    }

    /** Öffnet ein Pack (Ordner oder ZIP) und gibt den textures-Ordner weiter. */
    private static void open(Path pack, PackAction action) throws IOException {
        if (Files.isDirectory(pack)) {
            Path textures = pack.resolve("assets/minecraft/textures");
            if (Files.isDirectory(textures)) action.run(textures);
        } else if (pack.toString().toLowerCase(Locale.ROOT).endsWith(".zip")) {
            try (FileSystem zip = FileSystems.newFileSystem(pack)) {
                Path textures = zip.getPath("assets/minecraft/textures");
                if (Files.isDirectory(textures)) action.run(textures);
            }
        }
    }

    private static List<Path> files(Path textures, Pattern pattern) throws IOException {
        try (Stream<Path> walk = Files.walk(textures)) {
            return walk.filter(Files::isRegularFile)
                    .filter(f -> pattern.matcher(textures.relativize(f).toString().replace('\\', '/')).matches())
                    .toList();
        }
    }

    private void scan() {
        CATEGORIES.forEach(c -> {
            List<String> list = new ArrayList<>(List.of(""));
            TINTS.keySet().forEach(name -> list.add(COLOR + name));
            list.add(COLOR + "Regenbogen");
            for (String effect : EFFECTS) {
                for (String color : EFFECT_COLORS) list.add(COLOR + effect + " " + color);
            }
            options.put(c, list);
        });
        try (Stream<Path> packs = Files.list(packDir())) {
            for (Path pack : packs.sorted().toList()) {
                String name = pack.getFileName().toString();
                if (name.startsWith(OUTPUT)) continue;
                try {
                    open(pack, textures -> {
                        for (Category c : CATEGORIES) {
                            if (!files(textures, c.pattern()).isEmpty()) options.get(c).add(name);
                        }
                    });
                } catch (Exception e) {
                    System.err.println("Bropoint: Pack nicht lesbar: " + name + " " + e);
                }
            }
        } catch (IOException e) {
            System.err.println("Bropoint: resourcepacks nicht lesbar " + e);
        }
    }

    private List<Category> variants() {
        return CATEGORIES.stream().filter(c -> c.group().equals(GROUPS.get(current))).toList();
    }

    private Category category() {
        List<Category> v = variants();
        return v.get(Math.min(currentSub, v.size() - 1));
    }

    private String selected(Category c) {
        String pack = Config.INSTANCE.styles.getOrDefault(c.name(), "");
        return options.get(c).contains(pack) ? pack : "";
    }

    private static String title(String pack) {
        if (pack.startsWith(COLOR)) return pack.substring(COLOR.length());
        return pack.isEmpty() ? "Standard" : pack.replaceAll("§.", "").replace(".zip", "");
    }

    private String favoriteKey(String pack) { return category().name() + "/" + pack; }

    private List<String> shown() {
        String q = query.toLowerCase(Locale.ROOT);
        return options.get(category()).stream()
                .filter(p -> title(p).toLowerCase(Locale.ROOT).contains(q))
                .filter(p -> !onlyFavorites || Config.INSTANCE.favorites.contains(favoriteKey(p)))
                .toList();
    }

    // ---- Vorschaubilder ----

    private Preview preview(String pack) {
        if (!previews.containsKey(pack)) previews.put(pack, load(pack, category()));
        return previews.get(pack);
    }

    private Preview load(String pack, Category c) {
        NativeImage[] image = {null};
        try {
            if (!pack.isEmpty() && !pack.startsWith(COLOR)) {
                open(packDir().resolve(pack), textures -> {
                    Path file = textures.resolve(c.preview());
                    if (!Files.exists(file)) {
                        List<Path> other = files(textures, c.pattern()).stream()
                                .filter(p -> p.toString().endsWith(".png")).sorted().toList();
                        if (other.isEmpty()) return;
                        file = other.get(0);
                    }
                    try (InputStream in = Files.newInputStream(file)) {
                        image[0] = NativeImage.read(in);
                    }
                });
            }
            if (image[0] == null) {
                var original = client.getDefaultResourcePack()
                        .open(ResourceType.CLIENT_RESOURCES, Identifier.ofVanilla("textures/" + c.preview()));
                if (original == null) return null;
                try (InputStream in = original.get()) {
                    image[0] = NativeImage.read(in);
                }
            }
        } catch (Exception e) {
            System.err.println("Bropoint: keine Vorschau " + pack + " " + e);
            return null;
        }
        if (pack.startsWith(COLOR)) paint(image[0], pack.substring(COLOR.length()), c.preview());
        int w = image[0].getWidth(), h = image[0].getHeight();
        Identifier id = Identifier.of("dropschutz", "preview/" + imageCounter++);
        client.getTextureManager().registerTexture(id,
                new NativeImageBackedTexture(() -> "bropoint-preview", image[0]));
        return new Preview(id, w, Math.min(w, h), h); // animiert: nur erstes Bild
    }

    private static final String[] EFFECTS = {"Neon", "Rahmen", "Glas", "Verlauf", "Streifen", "Punkte", "Karo", "Mini"};
    private static final String[] EFFECT_COLORS = {"Weiß", "Rot", "Gelb", "Grün", "Türkis", "Blau", "Lila", "Pink"};

    private static int shade(int rgb, float f) {
        int r = Math.min(255, (int) ((rgb >> 16 & 255) * f));
        int g = Math.min(255, (int) ((rgb >> 8 & 255) * f));
        int b = Math.min(255, (int) ((rgb & 255) * f));
        return r << 16 | g << 8 | b;
    }

    private static boolean clear(int[] px, int w, int x, int y) {
        return x < 0 || y < 0 || x >= w || y >= px.length / w || (px[y * w + x] >>> 24) == 0;
    }

    /** Wendet Farbe oder Effekt an. Animierte Texturen: jedes Einzelbild ist w x w groß. */
    private static void paint(NativeImage image, String style, String path) {
        String[] parts = style.split(" ");
        String effect = parts.length > 1 ? parts[0] : style.equals("Regenbogen") ? style : "";
        int rgb = TINTS.getOrDefault(parts[parts.length - 1], 0xFFFFFF);
        int w = image.getWidth(), h = image.getHeight();
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) px[y * w + x] = image.getColorArgb(x, y);
        }
        boolean item = path.startsWith("item/");
        int step = Math.max(1, w / 16), frame = Math.min(w, h);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int fy = y % frame, source = px[y * w + x];
                if (effect.equals("Mini") && item) {
                    int sx = (x - w / 5) * 5 / 3, sy = (fy - frame / 5) * 5 / 3;
                    boolean inside = x >= w / 5 && fy >= frame / 5 && sx < w && sy < frame;
                    source = inside ? px[(y - fy + sy) * w + sx] : 0;
                }
                int alpha = source >>> 24;
                float light = (0.3f * (source >> 16 & 255) + 0.59f * (source >> 8 & 255) + 0.11f * (source & 255)) / 255f;
                float f = 0.25f + 1.15f * light;
                int cx = x / step, cy = fy / step;
                int out = shade(rgb, f);
                boolean edge = clear(px, w, x - step, y) || clear(px, w, x + step, y)
                        || clear(px, w, x, y - step) || clear(px, w, x, y + step) || fy < step || fy >= frame - step;
                switch (effect) {
                    case "Regenbogen" -> out = shade(java.awt.Color.HSBtoRGB((cx + cy) / 24f, 0.75f, 1f), f);
                    case "Neon" -> out = edge ? shade(rgb, 1.3f) : shade(rgb, 0.12f + 0.3f * light);
                    case "Rahmen" -> {
                        if (!edge) {
                            if (item) alpha = 0;
                            out = shade(rgb, 0.1f);
                        }
                    }
                    case "Glas" -> {
                        if (!edge) alpha = alpha * 2 / 5;
                    }
                    case "Verlauf" -> {
                        float t = (float) fy / frame;
                        int other = (rgb << 8 | rgb >>> 16) & 0xFFFFFF;
                        int mixed = 0;
                        for (int bit = 0; bit <= 16; bit += 8) {
                            mixed |= (int) ((rgb >> bit & 255) * (1 - t) + (other >> bit & 255) * t) << bit;
                        }
                        out = shade(mixed, f);
                    }
                    case "Streifen" -> {
                        if ((cx + cy) / 2 % 2 == 0) out = shade(0xFFFFFF, f);
                    }
                    case "Punkte" -> {
                        if (cx % 4 == 1 && cy % 4 == 1 || cx % 4 == 3 && cy % 4 == 3) out = shade(0xFFFFFF, f);
                    }
                    case "Karo" -> {
                        if ((cx / 2 + cy / 2) % 2 == 0) out = shade(rgb, f * 0.45f);
                    }
                    default -> { }
                }
                // Obsidian: dunkle Grundtextur behalten, nur die hellen Stellen einfärben
                if (path.contains("obsidian") && !effect.equals("Neon") && !effect.equals("Rahmen")) {
                    float t = Math.max(0f, Math.min(1f, (light - 0.045f) / 0.11f));
                    int bright = shade(out, 1.9f), mixed = 0;
                    for (int bit = 0; bit <= 16; bit += 8) {
                        mixed |= (int) ((source >> bit & 255) * (1 - t) + (bright >> bit & 255) * t) << bit;
                    }
                    out = mixed;
                }
                image.setColorArgb(x, y, alpha << 24 | out);
            }
        }
    }

    /** Schreibt die eingefärbten Originaltexturen einer Kategorie ins Mix-Pack. */
    private void writeTinted(Category category, String style, Path target) throws IOException {
        IOException[] error = {null};
        client.getDefaultResourcePack().findResources(ResourceType.CLIENT_RESOURCES, "minecraft", "textures",
                (id, supplier) -> {
                    String path = id.getPath().substring("textures/".length());
                    if (!category.pattern().matcher(path).matches()) return;
                    Path to = target.resolve(path);
                    try (InputStream in = supplier.get()) {
                        Files.createDirectories(to.getParent());
                        if (path.endsWith(".mcmeta")) {
                            Files.copy(in, to, StandardCopyOption.REPLACE_EXISTING);
                        } else {
                            try (NativeImage image = NativeImage.read(in)) {
                                paint(image, style, path);
                                image.writeTo(to);
                            }
                        }
                    } catch (IOException e) {
                        error[0] = e;
                    }
                });
        if (error[0] != null) throw error[0];
    }

    private void unload() {
        for (Preview p : previews.values()) {
            if (p != null) client.getTextureManager().destroyTexture(p.id());
        }
        previews.clear();
    }

    @Override
    public void removed() {
        unload();
    }

    // ---- Oberfläche ----

    private static final int ROW = 18;
    private int listScroll;

    private int winW() { return Math.min(width - 12, 600); }
    private int winH() { return Math.min(height - 10, 340); }
    private int x0() { return (width - winW()) / 2; }
    private int y0() { return (height - winH()) / 2; }
    private int gridX() { return x0() + 188; }
    private int gridY() { return y0() + (variants().size() > 1 ? 50 : 30); }
    private int columns() { return Math.max(1, (winW() - 194) / CARD_W); }
    private int rows() { return Math.max(1, (y0() + winH() - 28 - gridY()) / CARD_H); }
    private int listRows() { return Math.max(1, (winH() - 12) / ROW); }

    private void button(String label, int x, int y, int w, boolean active, Runnable action) {
        ButtonWidget b = ButtonWidget.builder(Text.literal(label), k -> action.run()).dimensions(x, y, w, 16).build();
        b.active = active;
        addDrawableChild(b);
    }

    private void switchTo(Screen next) {
        if (dirty) apply();
        client.setScreen(next);
    }

    @Override
    protected void init() {
        int x = x0(), y = y0(), right = x + winW(), bottom = y + winH();
        button("Items", x + 6, y + 28, 72, false, () -> {});
        button("Anti-Drop", x + 6, y + 48, 72, true, () -> switchTo(new MenuScreen()));
        button("Pop Chams", x + 6, y + 68, 72, true, () -> switchTo(new ChamsScreen()));

        TextFieldWidget search = new TextFieldWidget(textRenderer, right - 98, y + 7, 90, 14, Text.literal("Suche"));
        search.setPlaceholder(Text.literal("Suchen..."));
        search.setText(query);
        search.setChangedListener(t -> { query = t; scroll = 0; });
        addDrawableChild(search);

        List<Category> v = variants();
        if (v.size() > 1) {
            int w = Math.min(52, (winW() - 194) / v.size());
            for (int i = 0; i < v.size(); i++) {
                int n = i;
                button(v.get(i).sub(), gridX() + i * w, y + 28, w - 2, i != currentSub, () -> {
                    currentSub = n;
                    scroll = 0;
                    unload();
                    clearAndInit();
                });
            }
        }

        button(onlyFavorites ? "§e★" : "☆", gridX(), bottom - 22, 18, true, () -> {
            onlyFavorites = !onlyFavorites;
            scroll = 0;
            clearAndInit();
        });
        button("Auf Standard", right - 156, bottom - 22, 80, true, () -> {
            variants().forEach(c -> Config.INSTANCE.styles.remove(c.name()));
            Config.INSTANCE.save();
            dirty = true;
        });
        button("§aAnwenden", right - 72, bottom - 22, 66, true, () -> {
            if (dirty) apply();
        });
    }

    private Item groupIcon(String group) {
        return CATEGORIES.stream().filter(k -> k.group().equals(group)).findFirst().get().icon();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        int accent = Ui.accent(), x = x0(), y = y0(), right = x + winW(), bottom = y + winH();
        context.fill(0, 0, width, height, 0x90000000);
        Ui.box(context, x - 1, y - 1, right + 1, bottom + 1, 0xFF4A3F66);
        Ui.box(context, x, y, right, bottom, 0xF5120F1C);
        context.fillGradient(x + 186, y + 2, right - 2, bottom - 2, 0x00000000, accent & 0x30FFFFFF);
        context.fill(x + 83, y + 6, x + 84, bottom - 6, 0xFF2E2745);
        context.fill(x + 185, y + 6, x + 186, bottom - 6, 0xFF2E2745);

        super.render(context, mouseX, mouseY, delta);
        Ui.buttons(this, context);

        context.drawTextWithShadow(textRenderer, "§lBROPOINT", x + 10, y + 10, accent);
        context.drawTextWithShadow(textRenderer, "Essentials", x + 10, bottom - 14, 0xFF6F6888);

        for (int n = 0; n < listRows() && n + listScroll < GROUPS.size(); n++) {
            int i = n + listScroll, ry = y + 6 + n * ROW;
            boolean selected = i == current, hover = categoryAt(mouseX, mouseY) == i;
            if (selected || hover) Ui.box(context, x + 88, ry, x + 181, ry + ROW - 1, selected ? accent : 0xFF3A3350);
            if (selected || hover) Ui.box(context, x + 89, ry + 1, x + 180, ry + ROW - 2, 0xFF231D33);
            context.drawItem(new ItemStack(groupIcon(GROUPS.get(i))), x + 91, ry);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(GROUPS.get(i), 68), x + 110, ry + 5,
                    selected ? 0xFFFFFFFF : 0xFFB8B0D0);
        }

        Category c = category();
        context.drawTextWithShadow(textRenderer, "§l" + c.group(), gridX(), y + 10, 0xFFFFFFFF);

        List<String> list = shown();
        String tooltip = null;
        for (int n = 0; n < rows() * columns(); n++) {
            int i = scroll * columns() + n;
            if (i >= list.size()) break;
            String pack = list.get(i);
            int cx = gridX() + n % columns() * CARD_W, cy = gridY() + n / columns() * CARD_H;
            boolean active = pack.equals(selected(c));
            boolean hover = mouseX >= cx && mouseX < cx + CARD_W - 3 && mouseY >= cy && mouseY < cy + CARD_H - 3;
            Ui.box(context, cx, cy, cx + CARD_W - 3, cy + CARD_H - 3, active || hover ? accent : 0x50FFFFFF);
            Ui.box(context, cx + 1, cy + 1, cx + CARD_W - 4, cy + CARD_H - 4, hover ? 0xF02F2745 : 0xE01A1626);

            Preview p = preview(pack);
            if (p != null && c.group().equals("Schild")) {
                // Nur die Vorderseite zeigen: im 64x64-Bild liegt sie bei (1,1) und ist 12x22 groß
                int unit = Math.max(1, p.w() / 64);
                int dh = hover ? 36 : 34, dw = dh * 12 / 22;
                context.drawTexture(RenderPipelines.GUI_TEXTURED, p.id(), cx + (CARD_W - 3 - dw) / 2,
                        cy + (CARD_H - 3 - dh) / 2, unit, unit, dw, dh, 12 * unit, 22 * unit, p.w(), p.fullHeight());
            } else if (p != null) {
                int size = hover ? 32 : 28, max = Math.max(p.w(), p.h());
                int dw = Math.max(1, size * p.w() / max), dh = Math.max(1, size * p.h() / max);
                context.drawTexture(RenderPipelines.GUI_TEXTURED, p.id(), cx + (CARD_W - 3 - dw) / 2,
                        cy + (CARD_H - 3 - dh) / 2, 0f, 0f, dw, dh, p.w(), p.h(), p.w(), p.fullHeight());
            }
            if (active) context.drawTextWithShadow(textRenderer, "✔", cx + 2, cy + 2, accent);
            if (Config.INSTANCE.favorites.contains(favoriteKey(pack)))
                context.drawTextWithShadow(textRenderer, "★", cx + CARD_W - 11, cy + 2, 0xFFFFE066);
            if (hover) tooltip = title(pack);
        }

        String info = list.size() + " Stile · " + title(selected(c));
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(info, winW() - 376), gridX() + 24, bottom - 18, 0xFF8F87A8);
        if (tooltip != null) context.drawTooltip(textRenderer, Text.literal(tooltip), mouseX, mouseY);
    }

    private int categoryAt(double mx, double my) {
        if (mx < x0() + 88 || mx >= x0() + 181 || my < y0() + 6) return -1;
        int n = (int) ((my - y0() - 6) / ROW), i = n + listScroll;
        return n < listRows() && i < GROUPS.size() ? i : -1;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        int tab = categoryAt(click.x(), click.y());
        if (tab >= 0) {
            current = tab;
            currentSub = 0;
            scroll = 0;
            unload();
            clearAndInit();
            return true;
        }
        if (click.x() >= gridX() && click.y() >= gridY()) {
            int col = (int) ((click.x() - gridX()) / CARD_W), row = (int) ((click.y() - gridY()) / CARD_H);
            int i = (scroll + row) * columns() + col;
            List<String> list = shown();
            if (col < columns() && row < rows() && i < list.size()) {
                String pack = list.get(i);
                if (click.button() == 1) {
                    if (!Config.INSTANCE.favorites.remove(favoriteKey(pack)))
                        Config.INSTANCE.favorites.add(favoriteKey(pack));
                } else {
                    Config.INSTANCE.styles.put(category().name(), pack);
                    dirty = true;
                }
                Config.INSTANCE.save();
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        int step = (int) Math.signum(vertical);
        if (mouseX < x0() + 185) {
            listScroll = Math.max(0, Math.min(Math.max(0, GROUPS.size() - listRows()), listScroll - step));
        } else {
            int max = Math.max(0, (shown().size() + columns() - 1) / columns() - rows());
            scroll = Math.max(0, Math.min(max, scroll - step));
        }
        return true;
    }

    @Override
    public void close() {
        if (dirty) apply();
        super.close();
    }

    /** Löscht alte Mix-Ordner. Gesperrte Dateien bleiben liegen und stören nicht. */
    private static void deleteOldPacks() {
        try (Stream<Path> packs = Files.list(packDir())) {
            for (Path pack : packs.filter(p -> p.getFileName().toString().startsWith(OUTPUT)).toList()) {
                try (Stream<Path> walk = Files.walk(pack)) {
                    walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                        p.toFile().setWritable(true);
                        p.toFile().delete();
                    });
                }
            }
        } catch (IOException e) {
            System.err.println("Bropoint: Aufräumen fehlgeschlagen " + e);
        }
    }

    private static void copy(Path from, Path to) throws IOException {
        Files.createDirectories(to.getParent());
        try (InputStream in = Files.newInputStream(from)) {
            Files.copy(in, to, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** Baut aus der Auswahl ein eigenes Pack und lädt es ganz oben. */
    private void apply() {
        String folder = OUTPUT + "-" + System.currentTimeMillis();
        Path out = packDir().resolve(folder);
        boolean any = false;
        dirty = false;
        try {
            deleteOldPacks();
            Path target = out.resolve("assets/minecraft/textures");
            Files.createDirectories(target);
            Files.writeString(out.resolve("pack.mcmeta"),
                    "{\"pack\":{\"min_format\":75,\"max_format\":75,\"description\":\"Bropoint Essentials\"}}");
            for (Category category : CATEGORIES) {
                String pack = selected(category);
                if (pack.isEmpty()) continue;
                any = true;
                // Normale Item-Form erzwingen, damit kein anderes Pack das Totem vergrößert.
                // Bringt der gewählte Stil ein eigenes Modell mit, überschreibt es diese Dateien.
                if (category.group().equals("Totems")) {
                    Path assets = out.resolve("assets/minecraft");
                    Files.createDirectories(assets.resolve("items"));
                    Files.createDirectories(assets.resolve("models/item"));
                    Files.writeString(assets.resolve("items/totem_of_undying.json"),
                            "{\"model\":{\"type\":\"minecraft:model\",\"model\":\"minecraft:item/totem_of_undying\"}}");
                    Files.writeString(assets.resolve("models/item/totem_of_undying.json"),
                            "{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\"minecraft:item/totem_of_undying\"}}");
                }
                if (pack.startsWith(COLOR)) {
                    // Eigenes Modell ohne Biomfarbe, sonst mischt das Spiel Grün in die gewählte Farbe
                    if (category.group().equals("Grasblock")) {
                        Path model = out.resolve("assets/minecraft/models/block/grass_block.json");
                        Files.createDirectories(model.getParent());
                        Files.writeString(model, """
                                {"parent":"minecraft:block/cube_bottom_top","textures":{
                                "top":"minecraft:block/grass_block_top",
                                "side":"minecraft:block/grass_block_side",
                                "bottom":"minecraft:block/dirt"}}
                                """);
                    }
                    writeTinted(category, pack.substring(COLOR.length()), target);
                    continue;
                }
                open(packDir().resolve(pack), textures -> {
                    for (Path file : files(textures, category.pattern())) {
                        Path to = target.resolve(textures.relativize(file).toString());
                        Files.createDirectories(to.getParent());
                        copy(file, to);
                        // Passendes Modell mitnehmen, sonst stimmt die Item-Größe nicht
                        String path = textures.relativize(file).toString().replace('\\', '/');
                        if (path.startsWith("item/") && path.endsWith(".png")) {
                            String name = path.substring(5, path.length() - 4);
                            for (String json : new String[]{"models/item/" + name + ".json", "items/" + name + ".json"}) {
                                Path source = textures.getParent().resolve(json);
                                if (Files.exists(source)) copy(source, out.resolve("assets/minecraft").resolve(json));
                            }
                        }
                    }
                });
            }
        } catch (IOException e) {
            System.err.println("Bropoint: Anwenden fehlgeschlagen " + e);
            return;
        }

        ResourcePackManager manager = client.getResourcePackManager();
        manager.scanPacks();
        List<String> enabled = new ArrayList<>(manager.getEnabledIds());
        enabled.removeIf(id -> id.startsWith("file/" + OUTPUT));
        if (any) enabled.add("file/" + folder);
        manager.setEnabledProfiles(enabled);
        // Neuer Ordnername = geänderte Liste, Minecraft lädt dadurch neu
        client.options.refreshResourcePacks(manager);
    }
}

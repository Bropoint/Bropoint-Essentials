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
        cat("Netherrack", "", Items.NETHERRACK, "block/netherrack", "block/netherrack");
        cat("Farbkraft", "", Items.CHERRY_LEAVES, "block/cherry_leaves",
                "(colormap/(grass|foliage)|block/(grass_block_side|grass_block_top|cherry_leaves|dirt|water_still|water_flow))");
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
            if (c.group().equals("Netherrack")) {
                // Eigene Designs gleich nach "Standard"
                List<String> extra = new ArrayList<>();
                for (String design : new String[]{"Adern", "Risse", "Nacht"}) {
                    for (String color : EFFECT_COLORS) extra.add(COLOR + design + " " + color);
                }
                list.addAll(1, extra);
            }
            if (c.group().equals("Farbkraft")) {
                list.subList(1, list.size()).clear();
                list.add(COLOR + "Welt Kräftig");
                list.add(COLOR + "Welt Sehrkräftig");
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
        float min = 1f, max = 0f;
        for (int c : px) {
            float l = (0.3f * (c >> 16 & 255) + 0.59f * (c >> 8 & 255) + 0.11f * (c & 255)) / 255f;
            min = Math.min(min, l);
            max = Math.max(max, l);
        }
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
                if (path.startsWith("entity/shield")) {
                    int unit = Math.max(1, w / 64), px1 = x / unit, py1 = y / unit;
                    if (px1 >= 1 && px1 <= 12 && py1 >= 1 && py1 <= 22) {
                        edge = px1 <= 2 || px1 >= 11 || py1 <= 2 || py1 >= 21;
                    }
                    // Mehr Kontrast, damit Holz und Beschläge erkennbar bleiben
                    f = Math.max(0.2f, Math.min(1.4f, (light - 0.45f) * 1.8f + 0.85f));
                    out = shade(rgb, f);
                }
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
                    // n: Helligkeit im Verhältnis zur ganzen Textur, 0 = dunkelste Stelle
                    case "Adern", "Risse", "Nacht" -> {
                        float n = (light - min) / Math.max(0.01f, max - min);
                        out = switch (effect) {
                            case "Adern" -> n > 0.6f ? shade(rgb, 0.45f + 0.7f * n) : source & 0xFFFFFF;
                            case "Risse" -> n < 0.25f ? shade(rgb, 1.15f) : shade(source & 0xFFFFFF, 0.55f);
                            default -> n > 0.72f ? shade(rgb, n) : shade(source & 0xFFFFFF, 0.3f);
                        };
                    }
                    case "Welt" -> {
                        boolean strong = style.endsWith("Sehrkräftig");
                        if (path.endsWith("grass_block_top.png")) {
                            out = shade(strong ? 0x82DA2C : 0x86CB42, light * 1.65f);
                        } else {
                            float[] hsb = java.awt.Color.RGBtoHSB(source >> 16 & 255, source >> 8 & 255, source & 255, null);
                            out = java.awt.Color.HSBtoRGB(hsb[0], Math.min(1f, hsb[1] * (strong ? 1.6f : 1.3f)),
                                    Math.min(1f, hsb[2] * (strong ? 1.15f : 1.08f))) & 0xFFFFFF;
                        }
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
                // Grasblock-Seite: Erde (mehr Rot als Grün) und Steinchen unverändert lassen
                if (path.endsWith("grass_block_side.png") && (source >> 16 & 255) >= (source >> 8 & 255)) {
                    out = source & 0xFFFFFF;
                    alpha = source >>> 24;
                }
                // Neon-Schild: nur der Rand bleibt, Vorder- und Rückseite innen leer
                if (path.startsWith("entity/shield") && effect.equals("Neon")) {
                    int unit = Math.max(1, w / 64), px1 = x / unit, py1 = y / unit;
                    boolean inner = py1 >= 3 && py1 <= 20 && (px1 >= 3 && px1 <= 10 || px1 >= 16 && px1 <= 23);
                    if (inner) {
                        alpha = 0;
                        out = 0;
                    }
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
    private float shownScroll;
    private long lastFrame;

    private int winW() { return Math.min(width - 12, 600); }
    private int winH() { return Math.min(height - 10, 340); }
    private int x0() { return (width - winW()) / 2; }
    private int y0() { return (height - winH()) / 2; }
    private int gridX() { return x0() + 188; }
    private int gridY() { return y0() + (variants().size() > 1 ? 50 : 30); }
    private int columns() { return Math.max(1, (winW() - 194 - panelW()) / CARD_W); }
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
        button("Scroll", x + 6, y + 88, 72, true, () -> switchTo(new HotbarScreen()));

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

    private int panelW() { return winW() >= 460 ? 96 : 0; }

    /** Zeichnet ein Vorschaubild mittig bei (mx, my). */
    private void drawPreview(DrawContext context, String pack, int mx, int my, int size) {
        Preview p = preview(pack);
        if (p == null) return;
        if (category().group().equals("Schild")) {
            int unit = Math.max(1, p.w() / 64);
            float scale = size / 24f;
            var matrices = context.getMatrices();
            matrices.pushMatrix();
            matrices.translate(mx - 7f * scale, my - 14f * scale);
            matrices.scale(scale, scale);
            // Spalte für Spalte etwas tiefer zeichnen ergibt die schräge Ansicht
            boolean hollow = pack.startsWith(COLOR + "Neon");
            for (int i = 0; i < 12 && !hollow; i++) context.fill(i + 3, i / 2 + 3, i + 4, i / 2 + 25, 0x50000000);
            context.drawTexture(RenderPipelines.GUI_TEXTURED, p.id(), 0, 0, 0f, unit,
                    1, 22, unit, 22 * unit, p.w(), p.fullHeight());
            context.fill(0, 0, 1, 22, 0x80000000);
            for (int i = 0; i < 12; i++) {
                context.drawTexture(RenderPipelines.GUI_TEXTURED, p.id(), i + 1, i / 2, (1 + i) * unit, unit,
                        1, 22, unit, 22 * unit, p.w(), p.fullHeight());
                context.fill(i + 1, i / 2, i + 2, i / 2 + 1, 0x60FFFFFF);
            }
            matrices.popMatrix();
            return;
        }
        int max = Math.max(p.w(), p.h()), dw = Math.max(1, size * p.w() / max), dh = Math.max(1, size * p.h() / max);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, p.id(), mx - dw / 2, my - dh / 2,
                0f, 0f, dw, dh, p.w(), p.h(), p.w(), p.fullHeight());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        int accent = Ui.accent(), x = x0(), y = y0(), right = x + winW(), bottom = y + winH();
        Category c = category();
        Ui.frame(context, width, height, c.group());
        context.fill(x + 185, y + 6, x + 186, bottom - 6, 0xFF2E2745);

        super.render(context, mouseX, mouseY, delta);
        Ui.buttons(this, context);

        // Die Markierung gleitet zur gewählten Kategorie
        int markY = Math.round(Ui.ease("category", y + 6 + (current - listScroll) * ROW));
        if (current >= listScroll && current < listScroll + listRows()) {
            Ui.box(context, x + 87, markY - 1, x + 182, markY + ROW, accent & 0x35FFFFFF);
            context.fillGradient(x + 88, markY, x + 181, markY + ROW - 1, accent & 0x90FFFFFF, accent & 0x45FFFFFF);
            context.fill(x + 88, markY + 2, x + 90, markY + ROW - 3, accent);
        }
        for (int n = 0; n < listRows() && n + listScroll < GROUPS.size(); n++) {
            int i = n + listScroll, ry = y + 6 + n * ROW;
            float h = Ui.ease("group" + i, categoryAt(mouseX, mouseY) == i ? 1f : 0f);
            if (i != current) Ui.box(context, x + 88, ry, x + 181, ry + ROW - 1, Ui.mix(0x00FFFFFF, 0x28FFFFFF, h));
            int push = Math.round(3 * h);
            context.drawItem(new ItemStack(groupIcon(GROUPS.get(i))), x + 92 + push, ry);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(GROUPS.get(i), 68), x + 110 + push, ry + 5,
                    i == current ? 0xFFFFFFFF : Ui.mix(0xFFA9A0C4, 0xFFFFFFFF, h));
        }

        List<String> list = shown();
        String hovered = null;
        // Weiches Scrollen: das Raster gleitet zur neuen Zeile
        long now = System.nanoTime();
        float seconds = Math.min(0.1f, (now - lastFrame) / 1_000_000_000f);
        lastFrame = now;
        shownScroll += (scroll - shownScroll) * (1f - (float) Math.exp(-16f * seconds));
        float slide = Config.INSTANCE.smoothMenu ? Math.max(-2f, Math.min(2f, scroll - shownScroll)) * CARD_H : 0f;
        context.enableScissor(gridX() - 3, gridY() - 3, gridX() + columns() * CARD_W, gridY() + rows() * CARD_H);
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(0f, slide);
        for (int n = 0; n < rows() * columns(); n++) {
            int i = scroll * columns() + n;
            if (i >= list.size()) break;
            String pack = list.get(i);
            int cx = gridX() + n % columns() * CARD_W, cy = gridY() + n / columns() * CARD_H;
            boolean active = pack.equals(selected(c));
            boolean hover = mouseX >= cx && mouseX < cx + CARD_W - 3 && mouseY >= cy && mouseY < cy + CARD_H - 3;
            float h = Ui.ease("card" + n, hover ? 1f : 0f), glow = active ? 1f : h;
            int top = cy - Math.round(2 * h); // Kachel hebt sich an
            Ui.box(context, cx + 1, cy + 3, cx + CARD_W - 2, cy + CARD_H - 1, 0x50000000);
            Ui.box(context, cx - 2, top - 2, cx + CARD_W - 1, top + CARD_H - 1, Ui.mix(accent & 0x00FFFFFF, accent & 0x45FFFFFF, glow));
            Ui.box(context, cx, top, cx + CARD_W - 3, top + CARD_H - 3, Ui.mix(0x38FFFFFF, accent, glow));
            Ui.box(context, cx + 1, top + 1, cx + CARD_W - 4, top + CARD_H - 4, 0xFF171322);
            context.fillGradient(cx + 2, top + 2, cx + CARD_W - 5, top + CARD_H - 5,
                    Ui.mix(0xFF241E36, 0xFF453870, h), active ? accent & 0x60FFFFFF : 0xFF171322);
            drawPreview(context, pack, cx + (CARD_W - 3) / 2, top + (CARD_H - 3) / 2, 28 + Math.round(5 * h));
            if (active) context.drawTextWithShadow(textRenderer, "✔", cx + 2, cy + 2, accent);
            if (Config.INSTANCE.favorites.contains(favoriteKey(pack)))
                context.drawTextWithShadow(textRenderer, "★", cx + CARD_W - 11, cy + 2, 0xFFFFE066);
            if (hover) hovered = pack;
        }

        context.getMatrices().popMatrix();
        context.disableScissor();

        // Scrollbalken
        int total = (list.size() + columns() - 1) / columns();
        if (total > rows()) {
            int sx = gridX() + columns() * CARD_W, h = rows() * CARD_H - 3, thumb = Math.max(12, h * rows() / total);
            int ty = gridY() + (h - thumb) * Math.min(scroll, total - rows()) / (total - rows());
            context.fill(sx, gridY(), sx + 2, gridY() + h, 0x30FFFFFF);
            context.fill(sx, ty, sx + 2, ty + thumb, accent);
        }

        // Große Vorschau rechts: Stil unter der Maus, sonst der gewählte
        if (panelW() > 0) {
            String pack = hovered != null ? hovered : selected(c);
            int px = right - panelW(), py = gridY(), mid = px + (panelW() - 6) / 2;
            Ui.box(context, px, py, right - 6, py + 132, 0xFF3A3350);
            Ui.box(context, px + 1, py + 1, right - 7, py + 131, 0xFF1A1528);
            context.fillGradient(px + 8, py + 8, right - 14, py + 90, accent & 0x50FFFFFF, 0x10000000);
            drawPreview(context, pack, mid, py + 49 + (int) Math.round(Math.sin(System.currentTimeMillis() / 450.0) * 3), 64);
            context.drawCenteredTextWithShadow(textRenderer, textRenderer.trimToWidth(title(pack), panelW() - 12),
                    mid, py + 98, 0xFFFFFFFF);
            boolean active = pack.equals(selected(c));
            context.drawCenteredTextWithShadow(textRenderer, active ? "✔ Ausgewählt" : "Klick: wählen",
                    mid, py + 114, active ? accent : 0xFF8F87A8);
            context.drawCenteredTextWithShadow(textRenderer, "Rechtsklick: ★", mid, py + 138, 0xFF6F6888);
        }

        String info = list.size() + " Stile · " + title(selected(c));
        context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(info, winW() - 376), gridX() + 24, bottom - 18, 0xFF8F87A8);
        Ui.end(context);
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
                    if (category.group().equals("Grasblock") || category.group().equals("Farbkraft")) {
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

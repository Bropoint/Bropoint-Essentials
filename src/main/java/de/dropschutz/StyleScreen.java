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
    private static final int CARD_W = 58, CARD_H = 62, TOP = 80, ACCENT = 0xFFFFB02E;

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
        cat("Erde", "", Items.DIRT, "block/dirt", "block/dirt");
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
        if (pack.startsWith(COLOR)) tint(image[0], TINTS.get(pack.substring(COLOR.length())));
        int w = image[0].getWidth(), h = image[0].getHeight();
        Identifier id = Identifier.of("dropschutz", "preview/" + imageCounter++);
        client.getTextureManager().registerTexture(id,
                new NativeImageBackedTexture(() -> "bropoint-preview", image[0]));
        return new Preview(id, w, Math.min(w, h), h); // animiert: nur erstes Bild
    }

    /** Färbt ein Bild ein, Helligkeit und Transparenz bleiben erhalten. */
    private static void tint(NativeImage image, int rgb) {
        for (int x = 0; x < image.getWidth(); x++) {
            for (int y = 0; y < image.getHeight(); y++) {
                int c = image.getColorArgb(x, y);
                float light = (0.3f * (c >> 16 & 255) + 0.59f * (c >> 8 & 255) + 0.11f * (c & 255)) / 255f;
                float f = 0.25f + 1.15f * light;
                int r = Math.min(255, (int) ((rgb >> 16 & 255) * f));
                int g = Math.min(255, (int) ((rgb >> 8 & 255) * f));
                int b = Math.min(255, (int) ((rgb & 255) * f));
                image.setColorArgb(x, y, c & 0xFF000000 | r << 16 | g << 8 | b);
            }
        }
    }

    /** Schreibt die eingefärbten Originaltexturen einer Kategorie ins Mix-Pack. */
    private void writeTinted(Category category, int rgb, Path target) throws IOException {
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
                                tint(image, rgb);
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

    private int columns() { return Math.max(1, (width - 20) / CARD_W); }
    private int rows() { return Math.max(1, (height - TOP - 26) / CARD_H); }
    private int left() { return (width - columns() * CARD_W) / 2; }
    private int barCell() { return Math.min(22, (width - 20) / GROUPS.size()); }
    private int barLeft() { return (width - GROUPS.size() * barCell()) / 2; }

    @Override
    protected void init() {
        addDrawableChild(ButtonWidget.builder(Text.literal("Anti-Drop"), b -> {
            if (dirty) apply();
            client.setScreen(new MenuScreen());
        }).dimensions(8, 6, 70, 16).build());
        ButtonWidget essentials = ButtonWidget.builder(Text.literal("§6Bropoint Essentials"), b -> {})
                .dimensions(80, 6, 120, 16).build();
        essentials.active = false;
        addDrawableChild(essentials);

        TextFieldWidget search = new TextFieldWidget(textRenderer, width - 108, 6, 100, 16, Text.literal("Suche"));
        search.setPlaceholder(Text.literal("Suchen..."));
        search.setText(query);
        search.setChangedListener(t -> { query = t; scroll = 0; });
        addDrawableChild(search);

        addDrawableChild(ButtonWidget.builder(Text.literal(onlyFavorites ? "§e★ Favoriten" : "☆ Favoriten"), b -> {
            onlyFavorites = !onlyFavorites;
            scroll = 0;
            clearAndInit();
        }).dimensions(width - 88, 46, 80, 16).build());
        List<Category> v = variants();
        if (v.size() > 1) {
            int w = Math.min(56, (width - 16) / v.size());
            for (int i = 0; i < v.size(); i++) {
                int n = i;
                ButtonWidget button = ButtonWidget.builder(Text.literal(v.get(i).sub()), b -> {
                    currentSub = n;
                    scroll = 0;
                    unload();
                    clearAndInit();
                }).dimensions(8 + i * w, 62, w - 2, 16).build();
                button.active = i != currentSub;
                addDrawableChild(button);
            }
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("Auf Standard"), b -> {
            variants().forEach(c -> Config.INSTANCE.styles.remove(c.name()));
            Config.INSTANCE.save();
            dirty = true;
        }).dimensions(width - 180, 46, 86, 16).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Pop Chams"), b -> {
            if (dirty) apply();
            client.setScreen(new ChamsScreen());
        }).dimensions(202, 6, 70, 16).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Fertig"), b -> close())
                .dimensions(width - 68, height - 22, 60, 18).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xE0100E14);
        context.fill(0, 25, width, 26, ACCENT);
        super.render(context, mouseX, mouseY, delta);

        int bar = barCell();
        for (int i = 0; i < GROUPS.size(); i++) {
            int x = barLeft() + i * bar;
            if (i == current) context.fill(x, 28, x + bar - 1, 45, 0x60FFB02E);
            String group = GROUPS.get(i);
            context.drawItem(new ItemStack(CATEGORIES.stream().filter(k -> k.group().equals(group)).findFirst().get().icon()), x + (bar - 16) / 2, 28);
        }

        Category c = category();
        context.drawTextWithShadow(textRenderer, c.name() + " §7" + (options.get(c).size() - 1) + " Stile", 10, 50, 0xFFFFFFFF);

        List<String> list = shown();
        for (int n = 0; n < rows() * columns(); n++) {
            int i = scroll * columns() + n;
            if (i >= list.size()) break;
            String pack = list.get(i);
            int x = left() + n % columns() * CARD_W, y = TOP + n / columns() * CARD_H;
            boolean active = pack.equals(selected(c));
            boolean hover = mouseX >= x && mouseX < x + CARD_W - 4 && mouseY >= y && mouseY < y + CARD_H - 4;
            if (active) context.fill(x - 1, y - 1, x + CARD_W - 3, y + CARD_H - 3, ACCENT);
            context.fill(x, y, x + CARD_W - 4, y + CARD_H - 4, hover ? 0xFF2E2A38 : 0xFF1C1924);

            Preview p = preview(pack);
            if (p != null) {
                int max = Math.max(p.w(), p.h()), dw = Math.max(1, 38 * p.w() / max), dh = Math.max(1, 38 * p.h() / max);
                context.drawTexture(RenderPipelines.GUI_TEXTURED, p.id(), x + (CARD_W - 4 - dw) / 2, y + 4 + (38 - dh) / 2,
                        0f, 0f, dw, dh, p.w(), p.h(), p.w(), p.fullHeight());
            }
            String name = textRenderer.trimToWidth(title(pack), CARD_W - 8);
            context.drawCenteredTextWithShadow(textRenderer, name, x + (CARD_W - 4) / 2, y + 47, 0xFFDDDDDD);
            if (active) context.drawTextWithShadow(textRenderer, "✔", x + 2, y + 2, ACCENT);
            if (Config.INSTANCE.favorites.contains(favoriteKey(pack)))
                context.drawTextWithShadow(textRenderer, "★", x + CARD_W - 13, y + 2, 0xFFFFE066);
            if (hover) context.drawTooltip(textRenderer, Text.literal(title(pack)), mouseX, mouseY);
        }

        context.drawTextWithShadow(textRenderer, "Linksklick: wählen · Rechtsklick: Favorit", 10, height - 16, 0xFF888888);
        int hovered = categoryAt(mouseX, mouseY);
        if (hovered >= 0) context.drawTooltip(textRenderer, Text.literal(GROUPS.get(hovered)), mouseX, mouseY);
    }

    private int categoryAt(double mx, double my) {
        if (my < 28 || my >= 45 || mx < barLeft()) return -1;
        int i = (int) ((mx - barLeft()) / barCell());
        return i < GROUPS.size() ? i : -1;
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
        if (click.x() >= left() && click.y() >= TOP) {
            int col = (int) ((click.x() - left()) / CARD_W), row = (int) ((click.y() - TOP) / CARD_H);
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
        int max = Math.max(0, (shown().size() + columns() - 1) / columns() - rows());
        scroll = Math.max(0, Math.min(max, scroll - (int) Math.signum(vertical)));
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
                    writeTinted(category, TINTS.get(pack.substring(COLOR.length())), target);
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

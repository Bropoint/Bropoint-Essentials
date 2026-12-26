package de.dropschutz;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.resource.ResourcePackManager;
import net.minecraft.text.Text;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Bropoint Essentials: Texturen aus den eigenen Packs pro Kategorie mischen. */
public class StyleScreen extends Screen {
    private static final String OUTPUT = "Bropoint-Mix";
    private static final String STANDARD = "";

    // Kategorie -> Pfade unter assets/minecraft/textures/
    private static final Map<String, Pattern> CATEGORIES = new LinkedHashMap<>();
    static {
        add("Schwerter", "item/.*_sword\\.png.*");
        add("Werkzeuge", "item/.*_(pickaxe|axe|shovel|hoe)\\.png.*");
        add("Bogen & Armbrust", "item/(bow|crossbow|arrow)(_.*)?\\.png.*");
        add("Rüstung", "(item/.*_(helmet|chestplate|leggings|boots)|entity/equipment/.*)\\.png.*");
        add("Totem & Gapple", "item/(totem_of_undying|golden_apple|enchanted_golden_apple)\\.png.*");
        add("Hotbar & GUI", "gui/.*");
        add("Blöcke", "block/.*");
    }

    private static void add(String name, String regex) {
        CATEGORIES.put(name, Pattern.compile(regex));
    }

    private final Screen parent;
    private final Map<String, List<String>> options = new HashMap<>();
    private String status = "";

    public StyleScreen(Screen parent) {
        super(Text.literal("Bropoint Essentials"));
        this.parent = parent;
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
        CATEGORIES.keySet().forEach(c -> options.put(c, new ArrayList<>(List.of(STANDARD))));
        try (Stream<Path> packs = Files.list(packDir())) {
            for (Path pack : packs.sorted().toList()) {
                String name = pack.getFileName().toString();
                if (name.equals(OUTPUT)) continue;
                try {
                    open(pack, textures -> {
                        for (var category : CATEGORIES.entrySet()) {
                            if (!files(textures, category.getValue()).isEmpty()) options.get(category.getKey()).add(name);
                        }
                    });
                } catch (Exception e) {
                    System.err.println("Bropoint: Pack nicht lesbar: " + name + " " + e);
                }
            }
        } catch (IOException e) {
            status = "§cresourcepacks-Ordner nicht lesbar";
        }
    }

    private String selected(String category) {
        String pack = Config.INSTANCE.styles.getOrDefault(category, STANDARD);
        return options.get(category).contains(pack) ? pack : STANDARD;
    }

    private String label(String category) {
        String pack = selected(category);
        String shown = pack.isEmpty() ? "Standard" : pack.replaceAll("§.", "").replace(".zip", "");
        if (shown.length() > 24) shown = shown.substring(0, 24) + "…";
        return category + ": " + shown;
    }

    @Override
    protected void init() {
        int x = width / 2 - 130, y = 30;
        for (String category : CATEGORIES.keySet()) {
            addDrawableChild(ButtonWidget.builder(Text.literal(label(category)), b -> {
                List<String> list = options.get(category);
                String next = list.get((list.indexOf(selected(category)) + 1) % list.size());
                Config.INSTANCE.styles.put(category, next);
                Config.INSTANCE.save();
                b.setMessage(Text.literal(label(category)));
            }).dimensions(x, y, 260, 20).build());
            y += 22;
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("§aAnwenden"), b -> apply())
                .dimensions(x, y + 4, 128, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Zurück"), b -> client.setScreen(parent))
                .dimensions(x + 132, y + 4, 128, 20).build());
    }

    private static void delete(Path dir) throws IOException {
        if (!Files.exists(dir)) return;
        try (Stream<Path> walk = Files.walk(dir)) {
            for (Path p : walk.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }

    /** Baut aus der Auswahl ein eigenes Pack und lädt es ganz oben. */
    private void apply() {
        Path out = packDir().resolve(OUTPUT);
        boolean any = false;
        try {
            delete(out);
            Path target = out.resolve("assets/minecraft/textures");
            Files.createDirectories(target);
            Files.writeString(out.resolve("pack.mcmeta"),
                    "{\"pack\":{\"min_format\":75,\"max_format\":75,\"description\":\"Bropoint Essentials\"}}");
            for (var category : CATEGORIES.entrySet()) {
                String pack = selected(category.getKey());
                if (pack.isEmpty()) continue;
                any = true;
                open(packDir().resolve(pack), textures -> {
                    for (Path file : files(textures, category.getValue())) {
                        Path to = target.resolve(textures.relativize(file).toString());
                        Files.createDirectories(to.getParent());
                        Files.copy(file, to, StandardCopyOption.REPLACE_EXISTING);
                    }
                });
            }
        } catch (IOException e) {
            status = "§cFehler: " + e.getMessage();
            return;
        }

        ResourcePackManager manager = client.getResourcePackManager();
        manager.scanPacks();
        String id = "file/" + OUTPUT;
        List<String> enabled = new ArrayList<>(manager.getEnabledIds());
        boolean wasEnabled = enabled.remove(id);
        if (any) enabled.add(id);
        manager.setEnabledProfiles(enabled);
        List<String> before = List.copyOf(client.options.resourcePacks);
        client.options.refreshResourcePacks(manager);
        // Liste unverändert, aber Inhalt neu: selbst neu laden
        if ((any || wasEnabled) && before.equals(client.options.resourcePacks)) client.reloadResources();
        status = "§aAngewendet";
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, 0xFFFFB02E);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal(status), width / 2, height - 14, 0xFFFFFFFF);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}

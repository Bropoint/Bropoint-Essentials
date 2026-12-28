package de.dropschutz;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.*;
import java.util.*;

public class Config {
    public boolean enabled = true;
    public boolean doubleQ = true;
    public int color = 0;
    public int size = 1;
    public boolean chams = true;
    public boolean chamsSelf = true;
    public int chamsColor = 0;
    public int chamsSize = 1;
    public int chamsTime = 1;
    public int chamsRise = 1;
    public int chamsType = 0;
    public boolean smoothScroll = true;
    public int smoothSpeed = 1;
    public boolean smoothChat = true;
    public boolean smoothMenu = true;
    public Set<String> items = new HashSet<>();
    public java.util.Map<String, String> styles = new HashMap<>();
    public Set<String> favorites = new HashSet<>();

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("dropschutz.json");
    public static Config INSTANCE = load();

    private static Config load() {
        try {
            Config c = new Gson().fromJson(Files.readString(FILE), Config.class);
            return c != null ? c : new Config();
        } catch (Exception e) {
            return new Config();
        }
    }

    public void save() {
        try {
            Files.writeString(FILE, new Gson().toJson(this));
        } catch (Exception e) {
            System.err.println("Drop-Schutz: Speichern fehlgeschlagen: " + e);
        }
    }
}

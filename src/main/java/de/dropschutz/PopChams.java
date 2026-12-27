package de.dropschutz;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;
import java.util.*;

/** Zeigt beim Totem-Pop den Umriss des Spielers als farbige Linien. */
public class PopChams {
    public static final String[] COLOR_NAMES = {"Lila", "Rot", "Grün", "Blau", "Gold", "Pink", "Weiß", "Schwarz"};
    private static final int[] COLORS = {0x9B4DCA, 0xE53935, 0x43C443, 0x3366FF, 0xFFC21A, 0xFF8AD0, 0xFFFFFF, 0x101010};
    private static final float[] WIDTHS = {2f, 4f, 7f};
    private static final int[] TIMES = {10, 30, 60};
    private static final double[] RISE = {0, 0.015, 0.04};

    // Körperteile: links, rechts, unten, oben, halbe Tiefe
    private static final double[][] PARTS = {
        {-0.234, 0.234, 1.406, 1.875, 0.234},   // Kopf
        {-0.234, 0.234, 0.703, 1.406, 0.117},   // Körper
        {-0.469, -0.234, 0.703, 1.406, 0.117},  // Arme
        {0.234, 0.469, 0.703, 1.406, 0.117},
        {-0.234, 0, 0, 0.703, 0.117},           // Beine
        {0, 0.234, 0, 0.703, 0.117}
    };

    private static class Ghost {
        double x, y, z, yaw;
        int age;
    }

    private static final List<Ghost> GHOSTS = new ArrayList<>();
    private static boolean errorLogged;

    private static void add(double x, double y, double z, float yaw) {
        Ghost g = new Ghost();
        g.x = x;
        g.y = y;
        g.z = z;
        g.yaw = Math.toRadians(yaw);
        GHOSTS.add(g);
    }

    public static void pop(PlayerEntity player) {
        Config c = Config.INSTANCE;
        System.out.println("dropschutz: TotemPop erkannt");
        if (!c.chams || (!c.chamsSelf && player == MinecraftClient.getInstance().player)) return;
        add(player.getX(), player.getY(), player.getZ(), player.bodyYaw);
    }

    /** Test: Umriss 3 Blöcke vor dem Spieler, ohne Totem. */
    public static void test() {
        var p = MinecraftClient.getInstance().player;
        if (p == null) return;
        double yaw = Math.toRadians(p.getYaw());
        add(p.getX() - Math.sin(yaw) * 3, p.getY(), p.getZ() + Math.cos(yaw) * 3, p.getYaw());
        System.out.println("dropschutz: Chams-Test gestartet");
        p.sendMessage(Text.literal("§dPop-Chams-Test: Umriss 3 Blöcke vor dir"), false);
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.world == null) {
                GHOSTS.clear();
                return;
            }
            Config c = Config.INSTANCE;
            int duration = TIMES[Math.floorMod(c.chamsTime, TIMES.length)];
            for (Ghost g : GHOSTS) {
                try {
                    draw(g, c, duration);
                } catch (Exception e) {
                    if (!errorLogged) System.out.println("dropschutz: Chams-Fehler " + e);
                    errorLogged = true;
                }
                g.age++;
            }
            GHOSTS.removeIf(g -> g.age > duration);
        });
    }

    private static void draw(Ghost g, Config c, int duration) {
        // Blendet im letzten Drittel aus
        int alpha = (int) (255 * Math.min(1.0, 3.0 * (duration - g.age) / duration));
        int color = Math.max(10, alpha) << 24 | COLORS[Math.floorMod(c.chamsColor, COLORS.length)];
        float width = WIDTHS[Math.floorMod(c.chamsSize, WIDTHS.length)];
        double up = g.age * RISE[Math.floorMod(c.chamsRise, RISE.length)];
        for (double[] p : PARTS) {
            Vec3d[] v = new Vec3d[8];
            for (int i = 0; i < 8; i++) {
                double side = p[(i & 1) == 0 ? 0 : 1], height = p[(i & 2) == 0 ? 2 : 3];
                double depth = (i & 4) == 0 ? -p[4] : p[4];
                v[i] = new Vec3d(g.x + Math.cos(g.yaw) * side - Math.sin(g.yaw) * depth, g.y + up + height,
                        g.z + Math.sin(g.yaw) * side + Math.cos(g.yaw) * depth);
            }
            // 12 Kanten: Ecken, die sich in genau einem Bit unterscheiden
            for (int i = 0; i < 8; i++) {
                for (int bit = 1; bit <= 4; bit <<= 1) {
                    if ((i & bit) == 0) GizmoDrawing.line(v[i], v[i | bit], color, width);
                }
            }
        }
    }
}

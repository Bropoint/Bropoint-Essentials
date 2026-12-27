package de.dropschutz;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import java.util.*;

/** Zeigt beim Totem-Pop eine Figur aus farbigen Partikeln. */
public class PopChams {
    public static final String[] COLOR_NAMES = {"Lila", "Rot", "Grün", "Blau", "Gold", "Pink", "Weiß", "Schwarz"};
    private static final int[] COLORS = {0x9B4DCA, 0xE53935, 0x43C443, 0x3366FF, 0xFFC21A, 0xFF8AD0, 0xFFFFFF, 0x101010};
    public static final String[] TYPE_NAMES = {"Farbstaub", "Leuchtstäbe", "Flammen"};
    public static final float[] SIZES = {0.5f, 0.8f, 1.2f};
    public static final int[] TIMES = {10, 30, 60};
    public static final double[] RISE = {0, 0.015, 0.04};

    private static class Ghost {
        double x, y, z, yaw;
        int age;
    }

    private static final List<Ghost> GHOSTS = new ArrayList<>();

    public static void pop(PlayerEntity player) {
        Config c = Config.INSTANCE;
        System.out.println("dropschutz: TotemPop erkannt");
        if (!c.chams || (!c.chamsSelf && player == MinecraftClient.getInstance().player)) return;
        Ghost g = new Ghost();
        g.x = player.getX();
        g.y = player.getY();
        g.z = player.getZ();
        g.yaw = Math.toRadians(player.getYaw());
        GHOSTS.add(g);
    }

    /** Test: Figur 3 Blöcke vor dem Spieler, ohne Totem. */
    public static void test() {
        var p = MinecraftClient.getInstance().player;
        if (p == null) return;
        Ghost g = new Ghost();
        double yaw = Math.toRadians(p.getYaw());
        g.x = p.getX() - Math.sin(yaw) * 3;
        g.y = p.getY();
        g.z = p.getZ() + Math.cos(yaw) * 3;
        g.yaw = yaw;
        GHOSTS.add(g);
        System.out.println("dropschutz: Chams-Test gestartet");
        p.sendMessage(Text.literal("§dPop-Chams-Test: Figur 3 Blöcke vor dir"), false);
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.world == null) {
                GHOSTS.clear();
                return;
            }
            Config c = Config.INSTANCE;
            ParticleEffect dust = switch (Math.floorMod(c.chamsType, TYPE_NAMES.length)) {
                case 1 -> ParticleTypes.END_ROD;
                case 2 -> ParticleTypes.FLAME;
                default -> new DustParticleEffect(COLORS[Math.floorMod(c.chamsColor, COLORS.length)],
                        SIZES[Math.floorMod(c.chamsSize, SIZES.length)]);
            };
            for (Ghost g : GHOSTS) {
                if (g.age % 4 == 0) {
                    double up = g.age * RISE[Math.floorMod(c.chamsRise, RISE.length)];
                    box(client, dust, g, up, -0.25, 0.25, 1.45, 1.9);   // Kopf
                    box(client, dust, g, up, -0.25, 0.25, 0.75, 1.4);   // Körper
                    box(client, dust, g, up, -0.5, -0.3, 0.75, 1.4);    // Arme
                    box(client, dust, g, up, 0.3, 0.5, 0.75, 1.4);
                    box(client, dust, g, up, -0.22, -0.05, 0.05, 0.7);  // Beine
                    box(client, dust, g, up, 0.05, 0.22, 0.05, 0.7);
                }
                g.age++;
            }
            GHOSTS.removeIf(g -> g.age > TIMES[Math.floorMod(c.chamsTime, TIMES.length)]);
        });
    }

    private static void box(MinecraftClient client, ParticleEffect dust, Ghost g, double up,
                            double left, double right, double bottom, double top) {
        for (double a = left; a <= right + 0.001; a += (right - left) / 2) {
            for (double h = bottom; h <= top + 0.001; h += (top - bottom) / 3) {
                client.world.addParticleClient(dust, g.x + Math.cos(g.yaw) * a, g.y + h + up,
                        g.z + Math.sin(g.yaw) * a, 0, 0, 0);
            }
        }
    }
}

package de.dropschutz;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class DropSchutz implements ClientModInitializer {
    private static long firstPress;
    private static int firstSlot = -1;
    private static boolean released = true;

    @Override
    public void onInitializeClient() {
        PopChams.register();
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("dropschutz", "main"));
        KeyBinding menu = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.dropschutz.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, category));
        KeyBinding toggle = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.dropschutz.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_J, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!client.options.dropKey.isPressed()) released = true;
            while (menu.wasPressed()) client.setScreen(new MenuScreen());
            while (toggle.wasPressed()) {
                Config c = Config.INSTANCE;
                c.enabled = !c.enabled;
                c.save();
                message("Bropoint Anti-Drop: " + (c.enabled ? "§aAN" : "§cAUS"));
            }
        });
    }

    public static boolean isProtected(ItemStack stack) {
        return Config.INSTANCE.enabled && !stack.isEmpty()
                && Config.INSTANCE.items.contains(Registries.ITEM.getId(stack.getItem()).toString());
    }

    /** true = Drop aus der Hotbar verhindern */
    public static boolean blockHotbarDrop() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || !Config.INSTANCE.enabled) return false;
        ItemStack stack = client.player.getMainHandStack();
        if (stack.isEmpty()) return false;
        if (isProtected(stack)) {
            message("§cGeschützt! Im Inventar mit der Maus herausziehen.");
            return true;
        }
        if (!Config.INSTANCE.doubleQ) return false;

        int slot = client.player.getInventory().getSelectedSlot();
        long now = System.currentTimeMillis();
        if (slot == firstSlot && now - firstPress < 1000) {
            if (!released) return true; // Taste nur gehalten
            firstSlot = -1;
            return false;
        }
        firstSlot = slot;
        firstPress = now;
        released = false;
        message("§eNochmal drücken zum Droppen");
        return true;
    }

    private static void message(String text) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null) client.player.sendMessage(Text.literal(text), true);
    }
}

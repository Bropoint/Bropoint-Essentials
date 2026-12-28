package de.dropschutz.mixin;

import de.dropschutz.Config;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.List;

/** Neue Nachrichten und Scrollen im Chat gleiten weich. */
@Mixin(ChatHud.class)
public class ChatMixin {
    @Shadow @Final private List<ChatHudLine.Visible> visibleMessages;
    @Shadow private int scrolledLines;

    @Unique private Object dropschutz$newest;
    @Unique private int dropschutz$scrolled;
    @Unique private float dropschutz$offset;
    @Unique private long dropschutz$last;

    @Inject(method = "render(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/font/TextRenderer;IIIZZ)V",
            at = @At("HEAD"), require = 0)
    private void dropschutz$before(DrawContext context, TextRenderer text, int tick, int mouseX, int mouseY,
                                   boolean a, boolean b, CallbackInfo ci) {
        int added = 0;
        for (int i = 0; i < visibleMessages.size(); i++) {
            if (visibleMessages.get(i) == dropschutz$newest) {
                added = i;
                break;
            }
        }
        dropschutz$newest = visibleMessages.isEmpty() ? null : visibleMessages.get(0);
        int lines = added - (scrolledLines - dropschutz$scrolled);
        dropschutz$scrolled = scrolledLines;

        var options = MinecraftClient.getInstance().options;
        float lineHeight = (float) (9 * (options.getChatLineSpacing().getValue() + 1) * options.getChatScale().getValue());
        long now = System.nanoTime();
        float seconds = Math.min(0.1f, (now - dropschutz$last) / 1_000_000_000f);
        dropschutz$last = now;
        float speed = new float[]{9f, 16f, 28f}[Math.floorMod(Config.INSTANCE.smoothSpeed, 3)];
        dropschutz$offset = Math.max(-60f, Math.min(60f, dropschutz$offset + lines * lineHeight))
                * (float) Math.exp(-speed * seconds);

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(0f, Config.INSTANCE.smoothChat ? dropschutz$offset : 0f);
    }

    @Inject(method = "render(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/font/TextRenderer;IIIZZ)V",
            at = @At("RETURN"), require = 0)
    private void dropschutz$after(DrawContext context, TextRenderer text, int tick, int mouseX, int mouseY,
                                  boolean a, boolean b, CallbackInfo ci) {
        context.getMatrices().popMatrix();
    }
}

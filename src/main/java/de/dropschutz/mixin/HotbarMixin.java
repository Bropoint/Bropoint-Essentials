package de.dropschutz.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import de.dropschutz.Config;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Lässt den Auswahlrahmen der Hotbar weich zum neuen Slot gleiten. */
@Mixin(InGameHud.class)
public class HotbarMixin {
    @Unique private float dropschutz$shown;
    @Unique private long dropschutz$last;

    // Der zweite drawGuiTexture-Aufruf in renderHotbar zeichnet den Auswahlrahmen
    @WrapOperation(method = "renderHotbar", require = 0, at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V"))
    private void dropschutz$smooth(DrawContext context, RenderPipeline pipeline, Identifier sprite,
                                   int x, int y, int w, int h, Operation<Void> original) {
        var player = MinecraftClient.getInstance().player;
        if (!Config.INSTANCE.smoothScroll || player == null) {
            original.call(context, pipeline, sprite, x, y, w, h);
            return;
        }
        int slot = player.getInventory().getSelectedSlot();
        long now = System.nanoTime();
        float seconds = Math.min(0.1f, (now - dropschutz$last) / 1_000_000_000f);
        dropschutz$last = now;
        float speed = new float[]{9f, 16f, 28f}[Math.floorMod(Config.INSTANCE.smoothSpeed, 3)];
        dropschutz$shown += (slot - dropschutz$shown) * (1f - (float) Math.exp(-speed * seconds));

        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate((dropschutz$shown - slot) * 20f, 0f);
        original.call(context, pipeline, sprite, x, y, w, h);
        matrices.popMatrix();
    }
}

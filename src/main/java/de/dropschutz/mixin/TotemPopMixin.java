package de.dropschutz.mixin;

import de.dropschutz.PopChams;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public class TotemPopMixin {
    @Inject(method = "onEntityStatus", at = @At("TAIL"))
    private void dropschutz$pop(EntityStatusS2CPacket packet, CallbackInfo ci) {
        var world = MinecraftClient.getInstance().world;
        if (packet.getStatus() == 35 && world != null && packet.getEntity(world) instanceof PlayerEntity player) {
            PopChams.pop(player);
        }
    }
}

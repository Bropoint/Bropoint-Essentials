package de.dropschutz.mixin;

import de.dropschutz.DropSchutz;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientPlayerEntity.class)
public class PlayerDropMixin {
    @Inject(method = "dropSelectedItem", at = @At("HEAD"), cancellable = true)
    private void dropschutz$drop(boolean entireStack, CallbackInfoReturnable<Boolean> cir) {
        if (DropSchutz.blockHotbarDrop()) cir.setReturnValue(false);
    }
}

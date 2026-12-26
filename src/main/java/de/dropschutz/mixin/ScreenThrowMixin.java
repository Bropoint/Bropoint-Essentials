package de.dropschutz.mixin;

import de.dropschutz.DropSchutz;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Drop-Taste im Inventar blocken. Herausziehen mit der Maus bleibt erlaubt. */
@Mixin({HandledScreen.class, CreativeInventoryScreen.class})
public class ScreenThrowMixin {
    @Inject(method = "onMouseClick(Lnet/minecraft/screen/slot/Slot;IILnet/minecraft/screen/slot/SlotActionType;)V",
            at = @At("HEAD"), cancellable = true)
    private void dropschutz$throw(Slot slot, int slotId, int button, SlotActionType type, CallbackInfo ci) {
        if (type == SlotActionType.THROW && slot != null && DropSchutz.isProtected(slot.getStack())) ci.cancel();
    }
}

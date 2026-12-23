package dev.pearl.mixin;

import dev.pearl.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
abstract class Overlay {
    @Inject(method="render",at=@At("HEAD"),cancellable=true)
    private void pearl$hide(GuiGraphics g,DeltaTracker t,CallbackInfo ci) {
        if(Minecraft.getInstance().screen instanceof Strike) ci.cancel();
    }
    @Inject(method="render",at=@At("TAIL"))
    private void pearl$hud(GuiGraphics g,DeltaTracker t,CallbackInfo ci) {
        if(Minecraft.getInstance().screen==null && !Minecraft.getInstance().options.hideGui) Hud.draw(g,false);
    }
}

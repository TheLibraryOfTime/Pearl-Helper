package dev.pearl.mixin;

import dev.pearl.Strike;
import net.minecraft.client.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class CameraMouse {
    @Inject(method="onMove",at=@At("HEAD"),cancellable=true)
    private void pearl$look(long window,double x,double y,CallbackInfo ci) {
        if(Minecraft.getInstance().screen instanceof Strike s && s.look(x,y)) ci.cancel();
    }
}

package dev.pearl.mixin;

import dev.pearl.Strike;
import net.minecraft.client.*;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
abstract class Lens {
    @Inject(method="getFov",at=@At("HEAD"),cancellable=true)
    private void pearl$lens(Camera camera,float partial,boolean dynamic,CallbackInfoReturnable<Float> cir) {
        if(Minecraft.getInstance().screen instanceof Strike s) cir.setReturnValue(s.fov());
    }
}

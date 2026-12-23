package dev.pearl.mixin;

import dev.pearl.Strike;
import net.minecraft.client.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class Orbit {
    @Shadow private boolean detached;
    @Shadow protected abstract void setRotation(float yaw,float pitch);
    @Shadow protected abstract void setPosition(Vec3 pos);
    @Inject(method="setup",at=@At("TAIL"))
    private void pearl$orbit(CallbackInfo ci) {
        if(Minecraft.getInstance().screen instanceof Strike s) {
            detached=true;
            s.updateFlight();
            setRotation(s.yaw,s.pitch);
            setPosition(s.eye());
        }
    }
}

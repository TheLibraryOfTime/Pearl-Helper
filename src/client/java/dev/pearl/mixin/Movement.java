package dev.pearl.mixin;

import dev.pearl.Launch;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
abstract class Movement {
    @Shadow private double xLast;
    @Shadow private double yLast;
    @Shadow private double zLast;
    @Unique private Vec3 pearl$previous;

    @Inject(method="sendPosition",at=@At("HEAD"))
    private void pearl$before(CallbackInfo ci) {
        pearl$previous=new Vec3(xLast,yLast,zLast);
    }
    @Inject(method="sendPosition",at=@At("RETURN"))
    private void pearl$after(CallbackInfo ci) {
        Launch.record((LocalPlayer)(Object)this,pearl$previous,new Vec3(xLast,yLast,zLast));
    }
}

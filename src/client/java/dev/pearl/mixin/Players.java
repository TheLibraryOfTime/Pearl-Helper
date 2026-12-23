package dev.pearl.mixin;

import dev.pearl.Strike;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
abstract class Players {
    @Inject(method="shouldRender",at=@At("HEAD"),cancellable=true)
    private void pearl$filter(Entity entity, Frustum frustum, double x,double y,double z, CallbackInfoReturnable<Boolean> cir) {
        if(Minecraft.getInstance().screen instanceof Strike s && entity instanceof Player p && !s.show(p))
            cir.setReturnValue(false);
    }
}

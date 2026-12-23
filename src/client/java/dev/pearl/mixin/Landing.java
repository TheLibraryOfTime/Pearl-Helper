package dev.pearl.mixin;

import dev.pearl.Strike;
import net.minecraft.client.*;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class Landing {
    @Inject(method="extractVisibleEntities",at=@At("TAIL"))
    private void pearl$preview(Camera camera, Frustum frustum, DeltaTracker time, LevelRenderState state, CallbackInfo ci) {
        if(Minecraft.getInstance().screen instanceof Strike s) s.addPreview(state);
    }
}

package dev.pearl.mixin;

import dev.pearl.Pearl;
import dev.pearl.Diagnostics;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class Network {
    @Inject(method="handleAddEntity",at=@At("TAIL"))
    private void pearl$spawn(ClientboundAddEntityPacket packet,CallbackInfo ci) {
        Diagnostics.spawn(packet);
    }
    @Inject(method="handleMovePlayer",at=@At("TAIL"))
    private void pearl$teleport(CallbackInfo ci) {
        Diagnostics.positionUpdate();
    }
    @Inject(method="handleDamageEvent",at=@At("TAIL"))
    private void pearl$damage(ClientboundDamageEventPacket event, CallbackInfo ci) {
        Pearl.damage(event.sourceCauseId(),event.entityId());
    }
}

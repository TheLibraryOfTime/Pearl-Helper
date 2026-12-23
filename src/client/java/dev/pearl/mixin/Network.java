package dev.pearl.mixin;

import dev.pearl.Pearl;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class Network {
    @Inject(method="handleDamageEvent",at=@At("TAIL"))
    private void pearl$damage(ClientboundDamageEventPacket event, CallbackInfo ci) {
        Pearl.damage(event.sourceCauseId(),event.entityId());
    }
}

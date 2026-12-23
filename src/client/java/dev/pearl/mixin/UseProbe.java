package dev.pearl.mixin;

import dev.pearl.Diagnostics;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
abstract class UseProbe {
    @Inject(method="send",at=@At("HEAD"))
    private void pearl$use(Packet<?> packet,CallbackInfo ci) {
        if(packet instanceof ServerboundUseItemPacket use) Diagnostics.sent(use);
    }
}

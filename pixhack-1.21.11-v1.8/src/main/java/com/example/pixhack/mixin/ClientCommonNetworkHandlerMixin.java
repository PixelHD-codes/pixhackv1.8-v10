package com.example.pixhack.mixin;

import com.example.pixhack.PixHackClient;
import net.minecraft.client.network.ClientCommonNetworkHandler;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonNetworkHandler.class)
public abstract class ClientCommonNetworkHandlerMixin {
    @Inject(method = "sendPacket", at = @At("HEAD"), cancellable = true)
    private void pixhack$cancelMovePacketsInFreecam(Packet<?> packet, CallbackInfo ci) {
        if (PixHackClient.freecamEnabled && packet instanceof PlayerMoveC2SPacket) {
            ci.cancel();
        }
    }
}

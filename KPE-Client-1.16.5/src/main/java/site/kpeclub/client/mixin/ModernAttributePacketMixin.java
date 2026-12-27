package site.kpeclub.client.mixin;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeModernCompat;

/**
 * Captures modern entity attributes (notably minecraft:scale) sent by 1.20.5-1.21.11 servers
 * through ViaVersion so 1.16.5 can render players, mobs and holograms at the server's scale.
 */
@Mixin(ClientPacketListener.class)
public class ModernAttributePacketMixin {
    @Inject(method = "handleLogin", at = @At("HEAD"))
    private void kpeclient$resetScalesOnLogin(ClientboundLoginPacket packet, CallbackInfo ci) {
        KpeModernCompat.clear();
    }

    @Inject(method = "handleUpdateAttributes", at = @At("RETURN"))
    private void kpeclient$captureModernAttributes(ClientboundUpdateAttributesPacket packet, CallbackInfo ci) {
        KpeModernCompat.onAttributesUpdated(packet);
    }

    @Inject(method = "handleRemoveEntity", at = @At("RETURN"))
    private void kpeclient$forgetRemovedScales(ClientboundRemoveEntitiesPacket packet, CallbackInfo ci) {
        KpeModernCompat.removeEntities(packet.getEntityIds());
    }
}

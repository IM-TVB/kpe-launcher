package site.kpeclub.client.mixin;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundChatPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeModernCompat;

/**
 * Client-only scale recovery from vanilla {@code /attribute} command feedback.
 *
 * <p>When someone runs {@code /attribute @s minecraft:scale base set 2.0}, the server prints
 * "Base value for attribute attribute.name.scale for entity &lt;name&gt; set to 2.0" to chat even
 * though ViaBackwards removed the attribute packet for 1.16.5 clients. Parsing that message lets
 * the 1.16.5 client render the scaled entity locally with no server plugin.
 */
@Mixin(ClientPacketListener.class)
public class ChatScaleMixin {

    @Inject(method = "handleChat", at = @At("HEAD"))
    private void kpeclient$parseAttributeScaleFeedback(ClientboundChatPacket packet, CallbackInfo ci) {
        try {
            if (packet != null) KpeModernCompat.onChatMessage(packet.getMessage());
        } catch (Throwable ignored) {
        }
    }
}

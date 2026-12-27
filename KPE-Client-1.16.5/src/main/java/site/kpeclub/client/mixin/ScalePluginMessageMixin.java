package site.kpeclub.client.mixin;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeModernCompat;

/**
 * Listens for the {@code kpe:scale} plugin message so a modern server can forward entity scales
 * to 1.16.5 clients.
 *
 * <p>Why a plugin message is required: ViaBackwards rewrites modern attribute packets for legacy
 * clients and drops any attribute that has no pre-1.20.5 equivalent - including
 * {@code minecraft:scale} - so the value can never reach 1.16.5 through the attribute channel.
 * Servers that want 1.16.5 players to see scaled entities/holograms (e.g. KPE Club mobs and
 * NPCs) can send this small packet per entity through ViaVersion.
 *
 * <p>Wire format (payload of channel {@code kpe:scale}, repeated as needed):
 * <pre>
 *   VarInt entityId
 *   Float scale      (big-endian, 0.0625 - 16.0, 1.0 = no override)
 * </pre>
 */
@Mixin(ClientPacketListener.class)
public class ScalePluginMessageMixin {

    @Inject(method = "handleCustomPayload", at = @At("HEAD"))
    private void kpeclient$readPluginScale(ClientboundCustomPayloadPacket packet, CallbackInfo ci) {
        try {
            if (packet == null || !KpeModernCompat.SCALE_CHANNEL.equals(packet.getIdentifier())) return;
            KpeModernCompat.applyPluginScale(packet.getData());
        } catch (Throwable ignored) {
        }
    }
}

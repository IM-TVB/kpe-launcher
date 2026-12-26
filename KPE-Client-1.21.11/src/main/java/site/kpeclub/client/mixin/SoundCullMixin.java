package site.kpeclub.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import site.kpeclub.client.KpeClient;
import site.kpeclub.client.KpeConfig;

/**
 * Smart Sound Culling (zero visual impact):
 * Deduplicates rapid repeated distant world sounds within the same tick and caps
 * distant non-UI/non-player sound bursts to eliminate OpenAL CPU audio stutters
 * in farms, SMP hubs, and explosions without turning on Potato PC Mode.
 */
@Mixin(SoundManager.class)
public class SoundCullMixin {
    @Unique private static int kpeclient$lastTickId = -1;
    @Unique private static int kpeclient$distantSoundsInTick = 0;
    @Unique private static int kpeclient$recentCount = 0;
    @Unique private static final int[] kpeclient$recentHashes = new int[16];
    @Unique private static boolean kpeclient$hasPlayer = false;
    @Unique private static double kpeclient$px = 0.0;
    @Unique private static double kpeclient$py = 0.0;
    @Unique private static double kpeclient$pz = 0.0;

    @Inject(method = "play", at = @At("HEAD"), cancellable = true)
    private void kpeclient$cullDistantSoundBursts(SoundInstance sound, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
        KpeConfig cfg = KpeClient.config;
        if (cfg == null || !cfg.fpsBoost || !cfg.fpsBoostSmartSound || sound == null) return;
        if (sound.isRelative()) return;

        SoundSource src = sound.getSource();
        if (src == SoundSource.MASTER || src == SoundSource.MUSIC || src == SoundSource.RECORDS
                || src == SoundSource.VOICE || src == SoundSource.PLAYERS) {
            return;
        }

        int tickId = KpeClient.clientTickId;
        if (tickId != kpeclient$lastTickId) {
            kpeclient$lastTickId = tickId;
            kpeclient$distantSoundsInTick = 0;
            kpeclient$recentCount = 0;
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.player != null) {
                kpeclient$hasPlayer = true;
                kpeclient$px = mc.player.getX();
                kpeclient$py = mc.player.getY();
                kpeclient$pz = mc.player.getZ();
            } else {
                kpeclient$hasPlayer = false;
            }
        }
        if (!kpeclient$hasPlayer) return;

        double dx = sound.getX() - kpeclient$px;
        double dy = sound.getY() - kpeclient$py;
        double dz = sound.getZ() - kpeclient$pz;
        double distSq = dx * dx + dy * dy + dz * dz;

        // Always allow nearby sounds (<= 18 blocks)
        if (distSq <= 324.0) return;

        int tier = KpeClient.perfTier;
        // Under load, drop very distant ambient/neutral sounds (> 36 blocks)
        if (tier >= 1 && distSq > 1296.0 && (src == SoundSource.AMBIENT || src == SoundSource.NEUTRAL || src == SoundSource.WEATHER)) {
            cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
            return;
        }

        // Deduplicate identical distant sound events in the same tick
        Object loc = sound.getIdentifier();
        int hash = loc != null ? loc.hashCode() : 0;
        for (int i = 0; i < kpeclient$recentCount; i++) {
            if (kpeclient$recentHashes[i] == hash) {
                cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
                return;
            }
        }

        int maxDistant = tier >= 3 ? 2 : (tier == 2 ? 4 : 6);
        if (++kpeclient$distantSoundsInTick > maxDistant) {
            cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
            return;
        }

        if (kpeclient$recentCount < kpeclient$recentHashes.length) {
            kpeclient$recentHashes[kpeclient$recentCount++] = hash;
        }
    }
}

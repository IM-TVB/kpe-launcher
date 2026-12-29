package site.kpeclub.client.mixin;

import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeClient;

/**
 * Applies the KPE Client "Unicode Font" setting (OFF by default) right after 1.16.5 loads options.txt.
 *
 * <p>Unicode glyph pages (e.g. {@code unicode_page_17.png} for Khmer) are only loaded when
 * {@code forceUnicodeFont} is true, but forcing it on changes the whole UI font and can hurt legibility.
 * Players can now enable it in KPE Client Settings -> VIS -> Unicode Font when needed; the value is
 * enforced here and on every client tick so other game sessions cannot leave a stale value behind.
 */
@Mixin(Options.class)
public class UnicodeFontMixin {

    @Inject(method = "load()V", at = @At("RETURN"))
    private void kpeclient$applyUnicodeFontSetting(CallbackInfo ci) {
        if (KpeClient.config == null) return;
        ((Options) (Object) this).forceUnicodeFont = KpeClient.config.unicodeFont;
    }
}

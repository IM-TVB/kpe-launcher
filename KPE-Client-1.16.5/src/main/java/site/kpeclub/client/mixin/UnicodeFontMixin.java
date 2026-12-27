package site.kpeclub.client.mixin;

import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Forces {@code forceUnicodeFont} on every time 1.16.5 loads options.txt.
 *
 * <p>The launcher pre-writes {@code forceUnicodeFont:true} before launching, but an older game
 * session that is still open (or exits a moment later) re-saves its own options.txt with
 * {@code false} and the new session then reads the stale value. Khmer/Unicode hologram text
 * rendered by ViaVersion then shows as {@code ????} because the legacy unicode glyph pages
 * (e.g. {@code unicode_page_17.png}) are only loaded when this option is on.
 *
 * <p>Setting the field right after {@code load()} (and before the first resource reload) makes
 * the fix immune to that race, and the value is persisted as {@code true} on the next save.
 */
@Mixin(Options.class)
public class UnicodeFontMixin {

    @Inject(method = "load()V", at = @At("RETURN"))
    private void kpeclient$forceUnicodeFont(CallbackInfo ci) {
        ((Options) (Object) this).forceUnicodeFont = true;
    }
}

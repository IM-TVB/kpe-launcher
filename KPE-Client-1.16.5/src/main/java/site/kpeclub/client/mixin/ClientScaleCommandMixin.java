package site.kpeclub.client.mixin;

import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeModernCompat;

/** Intercepts the client-only {@code /kpe-scale} command before it is sent to the server. */
@Mixin(Screen.class)
public class ClientScaleCommandMixin {

    @Inject(method = "sendMessage(Ljava/lang/String;Z)V", at = @At("HEAD"), cancellable = true)
    private void kpeclient$clientScaleCommand(String message, boolean addToHistory, CallbackInfo ci) {
        try {
            if (KpeModernCompat.handleScaleCommand(message)) ci.cancel();
        } catch (Throwable ignored) {
        }
    }
}

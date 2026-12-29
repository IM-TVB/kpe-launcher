package site.kpeclub.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.TextComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeRecorder;

/** Intercepts client-only /kpe-record commands before they are sent to the server. */
@Mixin(Screen.class)
public class ClientRecordCommandMixin {

    @Inject(method = "sendMessage(Ljava/lang/String;Z)V", at = @At("HEAD"), cancellable = true)
    private void kpeclient$clientRecordCommand(String message, boolean addToHistory, CallbackInfo ci) {
        try {
            if (KpeRecorder.handleCommand(message)) {
                ci.cancel();
                Minecraft mc = Minecraft.getInstance();
                String msg = KpeRecorder.getLastMessage();
                if (mc != null && mc.player != null) {
                    mc.player.displayClientMessage(new TextComponent(msg), false);
                } else {
                    System.out.println("[KPE Client] " + msg);
                }
            }
        } catch (Throwable ignored) {
        }
    }
}

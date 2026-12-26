package site.kpeclub.client.mixin;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import site.kpeclub.client.KpeCapesScreen;
import site.kpeclub.client.KpeClient;
import site.kpeclub.client.KpeSettingsScreen;

/**
 * Adds Lunar-style Lobby quick-access buttons (KPE Settings, Capes, Profile) to the Main Menu
 * so players can configure modules, capes, and profiles before joining a world or server.
 */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
    protected TitleScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void kpeclient$addLobbyButtons(CallbackInfo ci) {
        int y = 8;
        int gap = 5;
        int profW = 98;
        int capesW = 58;
        int settingsW = 84;
        int rightX = this.width - 8;

        int profX = rightX - profW;
        int capesX = profX - gap - capesW;
        int settingsX = capesX - gap - settingsW;

        this.addRenderableWidget(Button.builder(Component.literal("KPE Settings"), b -> {
            if (this.minecraft != null) this.minecraft.setScreen(new KpeSettingsScreen(this));
        }).bounds(settingsX, y, settingsW, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Capes"), b -> {
            if (this.minecraft != null) this.minecraft.setScreen(new KpeCapesScreen(this));
        }).bounds(capesX, y, capesW, 20).build());

        String profName = KpeClient.config != null ? KpeClient.config.getActiveProfile() : "Default";
        this.addRenderableWidget(Button.builder(Component.literal("Profile: " + profName), b -> {
            if (KpeClient.config != null) {
                String next = KpeClient.config.cycleProfile();
                b.setMessage(Component.literal("Profile: " + next));
            }
        }).bounds(profX, y, profW, 20).build());
    }
}

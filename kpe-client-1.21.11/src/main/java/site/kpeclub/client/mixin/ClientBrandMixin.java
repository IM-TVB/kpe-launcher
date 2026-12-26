package site.kpeclub.client.mixin;

import net.minecraft.client.ClientBrandRetriever;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ClientBrandRetriever.class, priority = 2000)
public class ClientBrandMixin {
    @Inject(method = "getClientModName", at = @At("RETURN"), cancellable = true, remap = false)
    private static void kpeclient$overrideClientBrand(CallbackInfoReturnable<String> cir) {
        // Core KPE Client brand — always enabled and cannot be disabled.
        cir.setReturnValue("KPE Client");
    }
}

package vn.autotrade.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vn.autotrade.HadesSplashScreen;
import vn.autotrade.HadesTitleScreen;

@Mixin(TitleScreen.class)
public class TitleScreenMixin {
    private static boolean hadesShownOnce = false;

    @Inject(method = "init", at = @At("HEAD"), cancellable = true)
    private void onInit(CallbackInfo ci) {
        if (!hadesShownOnce) {
            hadesShownOnce = true;
            MinecraftClient client = MinecraftClient.getInstance();
            client.setScreen(new HadesSplashScreen(new HadesTitleScreen()));
            ci.cancel();
        }
    }
}

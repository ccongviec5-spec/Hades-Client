package vn.autotrade.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vn.autotrade.LoadingDecor;

@Mixin(LevelLoadingScreen.class)
public class LevelLoadingScreenMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void hades$worldLoading(GuiGraphics graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        LoadingDecor.worldLoading(graphics);
    }
}

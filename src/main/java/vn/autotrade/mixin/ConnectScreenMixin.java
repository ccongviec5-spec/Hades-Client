package vn.autotrade.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ConnectScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vn.autotrade.LoadingDecor;

@Mixin(ConnectScreen.class)
public class ConnectScreenMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void hades$connecting(GuiGraphics graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        LoadingDecor.connecting(graphics);
    }
}

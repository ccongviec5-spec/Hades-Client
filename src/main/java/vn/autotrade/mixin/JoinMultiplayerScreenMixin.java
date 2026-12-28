package vn.autotrade.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vn.autotrade.LoadingDecor;

@Mixin(JoinMultiplayerScreen.class)
public class JoinMultiplayerScreenMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void hades$multiplayer(GuiGraphics graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        LoadingDecor.multiplayer(graphics);
    }
}

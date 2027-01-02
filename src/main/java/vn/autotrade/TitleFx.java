package vn.autotrade;

import net.fabricmc.fabric.api.client.gui.screen().v1.ScreenEvents;
import net.minecraft.client.gui.screens.TitleScreen;

/** thay màn hình chính mặc định bằng HadesTitleScreen. */
final class TitleFx {
    static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof TitleScreen) {
                client.execute(() -> {
                    if (client.gui.screen() == screen) client.setScreenAndShow(new HadesTitleScreen());
                });
            }
        });
    }
}

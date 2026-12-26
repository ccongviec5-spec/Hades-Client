package vn.autotrade;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class MenuScreen extends Screen {
    private final Trader trader;

    public MenuScreen(Trader trader) {
        super(Component.literal("Auto Trade"));
        this.trader = trader;
    }

    @Override
    protected void init() {
        int x = width / 2 - 100;
        int y = height / 2 - 110;
        add(x, y, trader.running ? "Dừng" : "Bắt đầu", () -> {
            if (trader.running) trader.stop(minecraft, "Đã dừng");
            else trader.start();
            onClose();
        });
        add(x, y + 24, "Cà rốt: " + onOff(trader.carrot), () -> { trader.carrot = !trader.carrot; rebuildWidgets(); });
        add(x, y + 48, "Khoai tây: " + onOff(trader.potato), () -> { trader.potato = !trader.potato; rebuildWidgets(); });
        add(x, y + 72, "Tự mở /shop khi hết: " + onOff(trader.autoShop), () -> { trader.autoShop = !trader.autoShop; rebuildWidgets(); });
        add(x, y + 96, "Tốc độ: " + (trader.delay == 2 ? "Nhanh" : trader.delay == 4 ? "Vừa" : "Chậm"), () -> {
            trader.delay = trader.delay == 2 ? 4 : trader.delay == 4 ? 8 : 2;
            rebuildWidgets();
        });
        add(x, y + 120, "Cất rương khi đủ: " + trader.depositAt + " ngọc", () -> {
            trader.depositAt = trader.depositAt == 64 ? 320 : trader.depositAt == 320 ? 1 : 64;
            rebuildWidgets();
        });
        add(x, y + 144, "Chỉ Nông dân: " + onOff(trader.farmerOnly), () -> { trader.farmerOnly = !trader.farmerOnly; rebuildWidgets(); });
        add(x, y + 192, "Bí ngô: " + onOff(trader.pumpkin), () -> { trader.pumpkin = !trader.pumpkin; rebuildWidgets(); });
        add(x, y + 168, "Vứt đồ dư ngay", () -> { trader.trimNow(); onClose(); });
    }

    private static String onOff(boolean b) { return b ? "BẬT" : "TẮT"; }

    private void add(int x, int y, String label, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> action.run()).bounds(x, y, 200, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        g.drawCenteredString(font, title, width / 2, height / 2 - 122, 0xFFFFFFFF);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}

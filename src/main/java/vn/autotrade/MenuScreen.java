package vn.autotrade;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Menu Hades Client: trời đêm, trăng, sao và hoa anh đào. By Hadesior. */
public class MenuScreen extends Screen {
    private static final int BG = 0xF51A1840, SIDE = 0x80241E4A, CARD = 0xD02C2856, HOVER = 0xE0453C78;
    private static final int FIRE = 0xFFF29AC4, GOLD = 0xFFFFE3A8, TEXT = 0xFFFDF6FF, DIM = 0xFFB7ACD9;
    private static final int W = 320, H = 204;
    private static final String[] TABS = {"Trade", "Mua & Bán", "Rương"};
    private static int tab;

    private record Card(int x, int y, int w, Item icon, String name, Supplier<String> info, Supplier<Boolean> on) {}

    private final Trader trader;
    private final List<Card> cards = new ArrayList<>();
    private int left, top;

    public MenuScreen(Trader trader) {
        super(Component.literal("Hades Client"));
        this.trader = trader;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        cards.clear();
        for (int i = 0; i < TABS.length; i++) {
            int t = i;
            hit(left + 6, top + 40 + i * 24, 68, 20, () -> { tab = t; rebuildWidgets(); });
        }
        if (tab == 0) {
            card(0, Items.CARROT, "Cà rốt", null, () -> trader.carrot, () -> trader.carrot = !trader.carrot);
            card(1, Items.POTATO, "Khoai tây", null, () -> trader.potato, () -> trader.potato = !trader.potato);
            card(2, Items.PUMPKIN, "Bí ngô", null, () -> trader.pumpkin, () -> trader.pumpkin = !trader.pumpkin);
            card(3, Items.WHEAT, "Chỉ Nông dân", null, () -> trader.farmerOnly, () -> trader.farmerOnly = !trader.farmerOnly);
            card(4, Items.CLOCK, "Tốc độ", () -> trader.delay == 1 ? "Cực nhanh" : trader.delay == 2 ? "Nhanh" : trader.delay == 4 ? "Vừa" : "Chậm", null,
                    () -> trader.delay = trader.delay == 8 ? 1 : trader.delay * 2);
        } else if (tab == 1) {
            card(0, Items.EMERALD, "Tự mua shop", null, () -> trader.autoShop, () -> trader.autoShop = !trader.autoShop);
            card(1, Items.GOLD_INGOT, "Bán đồ dư", () -> "Bấm để /sell", null, () -> { trader.trimNow(); onClose(); });
        } else {
            card(0, Items.CHEST, "Cất khi đủ", () -> trader.depositAt + " ngọc", null,
                    () -> trader.depositAt = trader.depositAt >= 320 ? 64 : trader.depositAt == 64 ? 128
                            : trader.depositAt == 128 ? 256 : 320);
            card(1, Items.SHULKER_BOX, "Quên rương", () -> "Tìm bí lại", null, trader::forgetBoxes);
            card(2, Items.STICK, "Rương ngọc", () -> trader.chest == null ? "Chưa đánh dấu" : trader.chest.toShortString(),
                    null, () -> {});
        }
        hit(left + 86, top + H - 28, W - 94, 22, () -> {
            if (trader.running) trader.stop(minecraft, "Đã dừng");
            else trader.start();
            onClose();
        });
    }

    private void card(int i, Item icon, String name, Supplier<String> info, Supplier<Boolean> on, Runnable click) {
        int x = left + 86 + (i % 2) * 115;
        int y = top + 40 + (i / 2) * 44;
        cards.add(new Card(x, y, 111, icon, name, info, on));
        hit(x, y, 111, 40, click);
    }

    // nút vô hình: chỉ nhận chuột, phần nhìn thấy tự vẽ trong render
    private void hit(int x, int y, int w, int h, Runnable action) {
        addWidget(Button.builder(Component.empty(), b -> action.run()).bounds(x, y, w, h).build());
    }

    private static boolean over(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // hình chữ nhật bo góc
    private static void box(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x + 2, y, x + w - 2, y + h, color);
        g.fill(x, y + 2, x + 2, y + h - 2, color);
        g.fill(x + w - 2, y + 2, x + w, y + h - 2, color);
    }

    // trời đêm chuyển màu, trăng, sao lấp lánh và cánh hoa rơi
    private void sky(GuiGraphics g) {
        long t = System.currentTimeMillis();
        g.fillGradient(left + 2, top + 2, left + W - 2, top + H - 2, 0x604B3A8F, 0x70C45C95);
        for (int i = 0; i < 40; i++) {
            int x = left + 6 + (i * 73) % (W - 12), y = top + 4 + (i * 41) % (H - 40);
            int alpha = 60 + (int) (150 * Math.abs(Math.sin(t / 700.0 + i)));
            g.fill(x, y, x + 1, y + 1, alpha << 24 | 0xFFFFFF);
        }
        box(g, left + W - 108, top + 8, 18, 18, 0xFFFFEBC2); // trăng khuyết
        box(g, left + W - 103, top + 5, 16, 16, 0xFF2A2458);
        for (int i = 0; i < 14; i++) {
            int y = top + 4 + (int) ((t / (45 + i * 4) + i * 57) % (H - 10));
            int x = left + 6 + (int) ((i * 97 + 12 * Math.sin(t / 900.0 + i) + W) % (W - 14));
            g.fill(x, y, x + 3, y + 2, 0xA0FFB7D5);
            g.fill(x + 1, y + 2, x + 3, y + 3, 0x80FF8FC0);
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        box(g, left - 2, top - 2, W + 4, H + 4, FIRE);
        box(g, left, top, W, H, BG);
        sky(g);
        g.fill(left, top + 2, left + 80, top + H - 2, SIDE);
        g.renderItem(new ItemStack(Items.PINK_PETALS), left + 8, top + 9);
        g.drawString(font, "Hades Client", left + 30, top + 9, FIRE, true);
        g.drawString(font, "✦ By Hadesior ✦", left + 30, top + 20, GOLD, false);
        g.drawString(font, trader.running ? "● Đang chạy" : "● Đang dừng", left + W - 76, top + 14,
                trader.running ? 0xFF6BE38B : DIM, false);
        g.fill(left + 86, top + 33, left + W - 8, top + 34, FIRE);
        for (int i = 0; i < TABS.length; i++) {
            int y = top + 40 + i * 24;
            if (i == tab || over(mx, my, left + 6, y, 68, 20)) box(g, left + 6, y, 68, 20, i == tab ? HOVER : CARD);
            if (i == tab) g.fill(left + 6, y + 4, left + 8, y + 16, FIRE);
            g.drawString(font, TABS[i], left + 14, y + 6, i == tab ? TEXT : DIM, false);
        }
        for (Card c : cards) {
            boolean on = c.on != null && c.on.get();
            box(g, c.x, c.y, c.w, 40, on ? FIRE : HOVER);
            box(g, c.x + 1, c.y + 1, c.w - 2, 38, over(mx, my, c.x, c.y, c.w, 40) ? HOVER : CARD);
            g.renderItem(new ItemStack(c.icon), c.x + 6, c.y + 5);
            g.drawString(font, c.name, c.x + 26, c.y + 9, TEXT, false);
            if (c.on != null) { // công tắc
                box(g, c.x + c.w - 28, c.y + 25, 22, 10, on ? FIRE : 0xFF4A3F5C);
                int knob = on ? c.x + c.w - 15 : c.x + c.w - 27;
                box(g, knob, c.y + 26, 8, 8, TEXT);
                g.drawString(font, on ? "Bật" : "Tắt", c.x + 8, c.y + 26, on ? GOLD : DIM, false);
            } else {
                g.drawString(font, c.info.get(), c.x + 8, c.y + 26, GOLD, false);
            }
        }
        boolean hov = over(mx, my, left + 86, top + H - 28, W - 94, 22);
        box(g, left + 86, top + H - 28, W - 94, 22, trader.running ? (hov ? 0xFFD9465A : 0xFFB8354A) : (hov ? 0xFFB79CFF : 0xFF9A7BEA));
        g.drawCenteredString(font, trader.running ? "■ DỪNG LẠI" : "▶ BẮT ĐẦU", left + 86 + (W - 94) / 2, top + H - 21, TEXT);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}

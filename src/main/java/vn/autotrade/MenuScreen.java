package vn.autotrade;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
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
            card(5, Items.GOLDEN_CARROT, "Tự ăn", null, () -> trader.autoEat, () -> trader.autoEat = !trader.autoEat);
            card(4, Items.CLOCK, "Tốc độ", () -> trader.delay == 2 ? "Cực nhanh" : trader.delay == 3 ? "Nhanh" : trader.delay == 5 ? "Vừa" : "Chậm", null,
                    () -> trader.delay = trader.delay == 2 ? 3 : trader.delay == 3 ? 5 : trader.delay == 5 ? 8 : 2);
        } else if (tab == 1) {
            card(0, Items.EMERALD, "Tự mua shop", null, () -> trader.autoShop, () -> trader.autoShop = !trader.autoShop);
            card(1, Items.GOLD_INGOT, "Bán đồ dư", () -> "Bấm để /sell", null, () -> { trader.trimNow(); onClose(); });
            card(2, Items.JUKEBOX, "Nhạc chill", () -> "Lofi (mở web)", null,
                    () -> ConfirmLinkScreen.confirmLinkNow(this, "https://www.youtube.com/@LofiGirl/live"));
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

    private static final String[] SEASONS = {"Xuân", "Hạ", "Thu", "Đông"};
    private static final int[] SKY_TOP = {0x704B3A8F, 0x701E6FA8, 0x708A3B2E, 0x70324A7A};
    private static final int[] SKY_LOW = {0x80E66FA8, 0x802FB89A, 0x80E0913A, 0x809BC4E8};

    private static int mix(int a, int b, float f) {
        int out = 0;
        for (int s = 0; s < 32; s += 8) {
            int x = a >>> s & 255, y = b >>> s & 255;
            out |= (int) (x + (y - x) * f) << s;
        }
        return out;
    }

    // mỗi mùa 8 giây, chuyển màu dần sang mùa sau
    private void sky(GuiGraphics g) {
        long t = System.currentTimeMillis();
        int s = (int) (t / 8000 % 4), n = (s + 1) % 4;
        float f = Math.max(0, (t % 8000 - 6000) / 2000f);
        g.fillGradient(left + 2, top + 2, left + W - 2, top + H - 2,
                mix(SKY_TOP[s], SKY_TOP[n], f), mix(SKY_LOW[s], SKY_LOW[n], f));
        int sun = s == 1 ? 0xFFFFD84D : s == 2 ? 0xFFFF9B4A : 0xFFFFEBC2;
        int bob = (int) (2 * Math.sin(t / 600.0));
        box(g, left + W - 108, top + 8 + bob, 18, 18, sun);
        for (int i = 0; i < 24; i++) {
            float speed = s == 3 ? 55 : s == 1 ? 140 : 40;
            int y = top + 4 + (int) ((t / (speed + i * 3) + i * 57) % (H - 12));
            if (s == 1) y = top + H - 12 - (y - top); // đom đóm bay lên
            int x = left + 6 + (int) ((i * 97 + 14 * Math.sin(t / 700.0 + i) + W) % (W - 16));
            if (s == 0) { // hoa anh đào
                g.fill(x, y, x + 3, y + 2, 0xC0FFB7D5);
                g.fill(x + 1, y + 2, x + 4, y + 3, 0xA0FF8FC0);
            } else if (s == 1) { // đom đóm
                int a = 80 + (int) (170 * Math.abs(Math.sin(t / 300.0 + i)));
                g.fill(x, y, x + 2, y + 2, a << 24 | 0xF6FF7A);
            } else if (s == 2) { // lá vàng xoay
                boolean flip = (t / 200 + i) % 2 == 0;
                g.fill(x, y, x + (flip ? 4 : 2), y + (flip ? 2 : 4), i % 2 == 0 ? 0xD0FF8A2A : 0xD0D9482B);
            } else { // tuyết
                int size = 1 + i % 3;
                g.fill(x, y, x + size, y + size, 0xD0FFFFFF);
            }
        }
        g.drawString(font, "Mùa " + SEASONS[s], left + 8, top + H - 14, GOLD, true);
    }

    // mây trôi, đồi nhấp nhô và lời thoại của mèo
    private void scenery(GuiGraphics g) {
        long t = System.currentTimeMillis();
        for (int i = 0; i < 3; i++) {
            int x = left + 4 + (int) ((t / (60 + i * 25) + i * 110) % (W - 44));
            int y = top + 30 + i * 46;
            box(g, x, y + 5, 36, 9, 0x40FFFFFF);
            box(g, x + 6, y, 16, 12, 0x40FFFFFF);
            box(g, x + 18, y + 3, 13, 9, 0x40FFFFFF);
        }
        for (int x = 82; x < W - 3; x += 3) {
            int far = (int) (16 + 9 * Math.sin(x / 31.0) + 4 * Math.sin(x / 11.0 + t / 1800.0));
            int near = (int) (9 + 5 * Math.sin(x / 19.0 + 2));
            g.fill(left + x, top + H - 2 - far, left + x + 3, top + H - 2, 0x50302860);
            g.fill(left + x, top + H - 2 - near, left + x + 3, top + H - 2, 0x80201A48);
        }
    }

    private void bubble(GuiGraphics g) {
        String[] lines = {"meo~", "chill nha", "trade thôi!", "zzz...", "♪ ♫"};
        long t = System.currentTimeMillis();
        String s = lines[(int) (t / 3500 % lines.length)];
        int y = top + H - 70 + (int) (2 * Math.sin(t / 500.0));
        int w = font.width(s) + 8;
        box(g, left + 40 - w / 2, y, w, 13, 0xF0FDF6FF);
        g.fill(left + 37, y + 13, left + 41, y + 15, 0xF0FDF6FF);
        g.drawString(font, s, left + 44 - w / 2, y + 3, 0xFF3A2F63, false);
    }

    // chữ tiêu đề nhảy sóng, đổi màu
    private void title(GuiGraphics g) {
        String s = "Hades Client";
        long t = System.currentTimeMillis();
        int x = left + 30;
        for (int i = 0; i < s.length(); i++) {
            String c = s.substring(i, i + 1);
            int y = top + 9 + (int) Math.round(1.6 * Math.sin(t / 220.0 - i * 0.6));
            float f = (float) (0.5 + 0.5 * Math.sin(t / 500.0 + i * 0.5));
            g.drawString(font, c, x, y, mix(FIRE, GOLD, f), true);
            x += font.width(c);
        }
    }

    // chú mèo ngồi vẫy đuôi, chớp mắt
    private void cat(GuiGraphics g) {
        long t = System.currentTimeMillis();
        int x = left + 28, y = top + H - 52 + (int) Math.abs(2 * Math.sin(t / 400.0));
        int fur = 0xFFFFC48A, eye = 0xFF2A2040;
        g.fill(x, y, x + 4, y + 5, fur);
        g.fill(x + 16, y, x + 20, y + 5, fur);
        box(g, x, y + 3, 20, 15, fur);
        box(g, x + 2, y + 17, 16, 12, fur);
        boolean blink = t % 3000 < 150;
        g.fill(x + 5, y + 9, x + 7, y + (blink ? 10 : 12), eye);
        g.fill(x + 13, y + 9, x + 15, y + (blink ? 10 : 12), eye);
        g.fill(x + 9, y + 13, x + 11, y + 14, 0xFFFF7FA8);
        int wag = (int) (4 * Math.sin(t / 250.0));
        g.fill(x + 18, y + 25, x + 25, y + 28, fur);
        g.fill(x + 23, y + 19 + wag, x + 26, y + 28, fur);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        box(g, left - 2, top - 2, W + 4, H + 4, FIRE);
        box(g, left, top, W, H, BG);
        sky(g);
        scenery(g);
        g.fill(left, top + 2, left + 80, top + H - 2, SIDE);
        g.renderItem(new ItemStack(Items.PINK_PETALS), left + 8, top + 9);
        title(g);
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
        cat(g);
        bubble(g);
        for (Card c : cards) {
            boolean on = c.on != null && c.on.get();
            box(g, c.x, c.y, c.w, 40, on ? FIRE : HOVER);
            box(g, c.x + 1, c.y + 1, c.w - 2, 38, over(mx, my, c.x, c.y, c.w, 40) ? HOVER : CARD);
            int hop = over(mx, my, c.x, c.y, c.w, 40) ? (int) Math.abs(3 * Math.sin(System.currentTimeMillis() / 150.0)) : 0;
            g.renderItem(new ItemStack(c.icon), c.x + 6, c.y + 5 - hop);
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

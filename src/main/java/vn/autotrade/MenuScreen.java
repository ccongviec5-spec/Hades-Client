package vn.autotrade;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Menu Hades Client: chuột trái bật/tắt module, chuột phải mở cài đặt. By Hadesior. */
public class MenuScreen extends Screen {
    private static final int BG = 0xF51A1840, SIDE = 0x80241E4A, CARD = 0xD02C2856, HOVER = 0xE0453C78;
    private static final int FIRE = 0xFFF29AC4, GOLD = 0xFFFFE3A8, TEXT = 0xFFFDF6FF, DIM = 0xFFB7ACD9;
    private static final int W = 440, H = 250, COL = 140;
    private static final boolean[] open = new boolean[3]; // cột nào đang xổ cài đặt

    private record Row(int col, int index, String name, Supplier<String> value, Runnable click) {}

    private final Trader trader;
    private final FreeCam cam;
    private final KeyMapping camKey;
    private final List<Row> rows = new ArrayList<>();
    private boolean binding;
    private int left, top;

    public MenuScreen(Trader trader, FreeCam cam, KeyMapping camKey) {
        super(Component.literal("Hades Client"));
        this.trader = trader;
        this.cam = cam;
        this.camKey = camKey;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        build();
    }

    private static String onOff(boolean b) { return b ? "§aBật" : "§7Tắt"; }

    private void row(int col, String name, Supplier<String> value, Runnable click) {
        if (!open[col]) return;
        int index = (int) rows.stream().filter(r -> r.col == col).count();
        rows.add(new Row(col, index, name, value, click));
    }

    private void build() {
        rows.clear();
        row(0, "Cà rốt", () -> onOff(trader.carrot), () -> trader.carrot = !trader.carrot);
        row(0, "Khoai tây", () -> onOff(trader.potato), () -> trader.potato = !trader.potato);
        row(0, "Bí ngô", () -> onOff(trader.pumpkin), () -> trader.pumpkin = !trader.pumpkin);
        row(0, "Chỉ Nông dân", () -> onOff(trader.farmerOnly), () -> trader.farmerOnly = !trader.farmerOnly);
        row(0, "Chạy nhanh", () -> onOff(trader.sprint), () -> trader.sprint = !trader.sprint);
        row(0, "Tự ăn", () -> onOff(trader.autoEat), () -> trader.autoEat = !trader.autoEat);
        row(0, "Tự mua shop", () -> onOff(trader.autoShop), () -> trader.autoShop = !trader.autoShop);
        row(0, "Tốc độ",
                () -> trader.delay == 2 ? "Cực nhanh" : trader.delay == 3 ? "Nhanh" : trader.delay == 5 ? "Vừa" : "Chậm",
                () -> trader.delay = trader.delay == 2 ? 3 : trader.delay == 3 ? 5 : trader.delay == 5 ? 8 : 2);
        row(0, "Cất khi đủ", () -> trader.depositAt + " ngọc",
                () -> trader.depositAt = trader.depositAt >= 320 ? 64 : trader.depositAt == 64 ? 128
                        : trader.depositAt == 128 ? 256 : 320);
        row(0, "Rương ngọc", () -> trader.chest == null ? "Chưa có" : "Đã nhớ", () -> {});
        row(0, "Bán đồ dư", () -> "/sell", () -> { trader.trimNow(); onClose(); });
        row(0, "Quên rương bí", () -> trader.boxCount() + " rương", trader::forgetBoxes);
        row(0, "Nhạc chill", () -> "Mở web",
                () -> ConfirmLinkScreen.confirmLinkNow(this, "https://www.youtube.com/@LofiGirl/live"));
        row(1, "Phím bật", () -> binding ? "Nhấn..." : camKey.getTranslatedKeyMessage().getString(), () -> binding = true);
        row(1, "Tốc độ bay", () -> (int) cam.speed + "",
                () -> cam.speed = cam.speed >= 24 ? 6 : cam.speed * 2);
        row(2, "Chọn item", () -> trader.ahItems.size() + " loại",
                () -> minecraft.setScreen(new AhScreen(trader, this)));
        row(2, "Giá tối đa", () -> "$" + trader.ahMax,
                () -> trader.ahMax = trader.ahMax >= 500 ? 1 : trader.ahMax == 1 ? 10 : trader.ahMax == 10 ? 100 : 500);
        row(2, "Săn ngay 30s", () -> "▶", () -> { cam.off(); trader.huntNow(); onClose(); });
    }

    private static boolean over(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private int colX(int col) { return left + 5 + col * (COL + 5); }

    private int rowY(int index) { return top + 61 + index * 14; }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        for (int i = 0; i < 3; i++) {
            if (!over(mx, my, colX(i), top + 36, COL, 22)) continue;
            if (i == 2 && event.button() == 0) {
                trader.autoAh = !trader.autoAh;
            } else if (event.button() == 1) {
                open[i] = !open[i];
                binding = false;
                build();
            } else if (i == 0) {
                if (trader.running) trader.stop(minecraft, "Đã dừng");
                else { cam.off(); trader.start(); }
                onClose();
            } else {
                cam.toggle(trader);
                onClose();
            }
            return true;
        }
        for (Row r : rows) {
            if (over(mx, my, colX(r.col) + 4, rowY(r.index), COL - 8, 13)) {
                r.click.run();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (binding) {
            if (event.key() != 256) { // 256 = Esc: huỷ
                camKey.setKey(InputConstants.Type.KEYSYM.getOrCreate(event.key()));
                KeyMapping.resetMapping();
                minecraft.options.save();
            }
            binding = false;
            return true;
        }
        return super.keyPressed(event);
    }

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
        int y = top + H - 52 + (int) (2 * Math.sin(t / 500.0));
        int w = font.width(s) + 8;
        box(g, left + W - 24 - w / 2, y, w, 13, 0xF0FDF6FF);
        g.fill(left + W - 27, y + 13, left + W - 23, y + 15, 0xF0FDF6FF);
        g.drawString(font, s, left + W - 20 - w / 2, y + 3, 0xFF3A2F63, false);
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
        int x = left + W - 36, y = top + H - 34 + (int) Math.abs(2 * Math.sin(t / 400.0));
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
        g.renderItem(new ItemStack(Items.PINK_PETALS), left + 8, top + 9);
        title(g);
        g.drawString(font, "✦ By Hadesior ✦", left + 30, top + 21, GOLD, false);
        g.drawString(font, "Trái: bật/tắt · Phải: cài đặt", left + 150, top + 14, DIM, false);
        cat(g);
        bubble(g);
        String[] names = {"Auto Trade", "Free Cam", "Auto AH"};
        Item[] icons = {Items.EMERALD, Items.ENDER_EYE, Items.GOLD_BLOCK};
        boolean[] on = {trader.running, cam.on(), trader.autoAh};
        for (int i = 0; i < 3; i++) {
            int x = colX(i), y = top + 36;
            box(g, x, y, COL, 22, on[i] ? FIRE : HOVER);
            box(g, x + 1, y + 1, COL - 2, 20, over(mx, my, x, y, COL, 22) ? HOVER : CARD);
            g.renderItem(new ItemStack(icons[i]), x + 4, y + 3);
            g.drawString(font, names[i], x + 24, y + 7, TEXT, false);
            g.drawString(font, open[i] ? "▾" : "▸", x + COL - 11, y + 7, GOLD, false);
            if (on[i]) g.fill(x + COL - 22, y + 8, x + COL - 17, y + 13, 0xFF6BE38B);
        }
        for (Row r : rows) {
            int x = colX(r.col) + 4, y = rowY(r.index), w = COL - 8;
            boolean hov = over(mx, my, x, y, w, 13);
            box(g, x, y, w, 13, hov ? HOVER : CARD);
            if (hov) g.fill(x, y + 2, x + 2, y + 11, FIRE);
            g.drawString(font, r.name, x + 5, y + 3, TEXT, false);
            String v = r.value.get();
            g.drawString(font, v, x + w - 4 - font.width(v), y + 3, GOLD, false);
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }
}

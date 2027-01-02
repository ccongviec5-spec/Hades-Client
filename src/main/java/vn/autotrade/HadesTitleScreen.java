package vn.autotrade;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** màn hình chính hades: hoàng hôn anh đào, thẻ chọn bên trái, thanh dưới, mèo đi dạo. */
public final class HadesTitleScreen extends Screen {
    private static final int BLUE = 0xFFE5E8F0, CARD = 0x9A06070B, CARD_HOT = 0xC8202430, TXT = 0xFFF2F4FA,
            GREY = 0xFFA3AAC0, INK = 0xFF0B0D14, CARD_H = 50;
    private static final String GITHUB = "https://github.com/ccongviec5-spec/Hades-Client";
    private static final String RELEASE = GITHUB + "/releases/latest";
    private static final String[] TITLE = {"Chơi đơn", "Chơi mạng", "Menu Hades", "Tùy chọn"};
    private static final String[] SUB = {"Thế giới trên máy", "Máy chủ đã lưu", "Trade, build, free cam", "Cài đặt game"};
    private static final Item[] ICON = {Items.GRASS_BLOCK, Items.COMPASS, Items.EMERALD, Items.COMPARATOR};
    private static final int[] DAY = {0xFF2B2A5C, 0xFFE8A0A0}, NIGHT = {0xFF05060F, 0xFF1A2442};
    private static final int[] RIDGE_DAY = {0xFFB48BB8, 0xFF8C78AE, 0xFF5E6A9A, 0xFF3A4478};
    private static final int[] RIDGE_NIGHT = {0xFF2A2F55, 0xFF1F2446, 0xFF161B36, 0xFF0C1025};
    private static final double[] RIDGE_BASE = {0.66, 0.74, 0.83, 0.92}, RIDGE_AMP = {34, 28, 22, 16},
            RIDGE_FREQ = {0.011, 0.017, 0.009, 0.021};
    private static final Style UI = Style.EMPTY.withFont(
            new FontDescription.Resource(Identifier.fromNamespaceAndPath("autotrade", "ui")));
    private static boolean night;

    public HadesTitleScreen() {
        super(Component.literal("Hades Client"));
    }

    private int cardX() { return Math.max(20, width / 22); }

    private int cardW() { return Math.max(190, Math.min(250, width * 26 / 100)); }

    private int cardY(int i) { return Math.max(110, height * 26 / 100) + i * (CARD_H + 10); }

    private int barY() { return height - 40; }

    private static boolean over(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static Component ui(String s) { return Component.literal(s).withStyle(UI); }

    private static void box(GuiGraphics g, int x, int y, int w, int h, int color) {
        MenuScreen.glass(g, x, y, w, h, color);
    }

    // hình tròn đặc, vẽ theo từng dòng
    private static void disc(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int dx = (int) Math.sqrt(r * r - dy * dy);
            g.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
        }
    }

    private void label(GuiGraphics g, String s, int x, int y, int color, boolean bold, boolean shadow) {
        Component c = ui(s);
        if (bold) c = c.copy().withStyle(ChatFormatting.BOLD);
        g.drawString(font, c, x, y, color, shadow);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        long t = System.currentTimeMillis();
        int[] sky = night ? NIGHT : DAY;
        g.fillGradient(0, 0, width, height, sky[0], sky[1]);
        int sx = width * 66 / 100, sy = height * 58 / 100;
        if (night) {
            disc(g, sx, sy, 90, 0x1AC8D2F5);
            disc(g, sx, sy, 44, 0xFFE8ECFA);
        } else {
            disc(g, sx, sy, 160, 0x18FFB27A);
            disc(g, sx, sy, 96, 0x30FFC48A);
            disc(g, sx, sy, 52, 0xFFFFD2A0);
        }
        int[] ridge = night ? RIDGE_NIGHT : RIDGE_DAY;
        for (int layer = 0; layer < 4; layer++) mountain(g, layer, ridge[layer]);
        petals(g, t);
        cat(g, t);
        logo(g);
        cards(g, mx, my);
        bottom(g, mx, my);
        account(g);
    }

    // dãy núi nhiều lớp, lớp gần thì đậm hơn
    private void mountain(GuiGraphics g, int layer, int color) {
        double base = height * RIDGE_BASE[layer], amp = RIDGE_AMP[layer], f = RIDGE_FREQ[layer], ph = layer * 1.7;
        for (int x = 0; x < width; x += 4) {
            double y = base - amp * (Math.sin(x * f + ph) + 0.5 * Math.sin(x * f * 2.3 + ph * 1.9));
            g.fill(x, (int) y, x + 4, height, color);
        }
    }

    private void petals(GuiGraphics g, long t) {
        for (int i = 0; i < 40; i++) {
            int x = (int) ((i * 97 + t / (30 + i % 5 * 7) + 12 * Math.sin(t / 900.0 + i)) % (width + 20)) - 10;
            int y = (int) ((i * 61 + t / (22 + i % 6 * 5)) % (height + 20)) - 10;
            disc(g, x, y, 1 + i % 2, i % 3 == 0 ? 0xE0FFD6E4 : 0xC0F59BBE);
        }
    }

    // mèo đen đi dạo trên sườn núi gần nhất
    private void cat(GuiGraphics g, long t) {
        int span = width + 60, x = (int) (t / 45 % span) - 30, y = (int) (height * 0.92) - 14, ink = 0xFF1A1830;
        MenuScreen.box(g, x, y, 16, 9, ink);
        MenuScreen.box(g, x + 11, y - 6, 11, 11, ink);
        g.fill(x + 13, y - 9, x + 15, y - 5, ink);
        g.fill(x + 19, y - 9, x + 21, y - 5, ink);
        g.fill(x + 17, y - 2, x + 19, y, 0xFFFFD96A);
        int wag = (int) (2 * Math.sin(t / 220.0));
        g.fill(x - 3, y - 4 + wag, x - 1, y + 4, ink);
        int step = (int) (t / 160 % 2);
        g.fill(x + 2 + step, y + 8, x + 4 + step, y + 12, ink);
        g.fill(x + 12 - step, y + 8, x + 14 - step, y + 12, ink);
    }

    private void logo(GuiGraphics g) {
        int x = cardX();
        g.pose().pushMatrix();
        g.pose().scale(2.4f, 2.4f);
        label(g, "HADES", (int) (x / 2.4f), (int) (18 / 2.4f), TXT, true, true);
        g.pose().popMatrix();
        label(g, "Minecraft client · Fabric", x, 52, GREY, false, false);
        box(g, x, 66, 74, 14, BLUE);
        label(g, "v2.3.8", x + 8, 69, INK, true, false);
    }

    private void cards(GuiGraphics g, int mx, int my) {
        for (int i = 0; i < TITLE.length; i++) {
            int x = cardX(), y = cardY(i), w = cardW();
            boolean hot = over(mx, my, x, y, w, CARD_H);
            box(g, x, y, w, CARD_H, hot ? CARD_HOT : CARD);
            disc(g, x + 26, y + CARD_H / 2, 15, BLUE);
            g.renderItem(new ItemStack(ICON[i]), x + 18, y + CARD_H / 2 - 8);
            label(g, TITLE[i], x + 50, y + 11, TXT, true, false);
            label(g, SUB[i], x + 50, y + 26, GREY, false, false);
        }
    }

    private void bottom(GuiGraphics g, int mx, int my) {
        int x = cardX(), y = barY(), rx = width - 20 - 230;
        box(g, x, y, 214, 26, CARD);
        hover(g, mx, my, x + 6, y + 3, 100, 20, "Thoát");
        hover(g, mx, my, x + 110, y + 3, 100, 20, night ? "Sang ngày" : "Sang đêm");
        box(g, rx, y, 230, 26, CARD);
        hover(g, mx, my, rx + 6, y + 3, 100, 20, "GitHub");
        hover(g, mx, my, rx + 116, y + 3, 108, 20, "Bản tải");
    }

    private void hover(GuiGraphics g, int mx, int my, int x, int y, int w, int h, String s) {
        boolean hot = over(mx, my, x, y, w, h);
        if (hot) box(g, x, y, w, h, CARD_HOT);
        label(g, s, x + 8, y + 6, hot ? TXT : GREY, false, false);
    }

    private void account(GuiGraphics g) {
        int x = width - 20 - 210, y = 16, w = 210, h = 44;
        box(g, x, y, w, h, CARD);
        String name = minecraft.getUser().getName();
        disc(g, x + 24, y + h / 2, 13, 0xFFE5E8F0);
        label(g, name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(), x + 20, y + 18, INK, true, false);
        label(g, name, x + 46, y + 11, TXT, true, false);
        label(g, "Đã đăng nhập", x + 46, y + 26, GREY, false, false);
    }

    private void open(int i) {
        switch (i) {
            case 0 -> minecraft.setScreenAndShow(new SelectWorldScreen(this));
            case 1 -> minecraft.setScreenAndShow(new JoinMultiplayerScreen(this));
            case 2 -> minecraft.setScreenAndShow(new MenuScreen(AutoTradeMod.trader, AutoTradeMod.freeCam,
                    AutoTradeMod.openMenuKey).returnTo(this));
            default -> minecraft.setScreenAndShow(new OptionsScreen(this, minecraft.options));
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        for (int i = 0; i < TITLE.length; i++) {
            if (over(mx, my, cardX(), cardY(i), cardW(), CARD_H)) {
                open(i);
                return true;
            }
        }
        int x = cardX(), y = barY(), rx = width - 20 - 230;
        if (over(mx, my, x + 6, y + 3, 100, 20)) { minecraft.stop(); return true; }
        if (over(mx, my, x + 110, y + 3, 100, 20)) { night = !night; return true; }
        if (over(mx, my, rx + 6, y + 3, 100, 20)) { ConfirmLinkScreen.confirmLinkNow(this, GITHUB); return true; }
        if (over(mx, my, rx + 116, y + 3, 108, 20)) { ConfirmLinkScreen.confirmLinkNow(this, RELEASE); return true; }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void onClose() { } // màn hình chính không tự đóng, như bản gốc

    @Override
    public boolean isPauseScreen() { return false; }
}

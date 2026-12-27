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
    private static final int INK = 0xFF3B2416, BROWN = 0xFF8A5A34;
    private static final int W = 440, H = 264, COL = 140;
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

    private static String onOff(boolean b) { return b ? "§2Bật" : "§8Tắt"; }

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
        row(1, "Free Look", () -> "giữ Alt", () -> {});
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
        if (over(mx, my, left + (int) catX, catY, 32, 26)) { // chọc mèo
            jumpAt = System.currentTimeMillis();
            return true;
        }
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

    private static final String[] CAT = {
        "..k.......k.....",
        ".kok.....kok....",
        ".koookkkkooook..",
        ".koooooooooook..",
        ".koweoooooweok..",
        ".koeeoooooeeok..",
        ".kooooppoooook..",
        "..kkoooooookk...",
        "...koooooooooook",
        "...koowwwoooooko",
        "...kowwwwwooook."
    };
    private static final String[] SEASONS = {"Xuân", "Hạ", "Thu", "Đông"};
    private static final int[] GRASS = {0xFF8CC265, 0xFF5FA84A, 0xFFD39A45, 0xFFEAF3FA};
    private static final int[] PETAL = {0xFFF4A6C0, 0xFFFFD447, 0xFFD9622B, 0xFFFFFFFF};

    // con mèo tự đi qua lại, thỉnh thoảng ngồi nghỉ, bấm vào thì nhảy
    private static float catX = 40;
    private static int catDir = 1;
    private long catLast, jumpAt;
    private int catY;

    private static void box(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x + 2, y, x + w - 2, y + h, color);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, color);
        g.fill(x, y + 2, x + w, y + h - 2, color);
    }

    // tấm biển gỗ viền mực, có đổ bóng
    private static void sign(GuiGraphics g, int x, int y, int w, int h, int color) {
        box(g, x + 2, y + 2, w, h, 0x40000000);
        box(g, x, y, w, h, INK);
        box(g, x + 1, y + 1, w - 2, h - 2, color);
    }

    private void scene(GuiGraphics g) {
        long t = System.currentTimeMillis();
        int s = (int) (t / 12000 % 4);
        int ground = top + H - 8;
        g.fill(left + 3, ground, left + W - 3, top + H - 3, GRASS[s]);
        for (int x = 6; x < W - 8; x += 9) { // cỏ đung đưa
            int lean = (int) Math.round(Math.sin(t / 500.0 + x));
            g.fill(left + x, ground - 2, left + x + 1, ground, GRASS[s]);
            g.fill(left + x + lean, ground - 4, left + x + lean + 1, ground - 2, GRASS[s]);
            if (x % 63 == 6) box(g, left + x - 2, ground - 7, 5, 5, PETAL[s]);
        }
        for (int i = 0; i < 9; i++) { // cánh hoa / lá / tuyết theo mùa
            int y = top + 4 + (int) ((t / (70 + i * 6) + i * 83) % (H - 16));
            int x = left + 8 + (int) ((i * 131 + 18 * Math.sin(t / 900.0 + i) + W) % (W - 20));
            g.fill(x, y, x + 3, y + 2, PETAL[s]);
            g.fill(x + 1, y + 2, x + 3, y + 3, PETAL[s]);
        }
        g.drawString(font, "Mùa " + SEASONS[s], left + W - 56, top + 14, BROWN, false);
    }

    private void cat(GuiGraphics g) {
        long t = System.currentTimeMillis();
        float dt = catLast == 0 ? 0 : Math.min((t - catLast) / 1000f, 0.1f);
        catLast = t;
        boolean sitting = t % 11000 > 8000;
        if (!sitting) catX += catDir * 34 * dt;
        if (catX > W - 40) catDir = -1;
        if (catX < 8) catDir = 1;
        float jump = t - jumpAt < 600 ? (float) Math.sin((t - jumpAt) / 600.0 * Math.PI) * 22 : 0;
        int x0 = left + (int) catX;
        catY = top + H - 8 - 26 - (int) jump;
        for (int row = 0; row < CAT.length; row++) {
            for (int col = 0; col < 16; col++) {
                char c = CAT[row].charAt(catDir < 0 ? col : 15 - col);
                if (c == '.') continue;
                boolean blink = t % 3300 < 140;
                int color = c == 'k' ? INK : c == 'o' ? 0xFFF5A04C : c == 'p' ? 0xFFF4788A
                        : c == 'w' ? 0xFFFFF4E0 : blink ? 0xFFF5A04C : INK;
                g.fill(x0 + col * 2, catY + row * 2, x0 + col * 2 + 2, catY + row * 2 + 2, color);
            }
        }
        int step = sitting || jump > 0 ? 0 : (int) (t / 140 % 2) * 3;
        int[] legs = {7, 12, 20, 25};
        for (int i = 0; i < 4; i++) {
            int lx = x0 + (catDir < 0 ? legs[i] : 30 - legs[i]);
            int lift = (i % 2 == 0) == (step == 0) || sitting ? 0 : 2;
            g.fill(lx - 1, catY + 22, lx + 3, catY + 26 - lift, INK);
            g.fill(lx, catY + 22, lx + 2, catY + 25 - lift, 0xFFF5A04C);
        }
        String say = jump > 0 ? "Meo!!" : sitting ? "zzz..." : null;
        if (say != null) {
            int w = font.width(say) + 8;
            sign(g, x0 + 16 - w / 2, catY - 16, w, 13, 0xFFFFFFFF);
            g.drawString(font, say, x0 + 20 - w / 2, catY - 13, INK, false);
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        sign(g, left - 3, top - 3, W + 6, H + 6, 0xFFB9804E);
        box(g, left + 2, top + 2, W - 4, H - 4, 0xFFF6E7C8);
        for (int y = top + 34; y < top + H - 10; y += 14) { // dòng kẻ như sổ tay
            g.fill(left + 6, y, left + W - 6, y + 1, 0x18603A20);
        }
        scene(g);
        g.renderItem(new ItemStack(Items.PINK_PETALS), left + 8, top + 9);
        title(g);
        g.drawString(font, "vẽ bởi Hadesior", left + 30, top + 21, BROWN, false);
        g.drawString(font, "chuột trái: bật tắt   chuột phải: mở ra", left + 138, top + 14, BROWN, false);
        cat(g);
        String[] names = {"Auto Trade", "Free Cam", "Auto AH"};
        Item[] icons = {Items.EMERALD, Items.ENDER_EYE, Items.GOLD_BLOCK};
        int[] woods = {0xFFC9E4A0, 0xFFBFDDF2, 0xFFFFD98A};
        boolean[] on = {trader.running, cam.on(), trader.autoAh};
        for (int i = 0; i < 3; i++) {
            int x = colX(i), y = top + 36 - (over(mx, my, colX(i), top + 36, COL, 22) ? 1 : 0);
            sign(g, x, y, COL, 22, woods[i]);
            g.renderItem(new ItemStack(icons[i]), x + 4, y + 3);
            g.drawString(font, names[i], x + 24, y + 7, INK, false);
            g.drawString(font, open[i] ? "▾" : "▸", x + COL - 11, y + 7, INK, false);
            sign(g, x + COL - 24, y + 7, 8, 8, on[i] ? 0xFF4CC35B : 0xFFB8AA98);
        }
        for (Row r : rows) {
            int w = COL - 8, y = rowY(r.index);
            boolean hov = over(mx, my, colX(r.col) + 4, y, w, 13);
            int x = colX(r.col) + 4 + (hov ? 2 : 0);
            box(g, x, y, w, 13, hov ? 0xFFFFE6A8 : 0xFFFFFAEC);
            g.fill(x + 2, y + 12, x + w - 2, y + 13, 0x80603A20);
            g.drawString(font, r.name, x + 4, y + 3, INK, false);
            String v = r.value.get();
            g.drawString(font, v, x + w - 4 - font.width(v), y + 3, BROWN, false);
        }
    }

    private void title(GuiGraphics g) {
        String s = "Hades Client";
        long t = System.currentTimeMillis();
        int x = left + 30;
        for (int i = 0; i < s.length(); i++) {
            String c = s.substring(i, i + 1);
            int y = top + 9 + (int) Math.round(1.6 * Math.sin(t / 220.0 - i * 0.6));
            g.drawString(font, c, x + 1, y + 1, 0x50000000, false);
            g.drawString(font, c, x, y, INK, false);
            x += font.width(c);
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }
}

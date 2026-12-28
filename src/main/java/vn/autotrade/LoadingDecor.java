package vn.autotrade;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Giao diện HADES cho các màn hình Title / Multiplayer / Loading.
 * Chỉ vẽ lớp trang trí; không can thiệp tiến trình tải hoặc trạng thái kết nối gốc.
 */
public final class LoadingDecor {
    private static final int INK = 0xFF292929;
    private static final int PAPER = 0xFFF8F7F2;
    private static final int GREY = 0xFF77756F;
    private static final int PEACH = 0xFFFFCBA4;
    private static final int PICK = 0xFFFFF0B8;
    private static final int BLUE = 0xFF9BCDF5;
    public static boolean enabled = true;

    private LoadingDecor() {}

    private static void card(GuiGraphics g, int x, int y, int w, int h, int fill) {
        g.fill(x + 3, y + 4, x + w + 3, y + h + 4, 0x50000000);
        g.fill(x + 2, y, x + w - 2, y + h, INK);
        g.fill(x, y + 2, x + w, y + h - 2, INK);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 3, fill);
    }

    private static void text(GuiGraphics g, String value, int x, int y, int color) {
        g.drawString(Minecraft.getInstance().font, value, x, y, color, false);
    }

    private static void brand(GuiGraphics g, int x, int y, String subtitle) {
        card(g, x, y, 142, 32, PAPER);
        // Mặt mèo pixel nhỏ làm linh vật HADES.
        g.fill(x + 8, y + 10, x + 24, y + 23, PEACH);
        g.fill(x + 9, y + 7, x + 13, y + 12, INK);
        g.fill(x + 19, y + 7, x + 23, y + 12, INK);
        g.fill(x + 12, y + 14, x + 14, y + 16, INK);
        g.fill(x + 19, y + 14, x + 21, y + 16, INK);
        text(g, "HADES ✦", x + 30, y + 7, INK);
        text(g, subtitle, x + 30, y + 19, GREY);
    }

    private static void spinner(GuiGraphics g, int cx, int cy) {
        int phase = (int) (System.currentTimeMillis() / 90L % 8L);
        for (int i = 0; i < 8; i++) {
            double angle = (Math.PI * 2.0 * i / 8.0) - Math.PI / 2.0;
            int x = cx + (int) Math.round(Math.cos(angle) * 8);
            int y = cy + (int) Math.round(Math.sin(angle) * 8);
            int color = i == phase ? BLUE : 0xFFB9B5AC;
            g.fill(x - 2, y - 2, x + 2, y + 2, color);
        }
    }

    private static void loadingCard(GuiGraphics g, String heading, String detail) {
        int width = g.guiWidth();
        int height = g.guiHeight();
        int w = 236, h = 42;
        int x = (width - w) / 2;
        int y = height - 58;
        card(g, x, y, w, h, PAPER);
        text(g, heading, x + 11, y + 8, INK);
        text(g, detail, x + 11, y + 22, GREY);
        spinner(g, x + w - 19, y + 21);
        // Gạch trang trí kiểu doodle, không phải thanh % giả.
        g.fill(x + 10, y + h - 5, x + 40, y + h - 3, PEACH);
        g.fill(x + 43, y + h - 5, x + 55, y + h - 3, PICK);
    }

    /** Màn hình chính: giữ nguyên nút Play/Multiplayer/Options của Minecraft. */
    public static void title(GuiGraphics g) {
        if (!enabled) return;
        brand(g, 12, 12, "MINECRAFT CLIENT");
        int w = g.guiWidth();
        text(g, "Made with ♡ by Hadesior", Math.max(12, w - 145), 14, 0xDFFFFFFF);
    }

    /** Danh sách máy chủ: chỉ thêm nhãn, không che server list hoặc các nút. */
    public static void multiplayer(GuiGraphics g) {
        if (!enabled) return;
        brand(g, 12, 12, "MULTIPLAYER");
        int w = g.guiWidth();
        text(g, "Choose your world ✦", Math.max(12, w - 150), 16, 0xDFFFFFFF);
    }

    /** Kết nối server: hiện spinner trang trí, giữ nguyên nút Hủy và thông báo lỗi gốc. */
    public static void connecting(GuiGraphics g) {
        if (!enabled) return;
        loadingCard(g, "HADES • CONNECTING", "Dang ket noi toi may chu...");
    }

    /** Tải terrain/chunk: thanh tiến trình gốc của Minecraft vẫn được giữ nguyên. */
    public static void worldLoading(GuiGraphics g) {
        if (!enabled) return;
        loadingCard(g, "HADES • WORLD LOADING", "Dang nap the gioi va cac chunk...");
    }

    /** Màn hình tạm dừng: giữ nguyên menu vanilla, chỉ thêm dấu nhận diện nhỏ. */
    public static void pause(GuiGraphics g) {
        if (!enabled) return;
        brand(g, 12, 12, "PAUSED");
    }

    /** Các tác vụ có ProgressListener: giữ nguyên % tiến trình gốc của Minecraft. */
    public static void progress(GuiGraphics g) {
        if (!enabled) return;
        loadingCard(g, "HADES • WORKING", "Minecraft is processing the current task...");
    }

    /** Nạp/cập nhật resource pack: không che thanh tiến trình thật của Minecraft. */
    public static void resources(GuiGraphics g) {
        if (!enabled) return;
        brand(g, 12, 12, "PREPARING RESOURCES");
        int w = g.guiWidth();
        text(g, "HADES is getting things ready...", Math.max(12, w - 190), 16, 0xDFFFFFFF);
    }
}

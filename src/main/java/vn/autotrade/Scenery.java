package vn.autotrade;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalTime;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Cảnh nền phủ kín màn hình: giờ trong ngày, 4 mùa, thời tiết, cây cổ thụ và cô bé đi dạo. */
final class Scenery {
    static int season, weather, hour; // 0 = tự động
    static final String[] SEASON = {"Tự động", "Xuân", "Hạ", "Thu", "Đông"};
    static final String[] WEATHER = {"Tự động", "Trời quang", "Mưa", "Giông bão"};
    static final String[] HOUR = {"Theo đồng hồ", "Bình minh", "Ban ngày", "Hoàng hôn", "Ban đêm"};

    static int season() { return season > 0 ? season - 1 : (int) (System.currentTimeMillis() / 20000 % 4); }

    private static int weather() {
        if (weather > 0) return weather - 1;
        int step = (int) (System.currentTimeMillis() / 13000 % 5);
        return step == 3 ? 1 : step == 4 ? 2 : 0;
    }

    private static int time() {
        if (hour > 0) return hour - 1;
        int h = LocalTime.now().getHour();
        return h >= 5 && h < 8 ? 0 : h >= 8 && h < 17 ? 1 : h >= 17 && h < 19 ? 2 : 3;
    }

    private static void disc(GuiGraphics g, int x, int y, int r, int color) {
        for (int dy = -r; dy <= r; dy += 2) {
            int dx = (int) Math.sqrt(r * r - dy * dy);
            g.fill(x - dx, y + dy, x + dx, y + dy + 2, color);
        }
    }

    static void draw(GuiGraphics g, Font font, int w, int h) {
        long t = System.currentTimeMillis();
        int s = season(), sky = weather(), day = time(), ground = h - 22;
        int[] top = {0xFF6B5B95, 0xFF5AB4F0, 0xFF5B3A78, 0xFF0D1030};
        int[] low = {0xFFFFC3A0, 0xFFD4F1FF, 0xFFFF8E53, 0xFF2D3A70};
        g.fillGradient(0, 0, w, h, top[day], low[day]);
        if (day == 3) {
            for (int i = 0; i < 70; i++) {
                if ((t / 400 + i) % 9 != 0) g.fill(i * 137 % w, i * 53 % (h / 2), i * 137 % w + 1, i * 53 % (h / 2) + 1, 0xFFFFFFFF);
            }
        }
        if (sky == 0) disc(g, w - 60, day == 0 || day == 2 ? 70 : 34, 16, day == 3 ? 0xFFFFF3C4 : 0xFFFFD447);
        if (sky > 0) g.fill(0, 0, w, h, sky == 2 ? 0x90101828 : 0x50404A60);
        for (int i = 0; i < 6; i++) { // mây
            int x = (int) ((t / (50 + i * 15) + i * 211) % (w + 120)) - 60, y = 14 + i * 23 % 70;
            int c = sky == 0 ? 0xB0FFFFFF : 0xD0586074;
            disc(g, x, y, 11, c);
            disc(g, x + 14, y - 4, 15, c);
            disc(g, x + 30, y, 10, c);
        }
        for (int x = 0; x < w; x += 4) { // núi xa
            int m = (int) (40 + 18 * Math.sin(x / 70.0) + 9 * Math.sin(x / 23.0));
            g.fill(x, ground - m, x + 4, ground, 0x60302A60);
        }
        int[] grass = {0xFF8FCB6B, 0xFF4E9B45, 0xFFC98A3C, 0xFFEFF6FC};
        g.fill(0, ground, w, h, grass[s]);
        for (int x = 3; x < w; x += 11) {
            int lean = (int) Math.round(2 * Math.sin(t / (sky == 2 ? 120.0 : 600.0) + x));
            g.fill(x + lean, ground - 5, x + lean + 2, ground, grass[s]);
        }
        tree(g, w - Math.max(50, w / 10), ground, s, t, sky);
        tree(g, Math.max(30, w / 14), ground, s, t + 900, sky);
        int[] bits = {0xFFF7A8C4, 0xFFF5FF7A, 0xFFE8702A, 0xFFFFFFFF};
        for (int i = 0; i < 45; i++) { // hoa, đom đóm, lá, tuyết
            int x = (int) ((i * 173 + t / (sky == 2 ? 8 : 60) + 20 * Math.sin(t / 800.0 + i)) % w);
            int y = (int) ((i * 97 + t / (30 + i % 7 * 8)) % ground);
            if (s == 1) y = ground - y / 3;
            g.fill(x, y, x + 2 + i % 2, y + 2, bits[s]);
        }
        if (sky > 0) {
            for (int i = 0; i < (sky == 2 ? 220 : 110); i++) {
                int x = (int) ((i * 61 + (sky == 2 ? t / 3 : 0)) % w), y = (int) ((i * 43 + t / 2) % h);
                g.fill(x, y, x + 1, y + 7, 0x90BFD8FF);
            }
        }
        if (sky == 2 && t % 3700 < 260) { // sét
            int x = (int) (t / 3700 * 331 % w), y = 0;
            for (int i = 0; i < 9; i++, y += 16) {
                x += i % 2 == 0 ? 9 : -5;
                g.fill(x, y, x + 3, y + 18, 0xFFFFF7B0);
            }
            if (t % 3700 < 90) g.fill(0, 0, w, h, 0x50FFFFFF);
        }
        LocalTime now = LocalTime.now();
        String info = String.format("%02d:%02d · Mùa %s · %s", now.getHour(), now.getMinute(), SEASON[s + 1], WEATHER[sky + 1]);
        g.drawString(font, info, 8, 8, 0xFFFFFFFF, true);
    }

    // mỗi mùa một loại cây cổ thụ
    private static void tree(GuiGraphics g, int x, int ground, int s, long t, int sky) {
        int sway = (int) Math.round((sky == 2 ? 6 : 2) * Math.sin(t / (sky == 2 ? 250.0 : 900.0)));
        int trunk = s == 3 ? 0xFF4A3A34 : 0xFF6B4428;
        g.fill(x - 9, ground - 90, x + 9, ground, trunk);
        g.fill(x - 17, ground - 9, x + 17, ground, trunk);
        g.fill(x - 4, ground - 80, x - 2, ground - 20, 0x60000000);
        for (int i = 0; i < 26; i += 2) { // cành
            g.fill(x - 9 - i, ground - 70 - i, x - 3 - i, ground - 66 - i, trunk);
            g.fill(x + 3 + i, ground - 62 - i, x + 9 + i, ground - 58 - i, trunk);
        }
        int cx = x + sway, cy = ground - 108;
        if (s == 0) { // anh đào
            disc(g, cx - 30, cy + 12, 28, 0xFFE986AE);
            disc(g, cx + 30, cy + 8, 30, 0xFFF39BBE);
            disc(g, cx, cy - 14, 36, 0xFFF9B7D0);
            disc(g, cx - 10, cy - 24, 16, 0xFFFFD6E4);
        } else if (s == 1) { // đa cổ thụ, rễ rủ
            for (int i = -46; i <= 46; i += 13) g.fill(cx + i, cy + 10, cx + i + 1, cy + 50 + Math.abs(i * 7) % 30, 0xFF7A6A40);
            disc(g, cx - 34, cy + 6, 27, 0xFF2F6B38);
            disc(g, cx + 34, cy + 6, 27, 0xFF2F6B38);
            disc(g, cx, cy - 10, 37, 0xFF3F8A46);
            disc(g, cx - 8, cy - 22, 18, 0xFF5AA855);
        } else if (s == 2) { // phong lá đỏ
            int[] c = {0xFFB93A24, 0xFFDA5A22, 0xFFF08A24, 0xFFF7B23C};
            for (int i = 0; i < 4; i++) {
                for (int k = 0; k < 30 - i * 3; k += 3) g.fill(cx - 14 - k * 2 + i * 6, cy + 24 - i * 22 + k / 2 - 14, cx + 14 + k * 2 - i * 6, cy + 27 - i * 22 + k / 2 - 14, c[i]);
            }
        } else { // cây trụi phủ tuyết
            for (int i = 0; i < 44; i += 2) {
                for (int side = -1; side <= 1; side += 2) {
                    int bx = cx + side * i, by = cy + 22 - i + (i % 12 < 6 ? 0 : 4);
                    g.fill(bx - 2, by, bx + 3, by + 5, trunk);
                    g.fill(bx - 2, by - 3, bx + 3, by, 0xFFFFFFFF);
                }
            }
            g.fill(cx - 3, cy - 30, cx + 3, ground - 90, trunk);
            disc(g, cx, cy - 30, 7, 0xFFFFFFFF);
        }
    }

    private static void oval(GuiGraphics g, int cx, int cy, int rx, int ry, int color) {
        for (int dy = -ry; dy <= ry; dy++) {
            int dx = (int) Math.round(rx * Math.sqrt(1 - (double) dy * dy / (ry * ry)));
            g.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
        }
    }

    private static int girlX, girlY, line;
    private static long talkUntil;
    private static int girlW = 40, girlH = 96, imageW, imageH;
    private static boolean tried;
    private static final Identifier IMAGE = Identifier.fromNamespaceAndPath("autotrade", "custom_girl");

    // ảnh riêng của người chơi: config/hades-girl.png (thu nhỏ cho mịn)
    private static void loadImage() {
        tried = true;
        Path file = FabricLoader.getInstance().getConfigDir().resolve("hades-girl.png");
        if (!Files.exists(file)) return;
        try (InputStream in = Files.newInputStream(file); NativeImage full = NativeImage.read(in)) {
            int h = Math.min(full.getHeight(), 512);
            int w = Math.max(1, full.getWidth() * h / full.getHeight());
            NativeImage small = new NativeImage(w, h, false);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int x0 = x * full.getWidth() / w, x1 = Math.max(x0 + 1, (x + 1) * full.getWidth() / w);
                    int y0 = y * full.getHeight() / h, y1 = Math.max(y0 + 1, (y + 1) * full.getHeight() / h);
                    long a = 0, r = 0, g = 0, b = 0, n = 0;
                    for (int j = y0; j < y1; j++) {
                        for (int i = x0; i < x1; i++) {
                            int c = full.getPixel(i, j), alpha = c >>> 24;
                            a += alpha;
                            r += (c >> 16 & 255) * alpha;
                            g += (c >> 8 & 255) * alpha;
                            b += (c & 255) * alpha;
                            n++;
                        }
                    }
                    int color = a == 0 ? 0 : (int) (a / n) << 24 | (int) (r / a) << 16 | (int) (g / a) << 8 | (int) (b / a);
                    small.setPixel(x, y, color);
                }
            }
            Minecraft.getInstance().getTextureManager().register(IMAGE, new DynamicTexture(() -> "hades-girl", small));
            imageW = w;
            imageH = h;
        } catch (IOException | RuntimeException e) {
            imageW = 0; // ảnh hỏng hoặc không phải PNG: dùng nhân vật có sẵn
        }
    }
    private static final String[] TALK = {"Hi, mình là Haru ♡", "Hôm nay xây gì thế?", "Nhớ nghỉ mắt nha!",
            "Trade được nhiều ngọc chưa?", "Cẩn thận creeper đó!", "Mình thích mùa xuân nhất ✿"};

    static boolean click(double mx, double my) {
        if (Math.abs(mx - girlX) > girlW / 2 || my < girlY || my > girlY + girlH) return false;
        line = (line + 1) % TALK.length;
        talkUntil = System.currentTimeMillis() + 3500;
        return true;
    }

    private static void picture(GuiGraphics g, Font font, int room, int h, long t) {
        girlH = Math.min(h * 2 / 3, imageH);
        girlW = imageW * girlH / imageH;
        if (girlW > room - 8) {
            girlW = room - 8;
            girlH = imageH * girlW / imageW;
        }
        int span = Math.max(1, room - girlW - 8), p = (int) (t / 60 % (span * 2));
        int x = 4 + (p > span ? span * 2 - p : p), y = h - girlH - (int) Math.abs(3 * Math.sin(t / 400.0));
        girlX = x + girlW / 2;
        girlY = y;
        g.blit(RenderPipelines.GUI_TEXTURED, IMAGE, x, y, 0, 0, girlW, girlH, imageW, imageH, imageW, imageH);
        if (t < talkUntil) {
            int tw = font.width(TALK[line]) + 8, bx = Math.max(2, girlX - tw / 2), by = Math.max(20, y - 14);
            g.fill(bx, by, bx + tw, by + 14, 0xF0FFFFFF);
            g.drawString(font, TALK[line], bx + 4, by + 3, 0xFF3A2348, false);
        }
    }

    // cô bé đi qua đi lại ở khoảng trống bên trái bảng
    static void girl(GuiGraphics g, Font font, int room, int h) {
        long t = System.currentTimeMillis();
        if (!tried) loadImage();
        if (imageW > 0) {
            picture(g, font, room, h, t);
            return;
        }
        girlW = 40;
        girlH = 96;
        int span = Math.max(1, room - 58), p = (int) (t / 40 % (span * 2));
        boolean back = p > span;
        int f = back ? -1 : 1, x = 30 + (back ? span * 2 - p : p);
        double walk = Math.sin(t / 160.0);
        int y = h - 12 - 96 - (int) Math.abs(walk * 2), sway = (int) Math.round(walk * 2);
        int[] hairs = {0xFFF29AC4, 0xFFF2C25A, 0xFFB0503A, 0xFF8FA9E0};
        int[] darks = {0xFFD0709F, 0xFFD09A38, 0xFF85352A, 0xFF6A82C0};
        girlX = x;
        girlY = y;
        int hair = hairs[season()], dark = darks[season()], skin = 0xFFFFE3D0, navy = 0xFF39467E;
        oval(g, x, h - 12, 18, 3, 0x50000000);
        oval(g, x - f * 4 - sway, y + 34, 17, 30, dark); // tóc sau
        for (int leg = -1; leg <= 1; leg += 2) { // chân, tất, giày
            int lx = x + leg * 6 + (int) Math.round(walk * 4 * leg);
            g.fill(lx - 3, y + 68, lx + 3, y + 84, skin);
            g.fill(lx - 3, y + 80, lx + 3, y + 91, 0xFFFFFFFF);
            oval(g, lx + f * 2, y + 92, 5, 3, 0xFF5A3030);
        }
        for (int i = 0; i < 22; i++) { // váy xếp ly
            int half = 9 + i / 2;
            g.fill(x - half, y + 52 + i, x + half + 1, y + 53 + i, navy);
            for (int k = -half + 4; k < half; k += 6) g.fill(x + k, y + 56 + i, x + k + 1, y + 57 + i, 0xFF2A335E);
        }
        g.fill(x - 14, y + 71, x + 15, y + 73, 0xFFFFFFFF);
        for (int i = 0; i < 18; i++) g.fill(x - 8 - i / 6, y + 36 + i, x + 9 + i / 6, y + 37 + i, 0xFFFDFBFF);
        for (int arm = -1; arm <= 1; arm += 2) {
            int swing = (int) Math.round(walk * 3 * -arm);
            for (int i = 0; i < 24; i++) {
                int ax = x + arm * (10 + i / 5) + swing * i / 20;
                g.fill(ax - 2, y + 38 + i, ax + 3, y + 39 + i, i < 9 ? 0xFFFDFBFF : skin);
            }
            oval(g, x + arm * 14 + swing, y + 63, 3, 3, skin);
        }
        for (int i = 0; i < 8; i++) { // cổ áo thủy thủ và nơ
            g.fill(x - 10 + i, y + 36 + i, x - 5 + i, y + 37 + i, navy);
            g.fill(x + 6 - i, y + 36 + i, x + 11 - i, y + 37 + i, navy);
        }
        oval(g, x - 3, y + 46, 3, 2, 0xFFE8456B);
        oval(g, x + 3, y + 46, 3, 2, 0xFFE8456B);
        g.fill(x - 1, y + 45, x + 2, y + 52, 0xFFC4304F);
        oval(g, x, y + 19, 16, 18, hair);
        oval(g, x + f, y + 23, 12, 13, skin);
        boolean blink = t % 3100 < 130;
        for (int eye = -1; eye <= 1; eye += 2) {
            int ex = x + f * 2 + eye * 6;
            if (blink) {
                g.fill(ex - 3, y + 24, ex + 4, y + 25, 0xFF4A2E3E);
            } else {
                oval(g, ex, y + 24, 3, 4, 0xFF4A2E6E);
                oval(g, ex, y + 26, 2, 2, 0xFF8F6FD8);
                g.fill(ex - 2, y + 21, ex, y + 23, 0xFFFFFFFF);
                g.fill(ex - 4, y + 19, ex + 4, y + 20, 0xFF4A2E3E);
            }
            oval(g, ex + eye * 2, y + 30, 3, 1, 0x80FF7F9C);
        }
        g.fill(x + f * 2 - 2, y + 32, x + f * 2 + 3, y + 33, 0xFFD9546E);
        for (int i = -14; i <= 14; i += 4) { // tóc mái
            int len = 11 + Math.abs(i) / 3 + (i % 8 == 0 ? 2 : 0);
            for (int k = 0; k < len; k++) g.fill(x + i - 2 + k / 6, y + 4 + k, x + i + 3 - k / 4, y + 5 + k, hair);
        }
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 30; i++) {
                int sx = x + side * 14 + (int) (sway * i / 24.0);
                g.fill(sx - 2, y + 18 + i, sx + 3 - i / 12, y + 19 + i, hair);
            }
        }
        g.fill(x - 7, y + 6, x + 4, y + 8, 0x70FFFFFF);
        oval(g, x + 10, y + 6, 4, 3, 0xFFE8456B);
        oval(g, x + 17, y + 7, 4, 3, 0xFFE8456B);
        if (t < talkUntil) {
            String text = TALK[line];
            int tw = font.width(text) + 8, bx = Math.max(2, x - tw / 2);
            g.fill(bx, y - 17, bx + tw, y - 3, 0xF0FFFFFF);
            g.drawString(font, text, bx + 4, y - 14, 0xFF3A2348, false);
        }
    }
}

package vn.autotrade;

import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.fabricmc.loader.api.FabricLoader;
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

/** Menu Hades Client: thanh bên chọn module, bảng cài đặt có công tắc và thanh trượt. */
public class MenuScreen extends Screen {
    private static final int W = 420, H = 250, SIDE = 112, ROW = 16;
    private static final int INK = 0xFF2B2438, GREY = 0xFF8C8598, PAPER = 0xFFFCFAF5;
    private static final int PEACH = 0xFFFFD9C2, MINT = 0xFF6FD3A8, LINE = 0xFFDDD6E4;
    private static final Path LANG = FabricLoader.getInstance().getConfigDir().resolve("hades-lang.txt");
    private static boolean english = Files.exists(LANG);
    private static int page;

    private interface Row { String name(); }
    private record Toggle(String name, BooleanSupplier on, Runnable flip) implements Row {}
    private record Slider(String name, int min, int max, int step, IntSupplier get, IntConsumer set) implements Row {}
    private record Action(String name, Supplier<String> value, Runnable run) implements Row {}

    private final Trader trader;
    private final FreeCam cam;
    private final KeyMapping camKey;
    private final List<Row> rows = new ArrayList<>();
    private Slider dragging;
    private boolean binding;
    private int left, top;

    public MenuScreen(Trader trader, FreeCam cam, KeyMapping camKey) {
        super(Component.literal("Hades Client"));
        this.trader = trader;
        this.cam = cam;
        this.camKey = camKey;
    }

    private static String t(String vi, String en) { return english ? en : vi; }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2 + 6;
        build();
    }

    private static void setEnglish(boolean on) {
        english = on;
        try {
            if (on) Files.writeString(LANG, "en");
            else Files.deleteIfExists(LANG);
        } catch (IOException e) {
            // không lưu được thì chỉ đổi cho lần chơi này
        }
    }

    private void build() {
        rows.clear();
        if (page == 0) {
            rows.add(new Toggle(t("Cà rốt", "Carrots"), () -> trader.carrot, () -> trader.carrot = !trader.carrot));
            rows.add(new Toggle(t("Khoai tây", "Potatoes"), () -> trader.potato, () -> trader.potato = !trader.potato));
            rows.add(new Toggle(t("Bí ngô", "Pumpkins"), () -> trader.pumpkin, () -> trader.pumpkin = !trader.pumpkin));
            rows.add(new Toggle(t("Chỉ Nông dân", "Farmers only"), () -> trader.farmerOnly, () -> trader.farmerOnly = !trader.farmerOnly));
            rows.add(new Toggle(t("Chạy nhanh", "Sprint"), () -> trader.sprint, () -> trader.sprint = !trader.sprint));
            rows.add(new Toggle(t("Tự ăn", "Auto eat"), () -> trader.autoEat, () -> trader.autoEat = !trader.autoEat));
            rows.add(new Toggle(t("Tự mua shop", "Auto buy"), () -> trader.autoShop, () -> trader.autoShop = !trader.autoShop));
            rows.add(new Slider(t("Độ trễ trade (tick)", "Trade delay (ticks)"), 2, 8, 1, () -> trader.delay, v -> trader.delay = v));
            rows.add(new Slider(t("Cất ngọc khi đủ", "Store emeralds at"), 64, 320, 64, () -> trader.depositAt, v -> trader.depositAt = v));
            rows.add(new Action(t("Bán đồ dư", "Sell extras"), () -> "/sell", () -> { trader.trimNow(); onClose(); }));
            rows.add(new Action(t("Quên rương bí", "Forget boxes"), () -> String.valueOf(trader.boxCount()), trader::forgetBoxes));
        } else if (page == 1) {
            rows.add(new Action(t("Chọn item", "Pick items"), () -> String.valueOf(trader.ahItems.size()),
                    () -> minecraft.setScreen(new AhScreen(trader, this))));
            rows.add(new Slider(t("Giá tối đa ($)", "Max price ($)"), 1, 500, 1, () -> trader.ahMax, v -> trader.ahMax = v));
            rows.add(new Action(t("Săn ngay 30s", "Hunt now 30s"), () -> "▶", () -> { cam.off(); trader.huntNow(); onClose(); }));
        } else if (page == 2) {
            rows.add(new Action(t("Phím bật", "Toggle key"),
                    () -> binding ? "..." : camKey.getTranslatedKeyMessage().getString(), () -> binding = true));
            rows.add(new Slider(t("Tốc độ bay", "Fly speed"), 4, 32, 2, () -> (int) cam.speed, v -> cam.speed = v));
            rows.add(new Action("Free Look", () -> t("giữ Alt", "hold Alt"), () -> {}));
        } else if (page == 3) {
            Builder b = Builder.INSTANCE;
            rows.add(new Action(t("File litematic", "Schematic"), b::fileName, b::nextFile));
            rows.add(new Action(t("Đặt vị trí tại đây", "Set origin here"), b::originText, b::setOrigin));
            rows.add(new Action(t("Số block", "Blocks"), () -> String.valueOf(b.size()), () -> {}));
            rows.add(new Toggle(t("Tự đi theo", "Auto walk"), () -> b.autoWalk, () -> b.autoWalk = !b.autoWalk));
            rows.add(new Toggle(t("Khung xem trước", "Preview"), () -> b.frame, () -> b.frame = !b.frame));
            rows.add(new Toggle(t("Tự dọn block kê", "Clean scaffold"), () -> b.cleanup, () -> b.cleanup = !b.cleanup));
            rows.add(new Toggle(t("Tự lấy đồ trong rương", "Restock from chests"), () -> b.restock, () -> b.restock = !b.restock));
            rows.add(new Toggle(t("Tự mua trên /ah", "Buy from /ah"), () -> b.buyAh, () -> b.buyAh = !b.buyAh));
            rows.add(new Action(t("Giá tối đa mỗi món", "Max price per item"), () -> "$" + b.maxUnit,
                    () -> b.maxUnit = b.maxUnit >= 50000 ? 100 : b.maxUnit == 100 ? 500 : b.maxUnit == 500 ? 1000
                            : b.maxUnit == 1000 ? 5000 : b.maxUnit == 5000 ? 10000 : 50000));
            rows.add(new Action(t("Tổng tiền tối đa", "Total budget"), () -> "$" + b.budget + "M",
                    () -> b.budget = b.budget >= 50 ? 1 : b.budget == 1 ? 5 : b.budget == 5 ? 20 : 50));
            rows.add(new Toggle("Easy Redstone", () -> b.easyRedstone, () -> b.easyRedstone = !b.easyRedstone));
            rows.add(new Slider(t("Tầm đặt", "Place range"), 2, 4, 1, () -> b.range, v -> b.range = v));
            rows.add(new Slider(t("Độ trễ đặt (tick)", "Place delay (ticks)"), 1, 10, 1, () -> b.delay, v -> b.delay = v));
        } else {
            rows.add(new Action(t("Mùa", "Season"), () -> Scenery.SEASON[Scenery.season],
                    () -> Scenery.season = (Scenery.season + 1) % Scenery.SEASON.length));
            rows.add(new Action(t("Thời tiết", "Weather"), () -> Scenery.WEATHER[Scenery.weather],
                    () -> Scenery.weather = (Scenery.weather + 1) % Scenery.WEATHER.length));
            rows.add(new Action(t("Giờ", "Time"), () -> Scenery.HOUR[Scenery.hour],
                    () -> Scenery.hour = (Scenery.hour + 1) % Scenery.HOUR.length));
            rows.add(new Action("Ngôn ngữ / Language", () -> t("Tiếng Việt", "English"), () -> { setEnglish(!english); build(); }));
            rows.add(new Action(t("Nhạc chill", "Chill music"), () -> t("Mở web", "Open web"),
                    () -> ConfirmLinkScreen.confirmLinkNow(this, "https://www.youtube.com/@LofiGirl/live")));
        }
    }

    private static boolean over(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private boolean moduleOn() {
        return page == 3 ? Builder.INSTANCE.on : page == 0 ? trader.running : page == 1 ? trader.autoAh : cam.on();
    }

    private void slide(Slider s, double mx) {
        double f = Math.max(0, Math.min(1, (mx - (left + W - 130)) / 80.0));
        int v = s.min + (int) Math.round(f * (s.max - s.min) / s.step) * s.step;
        s.set.accept(v);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        if (mx < left && Scenery.click(mx, my)) return true;
        for (int i = 0; i < 5; i++) {
            if (over(mx, my, left + 8, top + 44 + i * 26, SIDE - 16, 22)) {
                page = i;
                binding = false;
                build();
                return true;
            }
        }
        if (page < 4 && over(mx, my, left + W - 44, top + 12, 30, 14)) { // công tắc chính
            if (page == 3) {
                Builder.INSTANCE.toggle(trader);
                if (Builder.INSTANCE.on) onClose();
            } else if (page == 1) {
                trader.autoAh = !trader.autoAh;
            } else if (page == 2) {
                cam.toggle(trader);
                onClose();
            } else if (trader.running) {
                trader.stop(minecraft, t("Đã dừng", "Stopped"));
            } else {
                cam.off();
                trader.start();
                onClose();
            }
            return true;
        }
        for (int i = 0; i < rows.size(); i++) {
            int y = top + 38 + i * ROW;
            if (!over(mx, my, left + SIDE + 8, y, W - SIDE - 16, ROW)) continue;
            Row row = rows.get(i);
            if (row instanceof Toggle toggle) toggle.flip.run();
            else if (row instanceof Action action) action.run.run();
            else if (row instanceof Slider slider) {
                dragging = slider;
                slide(slider, mx);
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging == null) return super.mouseDragged(event, dx, dy);
        slide(dragging, event.x());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = null;
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (binding) {
            if (event.key() != 256) {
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
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, color);
        g.fill(x, y + 2, x + w, y + h - 2, color);
    }

    private static void card(GuiGraphics g, int x, int y, int w, int h, int color) {
        box(g, x, y, w, h, INK);
        box(g, x + 1, y + 1, w - 2, h - 2, color);
    }

    private static void toggle(GuiGraphics g, int x, int y, boolean on) {
        card(g, x, y, 22, 11, on ? MINT : LINE);
        card(g, on ? x + 11 : x, y, 11, 11, PAPER);
    }

    // mèo đi trên mép bảng
    private void cat(GuiGraphics g) {
        long t = System.currentTimeMillis();
        int span = W - 180, p = (int) (t / 35 % (span * 2));
        boolean back = p > span;
        int x = left + 130 + (back ? span * 2 - p : p), y = top - 12;
        int head = back ? x - 3 : x + 9, tail = back ? x + 14 : x - 2;
        card(g, x, y + 3, 15, 8, PEACH);
        card(g, head, y - 2, 10, 9, PEACH);
        g.fill(head + 1, y - 4, head + 3, y - 1, INK);
        g.fill(head + 7, y - 4, head + 9, y - 1, INK);
        g.fill(head + (back ? 2 : 6), y + 1, head + (back ? 4 : 8), y + 3, INK);
        g.fill(tail, y - (int) (t / 250 % 2), tail + 2, y + 6, INK);
        int step = (int) (t / 160 % 2);
        g.fill(x + 2 + step, y + 10, x + 4 + step, y + 12, INK);
        g.fill(x + 11 - step, y + 10, x + 13 - step, y + 12, INK);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        Scenery.draw(g, font, width, height);
        Scenery.girl(g, font, Math.max(70, left), height);
        box(g, left + 4, top + 4, W, H, 0x60000000);
        card(g, left, top, W, H, 0xEBFCFAF5);
        cat(g);
        g.drawString(font, "HADES ✦", left + 12, top + 12, INK, false);
        g.drawString(font, "by Hadesior", left + 12, top + 24, GREY, false);
        g.fill(left + SIDE, top + 8, left + SIDE + 1, top + H - 8, LINE);
        String[] names = {"Auto Trade", "Auto AH", "Free Cam", "Auto Build", t("Chung", "General")};
        Item[] icons = {Items.EMERALD, Items.GOLD_INGOT, Items.ENDER_EYE, Items.BRICKS, Items.COMPASS};
        for (int i = 0; i < 5; i++) {
            int y = top + 44 + i * 26;
            if (i == page) card(g, left + 8, y, SIDE - 16, 22, PEACH);
            else if (over(mx, my, left + 8, y, SIDE - 16, 22)) box(g, left + 8, y, SIDE - 16, 22, 0xFFF0EBF4);
            g.renderItem(new ItemStack(icons[i]), left + 12, y + 3);
            g.drawString(font, names[i], left + 32, y + 7, INK, false);
        }
        g.drawString(font, names[page], left + SIDE + 12, top + 15, INK, false);
        g.fill(left + SIDE + 10, top + 31, left + W - 10, top + 32, LINE);
        if (page < 4) toggle(g, left + W - 40, top + 13, moduleOn());
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            int y = top + 38 + i * ROW;
            if (over(mx, my, left + SIDE + 8, y, W - SIDE - 16, ROW)) box(g, left + SIDE + 8, y, W - SIDE - 16, ROW - 1, 0xFFF0EBF4);
            g.drawString(font, row.name(), left + SIDE + 12, y + 4, INK, false);
            if (row instanceof Toggle toggle) {
                toggle(g, left + W - 40, y + 2, toggle.on.getAsBoolean());
            } else if (row instanceof Slider s) {
                int x = left + W - 130, v = s.get.getAsInt();
                int fill = 80 * (v - s.min) / (s.max - s.min);
                card(g, x, y + 5, 80, 5, LINE);
                g.fill(x + 1, y + 6, x + Math.max(1, fill), y + 9, MINT);
                card(g, x + fill - 3, y + 3, 7, 9, PAPER);
                card(g, left + W - 42, y + 1, 30, 13, PAPER);
                g.drawString(font, String.valueOf(v), left + W - 38, y + 4, INK, false);
            } else if (row instanceof Action a) {
                String v = a.value.get();
                int w = font.width(v) + 10;
                card(g, left + W - 14 - w, y + 1, w, 13, PAPER);
                g.drawString(font, v, left + W - 9 - w, y + 4, INK, false);
            }
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }
}

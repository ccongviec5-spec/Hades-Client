package vn.autotrade;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class HadesTitleScreen extends Screen {

    public HadesTitleScreen() {
        super(Text.literal("Hades Client"));
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int noteW = Math.min(300, this.width / 2);
        int noteX = centerX - noteW / 2;
        int startY = this.height / 2 - 66;
        int btnW = noteW - 44;
        int btnH = 24;
        int gap = 5;

        addDrawableChild(ButtonWidget.builder(Text.literal("Chơi đơn"), b -> {
            if (client != null) client.setScreen(new SelectWorldScreen(this));
        }).dimensions(noteX + 22, startY, btnW, btnH).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Chơi mạng"), b -> {
            if (client != null) client.setScreen(new MultiplayerScreen(this));
        }).dimensions(noteX + 22, startY + (btnH + gap), btnW, btnH).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Minecraft Realms"), b -> {
        }).dimensions(noteX + 22, startY + (btnH + gap) * 2, btnW, btnH).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("HADES CLIENT MENU (Mod)"), b -> {
            if (client != null) client.setScreen(new MenuScreen());
        }).dimensions(noteX + 22, startY + (btnH + gap) * 3, btnW, btnH).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Tuỳ chọn..."), b -> {
            if (client != null) client.setScreen(new OptionsScreen(this, client.options));
        }).dimensions(noteX + 22, startY + (btnH + gap) * 4, btnW, btnH).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Thoát trò chơi"), b -> {
            if (client != null) client.scheduleStop();
        }).dimensions(noteX + 22, startY + (btnH + gap) * 5, btnW, btnH).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, this.width, this.height, 0xFFFBF3E4);

        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("HADES CLIENT"), this.width / 2, 22, 0xFF3A2E2A);
        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("v2.3.0 - fixed  |  by Hadesior | AutoTrade & Client Edition"),
                this.width / 2, 36, 0xFF7A685F);

        int sideW = Math.min(145, (this.width - 340) / 2);
        if (sideW >= 95) {
            int lx = 16;
            int ly = this.height / 2 - 95;
            drawCard(context, lx, ly, sideW, 205);
            context.drawTextWithShadow(this.textRenderer, Text.literal("HADES QUICK TOOLS"), lx + 8, ly + 8, 0xFF3A2E2A);

            String[][] tools = {
                {"Auto Trade", "o tắt"},
                {"Auto AH", "• đang bật"},
                {"Free Cam", "o tắt"},
                {"Auto Build", "o tắt"},
                {"Chung ♪", ""}
            };
            for (int i = 0; i < tools.length; i++) {
                int ty = ly + 26 + i * 34;
                int bg = i == 0 ? 0xFFFFF0C2 : 0xFFFFFFFF;
                drawCard(context, lx + 8, ty, sideW - 16, 28);
                context.fill(lx + 9, ty + 1, lx + sideW - 9, ty + 27, bg);
                context.drawTextWithShadow(this.textRenderer, Text.literal(tools[i][0]), lx + 14, ty + 5, 0xFF231F1E);
                if (!tools[i][1].isEmpty()) {
                    int col = tools[i][1].contains("bật") ? 0xFF1E8E5A : 0xFF7A685F;
                    context.drawTextWithShadow(this.textRenderer, Text.literal(tools[i][1]), lx + 14, ty + 16, col);
                }
            }

            int rx = this.width - sideW - 16;
            int ry = this.height / 2 - 95;
            drawCard(context, rx, ry, sideW, 132);
            context.drawTextWithShadow(this.textRenderer, Text.literal("STATISTICS / SERVER"), rx + 8, ry + 8, 0xFF3A2E2A);

            int fps = client != null ? client.getCurrentFps() : 0;
            String[] stats = {
                "Ping: OK",
                "AutoTrade: Ready",
                "FPS: " + fps
            };
            for (int i = 0; i < stats.length; i++) {
                int sy = ry + 26 + i * 32;
                drawCard(context, rx + 8, sy, sideW - 16, 25);
                context.drawTextWithShadow(this.textRenderer, Text.literal(stats[i]), rx + 14, sy + 8, 0xFF231F1E);
            }
        }

        int noteW = Math.min(300, this.width / 2);
        int noteX = this.width / 2 - noteW / 2;
        int noteY = this.height / 2 - 84;
        int noteH = 205;
        drawCard(context, noteX, noteY, noteW, noteH);

        for (int x = noteX + 14; x < noteX + noteW - 14; x += 14) {
            context.fill(x, noteY - 6, x + 6, noteY + 4, 0xFF5C4B43);
        }

        super.render(context, mouseX, mouseY, delta);

        context.drawTextWithShadow(this.textRenderer,
                Text.literal("Minecraft 1.21.11/modified/Fabric | HADES CLIENT v2.3.0"),
                10, this.height - 14, 0xFF5C4B43);
        String rightFooter = "© Mojang AB. Không phân phối! | Created by Hadesior";
        context.drawTextWithShadow(this.textRenderer,
                Text.literal(rightFooter),
                this.width - this.textRenderer.getWidth(rightFooter) - 10,
                this.height - 14, 0xFF5C4B43);
    }

    private void drawCard(DrawContext ctx, int x, int y, int w, int h) {
        ctx.fill(x + 3, y + 3, x + w + 3, y + h + 3, 0x26000000);
        ctx.fill(x, y, x + w, y + h, 0xFFFFFDF7);
        ctx.fill(x, y, x + w, y + 2, 0xFF3A2E2A);
        ctx.fill(x, y + h - 2, x + w, y + h, 0xFF3A2E2A);
        ctx.fill(x, y, x + 2, y + h, 0xFF3A2E2A);
        ctx.fill(x + w - 2, y, x + w, y + h, 0xFF3A2E2A);
    }
}

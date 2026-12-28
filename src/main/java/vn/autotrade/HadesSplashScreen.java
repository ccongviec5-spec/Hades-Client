package vn.autotrade;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public class HadesSplashScreen extends Screen {
    private final Screen nextScreen;
    private final long startTimeMs = System.currentTimeMillis();
    private static final long DURATION_MS = 1800L;

    public HadesSplashScreen(Screen nextScreen) {
        super(Text.literal("Hades Client Loading"));
        this.nextScreen = nextScreen;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        long elapsed = System.currentTimeMillis() - startTimeMs;
        float progress = Math.min(1.0f, elapsed / (float) DURATION_MS);

        context.fill(0, 0, this.width, this.height, 0xFFFBF3E4);

        int boxW = Math.min(420, this.width - 40);
        int boxH = 150;
        int bx = (this.width - boxW) / 2;
        int by = (this.height - boxH) / 2;

        drawPixelPanel(context, bx, by, boxW, boxH, 0xFFFFFDF7, 0xFF3A2E2A);

        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("HADES CLIENT v2.3.0 - FIXED"),
                this.width / 2, by + 22, 0xFF3A2E2A);
        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("Đang tải giao diện Hades..."),
                this.width / 2, by + 46, 0xFF7A685F);

        int barX = bx + 28;
        int barY = by + 82;
        int barW = boxW - 56;
        int barH = 18;
        context.fill(barX - 2, barY - 2, barX + barW + 2, barY + barH + 2, 0xFF3A2E2A);
        context.fill(barX, barY, barX + barW, barY + barH, 0xFFEADBC8);
        context.fill(barX, barY, barX + (int) (barW * progress), barY + barH, 0xFF9AD0A8);

        int pct = (int) (progress * 100);
        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal(pct + "%"),
                this.width / 2, barY + 5, 0xFF231F1E);

        if (elapsed >= DURATION_MS && this.client != null) {
            this.client.setScreen(nextScreen);
        }
    }

    private void drawPixelPanel(DrawContext ctx, int x, int y, int w, int h, int fill, int border) {
        ctx.fill(x + 4, y + 4, x + w + 4, y + h + 4, 0x33000000);
        ctx.fill(x, y, x + w, y + h, fill);
        ctx.fill(x, y, x + w, y + 2, border);
        ctx.fill(x, y + h - 2, x + w, y + h, border);
        ctx.fill(x, y, x + 2, y + h, border);
        ctx.fill(x + w - 2, y, x + w, y + h, border);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}

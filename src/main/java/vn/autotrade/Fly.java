package vn.autotrade;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.lwjgl.glfw.GLFW;

/** bay ở chế độ sinh tồn bằng cách đặt vận tốc mỗi tick. server có thể kéo bạn về, hoặc coi là hack. */
final class Fly {
    static boolean on;
    static int speed = 3;            // 1..10, nhân với 0.25 block mỗi tick
    private static boolean held;     // đã tắt trọng lực của nhân vật chưa

    private Fly() { }

    static void register() {
        KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "Hades Fly (G)", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, KeyMapping.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (key.consumeClick()) toggle(mc);
            tick(mc);
        });
    }

    static void toggle(Minecraft mc) {
        on = !on;
        if (!on) release(mc);
    }

    private static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null) return;
        boolean busy = mc.gui.screen() != null || AutoTradeMod.trader.running || AutoTradeMod.freeCam.on()
                || !p.isAlive() || p.isPassenger();
        if (!on || busy) {
            release(mc);
            return;
        }
        double f = bit(mc.options.keyUp) - bit(mc.options.keyDown);
        double s = bit(mc.options.keyLeft) - bit(mc.options.keyRight);
        double u = bit(mc.options.keyJump) - bit(mc.options.keyShift);
        double r = Math.toRadians(p.getYRot());
        double v = 0.25 * speed * (mc.options.keySprint.isDown() ? 2 : 1);
        p.setDeltaMovement((-Math.sin(r) * f + Math.cos(r) * s) * v, u * v, (Math.cos(r) * f + Math.sin(r) * s) * v);
        p.setNoGravity(true);
        p.resetFallDistance();
        held = true;
    }

    private static void release(Minecraft mc) {
        if (held && mc.player != null) mc.player.setNoGravity(false);
        held = false;
    }

    private static double bit(KeyMapping k) { return k.isDown() ? 1 : 0; }
}

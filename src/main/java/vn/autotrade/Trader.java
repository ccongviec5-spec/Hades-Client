package vn.autotrade;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSelectTradePacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;

public class Trader {
    private enum State { FIND, WALK, OPENING, TRADING, SHOP }

    private static final double RANGE = 32;           // tìm dân làng trong 32 block
    private static final long SKIP_TICKS = 20 * 300;  // 5 phút sau mới quay lại

    public boolean running, carrot = true, potato = true, autoShop = true;

    private State state = State.FIND;
    private Entity target;
    private long now;
    private int timer, selected = -1, lastCount, stall;
    private final Map<Integer, Long> skip = new HashMap<>();

    public void start() {
        running = true;
        skip.clear();
        go(State.FIND);
    }

    public void stop(Minecraft mc, String why) {
        running = false;
        release(mc);
        say(mc, why);
    }

    private void go(State s) {
        state = s;
        timer = 0;
        selected = -1;
        stall = 0;
    }

    public void tick(Minecraft mc) {
        now++;
        if (!running) return;
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.gameMode == null || !p.isAlive()) {
            running = false;
            release(mc);
            return;
        }
        timer++;
        switch (state) {
            case FIND -> find(mc, p);
            case WALK -> walk(mc, p);
            case OPENING -> {
                if (p.containerMenu instanceof MerchantMenu m && !m.getOffers().isEmpty()) go(State.TRADING);
                else if (timer > 60) done(mc, p);
            }
            case TRADING -> trade(mc, p);
            case SHOP -> {
                // chờ bạn mua xong và đóng shop
                if (timer > 60 && mc.screen == null && (count(p, Items.CARROT) >= 26 && carrot
                        || count(p, Items.POTATO) >= 26 && potato)) go(State.FIND);
            }
        }
    }

    private void find(Minecraft mc, LocalPlayer p) {
        if (mc.screen != null || timer < 10) return;
        int crops = (carrot ? count(p, Items.CARROT) : 0) + (potato ? count(p, Items.POTATO) : 0);
        if (crops == 0) { shop(mc, p); return; }
        target = null;
        double best = RANGE;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e.getType() != EntityType.VILLAGER || !e.isAlive()) continue;
            if (e instanceof LivingEntity l && l.isBaby()) continue;
            if (skip.getOrDefault(e.getId(), 0L) > now) continue;
            double d = p.distanceTo(e);
            if (d < best) { best = d; target = e; }
        }
        if (target != null) go(State.WALK);
        else timer = 0;
    }

    private void walk(Minecraft mc, LocalPlayer p) {
        if (mc.screen != null) { release(mc); timer = 0; return; }
        if (!target.isAlive() || timer > 200) { done(mc, p); return; }
        double dx = target.getX() - p.getX();
        double dz = target.getZ() - p.getZ();
        double dy = target.getEyeY() - p.getEyeY();
        double flat = Math.sqrt(dx * dx + dz * dz);
        p.setYRot((float) Math.toDegrees(Math.atan2(dz, dx)) - 90f);
        p.setXRot((float) -Math.toDegrees(Math.atan2(dy, flat)));
        if (p.distanceTo(target) > 2.5) {
            mc.options.keyUp.setDown(true);
            mc.options.keyJump.setDown(p.horizontalCollision || p.isInWater());
        } else {
            release(mc);
            mc.gameMode.interact(p, target, InteractionHand.MAIN_HAND);
            go(State.OPENING);
        }
    }

    private void trade(Minecraft mc, LocalPlayer p) {
        if (!(p.containerMenu instanceof MerchantMenu menu)) { done(mc, p); return; }
        if (timer < 8) return; // nghỉ giữa các thao tác
        timer = 0;

        if (selected >= 0) {
            mc.gameMode.handleInventoryMouseClick(menu.containerId, 2, 0, ClickType.QUICK_MOVE, p);
            selected = -1;
            return;
        }

        int need = 0;
        for (int i = 0; i < menu.getOffers().size(); i++) {
            MerchantOffer o = menu.getOffers().get(i);
            ItemStack cost = o.getCostA();
            Item item = cost.getItem();
            boolean wanted = carrot && item == Items.CARROT || potato && item == Items.POTATO;
            if (!wanted || !o.getCostB().isEmpty() || o.isOutOfStock()) continue;

            int have = count(p, item) + inSlot(menu, 0, item) + inSlot(menu, 1, item);
            if (have < cost.getCount()) { need = cost.getCount(); continue; }

            int total = count(p, Items.CARROT) + count(p, Items.POTATO)
                    + inSlot(menu, 0, Items.CARROT) + inSlot(menu, 0, Items.POTATO);
            stall = total == lastCount ? stall + 1 : 0;
            lastCount = total;
            if (stall >= 4) {
                p.closeContainer();
                stop(mc, "Không trade được (túi đầy?). Đã dừng.");
                return;
            }
            selected = i;
            menu.setSelectionHint(i);
            menu.tryMoveItems(i);
            p.connection.send(new ServerboundSelectTradePacket(i));
            return;
        }

        if (need > 0 && (!carrot || count(p, Items.CARROT) < need) && (!potato || count(p, Items.POTATO) < need)) {
            shop(mc, p);
        } else {
            done(mc, p);
        }
    }

    private void shop(Minecraft mc, LocalPlayer p) {
        release(mc);
        p.closeContainer();
        if (!autoShop) { stop(mc, "Hết cà rốt / khoai tây. Đã dừng."); return; }
        p.connection.sendCommand("shop open food");
        say(mc, "Hết hàng: mua thêm rồi đóng shop, mod sẽ chạy tiếp");
        go(State.SHOP);
    }

    private void done(Minecraft mc, LocalPlayer p) {
        release(mc);
        p.closeContainer();
        if (target != null) skip.put(target.getId(), now + SKIP_TICKS);
        go(State.FIND);
    }

    private static int inSlot(MerchantMenu menu, int slot, Item item) {
        ItemStack s = menu.getSlot(slot).getItem();
        return s.getItem() == item ? s.getCount() : 0;
    }

    private static int count(LocalPlayer p, Item item) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.getItem() == item) n += s.getCount();
        }
        return n;
    }

    private static void release(Minecraft mc) {
        mc.options.keyUp.setDown(false);
        mc.options.keyJump.setDown(false);
    }

    private static void say(Minecraft mc, String text) {
        if (mc.player != null) mc.player.displayClientMessage(Component.literal("[AutoTrade] " + text), false);
    }
}

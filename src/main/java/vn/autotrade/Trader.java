package vn.autotrade;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.Level;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSelectTradePacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;

public class Trader {
    private enum State { FIND, WALK, AIM, OPENING, TRADING, DEPOSIT, TAKE, SHOP, TRIM }

    private static final double RANGE = 32;           // tìm dân làng trong 32 block

    public boolean running, carrot = true, potato = true, autoShop = true;

    public int delay = 2;          // số tick giữa các thao tác (2 = nhanh)
    public int depositAt = 64;     // đủ số ngọc này thì đi cất
    public BlockPos chest;         // rương đã đánh dấu bằng gậy
    public boolean farmerOnly = true; // chỉ trade với Nông dân
    private boolean toChest, openingChest;
    private int tries, step, stepTicks, repaths;
    private List<BlockPos> path;
    private int waitTicks;
    private boolean stopAfterTrim, forceExcess;
    public boolean pumpkin = true;                  // trade thêm bí ngô
    private BlockPos dest;                          // rương đang đi tới
    private boolean fetching;                       // đi lấy bí ngô (không phải cất ngọc)
    private final Set<Integer> finished = new HashSet<>();   // dân làng đã trade xong trong vòng này
    private final Set<BlockPos> checked = new HashSet<>();   // rương đã xem, không có bí ngô
    private long roundWait;
    private int buyFails, lastBought = -1;
    private Item buying;

    private State state = State.FIND;
    private Entity target;
    private long now;
    private int timer, selected = -1, lastCount, stall;
    private final Map<Integer, Long> skip = new HashMap<>();

    public InteractionResult markChest(Player player, Level world, InteractionHand hand, BlockHitResult hit) {
        if (openingChest || !world.isClientSide() || !player.getItemInHand(hand).is(Items.STICK)) {
            return InteractionResult.PASS;
        }
        Block b = world.getBlockState(hit.getBlockPos()).getBlock();
        if (!(b instanceof ChestBlock || b instanceof BarrelBlock)) return InteractionResult.PASS;
        chest = hit.getBlockPos().immutable();
        say(Minecraft.getInstance(), "Đã đánh dấu rương tại " + chest.toShortString());
        return InteractionResult.FAIL;
    }

    public void trimNow() {
        stopAfterTrim = !running;
        forceExcess = true;
        running = true;
        go(State.TRIM);
    }

    private boolean excess(LocalPlayer p) {
        int each = stacksEach(p);
        return each > 0 && (carrot && count(p, Items.CARROT) >= (each + 1) * 64
                || potato && count(p, Items.POTATO) >= (each + 1) * 64);
    }

    public void start() {
        stopAfterTrim = false;
        running = true;
        skip.clear();
        finished.clear();
        checked.clear();
        forceExcess = false;
        roundWait = 0;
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
        path = null;
        repaths = 0;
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
        // bạn tự mở bảng trade thì mod cũng trade luôn
        if ((state == State.FIND || state == State.WALK) && p.containerMenu instanceof MerchantMenu) {
            release(mc);
            target = null;
            go(State.TRADING);
        }
        switch (state) {
            case FIND -> find(mc, p);
            case WALK -> walk(mc, p);
            case AIM -> aim(mc, p);
            case OPENING -> opening(mc, p);
            case DEPOSIT -> deposit(mc, p);
            case TAKE -> take(mc, p);
            case TRADING -> trade(mc, p);
            case SHOP -> buy(mc, p);
            case TRIM -> trim(mc, p);
        }
    }

    private void find(Minecraft mc, LocalPlayer p) {
        if (mc.screen != null || timer < 10) return;
        int crops = (carrot ? count(p, Items.CARROT) : 0) + (potato ? count(p, Items.POTATO) : 0);
        int pumpkins = pumpkin ? count(p, Items.PUMPKIN) : 0;
        int emeralds = count(p, Items.EMERALD);
        if (chest != null && emeralds > 0 && (emeralds >= depositAt || crops + pumpkins == 0)) {
            walkToBox(chest, false);
            return;
        }
        if (pumpkin && pumpkins < 6 && p.getInventory().getFreeSlot() >= 0) {
            BlockPos box = findBox(mc, p);
            if (box != null) { walkToBox(box, true); return; }
        }
        boolean over = excess(p); // còn dư thì ưu tiên đem trade trước, chưa mua
        boolean low = autoShop && (carrot && count(p, Items.CARROT) < 26 || potato && count(p, Items.POTATO) < 26);
        if (!over && (low || crops + pumpkins == 0)) { shop(mc, p); return; }
        if (now < roundWait) return;
        toChest = false;
        tries = 0;
        target = null;
        double best = RANGE;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e.getType() != EntityType.VILLAGER || !e.isAlive()) continue;
            if (e instanceof LivingEntity l && l.isBaby()) continue;
            if (farmerOnly && !(e instanceof Villager v && v.getVillagerData().profession().is(VillagerProfession.FARMER))) continue;
            if (finished.contains(e.getId()) || skip.getOrDefault(e.getId(), 0L) > now) continue;
            double d = p.distanceTo(e);
            if (d < best) { best = d; target = e; }
        }
        if (target != null) { go(State.WALK); return; }
        timer = 0;
        if (over) { // không còn ai mua được nữa: vứt phần dư
            forceExcess = true;
            go(State.TRIM);
        } else if (!finished.isEmpty()) {
            finished.clear();
            checked.clear();
            roundWait = now + 20 * 30;
            say(mc, "Đã trade hết một vòng, 30 giây nữa quay lại kiểm tra");
        }
    }

    private void walkToBox(BlockPos pos, boolean fetch) {
        dest = pos;
        fetching = fetch;
        toChest = true;
        tries = 0;
        go(State.WALK);
    }

    /** Rương / shulker / thùng gần nhất (trong 8 block) chưa xem. */
    private BlockPos findBox(Minecraft mc, LocalPlayer p) {
        BlockPos at = p.blockPosition(), best = null;
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-8, -3, -8), at.offset(8, 3, 8))) {
            if (pos.equals(chest) || checked.contains(pos)) continue;
            Block b = mc.level.getBlockState(pos).getBlock();
            if (!(b instanceof ChestBlock || b instanceof BarrelBlock || b instanceof ShulkerBoxBlock)) continue;
            if (best == null || pos.distSqr(at) < best.distSqr(at)) best = pos.immutable();
        }
        return best;
    }

    // lấy đúng 1 stack bí ngô từ rương / shulker đang mở
    private void take(Minecraft mc, LocalPlayer p) {
        if (timer < 8) return;
        AbstractContainerMenu menu = p.containerMenu;
        if (menu == p.inventoryMenu) { go(State.FIND); return; }
        for (int i = 0; i < menu.slots.size() - 36; i++) {
            if (!menu.getSlot(i).getItem().is(Items.PUMPKIN)) continue;
            mc.gameMode.handleInventoryMouseClick(menu.containerId, i, 0, ClickType.QUICK_MOVE, p);
            p.closeContainer();
            say(mc, "Đã lấy bí ngô");
            go(State.FIND);
            return;
        }
        checked.add(dest);
        p.closeContainer();
        go(State.FIND);
    }

    private Vec3 goal() {
        return toChest ? Vec3.atCenterOf(dest) : target.getEyePosition();
    }

    private void lookAt(LocalPlayer p, Vec3 g) {
        double dx = g.x - p.getX();
        double dy = g.y - p.getEyeY();
        double dz = g.z - p.getZ();
        p.setYRot((float) Math.toDegrees(Math.atan2(dz, dx)) - 90f);
        p.setXRot((float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
    }

    private void walk(Minecraft mc, LocalPlayer p) {
        if (mc.screen != null) { release(mc); timer = 0; return; }
        if (!toChest && !target.isAlive()) { done(mc, p); return; }
        if (timer > (toChest ? 800 : 400)) {
            if (toChest) { boxFailed(mc, "Không đi tới được rương"); return; }
            say(mc, "Không đi tới được dân làng này, bỏ qua");
            done(mc, p);
            return;
        }
        if (path == null) {
            release(mc);
            path = PathFinder.find(mc.level, p, goal());
            step = 0;
            stepTicks = 0;
            if (path == null) {
                if (toChest) { boxFailed(mc, "Không tìm được đường tới rương"); return; }
                say(mc, "Không có đường tới dân làng này, bỏ qua");
                done(mc, p);
                return;
            }
        }
        BlockPos node = path.get(step);
        double dx = node.getX() + 0.5 - p.getX();
        double dz = node.getZ() + 0.5 - p.getZ();
        if (Math.hypot(dx, dz) < 0.35 && Math.abs(node.getY() - p.getY()) < 1.2) {
            stepTicks = 0;
            if (++step >= path.size()) {
                release(mc);
                go(State.AIM);
            }
            return;
        }
        if (++stepTicks > 40) { // bị kẹt thì tìm đường lại
            if (++repaths > 3) timer = 10000;
            path = null;
            return;
        }
        p.setYRot((float) Math.toDegrees(Math.atan2(dz, dx)) - 90f);
        p.setXRot(10f);
        mc.options.keyUp.setDown(true);
        mc.options.keyJump.setDown(node.getY() > p.getY() + 0.6 || p.isInWater());
    }

    // quay mặt, chờ server nhận hướng nhìn rồi mới bấm
    private void aim(Minecraft mc, LocalPlayer p) {
        if (!toChest && !target.isAlive()) { done(mc, p); return; }
        lookAt(p, goal());
        if (timer < 5) return;
        tries++;
        if (toChest) {
            Vec3 top = Vec3.atCenterOf(dest).add(0, 0.4, 0);
            openingChest = true;
            mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, new BlockHitResult(top, Direction.UP, dest, false));
            openingChest = false;
        } else {
            EntityHitResult hit = new EntityHitResult(target, target.position().add(0, target.getBbHeight() * 0.6, 0));
            InteractionResult r = mc.gameMode.interactAt(p, target, hit, InteractionHand.MAIN_HAND);
            if (!r.consumesAction()) mc.gameMode.interact(p, target, InteractionHand.MAIN_HAND);
        }
        p.swing(InteractionHand.MAIN_HAND);
        go(State.OPENING);
    }

    private void opening(Minecraft mc, LocalPlayer p) {
        if (!toChest && p.containerMenu instanceof MerchantMenu m && !m.getOffers().isEmpty()) {
            go(State.TRADING);
        } else if (toChest && p.containerMenu != p.inventoryMenu) {
            go(fetching ? State.TAKE : State.DEPOSIT);
        } else if (timer > 30) {
            if (tries < 3) { go(State.AIM); return; }
            if (toChest) { boxFailed(mc, "Không mở được rương"); return; }
            say(mc, "Bấm 3 lần không mở được dân làng, thử lại sau");
            done(mc, p);
            if (target != null) skip.put(target.getId(), now + 200);
        }
    }

    private void boxFailed(Minecraft mc, String why) {
        release(mc);
        if (fetching) { // bỏ qua rương này, tìm rương khác
            checked.add(dest);
            go(State.FIND);
        } else {
            stop(mc, why + ". Đã dừng.");
        }
    }

    private void deposit(Minecraft mc, LocalPlayer p) {
        if (!(p.containerMenu instanceof ChestMenu menu)) { go(State.FIND); return; }
        if (timer < Math.max(delay, 3)) return;
        timer = 0;
        for (int i = menu.getRowCount() * 9; i < menu.slots.size(); i++) {
            if (!menu.getSlot(i).getItem().is(Items.EMERALD)) continue;
            int total = count(p, Items.EMERALD);
            stall = total == lastCount ? stall + 1 : 0;
            lastCount = total;
            if (stall >= 4) {
                p.closeContainer();
                stop(mc, "Rương đầy. Đã dừng.");
                return;
            }
            mc.gameMode.handleInventoryMouseClick(menu.containerId, i, 0, ClickType.QUICK_MOVE, p);
            return;
        }
        p.closeContainer();
        say(mc, "Đã cất ngọc vào rương");
        go(State.FIND);
    }

    private void trade(Minecraft mc, LocalPlayer p) {
        if (!(p.containerMenu instanceof MerchantMenu menu)) { done(mc, p); return; }
        if (timer < delay) return; // nghỉ giữa các thao tác
        timer = 0;

        if (selected >= 0) {
            mc.gameMode.handleInventoryMouseClick(menu.containerId, 2, 0, ClickType.QUICK_MOVE, p);
            selected = -1;
            return;
        }

        int need = 0;
        boolean lacking = false;
        for (int i = 0; i < menu.getOffers().size(); i++) {
            MerchantOffer o = menu.getOffers().get(i);
            ItemStack cost = o.getCostA();
            Item item = cost.getItem();
            boolean wanted = carrot && item == Items.CARROT || potato && item == Items.POTATO
                    || pumpkin && item == Items.PUMPKIN;
            if (!wanted || !o.getCostB().isEmpty() || o.isOutOfStock()) continue;

            int have = count(p, item) + inSlot(menu, 0, item) + inSlot(menu, 1, item);
            if (have < cost.getCount()) {
                if (item == Items.PUMPKIN) lacking = true;
                else need = cost.getCount();
                continue;
            }

            int total = count(p, item) + inSlot(menu, 0, item);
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
        } else if (need > 0 || lacking) { // thiếu hàng: chưa tính là xong
            if (target != null) skip.put(target.getId(), now + 20 * 30);
            release(mc);
            p.closeContainer();
            go(State.FIND);
        } else {
            done(mc, p);
        }
    }

    private void shop(Minecraft mc, LocalPlayer p) {
        // còn ngọc thì cất trước, vòng sau mới mở shop
        if (chest != null && count(p, Items.EMERALD) > 0) {
            release(mc);
            p.closeContainer();
            walkToBox(chest, false);
            return;
        }
        release(mc);
        p.closeContainer();
        // phần lẻ không đủ trade thì vứt trước khi mua
        int c = count(p, Items.CARROT), t = count(p, Items.POTATO);
        if (autoShop && (carrot && c > 0 && c < 26 || potato && t > 0 && t < 26)) {
            go(State.TRIM);
            return;
        }
        if (!autoShop) { stop(mc, "Hết cà rốt / khoai tây. Đã dừng."); return; }
        p.connection.sendCommand("shop open food");
        buyFails = 0;
        lastBought = -1;
        buying = null;
        go(State.SHOP);
    }

    /** Số stack cho mỗi loại: nửa túi đồ, chừa 2 ô trống để nhận ngọc. */
    private int stacksEach(LocalPlayer p) {
        int usable = pumpkin ? -3 : -2;
        for (int i = 0; i < 36; i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.isEmpty() || pumpkin && s.getItem() == Items.PUMPKIN || carrot && s.getItem() == Items.CARROT || potato && s.getItem() == Items.POTATO) usable++;
        }
        return Math.max(0, usable / (carrot && potato ? 2 : 1));
    }

    private boolean wants(LocalPlayer p, Item item, int each) {
        int have = count(p, item);
        return have <= (each - 1) * 64 || have < 26;
    }

    private void buy(Minecraft mc, LocalPlayer p) {
        if (timer < 5) return;
        if (excess(p)) { // mua lố thì đem đi trade trước
            p.closeContainer();
            go(State.FIND);
            return;
        }
        int each = stacksEach(p);
        Item want = carrot && wants(p, Items.CARROT, each) ? Items.CARROT
                : potato && wants(p, Items.POTATO, each) ? Items.POTATO : null;
        if (each == 0) { closeAndStop(mc, p, "Túi đồ không còn chỗ để mua. Đã dừng."); return; }
        if (want == null) {
            p.closeContainer();
            go(State.FIND);
            return;
        }
        if (!(p.containerMenu instanceof ChestMenu menu)) {
            if (timer < 40) return;
            if (++buyFails > 5) { stop(mc, "Không mở được shop. Đã dừng."); return; }
            p.connection.sendCommand("shop open food");
            timer = 0;
            return;
        }
        timer = 0;
        if (menu.getRowCount() < 3) return;
        Item shown = menu.getSlot(13).getItem().getItem();
        if (shown == Items.CARROT || shown == Items.POTATO) { // bảng "Mua ..."
            if (shown != want) { click(mc, p, menu, 21); return; }
            if (menu.getSlot(23).getItem().isEmpty()) return; // bảng chưa tải xong
            ItemStack max = menu.getSlot(17).getItem();
            if (!max.isEmpty() && menu.getSlot(13).getItem().getCount() < 64) { // nút "đặt 64"; shop ẩn nút này khi đã đủ 64
                String name = max.getHoverName().getString();
                if (!name.contains("64")) { closeAndStop(mc, p, "Nút lạ, chưa mua gì: " + name); return; }
                click(mc, p, menu, 17);
                return;
            }
            // bấm xác nhận liên tục; lâu mà hàng không tăng thì dừng
            int have = count(p, want);
            if (buying != want || have > lastBought) {
                buying = want;
                lastBought = have;
                waitTicks = 0;
            } else if ((waitTicks += 5) > 80) {
                closeAndStop(mc, p, "Mua không được (hết tiền?). Đã dừng.");
                return;
            } else if (have > (each - 4) * 64) {
                return; // gần đủ: chờ hàng về rồi mới bấm tiếp để khỏi mua lố
            }
            click(mc, p, menu, 23); // ✓ xác nhận
            return;
        }
        for (int i = 9; i < 18; i++) { // trang chính của shop food
            if (menu.getSlot(i).getItem().is(want)) { click(mc, p, menu, i); return; }
        }
    }

    // vứt các stack mua dư về phía dân làng (ưu tiên người chưa có nghề)
    private void trim(Minecraft mc, LocalPlayer p) {
        if (mc.screen != null) { timer = 0; return; }
        int each = stacksEach(p);
        Entity villager = throwTarget(mc, p);
        if (villager != null) {
            lookAt(p, villager.getEyePosition().add(0, 0.6, 0));
        }
        if (timer < 10) return; // chờ server nhận hướng nhìn
        for (int slot = 9; slot < 46; slot++) {
            ItemStack s = p.inventoryMenu.getSlot(slot).getItem();
            Item item = s.getItem();
            if (!(carrot && item == Items.CARROT || potato && item == Items.POTATO)) continue;
            boolean leftover = count(p, item) < 26;
            boolean over = forceExcess && each > 0 && count(p, item) - s.getCount() >= each * 64;
            if (!leftover && !over) continue;
            mc.gameMode.handleInventoryMouseClick(p.inventoryMenu.containerId, slot, 1, ClickType.THROW, p);
            timer = 7;
            return;
        }
        forceExcess = false;
        if (stopAfterTrim) { stop(mc, "Đã vứt đồ dư"); return; }
        go(State.FIND);
    }

    private Entity throwTarget(Minecraft mc, LocalPlayer p) {
        Entity best = null;
        double bestScore = Double.MAX_VALUE;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof Villager v) || !v.isAlive() || p.distanceTo(v) > 8) continue;
            boolean jobless = v.getVillagerData().profession().is(VillagerProfession.NONE)
                    || v.getVillagerData().profession().is(VillagerProfession.NITWIT);
            double score = p.distanceTo(v) + (jobless ? 0 : 100);
            if (score < bestScore) { bestScore = score; best = v; }
        }
        return best;
    }

    private void click(Minecraft mc, LocalPlayer p, ChestMenu menu, int slot) {
        mc.gameMode.handleInventoryMouseClick(menu.containerId, slot, 0, ClickType.PICKUP, p);
    }

    private void closeAndStop(Minecraft mc, LocalPlayer p, String why) {
        p.closeContainer();
        stop(mc, why);
    }

    private void done(Minecraft mc, LocalPlayer p) {
        release(mc);
        p.closeContainer();
        if (target != null) finished.add(target.getId());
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

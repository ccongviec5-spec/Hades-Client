package vn.autotrade;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResult;
import vn.autotrade.mixin.DisplayAccessor;
import vn.autotrade.mixin.BlockDisplayAccessor;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Display;
import org.joml.Vector3f;
import com.mojang.math.Transformation;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Auto Build: đọc file .litematic và tự đặt block trong tầm tay. */
public class Builder {
    public static final Builder INSTANCE = new Builder();
    public boolean on;
    public int range = 4, delay = 3;
    public boolean frame = true, autoWalk = true, easyRedstone = true;
    private record Plan(BlockPos pos, int slot, Vec3 hit, Direction face, BlockPos base, float yaw, float pitch) {}
    private Plan pending;
    private List<BlockPos> path;
    private BlockPos goal;
    private int step, stuck, idle, back, ticks;
    private final Map<BlockPos, Integer> skip = new HashMap<>();
    private final Map<BlockPos, BlockState> plan = new HashMap<>(); // vị trí tính từ góc nhỏ nhất
    private BlockPos origin;
    private String file = "";
    private int timer;

    public String fileName() { return file.isEmpty() ? "-" : file.length() > 22 ? file.substring(0, 20) + "…" : file; }

    public int size() { return plan.size(); }

    public String originText() { return origin == null ? "-" : origin.toShortString(); }

    private static void say(String text) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.displayClientMessage(Component.literal("[Hades] " + text), false);
    }

    private static Path folder() { return Minecraft.getInstance().gameDirectory.toPath().resolve("schematics"); }

    /** Bấm lần lượt qua các file trong thư mục schematics. */
    public void nextFile() {
        List<String> names = new ArrayList<>();
        try {
            Files.createDirectories(folder());
            try (Stream<Path> list = Files.list(folder())) {
                list.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".litematic")).sorted().forEach(names::add);
            }
        } catch (IOException e) {
            say("Không đọc được thư mục schematics");
            return;
        }
        if (names.isEmpty()) { say("Hãy bỏ file .litematic vào thư mục .minecraft/schematics"); return; }
        load(names.get((names.indexOf(file) + 1) % names.size()));
    }

    private void load(String name) {
        on = false;
        plan.clear();
        clearGhosts();
        file = name;
        Map<String, Block> blocks = new HashMap<>();
        for (Block b : BuiltInRegistries.BLOCK) blocks.put(BuiltInRegistries.BLOCK.getKey(b).toString(), b);
        try {
            CompoundTag regions = NbtIo.readCompressed(folder().resolve(name), NbtAccounter.unlimitedHeap())
                    .getCompoundOrEmpty("Regions");
            Map<BlockPos, BlockState> found = new HashMap<>();
            for (String key : regions.keySet()) {
                CompoundTag r = regions.getCompoundOrEmpty(key);
                CompoundTag pos = r.getCompoundOrEmpty("Position"), size = r.getCompoundOrEmpty("Size");
                int sx = size.getIntOr("x", 0), sy = size.getIntOr("y", 0), sz = size.getIntOr("z", 0);
                BlockPos min = new BlockPos(pos.getIntOr("x", 0) + (sx < 0 ? sx + 1 : 0),
                        pos.getIntOr("y", 0) + (sy < 0 ? sy + 1 : 0), pos.getIntOr("z", 0) + (sz < 0 ? sz + 1 : 0));
                sx = Math.abs(sx);
                sy = Math.abs(sy);
                sz = Math.abs(sz);
                ListTag palette = r.getListOrEmpty("BlockStatePalette");
                long[] data = r.getLongArray("BlockStates").orElse(new long[0]);
                int bits = Math.max(2, 32 - Integer.numberOfLeadingZeros(Math.max(1, palette.size() - 1)));
                long volume = (long) sx * sy * sz;
                if (volume > 2_000_000 || data.length * 64L < volume * bits) throw new IOException("quá lớn hoặc hỏng");
                for (int i = 0; i < volume; i++) {
                    long start = (long) i * bits;
                    int word = (int) (start >>> 6), off = (int) (start & 63);
                    long v = data[word] >>> off;
                    if (off + bits > 64) v |= data[word + 1] << (64 - off);
                    int id = (int) (v & ((1L << bits) - 1));
                    CompoundTag entry = palette.getCompoundOrEmpty(id);
                    Block b = blocks.get(entry.getStringOr("Name", ""));
                    if (b == null || b.asItem() == Items.AIR) continue;
                    BlockState want = b.defaultBlockState();
                    CompoundTag props = entry.getCompoundOrEmpty("Properties");
                    for (String n : props.keySet()) {
                        Property<?> prop = b.getStateDefinition().getProperty(n);
                        if (prop != null) want = with(want, prop, props.getStringOr(n, ""));
                    }
                    found.put(min.offset(i % sx, i / (sx * sz), i / sx % sz), want);
                }
            }
            if (found.isEmpty()) { say("File không có block nào đặt được"); return; }
            int x = found.keySet().stream().mapToInt(BlockPos::getX).min().orElse(0);
            int y = found.keySet().stream().mapToInt(BlockPos::getY).min().orElse(0);
            int z = found.keySet().stream().mapToInt(BlockPos::getZ).min().orElse(0);
            found.forEach((p, b) -> plan.put(p.offset(-x, -y, -z), b));
            say("Đã nạp " + name + ": " + plan.size() + " block");
        } catch (IOException | RuntimeException e) {
            say("Không đọc được file: " + e.getMessage());
        }
    }

    /** Góc bản thiết kế = chỗ đang đứng; công trình trải theo hướng Đông (+X) và Nam (+Z). */
    public void setOrigin() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        origin = p.blockPosition();
        clearGhosts();
        say("Góc công trình: " + origin.toShortString() + " (trải về +X và +Z)");
    }

    public void toggle(Trader trader) {
        if (!on && (plan.isEmpty() || origin == null)) { say("Hãy chọn file và đặt vị trí trước"); return; }
        on = !on;
        if (on && trader.running) trader.stop(Minecraft.getInstance(), "Tạm dừng Auto Trade để xây");
        say(on ? "Auto Build BẬT: đi quanh công trình, bot tự đặt" : "Auto Build TẮT");
    }

    private static <T extends Comparable<T>> BlockState with(BlockState s, Property<T> prop, String value) {
        return prop.getValue(value).map(v -> s.setValue(prop, v)).orElse(s);
    }

    public void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.gameMode == null) { on = false; return; }
        ticks++;
        if (easyWait > 0 && --easyWait == 0) { // server đã nhận hướng mới, giờ mới đặt
            placing = true;
            mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, easyHit);
            placing = false;
            p.swing(InteractionHand.MAIN_HAND);
            p.setYRot(easyYaw);
            p.setXRot(easyPitch);
        }
        if (ticks % 8 == 0) drawFrame(mc, p);
        if (!on || mc.screen != null) {
            if (pillar > 0) { pillar = 0; mc.options.keyJump.setDown(false); }
            stopWalking(mc);
            pending = null;
            return;
        }
        if (pillar > 0) { pillarUp(mc, p); return; }
        if (back > 0) { // lùi ra khỏi chỗ cần đặt
            mc.options.keyDown.setDown(--back > 0);
            return;
        }
        if (path != null) walk(mc, p);
        if (++timer < delay) return;
        timer = 0;
        if (pending != null) { place(mc, p); return; }
        if (adjust(mc, p)) return;
        if (path == null && p.getDeltaMovement().horizontalDistance() > 0.01) return; // chờ đứng hẳn
        pending = path == null ? choose(mc, p) : null;
        if (pending != null) {
            stopWalking(mc);
            idle = 0;
            p.setYRot(pending.yaw); // quay trước, lượt sau mới đặt để server nhận đúng hướng
            p.setXRot(pending.pitch);
        } else if (autoWalk && path == null && ++idle > 3) {
            idle = 0;
            if (!startPillar(mc, p)) findPath(mc, p);
        }
    }

    private int pillar, easyWait;
    private double pillarY;
    private boolean placing;
    private BlockHitResult easyHit;
    private float easyYaw, easyPitch;

    private static final List<Item> SCAFFOLD = List.of(Items.COBBLESTONE, Items.DIRT, Items.COBBLED_DEEPSLATE,
            Items.NETHERRACK, Items.STONE,
            Items.DEEPSLATE, Items.ANDESITE, Items.DIORITE, Items.GRANITE, Items.TUFF);

    // block cần đặt ở trên cao: nhảy lên và kê block dưới chân
    private boolean startPillar(Minecraft mc, LocalPlayer p) {
        if (!autoWalk || !p.onGround() || plan.containsKey(p.blockPosition().subtract(origin))) return false;
        BlockPos low = null;
        for (Map.Entry<BlockPos, BlockState> e : plan.entrySet()) {
            BlockPos pos = origin.offset(e.getKey());
            if ((low == null || pos.getY() < low.getY()) && skip.getOrDefault(pos, 0) <= ticks
                    && mc.level.getBlockState(pos).canBeReplaced()
                    && slotOf(p, e.getValue().getBlock().asItem()) >= 0) low = pos;
        }
        if (low == null || low.getY() - p.getBlockY() < 2) return false;
        BlockPos stand = standFor(mc, p, low, plan.get(low.subtract(origin)));
        BlockPos under = stand != null ? stand : low;
        double limit = stand != null ? 0.8 : 3.5;
        if (Math.hypot(under.getX() + 0.5 - p.getX(), under.getZ() + 0.5 - p.getZ()) > limit) { // tới chỗ kê trước
            PathFinder.exact = stand != null;
            path = PathFinder.find(mc.level, p, new Vec3(under.getX() + 0.5, p.getY() + 1.2, under.getZ() + 0.5));
            PathFinder.exact = false;
            step = 0;
            stuck = 0;
            if (path == null) skip.put(low, ticks + 100);
            return path != null;
        }
        for (int i = 0; i < 36; i++) {
            if (!SCAFFOLD.contains(p.getInventory().getItem(i).getItem())) continue;
            if (i > 8) { // chuyển lên thanh tay, lượt sau mới nhảy
                mc.gameMode.handleInventoryMouseClick(p.inventoryMenu.containerId, i,
                        p.getInventory().getSelectedSlot(), ClickType.SWAP, p);
                return true;
            }
            p.getInventory().setSelectedSlot(i);
            pillar = 20;
            pillarY = p.getY();
            return true;
        }
        say("Cần đá cuội hoặc đất trong túi để kê lên cao");
        return false;
    }

    private void pillarUp(Minecraft mc, LocalPlayer p) {
        pillar--;
        p.setXRot(90);
        mc.options.keyJump.setDown(true);
        if (p.getY() > pillarY + 1.05) {
            BlockPos base = BlockPos.containing(p.getX(), pillarY - 0.5, p.getZ());
            mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, new BlockHitResult(
                    new Vec3(p.getX(), base.getY() + 1, p.getZ()), Direction.UP, base, false));
            p.swing(InteractionHand.MAIN_HAND);
            pillar = 0;
        }
        if (pillar == 0) mc.options.keyJump.setDown(false);
    }

    /** Easy Redstone: bạn bấm đặt một lần, mod tự quay đúng hướng theo bản thiết kế. */
    public InteractionResult easy(Player player, Level world, InteractionHand hand, BlockHitResult hit) {
        if (on || placing || !easyRedstone || origin == null || !world.isClientSide()
                || !(player instanceof LocalPlayer p)) return InteractionResult.PASS;
        BlockPos pos = hit.getBlockPos().relative(hit.getDirection());
        BlockState want = plan.get(pos.subtract(origin));
        ItemStack stack = p.getItemInHand(hand);
        if (want == null || hand != InteractionHand.MAIN_HAND || !stack.is(want.getBlock().asItem())) return InteractionResult.PASS;
        float yaw = p.getYRot(), pitch = p.getXRot();
        BlockPlaceContext context = new BlockPlaceContext(p, hand, stack, hit);
        BlockState now = want.getBlock().getStateForPlacement(context);
        if (now != null && matches(want, now)) return InteractionResult.PASS;
        for (Direction d : Direction.values()) {
            p.setYRot(d.getAxis().isVertical() ? yaw : d.toYRot());
            p.setXRot(d == Direction.UP ? -90 : d == Direction.DOWN ? 90 : 0);
            BlockState got = want.getBlock().getStateForPlacement(new BlockPlaceContext(p, hand, stack, hit));
            if (got != null && matches(want, got)) {
                easyYaw = yaw;
                easyPitch = pitch;
                easyHit = hit;
                easyWait = 2;
                return InteractionResult.FAIL;
            }
        }
        p.setYRot(yaw);
        p.setXRot(pitch);
        return InteractionResult.PASS;
    }

    private Plan choose(Minecraft mc, LocalPlayer p) {
        BlockPos at = BlockPos.containing(p.getEyePosition());
        Plan best = null;
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-range, -range, -range), at.offset(range, range, range))) {
            BlockState want = plan.get(pos.subtract(origin));
            if (want == null || (best != null && pos.getY() >= best.pos.getY())) continue;
            if (!mc.level.getBlockState(pos).canBeReplaced()) continue;
            int slot = slotOf(p, want.getBlock().asItem());
            if (slot < 0) continue;
            if (p.getBoundingBox().intersects(new AABB(pos))) {
                if (autoWalk && pos.getY() >= p.blockPosition().getY()) back = 5;
                continue;
            }
            Plan found = aim(mc, p, pos.immutable(), want, slot);
            if (found != null) best = found;
        }
        return best;
    }

    // thử các mặt tựa và hướng nhìn, chọn cách cho ra đúng hướng như bản thiết kế
    private Plan aim(Minecraft mc, LocalPlayer p, BlockPos pos, BlockState want, int slot) {
        Block block = want.getBlock();
        ItemStack stack = new ItemStack(block.asItem());
        float oldYaw = p.getYRot(), oldPitch = p.getXRot();
        try {
            for (Direction side : Direction.values()) {
                BlockPos base = pos.relative(side);
                if (!usable(mc, p, base)) continue;
                Direction face = side.getOpposite();
                Vec3 center = Vec3.atCenterOf(base).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
                for (double dy : face.getAxis().isVertical() ? new double[] {0} : new double[] {-0.25, 0.25}) {
                    Vec3 hit = center.add(0, dy, 0);
                    Vec3 look = hit.subtract(p.getEyePosition());
                    float yaw = (float) Math.toDegrees(Math.atan2(look.z, look.x)) - 90f;
                    float pitch = (float) -Math.toDegrees(Math.atan2(look.y, Math.hypot(look.x, look.z)));
                    p.setYRot(yaw);
                    p.setXRot(pitch);
                    if (!easyRedstone) return new Plan(pos, slot, hit, face, base, yaw, pitch);
                    BlockState got = block.getStateForPlacement(new BlockPlaceContext(p, InteractionHand.MAIN_HAND,
                            stack, new BlockHitResult(hit, face, base, false)));
                    boolean sideways = want.getProperties().stream().anyMatch(x -> x.getName().equals("facing"))
                            && got != null && got.toString().matches(".*facing=(north|south|east|west).*");
                    if (sideways && Math.abs(pitch) > 38) continue; // đứng gần quá, cần lùi ra
                    if (got != null && matches(want, got)) return new Plan(pos, slot, hit, face, base, yaw, pitch);
                }
            }
            return null;
        } finally {
            p.setYRot(oldYaw);
            p.setXRot(oldPitch);
        }
    }

    private static boolean matches(BlockState want, BlockState got) {
        for (Property<?> prop : want.getProperties()) {
            String n = prop.getName();
            if (!(n.equals("facing") || n.equals("axis") || n.equals("half") || n.equals("type")
                    || n.equals("face") || n.equals("attachment"))) continue;
            if (got.hasProperty(prop) && !got.getValue(prop).equals(want.getValue(prop))) return false;
        }
        return true;
    }

    private void place(Minecraft mc, LocalPlayer p) {
        Plan now = pending;
        if (now.slot > 8) { // đưa lên thanh tay trước
            mc.gameMode.handleInventoryMouseClick(p.inventoryMenu.containerId, now.slot,
                    p.getInventory().getSelectedSlot(), ClickType.SWAP, p);
            pending = null;
            return;
        }
        pending = null;
        p.getInventory().setSelectedSlot(now.slot);
        if (Math.abs(p.getYRot() - now.yaw) > 1 || Math.abs(p.getXRot() - now.pitch) > 1) return; // bị xoay chuột
        BlockState want = plan.get(now.pos.subtract(origin));
        if (want == null) return;
        if (easyRedstone) {
            BlockState got = want.getBlock().getStateForPlacement(new BlockPlaceContext(p, InteractionHand.MAIN_HAND,
                    p.getMainHandItem(), new BlockHitResult(now.hit, now.face, now.base, false)));
            if (got == null || !matches(want, got)) return;
        }
        mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, new BlockHitResult(now.hit, now.face, now.base, false));
        p.swing(InteractionHand.MAIN_HAND);
    }

    // bấm chỉnh độ trễ repeater và chế độ comparator
    private boolean adjust(Minecraft mc, LocalPlayer p) {
        if (!easyRedstone || p.isShiftKeyDown()) return false;
        BlockPos at = BlockPos.containing(p.getEyePosition());
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-3, -3, -3), at.offset(3, 3, 3))) {
            BlockState want = plan.get(pos.subtract(origin)), got = mc.level.getBlockState(pos);
            if (want == null || got.getBlock() != want.getBlock()) continue;
            for (Property<?> prop : want.getProperties()) {
                if (!(prop.getName().equals("delay") || prop.getName().equals("mode"))) continue;
                String kind = want.getBlock().getDescriptionId();
                if (!(kind.endsWith("repeater") || kind.endsWith("comparator"))) continue;
                if (got.getValue(prop).equals(want.getValue(prop))) continue;
                mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos.immutable(), false));
                return true;
            }
        }
        return false;
    }

    private void findPath(Minecraft mc, LocalPlayer p) {
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        for (Map.Entry<BlockPos, BlockState> e : plan.entrySet()) {
            BlockPos pos = origin.offset(e.getKey());
            double score = pos.getY() * 1000.0 + Math.sqrt(pos.distSqr(p.blockPosition()));
            if (score >= bestScore || skip.getOrDefault(pos, 0) > ticks || !mc.level.getBlockState(pos).canBeReplaced()) continue;
            if (slotOf(p, e.getValue().getBlock().asItem()) < 0) continue;
            boolean supported = false;
            for (Direction side : Direction.values()) supported |= !mc.level.getBlockState(pos.relative(side)).canBeReplaced();
            if (supported) { best = pos; bestScore = score; }
        }
        if (best == null) return;
        goal = best;
        skip.put(best, ticks + 200); // đến nơi mà không đặt được thì tạm bỏ qua
        path = null;
        BlockPos stand = standFor(mc, p, best, plan.get(best.subtract(origin)));
        if (stand != null) {
            PathFinder.exact = true;
            path = PathFinder.find(mc.level, p, new Vec3(stand.getX() + 0.5, stand.getY() + 1.2, stand.getZ() + 0.5));
            PathFinder.exact = false;
        }
        if (path == null) path = PathFinder.find(mc.level, p, Vec3.atCenterOf(best));
        step = 0;
        stuck = 0;
    }

    /** Chỗ cần đứng để khi nhìn vào block thì nó quay đúng hướng. */
    private BlockPos standFor(Minecraft mc, LocalPlayer p, BlockPos pos, BlockState want) {
        float oldYaw = p.getYRot(), oldPitch = p.getXRot();
        ItemStack stack = new ItemStack(want.getBlock().asItem());
        try {
            for (Direction look : Direction.Plane.HORIZONTAL) {
                p.setYRot(look.toYRot());
                p.setXRot(0);
                BlockState got = want.getBlock().getStateForPlacement(new BlockPlaceContext(p, InteractionHand.MAIN_HAND,
                        stack, new BlockHitResult(Vec3.atCenterOf(pos.below()).add(0, 0.5, 0), Direction.UP, pos.below(), false)));
                if (got != null && matches(want, got)) return pos.relative(look.getOpposite(), 3);
            }
            return null;
        } finally {
            p.setYRot(oldYaw);
            p.setXRot(oldPitch);
        }
    }

    private void walk(Minecraft mc, LocalPlayer p) {
        BlockPos node = path.get(step);
        double dx = node.getX() + 0.5 - p.getX(), dz = node.getZ() + 0.5 - p.getZ();
        if (Math.hypot(dx, dz) < 0.35) {
            stuck = 0;
            if (++step >= path.size()) stopWalking(mc);
            return;
        }
        if (++stuck > 40) { stopWalking(mc); return; }
        p.setYRot((float) Math.toDegrees(Math.atan2(dz, dx)) - 90f);
        mc.options.keyUp.setDown(true);
        mc.options.keyJump.setDown(node.getY() > p.getY() + 0.6 || p.isInWater());
    }

    private void stopWalking(Minecraft mc) {
        if (path == null && back == 0) return;
        path = null;
        back = 0;
        mc.options.keyUp.setDown(false);
        mc.options.keyDown.setDown(false);
        mc.options.keyJump.setDown(false);
    }

    private final Map<BlockPos, Entity> ghosts = new HashMap<>();
    private int ghostId = -1000;

    // block thu nhỏ hiện ở chỗ còn thiếu, chỉ mình bạn thấy
    private void drawFrame(Minecraft mc, LocalPlayer p) {
        ghosts.entrySet().removeIf(e -> {
            boolean gone = !frame || e.getValue().level() != mc.level || !mc.level.getBlockState(e.getKey()).canBeReplaced()
                    || e.getKey().distSqr(p.blockPosition()) > 700;
            if (gone) mc.level.removeEntity(e.getValue().getId(), Entity.RemovalReason.DISCARDED);
            return gone;
        });
        if (!frame || origin == null) return;
        for (Map.Entry<BlockPos, BlockState> e : plan.entrySet()) {
            if (ghosts.size() >= 500) break;
            BlockPos pos = origin.offset(e.getKey());
            if (ghosts.containsKey(pos) || pos.distSqr(p.blockPosition()) > 576
                    || !mc.level.getBlockState(pos).canBeReplaced()) continue;
            Display.BlockDisplay ghost = new Display.BlockDisplay(EntityType.BLOCK_DISPLAY, mc.level);
            ghost.setId(ghostId--);
            ghost.setPos(pos.getX(), pos.getY(), pos.getZ());
            ((BlockDisplayAccessor) ghost).hades$block(e.getValue());
            ((DisplayAccessor) ghost).hades$transform(new Transformation(new Vector3f(0.15f), null, new Vector3f(0.7f), null));
            mc.level.addEntity(ghost);
            ghosts.put(pos, ghost);
        }
    }

    private void clearGhosts() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) ghosts.values().forEach(g -> mc.level.removeEntity(g.getId(), Entity.RemovalReason.DISCARDED));
        ghosts.clear();
    }

    /** Phím R: xoay bản thiết kế 90 độ quanh góc đặt. */
    public void rotate() {
        if (plan.isEmpty()) return;
        Map<BlockPos, BlockState> turned = new HashMap<>();
        plan.forEach((pos, state) -> turned.put(new BlockPos(-pos.getZ(), pos.getY(), pos.getX()),
                state.rotate(Rotation.CLOCKWISE_90)));
        plan.clear();
        plan.putAll(turned);
        clearGhosts();
        pending = null;
        skip.clear();
        say("Đã xoay bản thiết kế 90°");
    }

    private static int slotOf(LocalPlayer p, Item item) {
        for (int i = 0; i < 36; i++) {
            if (p.getInventory().getItem(i).is(item)) return i;
        }
        return -1;
    }

    // tránh tựa vào rương, cửa... vì bấm vào sẽ mở chúng
    private boolean usable(Minecraft mc, LocalPlayer p, BlockPos base) {
        BlockState s = mc.level.getBlockState(base);
        Block b = s.getBlock();
        if (s.canBeReplaced() || s.hasBlockEntity() && !p.isShiftKeyDown() || b instanceof CraftingTableBlock
                || b instanceof DoorBlock || b instanceof TrapDoorBlock || b instanceof ButtonBlock
                || b instanceof LeverBlock) return false;
        return p.getEyePosition().distanceTo(Vec3.atCenterOf(base)) <= range + 0.5;
    }
}

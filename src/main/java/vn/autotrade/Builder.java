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
        if (frame && origin != null && ticks % 8 == 0) drawFrame(mc, p);
        if (!on || mc.screen != null) { stopWalking(mc); pending = null; return; }
        if (back > 0) { // lùi ra khỏi chỗ cần đặt
            mc.options.keyDown.setDown(--back > 0);
            return;
        }
        if (path != null) walk(mc, p);
        if (++timer < delay) return;
        timer = 0;
        if (pending != null) { place(mc, p); return; }
        if (adjust(mc, p)) return;
        pending = choose(mc, p);
        if (pending != null) {
            stopWalking(mc);
            idle = 0;
            p.setYRot(pending.yaw); // quay trước, lượt sau mới đặt để server nhận đúng hướng
            p.setXRot(pending.pitch);
        } else if (autoWalk && path == null && ++idle > 3) {
            idle = 0;
            findPath(mc, p);
        }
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
                    if (!easyRedstone) return new Plan(pos, slot, hit, face, base, yaw, pitch);
                    for (float[] turn : new float[][] {{yaw, pitch}, {0, 0}, {90, 0}, {180, 0}, {-90, 0}, {yaw, 89}, {yaw, -89}}) {
                        p.setYRot(turn[0]);
                        p.setXRot(turn[1]);
                        BlockState got = block.getStateForPlacement(new BlockPlaceContext(p, InteractionHand.MAIN_HAND,
                                stack, new BlockHitResult(hit, face, base, false)));
                        if (got != null && matches(want, got)) return new Plan(pos, slot, hit, face, base, turn[0], turn[1]);
                    }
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
        path = PathFinder.find(mc.level, p, Vec3.atCenterOf(best));
        step = 0;
        stuck = 0;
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

    // khung xem trước bằng hạt màu, chỉ mình bạn thấy
    private void drawFrame(Minecraft mc, LocalPlayer p) {
        DustParticleOptions blue = new DustParticleOptions(0x55CCFF, 0.6f), pink = new DustParticleOptions(0xFF77BB, 1f);
        int shown = 0, mx = 0, my = 0, mz = 0;
        for (Map.Entry<BlockPos, BlockState> e : plan.entrySet()) {
            BlockPos rel = e.getKey();
            mx = Math.max(mx, rel.getX() + 1);
            my = Math.max(my, rel.getY() + 1);
            mz = Math.max(mz, rel.getZ() + 1);
            BlockPos pos = origin.offset(rel);
            if (shown >= 120 || pos.distSqr(p.blockPosition()) > 144 || !mc.level.getBlockState(pos).canBeReplaced()) continue;
            shown++;
            for (int c = 0; c < 8; c++) {
                mc.level.addParticle(blue, pos.getX() + 0.1 + (c & 1) * 0.8, pos.getY() + 0.1 + (c >> 1 & 1) * 0.8,
                        pos.getZ() + 0.1 + (c >> 2 & 1) * 0.8, 0, 0, 0);
            }
        }
        int[] size = {mx, my, mz};
        for (int axis = 0; axis < 3; axis++) { // 12 cạnh bao ngoài
            for (int c = 0; c < 4; c++) {
                for (int i = 0; i <= Math.min(size[axis], 64); i++) {
                    double[] v = new double[3];
                    v[axis] = i;
                    v[(axis + 1) % 3] = (c & 1) * size[(axis + 1) % 3];
                    v[(axis + 2) % 3] = (c >> 1) * size[(axis + 2) % 3];
                    mc.level.addParticle(pink, origin.getX() + v[0], origin.getY() + v[1], origin.getZ() + v[2], 0, 0, 0);
                }
            }
        }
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

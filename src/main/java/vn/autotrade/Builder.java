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
    private final Map<BlockPos, Block> plan = new HashMap<>(); // vị trí tính từ góc nhỏ nhất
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
            Map<BlockPos, Block> found = new HashMap<>();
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
                    Block b = blocks.get(palette.getCompoundOrEmpty(id).getStringOr("Name", ""));
                    if (b == null || b.asItem() == Items.AIR) continue;
                    found.put(min.offset(i % sx, i / (sx * sz), i / sx % sz), b);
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

    public void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.gameMode == null) { on = false; return; }
        if (!on || mc.screen != null || ++timer < delay) return;
        timer = 0;
        BlockPos at = BlockPos.containing(p.getEyePosition()), best = null;
        Direction bestSide = null;
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-range, -range, -range), at.offset(range, range, range))) {
            Block need = plan.get(pos.subtract(origin));
            if (need == null || (best != null && pos.getY() >= best.getY())) continue;
            if (!mc.level.getBlockState(pos).canBeReplaced() || p.getBoundingBox().intersects(new AABB(pos))) continue;
            if (slotOf(p, need.asItem()) < 0) continue;
            Direction side = support(mc, p, pos);
            if (side == null) continue;
            best = pos.immutable();
            bestSide = side;
        }
        if (best == null) return;
        int slot = slotOf(p, plan.get(best.subtract(origin)).asItem());
        if (slot > 8) { // đưa lên thanh tay rồi đặt ở lượt sau
            mc.gameMode.handleInventoryMouseClick(p.inventoryMenu.containerId, slot,
                    p.getInventory().getSelectedSlot(), ClickType.SWAP, p);
            return;
        }
        p.getInventory().setSelectedSlot(slot);
        BlockPos base = best.relative(bestSide);
        Direction face = bestSide.getOpposite();
        Vec3 hit = Vec3.atCenterOf(base).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
        Vec3 look = hit.subtract(p.getEyePosition());
        p.setYRot((float) Math.toDegrees(Math.atan2(look.z, look.x)) - 90f);
        p.setXRot((float) -Math.toDegrees(Math.atan2(look.y, Math.hypot(look.x, look.z))));
        mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, new BlockHitResult(hit, face, base, false));
        p.swing(InteractionHand.MAIN_HAND);
    }

    private static int slotOf(LocalPlayer p, Item item) {
        for (int i = 0; i < 36; i++) {
            if (p.getInventory().getItem(i).is(item)) return i;
        }
        return -1;
    }

    // tìm block bên cạnh để tựa vào; tránh rương, cửa... vì bấm vào sẽ mở chúng
    private Direction support(Minecraft mc, LocalPlayer p, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos base = pos.relative(side);
            BlockState s = mc.level.getBlockState(base);
            Block b = s.getBlock();
            if (s.canBeReplaced() || s.hasBlockEntity() || b instanceof CraftingTableBlock || b instanceof DoorBlock
                    || b instanceof TrapDoorBlock || b instanceof ButtonBlock || b instanceof LeverBlock) continue;
            if (p.getEyePosition().distanceTo(Vec3.atCenterOf(base)) <= range + 0.5) return side;
        }
        return null;
    }
}

package com.villagelife;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Small helpers the jobs share: walking, finding furnaces/chests, moving items. */
final class Work {
    private Work() {}

    /** Where the villager's workstation is, or its own position if it has none. */
    static BlockPos jobSite(Villager v) {
        return v.getBrain().getMemory(MemoryModuleType.JOB_SITE).map(GlobalPos::pos).orElse(v.blockPosition());
    }

    /** Walk to a block. Returns true when close enough (within ~2 blocks). */
    static boolean walkTo(Villager v, BlockPos pos, float speed) {
        if (v.blockPosition().distSqr(pos) <= 2.5 * 2.5 + 1) {
            v.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            return true;
        }
        v.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(pos, speed, 1));
        return false;
    }

    /** Walk to an entity. Returns true when close enough. */
    static boolean walkTo(Villager v, Entity e, float speed, double reach) {
        if (v.distanceToSqr(e) <= reach * reach) {
            v.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            return true;
        }
        v.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(e, speed, 1));
        return false;
    }

    /** All block entities of a kind within `radius` blocks of `center`, nearest first. */
    static <T extends BlockEntity> List<T> findNear(ServerLevel level, BlockPos center, int radius, Class<T> type, Predicate<T> filter) {
        List<T> out = new ArrayList<>();
        int cx = center.getX() >> 4, cz = center.getZ() >> 4, cr = (radius >> 4) + 1;
        for (int x = cx - cr; x <= cx + cr; x++) {
            for (int z = cz - cr; z <= cz + cr; z++) {
                if (!level.hasChunk(x, z)) continue;
                LevelChunk chunk = level.getChunk(x, z);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (type.isInstance(be) && be.getBlockPos().distSqr(center) <= (double) radius * radius) {
                        T t = type.cast(be);
                        if (filter.test(t)) out.add(t);
                    }
                }
            }
        }
        out.sort((a, b) -> Double.compare(a.getBlockPos().distSqr(center), b.getBlockPos().distSqr(center)));
        return out;
    }

    /** Puts as much of the stack as fits into the container. Returns what didn't fit. */
    static ItemStack insert(Container c, ItemStack stack, int fromSlot, int toSlot) {
        stack = stack.copy();
        for (int i = fromSlot; i < toSlot && !stack.isEmpty(); i++) {
            ItemStack in = c.getItem(i);
            if (!in.isEmpty() && ItemStack.isSameItemSameComponents(in, stack) && in.getCount() < in.getMaxStackSize()) {
                int move = Math.min(stack.getCount(), in.getMaxStackSize() - in.getCount());
                in.grow(move);
                stack.shrink(move);
            }
        }
        for (int i = fromSlot; i < toSlot && !stack.isEmpty(); i++) {
            if (c.getItem(i).isEmpty()) {
                c.setItem(i, stack.copy());
                stack = ItemStack.EMPTY;
            }
        }
        c.setChanged();
        return stack;
    }

    static int count(Container c, Predicate<ItemStack> test) {
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) if (test.test(c.getItem(i))) n += c.getItem(i).getCount();
        return n;
    }

    static boolean has(Container c, Predicate<ItemStack> test) {
        return count(c, test) > 0;
    }

    /** Removes up to `amount` matching items. Returns how many were removed. */
    static int remove(Container c, Item item, int amount) {
        int left = amount;
        for (int i = 0; i < c.getContainerSize() && left > 0; i++) {
            ItemStack s = c.getItem(i);
            if (s.is(item)) {
                int n = Math.min(left, s.getCount());
                s.shrink(n);
                left -= n;
            }
        }
        c.setChanged();
        return amount - left;
    }
}

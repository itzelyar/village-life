package com.villagelife.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.EnumSet;

/**
 * When there's nothing to fight and the Fighter is missing a weapon, a shield or a piece of armor,
 * it walks to a chest or barrel nearby (the smiths' chest) that has one, and puts it on.
 */
public class GearUpGoal extends Goal {
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private final Fighter fighter;
    private BlockPos chestPos;
    private int timeout;

    public GearUpGoal(Fighter fighter) {
        this.fighter = fighter;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private boolean useful(ItemStack s) {
        if (s.isEmpty()) return false;
        if (isWeapon(s)) return !isWeapon(fighter.getMainHandItem());
        if (s.is(Items.SHIELD)) return !fighter.getOffhandItem().is(Items.SHIELD);
        EquipmentSlot slot = armorSlot(s);
        return slot != null && fighter.getItemBySlot(slot).isEmpty();
    }

    static boolean isWeapon(ItemStack s) {
        return s.is(ItemTags.SWORDS) || s.is(ItemTags.AXES);
    }

    static EquipmentSlot armorSlot(ItemStack s) {
        Equippable eq = s.get(DataComponents.EQUIPPABLE);
        if (eq == null) return null;
        for (EquipmentSlot slot : ARMOR) if (eq.slot() == slot) return slot;
        return null;
    }

    @Override
    public boolean canUse() {
        if (fighter.tickCount % 40 != 0 || fighter.getTarget() != null || !(fighter.level() instanceof ServerLevel level)) return false;
        chestPos = findChest(level);
        return chestPos != null;
    }

    private BlockPos findChest(ServerLevel level) {
        BlockPos center = fighter.blockPosition();
        BlockPos best = null;
        double bestDist = 32 * 32;
        int cx = center.getX() >> 4, cz = center.getZ() >> 4;
        for (int x = cx - 2; x <= cx + 2; x++) {
            for (int z = cz - 2; z <= cz + 2; z++) {
                if (!level.hasChunk(x, z)) continue;
                LevelChunk chunk = level.getChunk(x, z);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (!(be instanceof ChestBlockEntity) && !(be instanceof BarrelBlockEntity)) continue;
                    double d = be.getBlockPos().distSqr(center);
                    if (d >= bestDist) continue;
                    Container c = (Container) be;
                    for (int i = 0; i < c.getContainerSize(); i++) {
                        if (useful(c.getItem(i))) { best = be.getBlockPos(); bestDist = d; break; }
                    }
                }
            }
        }
        return best;
    }

    @Override
    public void start() {
        timeout = 400;
        fighter.getNavigation().moveTo(chestPos.getX() + 0.5, chestPos.getY(), chestPos.getZ() + 0.5, 0.7);
    }

    @Override
    public boolean canContinueToUse() {
        return chestPos != null && timeout > 0 && fighter.getTarget() == null;
    }

    @Override
    public void tick() {
        timeout--;
        fighter.getLookControl().setLookAt(chestPos.getX() + 0.5, chestPos.getY() + 0.5, chestPos.getZ() + 0.5);
        if (fighter.blockPosition().distSqr(chestPos) > 2.5 * 2.5 + 1) {
            if (fighter.getNavigation().isDone()) fighter.getNavigation().moveTo(chestPos.getX() + 0.5, chestPos.getY(), chestPos.getZ() + 0.5, 0.7);
            return;
        }
        if (fighter.level().getBlockEntity(chestPos) instanceof Container c) {
            boolean took = false;
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack s = c.getItem(i);
                if (!useful(s)) continue;
                EquipmentSlot slot = isWeapon(s) ? EquipmentSlot.MAINHAND : s.is(Items.SHIELD) ? EquipmentSlot.OFFHAND : armorSlot(s);
                fighter.setItemSlot(slot, s.split(1));
                took = true;
            }
            if (took) {
                c.setChanged();
                fighter.level().playSound(null, fighter.getX(), fighter.getY(), fighter.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.NEUTRAL, 1.0F, 1.0F);
            }
        }
        chestPos = null;
    }

    @Override
    public void stop() {
        chestPos = null;
        fighter.getNavigation().stop();
    }
}

package com.villagelife;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.Container;
import net.minecraftforge.event.entity.living.LivingEvent;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Predicate;

/**
 * The village economy:
 *
 *  MINER     works at a Mining Table: digs for 30 seconds, comes up with raw iron, coal and sometimes copper,
 *            gold or a diamond, then walks over to a smith and hands them the ores.
 *  SMITHS    (weaponsmith, toolsmith, armorer) put raw ores and coal into the village furnaces / blast furnaces,
 *            come back for the ingots, craft iron gear at their workstation, and put finished gear and
 *            anything they don't use (gold, copper, diamonds) in the blacksmith's chest.
 *  FIGHTER   works at a Weapon Rack: takes a weapon and armor from the blacksmith's chest, and attacks
 *            monsters near the village, day and night. Fighters don't panic.
 *
 * Miners and smiths only do their jobs during work hours (when villagers normally work).
 */
public final class VillagerJobs {
    private VillagerJobs() {}

    private static final String FURNACES = "villagelife_furnaces";
    private static final String CHEST = "villagelife_chest";
    private static final int MINE_TIME = 600;   // 30 seconds of digging
    private static final int CRAFT_TIME = 60;   // 3 seconds at the anvil

    /** Per-villager progress that doesn't need saving. */
    private static final class State {
        int mining;
        int crafting;
        Item crafting_item;
        LivingEntity target;
        int attackCooldown;
    }
    private static final Map<Villager, State> STATES = new WeakHashMap<>();

    private static State state(Villager v) {
        return STATES.computeIfAbsent(v, k -> new State());
    }

    public static void register() {
        LivingEvent.LivingTickEvent.BUS.addListener(VillagerJobs::onTick);
    }

    private static void onTick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof Villager v) || !(v.level() instanceof ServerLevel level) || v.isBaby()) return;
        Holder<VillagerProfession> prof = v.getVillagerData().profession();
        if (prof.is(VillageLife.FIGHTER.getKey())) {
            fighterTick(level, v);
            return;
        }
        if (v.tickCount % 20 != 0 || v.isSleeping() || !v.getBrain().isActive(Activity.WORK)) return;
        if (prof.is(VillageLife.MINER.getKey())) {
            minerTick(level, v);
        } else if (isSmith(prof)) {
            smithTick(level, v, prof);
        }
    }

    static boolean isSmith(Holder<VillagerProfession> p) {
        return p.is(VillagerProfession.WEAPONSMITH) || p.is(VillagerProfession.TOOLSMITH) || p.is(VillagerProfession.ARMORER);
    }

    // =================================================================== MINER

    private static boolean isOre(ItemStack s) {
        return s.is(Items.RAW_IRON) || s.is(Items.RAW_GOLD) || s.is(Items.RAW_COPPER) || s.is(Items.COAL) || s.is(Items.DIAMOND);
    }

    private static void minerTick(ServerLevel level, Villager v) {
        SimpleContainer inv = v.getInventory();
        State st = state(v);
        if (Work.has(inv, VillagerJobs::isOre) && st.mining == 0) {
            // bring the ores to the nearest smith
            Villager smith = nearestSmith(level, v);
            if (smith == null) return; // no smith in the village: keep the ores
            if (Work.walkTo(v, smith, 0.6F, 2.5)) {
                for (int i = 0; i < inv.getContainerSize(); i++) {
                    ItemStack s = inv.getItem(i);
                    if (isOre(s)) inv.setItem(i, smith.getInventory().addItem(s));
                }
                level.playSound(null, v.getX(), v.getY(), v.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.6F, 0.8F);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, smith.getX(), smith.getY() + 2.0, smith.getZ(), 4, 0.3, 0.2, 0.3, 0.0);
            }
            return;
        }
        // go to the Mining Table and dig
        BlockPos site = Work.jobSite(v);
        if (!Work.walkTo(v, site, 0.5F)) return;
        v.getLookControl().setLookAt(site.getX() + 0.5, site.getY() + 0.5, site.getZ() + 0.5);
        st.mining += 20;
        level.playSound(null, site, SoundEvents.STONE_HIT, SoundSource.NEUTRAL, 0.7F, 0.8F + v.getRandom().nextFloat() * 0.3F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()),
                site.getX() + 0.5, site.getY() + 1.05, site.getZ() + 0.5, 8, 0.25, 0.05, 0.25, 0.05);
        if (st.mining >= MINE_TIME) {
            st.mining = 0;
            var r = v.getRandom();
            inv.addItem(new ItemStack(Items.RAW_IRON, 2 + r.nextInt(3)));
            inv.addItem(new ItemStack(Items.COAL, 1 + r.nextInt(3)));
            if (r.nextFloat() < 0.4F) inv.addItem(new ItemStack(Items.RAW_COPPER, 1 + r.nextInt(3)));
            if (r.nextFloat() < 0.15F) inv.addItem(new ItemStack(Items.RAW_GOLD, 1 + r.nextInt(2)));
            if (r.nextFloat() < 0.04F) inv.addItem(new ItemStack(Items.DIAMOND));
            level.playSound(null, site, SoundEvents.STONE_BREAK, SoundSource.NEUTRAL, 1.0F, 1.0F);
        }
    }

    private static Villager nearestSmith(ServerLevel level, Villager v) {
        List<Villager> smiths = level.getEntitiesOfClass(Villager.class, v.getBoundingBox().inflate(48.0),
                o -> o != v && !o.isBaby() && isSmith(o.getVillagerData().profession()));
        Villager best = null;
        for (Villager s : smiths) if (best == null || v.distanceToSqr(s) < v.distanceToSqr(best)) best = s;
        return best;
    }

    // =================================================================== SMITHS

    private record Recipe(Item item, int iron) {}

    private static List<Recipe> recipes(Holder<VillagerProfession> p) {
        if (p.is(VillagerProfession.WEAPONSMITH)) return List.of(new Recipe(Items.IRON_SWORD, 2), new Recipe(Items.IRON_AXE, 3));
        if (p.is(VillagerProfession.TOOLSMITH)) return List.of(new Recipe(Items.IRON_PICKAXE, 3), new Recipe(Items.IRON_SHOVEL, 1), new Recipe(Items.IRON_HOE, 2));
        return List.of(new Recipe(Items.IRON_HELMET, 5), new Recipe(Items.IRON_CHESTPLATE, 8), new Recipe(Items.IRON_LEGGINGS, 7), new Recipe(Items.IRON_BOOTS, 4));
    }

    private static boolean isRawOre(ItemStack s) {
        return s.is(Items.RAW_IRON) || s.is(Items.RAW_GOLD) || s.is(Items.RAW_COPPER);
    }

    private static boolean isIngot(ItemStack s) {
        return s.is(Items.IRON_INGOT) || s.is(Items.GOLD_INGOT) || s.is(Items.COPPER_INGOT);
    }

    /** Things a smith puts in the chest: finished gear and what it doesn't use. */
    private static boolean isForChest(ItemStack s, Holder<VillagerProfession> p) {
        if (s.isEmpty()) return false;
        for (Recipe r : recipes(p)) if (s.is(r.item())) return true;
        return s.is(Items.GOLD_INGOT) || s.is(Items.COPPER_INGOT) || s.is(Items.DIAMOND);
    }

    private static void smithTick(ServerLevel level, Villager v, Holder<VillagerProfession> prof) {
        SimpleContainer inv = v.getInventory();
        State st = state(v);
        BlockPos site = Work.jobSite(v);

        // 1. crafting in progress at the workstation
        if (st.crafting > 0) {
            if (!Work.walkTo(v, site, 0.5F)) return;
            v.getLookControl().setLookAt(site.getX() + 0.5, site.getY() + 0.5, site.getZ() + 0.5);
            st.crafting -= 20;
            level.playSound(null, site, SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.4F, 1.0F + v.getRandom().nextFloat() * 0.2F);
            level.sendParticles(ParticleTypes.CRIT, site.getX() + 0.5, site.getY() + 1.1, site.getZ() + 0.5, 6, 0.2, 0.1, 0.2, 0.1);
            if (st.crafting <= 0 && st.crafting_item != null) {
                Recipe r = null;
                for (Recipe rr : recipes(prof)) if (rr.item() == st.crafting_item) r = rr;
                if (r != null && Work.remove(inv, Items.IRON_INGOT, r.iron()) == r.iron()) {
                    ItemStack made = new ItemStack(r.item());
                    ItemStack left = inv.addItem(made);
                    if (!left.isEmpty()) v.spawnAtLocation(level, left);
                }
                st.crafting_item = null;
            }
            return;
        }

        // 2. put finished gear and spare items in the blacksmith's chest
        if (Work.has(inv, s -> isForChest(s, prof))) {
            Container chest = findChest(level, v, site);
            if (chest != null) {
                BlockPos chestPos = ((BlockEntity) chest).getBlockPos();
                if (Work.walkTo(v, chestPos, 0.5F)) {
                    for (int i = 0; i < inv.getContainerSize(); i++) {
                        ItemStack s = inv.getItem(i);
                        if (isForChest(s, prof)) inv.setItem(i, Work.insert(chest, s, 0, chest.getContainerSize()));
                    }
                    level.playSound(null, chestPos, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.5F, 1.0F);
                }
                return;
            }
        }

        // 3. collect ingots from the furnaces this smith filled
        for (AbstractFurnaceBlockEntity furnace : myFurnaces(level, v)) {
            if (isIngot(furnace.getItem(2))) {
                if (Work.walkTo(v, furnace.getBlockPos(), 0.5F)) {
                    ItemStack out = furnace.getItem(2);
                    furnace.setItem(2, inv.addItem(out.copy()));
                    furnace.setChanged();
                    if (furnace.getItem(0).isEmpty() && furnace.getItem(2).isEmpty()) forgetFurnace(v, furnace.getBlockPos());
                    level.playSound(null, furnace.getBlockPos(), SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.5F, 1.2F);
                }
                return;
            }
        }

        // 4. craft something if there's enough iron
        int iron = Work.count(inv, s -> s.is(Items.IRON_INGOT));
        Recipe next = chooseRecipe(level, v, site, prof, iron);
        if (next != null) {
            st.crafting = CRAFT_TIME;
            st.crafting_item = next.item();
            return;
        }

        // 5. smelt raw ores
        if (Work.has(inv, VillagerJobs::isRawOre)) {
            AbstractFurnaceBlockEntity furnace = findFurnace(level, v, site, inv);
            if (furnace == null) return;
            if (Work.walkTo(v, furnace.getBlockPos(), 0.5F)) {
                for (int i = 0; i < inv.getContainerSize(); i++) {
                    ItemStack s = inv.getItem(i);
                    if (isRawOre(s) && (furnace.getItem(0).isEmpty() || ItemStack.isSameItemSameComponents(furnace.getItem(0), s))) {
                        inv.setItem(i, Work.insert(furnace, s, 0, 1));
                    }
                }
                // fuel
                ItemStack fuel = furnace.getItem(1);
                if (fuel.isEmpty() || fuel.is(Items.COAL)) {
                    for (int i = 0; i < inv.getContainerSize(); i++) {
                        if (inv.getItem(i).is(Items.COAL)) inv.setItem(i, Work.insert(furnace, inv.getItem(i), 1, 2));
                    }
                }
                rememberFurnace(v, furnace.getBlockPos());
                level.playSound(null, furnace.getBlockPos(), SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
        }
    }

    /** The cheapest piece of gear the chest doesn't have yet, or any affordable one. */
    private static Recipe chooseRecipe(ServerLevel level, Villager v, BlockPos site, Holder<VillagerProfession> prof, int iron) {
        Container chest = findChest(level, v, site);
        Recipe fallback = null;
        for (Recipe r : recipes(prof)) {
            if (r.iron() > iron) continue;
            if (chest == null || !Work.has(chest, s -> s.is(r.item()))) return r;
            if (fallback == null) fallback = r;
        }
        // only make extras when there's plenty of iron, so the chest doesn't fill up with copies
        return iron >= 10 ? fallback : null;
    }

    /** The chest or barrel nearest to the workstation (within 12 blocks), remembered once found. */
    private static Container findChest(ServerLevel level, Villager v, BlockPos site) {
        CompoundTag data = v.getPersistentData();
        long saved = data.getLongOr(CHEST, Long.MIN_VALUE);
        if (saved != Long.MIN_VALUE) {
            BlockEntity be = level.getBlockEntity(BlockPos.of(saved));
            if ((be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity) && be.getBlockPos().distSqr(site) <= 24 * 24) {
                return (Container) be;
            }
            data.remove(CHEST);
        }
        List<BlockEntity> found = Work.findNear(level, site, 12, BlockEntity.class, be -> be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity);
        if (found.isEmpty()) return null;
        data.putLong(CHEST, found.get(0).getBlockPos().asLong());
        return (Container) found.get(0);
    }

    private static AbstractFurnaceBlockEntity findFurnace(ServerLevel level, Villager v, BlockPos site, SimpleContainer inv) {
        // prefer furnaces this smith already uses, then any free furnace or blast furnace near the workstation
        for (AbstractFurnaceBlockEntity f : myFurnaces(level, v)) {
            if (f.getItem(0).isEmpty() || (Work.has(inv, s -> ItemStack.isSameItemSameComponents(s, f.getItem(0))) && f.getItem(0).getCount() < 64)) return f;
        }
        List<AbstractFurnaceBlockEntity> list = Work.findNear(level, site, 16, AbstractFurnaceBlockEntity.class,
                f -> f.getItem(0).isEmpty() && f.getItem(2).isEmpty()
                        && (f.getBlockState().is(Blocks.FURNACE) || f.getBlockState().is(Blocks.BLAST_FURNACE)));
        return list.isEmpty() ? null : list.get(0);
    }

    private static List<AbstractFurnaceBlockEntity> myFurnaces(ServerLevel level, Villager v) {
        long[] saved = v.getPersistentData().getLongArray(FURNACES).orElse(new long[0]);
        java.util.ArrayList<AbstractFurnaceBlockEntity> out = new java.util.ArrayList<>();
        for (long l : saved) {
            if (level.getBlockEntity(BlockPos.of(l)) instanceof AbstractFurnaceBlockEntity f) out.add(f);
        }
        return out;
    }

    private static void rememberFurnace(Villager v, BlockPos pos) {
        long[] saved = v.getPersistentData().getLongArray(FURNACES).orElse(new long[0]);
        for (long l : saved) if (l == pos.asLong()) return;
        long[] more = java.util.Arrays.copyOf(saved, Math.min(saved.length + 1, 4));
        more[more.length - 1] = pos.asLong();
        v.getPersistentData().putLongArray(FURNACES, more);
    }

    private static void forgetFurnace(Villager v, BlockPos pos) {
        long[] saved = v.getPersistentData().getLongArray(FURNACES).orElse(new long[0]);
        v.getPersistentData().putLongArray(FURNACES, java.util.Arrays.stream(saved).filter(l -> l != pos.asLong()).toArray());
    }

    // =================================================================== FIGHTER

    private static boolean isHostile(LivingEntity e) {
        return e.isAlive() && e.getType().getCategory() == MobCategory.MONSTER;
    }

    private static void fighterTick(ServerLevel level, Villager v) {
        State st = state(v);
        if (st.attackCooldown > 0) st.attackCooldown--;
        // fighters don't panic
        v.getBrain().eraseMemory(MemoryModuleType.HURT_BY);
        v.getBrain().eraseMemory(MemoryModuleType.HURT_BY_ENTITY);
        v.getBrain().eraseMemory(MemoryModuleType.NEAREST_HOSTILE);

        // find a monster to fight
        if (st.target != null && (!st.target.isAlive() || st.target.level() != level || v.distanceToSqr(st.target) > 24 * 24)) st.target = null;
        if (st.target == null && v.tickCount % 10 == 0) {
            LivingEntity attacker = v.getLastHurtByMob();
            if (attacker != null && attacker.isAlive() && !(attacker instanceof net.minecraft.world.entity.player.Player)) {
                st.target = attacker;
            } else {
                List<Mob> monsters = level.getEntitiesOfClass(Mob.class, v.getBoundingBox().inflate(16.0, 6.0, 16.0),
                        m -> isHostile(m) && v.hasLineOfSight(m));
                Mob best = null;
                for (Mob m : monsters) if (best == null || v.distanceToSqr(m) < v.distanceToSqr(best)) best = m;
                st.target = best;
            }
        }

        if (st.target != null) {
            if (v.isSleeping()) v.stopSleeping(); // wake up and fight!
            v.getLookControl().setLookAt(st.target, 30.0F, 30.0F);
            double reach = 1.6 + st.target.getBbWidth() * 0.5;
            if (Work.walkTo(v, st.target, 0.75F, reach)) {
                if (st.attackCooldown <= 0) {
                    v.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                    v.doHurtTarget(level, st.target);
                    level.playSound(null, v.getX(), v.getY(), v.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.NEUTRAL, 0.6F, 1.1F);
                    st.attackCooldown = v.getMainHandItem().is(ItemTags.AXES) ? 25 : 16;
                }
            }
            return;
        }

        // no monsters: gear up from the blacksmith's chest during the day
        if (v.tickCount % 40 == 0 && !v.isSleeping() && needsGear(v)) {
            Container chest = gearChest(level, v);
            if (chest != null && Work.walkTo(v, ((BlockEntity) chest).getBlockPos(), 0.6F)) {
                takeGear(level, v, chest);
            }
        }
    }

    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private static boolean needsGear(Villager v) {
        if (!isWeapon(v.getMainHandItem())) return true;
        for (EquipmentSlot slot : ARMOR) if (v.getItemBySlot(slot).isEmpty()) return true;
        return false;
    }

    private static boolean isWeapon(ItemStack s) {
        return s.is(ItemTags.SWORDS) || s.is(ItemTags.AXES);
    }

    private static Optional<EquipmentSlot> armorSlot(ItemStack s) {
        Equippable eq = s.get(DataComponents.EQUIPPABLE);
        if (eq == null) return Optional.empty();
        for (EquipmentSlot slot : ARMOR) if (eq.slot() == slot) return Optional.of(slot);
        return Optional.empty();
    }

    /** A chest/barrel within 32 blocks that has something this fighter is missing. */
    private static Container gearChest(ServerLevel level, Villager v) {
        Predicate<ItemStack> useful = s -> (isWeapon(s) && !isWeapon(v.getMainHandItem()))
                || armorSlot(s).map(slot -> v.getItemBySlot(slot).isEmpty()).orElse(false);
        List<BlockEntity> list = Work.findNear(level, v.blockPosition(), 32, BlockEntity.class,
                be -> (be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity) && Work.has((Container) be, useful));
        return list.isEmpty() ? null : (Container) list.get(0);
    }

    private static void takeGear(ServerLevel level, Villager v, Container chest) {
        boolean took = false;
        for (int i = 0; i < chest.getContainerSize(); i++) {
            ItemStack s = chest.getItem(i);
            if (s.isEmpty()) continue;
            if (isWeapon(s) && !isWeapon(v.getMainHandItem())) {
                v.setItemSlot(EquipmentSlot.MAINHAND, s.split(1));
                took = true;
                continue;
            }
            Optional<EquipmentSlot> slot = armorSlot(s);
            if (slot.isPresent() && v.getItemBySlot(slot.get()).isEmpty()) {
                v.setItemSlot(slot.get(), s.split(1));
                took = true;
            }
        }
        if (took) {
            chest.setChanged();
            level.playSound(null, v.getX(), v.getY(), v.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.NEUTRAL, 1.0F, 1.0F);
        }
    }
}

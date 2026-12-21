package com.villagelife.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.GolemRandomStrollInVillageGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveBackToVillageGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Fighter: a village guard. Big villager head, but player-like arms that hold a weapon and a shield,
 * and it wears (and shows) armor. It gets its gear from the smiths' chest, protects villagers that
 * are being attacked, hunts monsters near the village and fights back when it's hit.
 * With a shield in its off hand it blocks some attacks from the front.
 */
public class Fighter extends PathfinderMob {
    public Fighter(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        if (this.getNavigation() instanceof net.minecraft.world.entity.ai.navigation.GroundPathNavigation nav) {
            nav.setCanOpenDoors(true);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ATTACK_DAMAGE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, true));
        this.goalSelector.addGoal(2, new OpenDoorGoal(this, true));
        this.goalSelector.addGoal(3, new GearUpGoal(this));
        this.goalSelector.addGoal(4, new MoveBackToVillageGoal(this, 0.6, false));
        this.goalSelector.addGoal(5, new GolemRandomStrollInVillageGoal(this, 0.6));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 6.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, Fighter.class).setAlertOthers()); // attacks back, calls friends
        this.targetSelector.addGoal(2, new DefendVillagersGoal(this));                           // helps villagers in trouble
        this.targetSelector.addGoal(3, new HuntMonstersGoal(this));                              // monsters near the village
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    /** A shield in the off hand blocks 40% of attacks from the front. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        ItemStack shield = this.getOffhandItem();
        Entity attacker = source.getEntity();
        if (shield.is(Items.SHIELD) && attacker != null && attacker != this && this.random.nextFloat() < 0.4F) {
            Vec3 toAttacker = attacker.position().subtract(this.position()).normalize();
            if (toAttacker.dot(this.getViewVector(1.0F)) > 0.2) {
                level.playSound(null, this.getX(), this.getY(), this.getZ(),
                        net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("item.shield.block")),
                        SoundSource.NEUTRAL, 1.0F, 1.0F);
                shield.hurtAndBreak(1, this, EquipmentSlot.OFFHAND);
                return false;
            }
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.VILLAGER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.VILLAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.VILLAGER_DEATH;
    }
}

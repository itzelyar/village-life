package com.villagelife.entity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;
import java.util.List;

/** When a villager nearby gets attacked, the Fighter goes after the attacker (mobs, and players too). */
public class DefendVillagersGoal extends Goal {
    private final Fighter fighter;
    private LivingEntity found;

    public DefendVillagersGoal(Fighter fighter) {
        this.fighter = fighter;
        this.setFlags(EnumSet.of(Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        if (fighter.tickCount % 10 != 0) return false;
        List<AbstractVillager> villagers = fighter.level().getEntitiesOfClass(AbstractVillager.class, fighter.getBoundingBox().inflate(20.0, 8.0, 20.0));
        for (AbstractVillager v : villagers) {
            LivingEntity attacker = v.getLastHurtByMob();
            if (attacker == null || !attacker.isAlive() || attacker instanceof Fighter || attacker instanceof AbstractVillager) continue;
            if (v.tickCount - v.getLastHurtByMobTimestamp() > 200) continue; // only fresh attacks
            if (attacker instanceof Player p && (p.isCreative() || p.isSpectator())) continue;
            found = attacker;
            return true;
        }
        return false;
    }

    @Override
    public void start() {
        fighter.setTarget(found);
    }

    @Override
    public boolean canContinueToUse() {
        return false;
    }
}

package com.villagelife.entity;

import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/** Goes after the nearest monster within 16 blocks. Leaves creepers alone (like iron golems do). */
public class HuntMonstersGoal extends Goal {
    private final Fighter fighter;
    private Mob found;

    public HuntMonstersGoal(Fighter fighter) {
        this.fighter = fighter;
        this.setFlags(EnumSet.of(Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        if (fighter.tickCount % 10 != 0 || (fighter.getTarget() != null && fighter.getTarget().isAlive())) return false;
        found = null;
        double best = Double.MAX_VALUE;
        for (Mob m : fighter.level().getEntitiesOfClass(Mob.class, fighter.getBoundingBox().inflate(16.0, 6.0, 16.0),
                m -> m.isAlive() && m.getType().getCategory() == MobCategory.MONSTER && m.getType() != EntityTypes.CREEPER)) {
            double d = fighter.distanceToSqr(m);
            if (d < best && fighter.hasLineOfSight(m)) { best = d; found = m; }
        }
        return found != null;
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

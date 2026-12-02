package com.colossalsiege.entity;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.Goal;

import java.util.EnumSet;

/**
 * Colossi are far too big for vanilla path finding, so they simply stride straight at their prey and
 * rely on their enormous step height to climb over whatever is in the way.
 */
public class ColossusChaseGoal extends Goal {
    private final AbstractColossusEntity colossus;
    private int stuckTicks;
    private double lastX;
    private double lastZ;

    public ColossusChaseGoal(AbstractColossusEntity colossus) {
        this.colossus = colossus;
        this.setControls(EnumSet.of(Control.MOVE, Control.LOOK));
    }

    @Override
    public boolean canStart() {
        LivingEntity target = this.colossus.getTarget();
        return target != null && target.isAlive();
    }

    @Override
    public boolean shouldContinue() {
        LivingEntity target = this.colossus.getTarget();
        if (target == null || !target.isAlive()) {
            return false;
        }
        return this.colossus.squaredDistanceTo(target) < 96 * 96;
    }

    @Override
    public boolean shouldRunEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        this.colossus.getNavigation().stop();
    }

    @Override
    public void tick() {
        LivingEntity target = this.colossus.getTarget();
        if (target == null) {
            return;
        }
        this.colossus.getLookControl().lookAt(target, 20.0F, 30.0F);
        if (this.colossus.getGrabbedId() != -1) {
            return;
        }
        double dx = target.getX() - this.colossus.getX();
        double dz = target.getZ() - this.colossus.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        double reach = this.colossus.getAttackReach();

        if (horizontal > reach * 0.7) {
            this.colossus.getMoveControl().moveTo(target.getX(), target.getY(), target.getZ(), this.colossus.getChaseSpeed());
        }
        double dy = target.getY() - this.colossus.getY();
        if (horizontal <= reach && dy < this.colossus.getHeight() + 1.5 && dy > -reach) {
            this.colossus.performAttack(target);
        }

        // Unstick: if we are pressing into a wall without moving, try to jump.
        if (this.colossus.age % 20 == 0) {
            double moved = Math.abs(this.colossus.getX() - this.lastX) + Math.abs(this.colossus.getZ() - this.lastZ);
            this.stuckTicks = moved < 0.3 && horizontal > reach ? this.stuckTicks + 1 : 0;
            this.lastX = this.colossus.getX();
            this.lastZ = this.colossus.getZ();
        }
        if (this.stuckTicks >= 2 && this.colossus.horizontalCollision && this.colossus.isOnGround()) {
            this.colossus.getJumpControl().setActive();
            this.colossus.onStuck(target);
        }
    }
}

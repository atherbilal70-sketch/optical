package com.colossalsiege.entity;

import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.EnumSet;

/** Slow, aimless wandering in a straight line toward a random far-away point. */
public class ColossusWanderGoal extends Goal {
    private final AbstractColossusEntity colossus;
    private Vec3d destination;
    private int timeout;

    public ColossusWanderGoal(AbstractColossusEntity colossus) {
        this.colossus = colossus;
        this.setControls(EnumSet.of(Control.MOVE));
    }

    @Override
    public boolean canStart() {
        if (this.colossus.getTarget() != null || this.colossus.hasPassengers()) {
            return false;
        }
        int chance = this.colossus.isDormant() ? 600 : 80;
        if (this.colossus.getRandom().nextInt(chance) != 0) {
            return false;
        }
        double angle = this.colossus.getRandom().nextDouble() * Math.PI * 2;
        double dist = 10 + this.colossus.getRandom().nextDouble() * (12 + this.colossus.getSize() * 1.5);
        double x = this.colossus.getX() + Math.cos(angle) * dist;
        double z = this.colossus.getZ() + Math.sin(angle) * dist;
        int y = this.colossus.getWorld().getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, MathHelper.floor(x), MathHelper.floor(z));
        this.destination = new Vec3d(x, y, z);
        this.timeout = 200 + (int) dist * 10;
        return true;
    }

    @Override
    public boolean shouldContinue() {
        return this.colossus.getTarget() == null && this.timeout > 0
                && this.destination != null && this.colossus.getPos().squaredDistanceTo(this.destination.x, this.colossus.getY(), this.destination.z) > 4.0;
    }

    @Override
    public void tick() {
        this.timeout--;
        this.colossus.getMoveControl().moveTo(this.destination.x, this.destination.y, this.destination.z, this.colossus.isDormant() ? 0.3 : 0.6);
    }

    @Override
    public void stop() {
        this.destination = null;
    }
}

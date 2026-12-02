package com.colossalsiege.entity;

import com.colossalsiege.logic.ShifterLogic;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.JumpingMount;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * The 15-block colossus body a serum-touched player transforms into. The player rides inside the nape
 * and steers it directly; it lasts until its stamina runs out, it is destroyed, or the player leaves it.
 */
public class ShifterColossusEntity extends AbstractColossusEntity implements JumpingMount {
    private static final TrackedData<Integer> STAMINA = DataTracker.registerData(ShifterColossusEntity.class, TrackedDataHandlerRegistry.INTEGER);
    public static final int MAX_STAMINA = 20 * 120;
    public static final float SIZE = 15.0F;

    @Nullable
    private UUID owner;
    private float jumpStrength;
    private boolean dissolving;

    public ShifterColossusEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
        this.setPersistent();
    }

    public void initShifter(PlayerEntity player) {
        this.owner = player.getUuid();
        this.applySize(SIZE, 300.0, 0.32, 24.0);
        this.dataTracker.set(STAMINA, MAX_STAMINA);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(STAMINA, MAX_STAMINA);
    }

    public int getStamina() {
        return this.dataTracker.get(STAMINA);
    }

    @Nullable
    public UUID getOwnerUuid() {
        return this.owner;
    }

    @Override
    protected void initGoals() {
        // Driven entirely by its rider.
    }

    @Override
    public boolean isDormant() {
        return false;
    }

    // ------------------------------------------------------------------ riding

    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        return this.getFirstPassenger() instanceof PlayerEntity p ? p : null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return !this.hasPassengers() && passenger instanceof PlayerEntity && passenger.getUuid().equals(this.owner) && !this.dissolving;
    }

    @Override
    protected Vec3d getPassengerAttachmentPos(Entity passenger, EntityDimensions dimensions, float scaleFactor) {
        Vec3d local = new Vec3d(0, dimensions.height() * 0.76, -dimensions.width() * 0.42);
        return local.rotateY(-this.bodyYaw * MathHelper.RADIANS_PER_DEGREE);
    }

    @Override
    protected void tickControlled(PlayerEntity player, Vec3d movementInput) {
        super.tickControlled(player, movementInput);
        this.setRotation(player.getYaw(), player.getPitch() * 0.5F);
        this.prevYaw = this.bodyYaw = this.headYaw = this.getYaw();
        if (this.isLogicalSideForUpdatingMovement() && this.isOnGround() && this.jumpStrength > 0) {
            Vec3d v = this.getVelocity();
            double up = 0.7 + this.jumpStrength * 0.9;
            this.setVelocity(v.x, up, v.z);
            if (movementInput.z > 0) {
                float yaw = this.getYaw() * MathHelper.RADIANS_PER_DEGREE;
                this.addVelocity(-MathHelper.sin(yaw) * 1.2 * this.jumpStrength, 0, MathHelper.cos(yaw) * 1.2 * this.jumpStrength);
            }
            this.velocityDirty = true;
            this.jumpStrength = 0;
        }
    }

    @Override
    protected Vec3d getControlledMovementInput(PlayerEntity player, Vec3d movementInput) {
        float side = player.sidewaysSpeed * 0.6F;
        float forward = player.forwardSpeed;
        if (forward < 0) {
            forward *= 0.4F;
        }
        return new Vec3d(side, 0, forward);
    }

    @Override
    protected float getSaddledSpeed(PlayerEntity player) {
        return (float) this.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED);
    }

    @Override
    public void setJumpStrength(int strength) {
        if (strength < 0) {
            strength = 0;
        }
        this.jumpStrength = strength >= 90 ? 1.0F : 0.4F + 0.6F * strength / 90.0F;
    }

    @Override
    public boolean canJump() {
        return true;
    }

    @Override
    public void startJumping(int height) {
        this.playSound(SoundEvents.ENTITY_RAVAGER_STEP, 2.0F, 0.5F);
    }

    @Override
    public void stopJumping() {
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (!this.getWorld().isClient && passenger instanceof ServerPlayerEntity sp && this.isAlive()) {
            this.dissolve(sp);
        }
    }

    /** Leaves the body to evaporate. */
    public void dissolve(@Nullable ServerPlayerEntity rider) {
        if (this.dissolving) {
            return;
        }
        this.dissolving = true;
        if (rider != null) {
            ShifterLogic.onDetransform(rider);
        }
        this.removeAllPassengers();
        this.kill();
    }

    // ------------------------------------------------------------------ ticking

    @Override
    protected void mobTick() {
        super.mobTick();
        if (!this.hasPassengers() && !this.dissolving && this.age > 5) {
            this.dissolve(null);
            return;
        }
        int stamina = this.getStamina() - 1;
        this.dataTracker.set(STAMINA, Math.max(0, stamina));
        if (stamina <= 0 && this.getFirstPassenger() instanceof ServerPlayerEntity sp) {
            this.notify(sp, "message.colossalsiege.stamina_out", Formatting.RED);
            sp.stopRiding();
        }
        if (this.age % 10 == 0) {
            this.spawnParticles(ParticleTypes.WHITE_SMOKE, this.getPos().add(0, this.getHeight() * 0.8, 0), 2, this.getWidth() * 0.4);
        }
    }

    @Override
    protected float getRegenPerSecond() {
        return 3.0F;
    }

    @Override
    protected float computeDamage(DamageSource source, float amount) {
        Entity attacker = source.getAttacker();
        if (attacker != null && this.hasPassenger(attacker)) {
            return 0.0F;
        }
        if (attacker instanceof AbstractColossusEntity) {
            return amount;
        }
        if (attacker instanceof LivingEntity living && source.getSource() == attacker && this.isNapePoint(living.getEyePos())
                && this.getFirstPassenger() instanceof ServerPlayerEntity rider) {
            // Someone cut the pilot out of the nape.
            this.notify(rider, "message.colossalsiege.cut_out", Formatting.RED);
            rider.stopRiding();
            return amount * 4.0F;
        }
        if (source.isIn(DamageTypeTags.IS_EXPLOSION)) {
            return amount * 0.5F;
        }
        return amount * 0.3F;
    }

    @Override
    public boolean canGrab() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canImmediatelyDespawn(double distanceSquared) {
        return false;
    }

    @Override
    protected boolean isDisallowedInPeaceful() {
        return false;
    }

    @Override
    public boolean isCollidable() {
        return false;
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        if (this.owner != null) {
            nbt.putUuid("Owner", this.owner);
        }
        nbt.putInt("Stamina", this.getStamina());
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.containsUuid("Owner")) {
            this.owner = nbt.getUuid("Owner");
        }
        this.dataTracker.set(STAMINA, nbt.getInt("Stamina"));
    }
}

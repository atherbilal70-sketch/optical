package com.colossalsiege.entity;

import com.colossalsiege.logic.GrappleLogic;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * The anchor end of a grapple line. Lives only while its owner holds the hook key; sticks either to a
 * block or to an entity (and follows it as it moves and turns).
 */
public class GrappleHookEntity extends Entity {
    private static final TrackedData<Integer> OWNER_ID = DataTracker.registerData(GrappleHookEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> ATTACHED_ID = DataTracker.registerData(GrappleHookEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> SIDE = DataTracker.registerData(GrappleHookEntity.class, TrackedDataHandlerRegistry.INTEGER);

    @Nullable
    private BlockPos anchorBlock;
    private Vec3d attachOffset = Vec3d.ZERO;
    private float attachYaw;

    public GrappleHookEntity(EntityType<? extends GrappleHookEntity> type, World world) {
        super(type, world);
        this.noClip = true;
    }

    public void anchorToBlock(PlayerEntity owner, Vec3d pos, BlockPos block) {
        this.dataTracker.set(OWNER_ID, owner.getId());
        this.dataTracker.set(ATTACHED_ID, -1);
        this.anchorBlock = block;
        this.setPosition(pos);
    }

    public void anchorToEntity(PlayerEntity owner, Vec3d pos, Entity target) {
        this.dataTracker.set(OWNER_ID, owner.getId());
        this.dataTracker.set(ATTACHED_ID, target.getId());
        this.attachOffset = pos.subtract(target.getPos());
        this.attachYaw = yawOf(target);
        this.setPosition(pos);
    }

    private static float yawOf(Entity e) {
        return e instanceof LivingEntity l ? l.bodyYaw : e.getYaw();
    }

    /** 0 = fired from the left hip launcher, 1 = the right one. */
    public int getSide() {
        return this.dataTracker.get(SIDE);
    }

    public void setSide(int side) {
        this.dataTracker.set(SIDE, side);
    }

    public int getOwnerId() {
        return this.dataTracker.get(OWNER_ID);
    }

    public int getAttachedId() {
        return this.dataTracker.get(ATTACHED_ID);
    }

    @Nullable
    public PlayerEntity getOwnerPlayer() {
        return this.getWorld().getEntityById(this.getOwnerId()) instanceof PlayerEntity p ? p : null;
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(OWNER_ID, -1);
        builder.add(ATTACHED_ID, -1);
        builder.add(SIDE, 1);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.getWorld().isClient) {
            return;
        }
        PlayerEntity owner = this.getOwnerPlayer();
        if (owner == null || !owner.isAlive() || owner.isRemoved() || !GrappleLogic.isWearingHarness(owner)
                || owner.squaredDistanceTo(this) > (GrappleLogic.range() + 16) * (GrappleLogic.range() + 16)) {
            this.discard();
            return;
        }
        int attached = this.getAttachedId();
        if (attached != -1) {
            Entity target = this.getWorld().getEntityById(attached);
            if (target == null || !target.isAlive() || target.isRemoved()) {
                this.discard();
                return;
            }
            float delta = (yawOf(target) - this.attachYaw) * MathHelper.RADIANS_PER_DEGREE;
            Vec3d pos = target.getPos().add(this.attachOffset.rotateY(-delta));
            this.setPosition(pos);
        } else if (this.anchorBlock != null && this.getWorld().getBlockState(this.anchorBlock).isAir()) {
            this.discard();
        }
    }

    @Override
    public boolean shouldRender(double distance) {
        return distance < 128 * 128;
    }

    @Override
    public boolean canHit() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean shouldSave() {
        return false;
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {
    }
}

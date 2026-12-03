package com.colossalsiege.entity;

import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * The common colossus: 4 to 15 blocks tall, mindless, always hungry. About one in seven is an
 * "erratic" that sprints, twitches and leaps at its prey instead of plodding.
 */
public class ColossusEntity extends AbstractColossusEntity {
    private static final TrackedData<Integer> VARIANT = DataTracker.registerData(ColossusEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> ERRATIC = DataTracker.registerData(ColossusEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    /** Abnormal that runs on all fours, low to the ground, nape just behind its head. */
    private static final TrackedData<Boolean> CRAWLER = DataTracker.registerData(ColossusEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    public static final int VARIANTS = 4;

    private int leapCooldown;

    public ColossusEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(VARIANT, 0);
        builder.add(ERRATIC, false);
        builder.add(CRAWLER, false);
    }

    public int getVariant() {
        return this.dataTracker.get(VARIANT);
    }

    public boolean isErratic() {
        return this.dataTracker.get(ERRATIC);
    }

    public boolean isCrawler() {
        return this.dataTracker.get(CRAWLER);
    }

    /** Turns this into a crawling abnormal of the given (upright) size. */
    public void setupCrawler(float size, int variant) {
        this.dataTracker.set(CRAWLER, true);
        this.setup(size, true, variant);
        this.setBase(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.3 + size * 0.015);
    }

    @Override
    public void onTrackedDataSet(TrackedData<?> data) {
        super.onTrackedDataSet(data);
        if (CRAWLER.equals(data)) {
            this.calculateDimensions();
        }
    }

    @Override
    protected net.minecraft.entity.EntityDimensions getBaseDimensions(net.minecraft.entity.EntityPose pose) {
        if (this.isCrawler()) {
            return net.minecraft.entity.EntityDimensions.changing(1.15F, 1.3F).scaled(this.getScaleFactor());
        }
        return super.getBaseDimensions(pose);
    }

    @Override
    public Vec3d getNapePos() {
        if (!this.isCrawler()) {
            return super.getNapePos();
        }
        float yaw = this.bodyYaw * MathHelper.RADIANS_PER_DEGREE;
        Vec3d fwd = new Vec3d(-MathHelper.sin(yaw), 0, MathHelper.cos(yaw));
        return this.getPos().add(fwd.multiply(this.getSize() * 0.2)).add(0, this.getHeight() * 0.88, 0);
    }

    @Override
    public boolean isNapePoint(Vec3d p) {
        if (!this.isCrawler()) {
            return super.isNapePoint(p);
        }
        Vec3d nape = this.getNapePos();
        return p.y > nape.y - 0.8 && p.distanceTo(nape) < this.getSize() * 0.16 + 2.5;
    }

    @Override
    protected boolean isEyePoint(Vec3d p) {
        return !this.isCrawler() && super.isEyePoint(p);
    }

    @Override
    protected int armAt(Vec3d p) {
        return this.isCrawler() ? 0 : super.armAt(p);
    }

    @Override
    protected boolean isLegPoint(Vec3d p) {
        return this.isCrawler() ? p.y - this.getY() < this.getHeight() * 0.5 : super.isLegPoint(p);
    }

    @Override
    public boolean canGrab() {
        return !this.isCrawler();
    }

    /** Sets up the colossus with a given height in blocks. */
    public void setup(float size, boolean erratic, int variant) {
        this.dataTracker.set(ERRATIC, erratic);
        this.dataTracker.set(VARIANT, MathHelper.clamp(variant, 0, VARIANTS - 1));
        double speed = 0.2 + size * 0.012;
        if (erratic) {
            speed *= 1.45;
        }
        this.applySize(size, 30.0 + size * 12.0, speed, 4.0 + size * 0.9);
        this.experiencePoints = 10 + (int) (size * 3);
    }

    @Override
    public EntityData initialize(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason spawnReason, @Nullable EntityData entityData) {
        EntityData data = super.initialize(world, difficulty, spawnReason, entityData);
        float r = this.random.nextFloat();
        float size = 4.0F + 11.0F * (float) Math.pow(r, 1.4);
        var cfg = com.colossalsiege.ColossalSiegeConfig.get();
        if (cfg.crawlerChance > 0 && this.random.nextInt(cfg.crawlerChance) == 0) {
            this.setupCrawler(Math.min(size, 10.0F), this.random.nextInt(VARIANTS));
            return data;
        }
        boolean erratic = cfg.erraticChance > 0 && this.random.nextInt(cfg.erraticChance) == 0;
        this.setup(size, erratic, this.random.nextInt(VARIANTS));
        return data;
    }

    @Override
    public double getChaseSpeed() {
        if (this.isErratic()) {
            return 1.2;
        }
        return super.getChaseSpeed();
    }

    @Override
    public boolean isDormant() {
        return !this.isErratic() && super.isDormant();
    }

    @Override
    public int getAttackInterval() {
        return this.isErratic() ? 18 : 30;
    }

    @Override
    protected void mobTick() {
        super.mobTick();
        if (this.leapCooldown > 0) {
            this.leapCooldown--;
        }
        LivingEntity target = this.getTarget();
        if (this.isErratic() && target != null && this.isOnGround() && this.leapCooldown == 0 && this.getGrabbedId() == -1) {
            double dist = this.distanceTo(target);
            if (dist > 6 && dist < 26 && this.random.nextInt(20) == 0) {
                Vec3d dir = target.getPos().subtract(this.getPos()).multiply(1, 0, 1).normalize();
                double power = 0.9 + this.getSize() * 0.04;
                this.setVelocity(dir.x * power, 0.55 + this.getSize() * 0.025, dir.z * power);
                this.velocityDirty = true;
                this.leapCooldown = 70;
                this.playSound(SoundEvents.ENTITY_RAVAGER_ROAR, 2.0F, 1.1F);
            }
        }
        if (this.isErratic() && this.isOnGround() && this.random.nextInt(40) == 0) {
            // Erratics lurch about unpredictably.
            float a = this.random.nextFloat() * MathHelper.TAU;
            this.addVelocity(MathHelper.cos(a) * 0.3, 0, MathHelper.sin(a) * 0.3);
        }
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putInt("Variant", this.getVariant());
        nbt.putBoolean("Erratic", this.isErratic());
        nbt.putBoolean("Crawler", this.isCrawler());
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        this.dataTracker.set(VARIANT, MathHelper.clamp(nbt.getInt("Variant"), 0, VARIANTS - 1));
        this.dataTracker.set(ERRATIC, nbt.getBoolean("Erratic"));
        this.dataTracker.set(CRAWLER, nbt.getBoolean("Crawler"));
    }
}

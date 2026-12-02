package com.colossalsiege.entity;

import com.colossalsiege.registry.ModDamageTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * A skinless, 30-block-tall wall breaker. Slow, nearly unkillable from the front, and every so often it
 * vents scalding steam that throws back and burns anything clinging to it. Strike the nape between bursts.
 */
public class BehemothColossusEntity extends AbstractColossusEntity {
    private static final TrackedData<Integer> STEAM = DataTracker.registerData(BehemothColossusEntity.class, TrackedDataHandlerRegistry.INTEGER);

    private int steamCooldown = 200;

    public BehemothColossusEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
        this.experiencePoints = 400;
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(STEAM, 0);
    }

    public boolean isSteaming() {
        return this.dataTracker.get(STEAM) > 0;
    }

    @Override
    public EntityData initialize(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason spawnReason, @Nullable EntityData entityData) {
        EntityData data = super.initialize(world, difficulty, spawnReason, entityData);
        this.applySize(30.0F, 1000.0, 0.17, 40.0);
        this.setPersistent();
        return data;
    }

    @Override
    public boolean isDormant() {
        return false;
    }

    @Override
    public boolean canGrab() {
        return false;
    }

    @Override
    public int getAttackInterval() {
        return 45;
    }

    @Override
    protected boolean hasBossBar() {
        return true;
    }

    @Override
    protected float getRegenPerSecond() {
        return 3.0F;
    }

    @Override
    public void performAttack(LivingEntity target) {
        if (this.attackCooldown > 0) {
            return;
        }
        super.performAttack(target);
        // Stomp shockwave.
        Box area = target.getBoundingBox().expand(5.0, 2.0, 5.0);
        for (LivingEntity e : this.getWorld().getEntitiesByClass(LivingEntity.class, area, e -> e != this && e != target && !(e instanceof AbstractColossusEntity))) {
            e.damage(this.getDamageSources().mobAttack(this), 10.0F);
            Vec3d push = e.getPos().subtract(target.getPos()).normalize().multiply(1.2);
            e.addVelocity(push.x, 0.5, push.z);
        }
        this.spawnParticles(ParticleTypes.EXPLOSION, target.getPos(), 3, 2.0);
    }

    @Override
    protected void mobTick() {
        super.mobTick();
        int steam = this.dataTracker.get(STEAM);
        if (steam > 0) {
            this.dataTracker.set(STEAM, steam - 1);
            this.tickSteam();
        } else if (--this.steamCooldown <= 0 && this.getTarget() != null && this.distanceTo(this.getTarget()) < 40) {
            this.dataTracker.set(STEAM, 70);
            this.playSound(com.colossalsiege.registry.ModSounds.STEAM_BURST, 5.0F, 0.7F);
            this.steamCooldown = 260 + this.random.nextInt(120);
            this.playSound(SoundEvents.BLOCK_FIRE_EXTINGUISH, 5.0F, 0.4F);
            this.playSound(SoundEvents.ENTITY_RAVAGER_ROAR, 5.0F, 0.35F);
        }
        if (this.horizontalCollision && this.age % 4 == 0) {
            this.smashForward(50.0F, 120);
        }
    }

    private void tickSteam() {
        Vec3d center = this.getPos().add(0, this.getHeight() * 0.55, 0);
        double radius = this.getWidth() * 0.5 + 9.0;
        this.spawnParticles(ParticleTypes.CLOUD, center, 30, this.getWidth() * 0.6);
        this.spawnParticles(ParticleTypes.WHITE_SMOKE, center, 10, this.getHeight() * 0.4);
        if (this.age % 5 != 0) {
            return;
        }
        Box area = this.getBoundingBox().expand(radius - this.getWidth() * 0.5);
        for (LivingEntity e : this.getWorld().getEntitiesByClass(LivingEntity.class, area, e -> e != this && !(e instanceof AbstractColossusEntity) && e.isAlive())) {
            if (e.getPos().distanceTo(center) > radius + this.getHeight() * 0.5) {
                continue;
            }
            e.damage(ModDamageTypes.of(this.getWorld(), ModDamageTypes.STEAM, this), 4.0F);
            Vec3d push = e.getPos().subtract(this.getPos()).multiply(1, 0, 1).normalize().multiply(0.9);
            e.addVelocity(push.x, 0.35, push.z);
            e.velocityModified = true;
        }
    }

    @Override
    protected float computeDamage(DamageSource source, float amount) {
        Entity attacker = source.getAttacker();
        if (attacker instanceof ShifterColossusEntity) {
            return amount * 0.6F;
        }
        if (source.isIn(DamageTypeTags.IS_EXPLOSION)) {
            return amount * 0.5F;
        }
        if (attacker instanceof LivingEntity living && source.getSource() == attacker && this.isNapePoint(living.getEyePos())) {
            if (this.isSteaming()) {
                this.notify(living, "message.colossalsiege.steam_block", Formatting.RED);
                return 0.0F;
            }
            ItemStack weapon = living.getMainHandStack();
            return this.napeStrike(living, weapon, weapon.isOf(com.colossalsiege.registry.ModItems.SERRATED_BLADE), amount);
        }
        return amount * 0.05F;
    }

    @Override
    protected float getNapeKillDamage() {
        return 150.0F;
    }

    @Override
    public void onThunderSpearBlast(Vec3d pos, @Nullable Entity owner) {
        if (this.isSteaming()) {
            return;
        }
        if (pos.distanceTo(this.getNapePos()) < 5.0) {
            if (owner instanceof PlayerEntity p) {
                this.notify(p, "message.colossalsiege.spear_nape", Formatting.GOLD);
            }
            this.damage(this.getDamageSources().explosion(null, owner), 200.0F);
        }
    }
}

package com.colossalsiege.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.projectile.thrown.ThrownEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.World;

/** A chunk of rock thrown by a Hurler shifter. Shatters on impact. */
public class BoulderEntity extends ThrownEntity {
    public static final float DAMAGE = 35.0F;

    public BoulderEntity(EntityType<? extends BoulderEntity> type, World world) {
        super(type, world);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
    }

    @Override
    protected double getGravity() {
        return 0.025;
    }

    @Override
    protected void onEntityHit(EntityHitResult hit) {
        super.onEntityHit(hit);
        Entity target = hit.getEntity();
        if (target == this.getOwner() || target.hasPassenger(e -> e == this.getOwner())) {
            return;
        }
        target.damage(this.getDamageSources().thrown(this, this.getOwner()), DAMAGE);
    }

    @Override
    protected boolean canHit(Entity entity) {
        Entity owner = this.getOwner();
        return super.canHit(entity) && entity != owner && (owner == null || !owner.hasPassenger(entity));
    }

    @Override
    protected void onCollision(HitResult hit) {
        super.onCollision(hit);
        if (this.getWorld() instanceof ServerWorld sw && !this.isRemoved()) {
            sw.createExplosion(this, this.getX(), this.getY(), this.getZ(), 2.5F, World.ExplosionSourceType.MOB);
            sw.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, net.minecraft.block.Blocks.COBBLESTONE.getDefaultState()),
                    this.getX(), this.getY(), this.getZ(), 80, 1.2, 1.2, 1.2, 0.2);
            for (LivingEntity e : sw.getEntitiesByClass(LivingEntity.class, this.getBoundingBox().expand(3), e -> e != this.getOwner())) {
                e.damage(this.getDamageSources().thrown(this, this.getOwner()), DAMAGE * 0.4F);
            }
            this.discard();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.getWorld().isClient && this.age % 2 == 0) {
            this.getWorld().addParticle(ParticleTypes.POOF, this.getX(), this.getY(), this.getZ(), 0, 0, 0);
        }
        if (this.age > 400) {
            this.discard();
        }
    }
}

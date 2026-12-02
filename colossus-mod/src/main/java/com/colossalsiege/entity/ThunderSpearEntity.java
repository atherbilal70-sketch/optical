package com.colossalsiege.entity;

import com.colossalsiege.registry.ModEntities;
import com.colossalsiege.registry.ModItems;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * A thrown explosive lance. It sticks into whatever it hits, hisses for a moment and then detonates.
 * Detonating next to a colossus's nape is lethal; detonating next to you is too.
 */
public class ThunderSpearEntity extends PersistentProjectileEntity {
    public static final int FUSE = 30;

    private int stuckEntityId = -1;
    private Vec3d stuckOffset = Vec3d.ZERO;
    private int fuse = -1;

    public ThunderSpearEntity(EntityType<? extends ThunderSpearEntity> type, World world) {
        super(type, world);
        this.pickupType = PickupPermission.DISALLOWED;
    }

    public ThunderSpearEntity(World world, LivingEntity owner, ItemStack stack) {
        super(ModEntities.THUNDER_SPEAR, owner, world, stack, null);
        this.pickupType = PickupPermission.DISALLOWED;
    }

    @Override
    protected ItemStack getDefaultItemStack() {
        return new ItemStack(ModItems.THUNDER_SPEAR);
    }

    @Override
    protected SoundEvent getHitSound() {
        return SoundEvents.ITEM_TRIDENT_HIT;
    }

    @Override
    protected void onEntityHit(EntityHitResult hit) {
        Entity target = hit.getEntity();
        if (target == this.getOwner()) {
            return;
        }
        this.stuckEntityId = target.getId();
        this.stuckOffset = this.getPos().subtract(target.getPos());
        this.setVelocity(Vec3d.ZERO);
        this.setNoGravity(true);
        this.startFuse();
        this.playSound(SoundEvents.ITEM_TRIDENT_HIT, 1.0F, 0.8F);
    }

    @Override
    protected void onBlockHit(BlockHitResult hit) {
        super.onBlockHit(hit);
        this.startFuse();
    }

    private void startFuse() {
        if (this.fuse < 0) {
            this.fuse = FUSE;
            this.playSound(SoundEvents.ENTITY_TNT_PRIMED, 1.0F, 1.4F);
        }
    }

    @Override
    public void tick() {
        if (this.stuckEntityId != -1) {
            Entity target = this.getWorld().getEntityById(this.stuckEntityId);
            if (target != null && target.isAlive()) {
                this.setPosition(target.getPos().add(this.stuckOffset));
            }
            this.baseTick();
        } else {
            super.tick();
        }
        if (this.getWorld().isClient) {
            if (this.fuse >= 0 || this.stuckEntityId != -1 || this.age % 2 == 0) {
                this.getWorld().addParticle(ParticleTypes.SMOKE, this.getX(), this.getY(), this.getZ(), 0, 0.02, 0);
            }
            return;
        }
        if (this.fuse >= 0) {
            if (this.fuse % 6 == 0) {
                ((ServerWorld) this.getWorld()).spawnParticles(ParticleTypes.FLAME, this.getX(), this.getY(), this.getZ(), 3, 0.1, 0.1, 0.1, 0.01);
            }
            if (--this.fuse <= 0) {
                this.detonate();
            }
        }
        if (this.age > 400) {
            this.discard();
        }
    }

    private void detonate() {
        Vec3d pos = this.getPos();
        Entity owner = this.getOwner();
        Box area = new Box(pos, pos).expand(40);
        for (AbstractColossusEntity c : this.getWorld().getEntitiesByClass(AbstractColossusEntity.class, area, Entity::isAlive)) {
            c.onThunderSpearBlast(pos, owner);
        }
        this.getWorld().createExplosion(this, pos.x, pos.y, pos.z, 3.5F, World.ExplosionSourceType.NONE);
        this.discard();
    }
}

package com.colossalsiege.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * A 14-block colossus covered in hardened plates. Blades only chip it; its armor has to be cracked
 * open with Thunder Spears (explosions) before the nape can be cut. It charges and smashes walls.
 */
public class IronhideColossusEntity extends AbstractColossusEntity {
    private static final TrackedData<Integer> ARMOR = DataTracker.registerData(IronhideColossusEntity.class, TrackedDataHandlerRegistry.INTEGER);
    public static final int MAX_ARMOR = 100;

    private int chargeTicks;

    public IronhideColossusEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
        this.experiencePoints = 120;
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(ARMOR, MAX_ARMOR);
    }

    public int getArmorIntegrity() {
        return this.dataTracker.get(ARMOR);
    }

    public boolean isArmorBroken() {
        return this.getArmorIntegrity() <= 0;
    }

    @Override
    public EntityData initialize(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason spawnReason, @Nullable EntityData entityData) {
        EntityData data = super.initialize(world, difficulty, spawnReason, entityData);
        this.applySize(14.0F, 360.0, 0.3, 22.0);
        this.dataTracker.set(ARMOR, MAX_ARMOR);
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
        return 26;
    }

    @Override
    public double getChaseSpeed() {
        return this.chargeTicks > 0 ? 1.9 : 1.0;
    }

    @Override
    protected boolean hasBossBar() {
        return true;
    }

    @Override
    protected BossBar.Color getBossBarColor() {
        return BossBar.Color.WHITE;
    }

    @Override
    protected float getRegenPerSecond() {
        return 1.0F;
    }

    @Override
    protected void mobTick() {
        super.mobTick();
        LivingEntity target = this.getTarget();
        if (this.chargeTicks > 0) {
            this.chargeTicks--;
            if (this.horizontalCollision) {
                this.smashForward(30.0F, 60);
            }
            if (this.age % 4 == 0) {
                this.spawnParticles(ParticleTypes.CLOUD, this.getPos(), 4, this.getWidth() * 0.5);
            }
        } else if (target != null && this.distanceTo(target) > 16 && this.random.nextInt(60) == 0) {
            this.chargeTicks = 100;
            this.playSound(SoundEvents.ENTITY_RAVAGER_ROAR, 3.0F, 0.5F);
        }
    }

    @Override
    public void onStuck(LivingEntity target) {
        this.smashForward(30.0F, 40);
    }

    @Override
    protected float computeDamage(DamageSource source, float amount) {
        Entity attacker = source.getAttacker();
        if (this.isArmorBroken()) {
            return super.computeDamage(source, amount);
        }
        if (source.isIn(DamageTypeTags.IS_EXPLOSION)) {
            this.crackArmor(amount >= 20 ? 25 : 10);
            return amount * 0.35F;
        }
        if (attacker instanceof ShifterColossusEntity) {
            this.crackArmor(4);
            return amount * 0.5F;
        }
        if (attacker instanceof LivingEntity living && source.getSource() == attacker) {
            ItemStack weapon = living.getMainHandStack();
            if (weapon.isDamageable()) {
                weapon.damage(6, living, EquipmentSlot.MAINHAND);
            }
            this.playSound(SoundEvents.BLOCK_ANVIL_LAND, 0.8F, 1.6F);
            this.spawnParticles(ParticleTypes.CRIT, living.getEyePos(), 8, 0.3);
            this.notify(living, "message.colossalsiege.armor_deflect", Formatting.GRAY);
        }
        return 0.0F;
    }

    private void crackArmor(int amount) {
        int before = this.getArmorIntegrity();
        int now = Math.max(0, before - amount);
        this.dataTracker.set(ARMOR, now);
        this.playSound(SoundEvents.ENTITY_IRON_GOLEM_DAMAGE, 3.0F, 0.5F);
        if (before > 0 && now == 0) {
            this.playSound(SoundEvents.ENTITY_ITEM_BREAK, 4.0F, 0.4F);
            this.spawnParticles(ParticleTypes.EXPLOSION, this.getPos().add(0, this.getHeight() * 0.6, 0), 6, this.getWidth() * 0.5);
            for (var p : this.getWorld().getPlayers()) {
                if (p.squaredDistanceTo(this) < 64 * 64) {
                    this.notify(p, "message.colossalsiege.armor_broken", Formatting.GOLD);
                }
            }
        }
    }

    @Override
    public void onThunderSpearBlast(Vec3d pos, @Nullable Entity owner) {
        if (this.isArmorBroken()) {
            super.onThunderSpearBlast(pos, owner);
        }
    }

    @Override
    protected float getNapeKillDamage() {
        return this.getHealth() + 100.0F;
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putInt("ArmorIntegrity", this.getArmorIntegrity());
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("ArmorIntegrity")) {
            this.dataTracker.set(ARMOR, nbt.getInt("ArmorIntegrity"));
        }
    }
}

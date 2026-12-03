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
    private static final TrackedData<Integer> MAX_STAMINA_DATA = DataTracker.registerData(ShifterColossusEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> FORM = DataTracker.registerData(ShifterColossusEntity.class, TrackedDataHandlerRegistry.INTEGER);
    /** Ticks of hardened skin left (Bulwark ability). */
    private static final TrackedData<Integer> HARDENED = DataTracker.registerData(ShifterColossusEntity.class, TrackedDataHandlerRegistry.INTEGER);
    /** Ticks until the form ability can be used again (shown on the HUD). */
    private static final TrackedData<Integer> ABILITY_COOLDOWN = DataTracker.registerData(ShifterColossusEntity.class, TrackedDataHandlerRegistry.INTEGER);
    public static final float SIZE = 15.0F;

    private int pounceTicks;

    @Nullable
    private UUID owner;
    private float jumpStrength;
    private boolean dissolving;

    public ShifterColossusEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
        this.setPersistent();
    }

    public void initShifter(PlayerEntity player) {
        this.initShifter(player, ShifterForm.VANGUARD);
    }

    public void initShifter(PlayerEntity player, ShifterForm form) {
        this.owner = player.getUuid();
        this.dataTracker.set(FORM, form.ordinal());
        this.applySize(form.size, form.health, form.speed, form.damage);
        int stamina = (int) (com.colossalsiege.ColossalSiegeConfig.get().shifterStaminaSeconds * 20 * form.staminaFactor);
        this.dataTracker.set(MAX_STAMINA_DATA, stamina);
        this.dataTracker.set(STAMINA, stamina);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(STAMINA, 2400);
        builder.add(MAX_STAMINA_DATA, 2400);
        builder.add(FORM, 0);
        builder.add(HARDENED, 0);
        builder.add(ABILITY_COOLDOWN, 0);
    }

    public int getStamina() {
        return this.dataTracker.get(STAMINA);
    }

    public int getMaxStamina() {
        return Math.max(1, this.dataTracker.get(MAX_STAMINA_DATA));
    }

    public ShifterForm getForm() {
        return ShifterForm.byIndex(this.dataTracker.get(FORM));
    }

    public boolean isHardened() {
        return this.dataTracker.get(HARDENED) > 0;
    }

    public int getAbilityCooldown() {
        return this.dataTracker.get(ABILITY_COOLDOWN);
    }

    public void setAbilityCooldown(int ticks) {
        this.dataTracker.set(ABILITY_COOLDOWN, ticks);
    }

    // ------------------------------------------------------------------ form abilities

    /** Bulwark: crystal-hard skin, nape included. */
    public void harden(int ticks) {
        this.dataTracker.set(HARDENED, ticks);
        this.playSound(net.minecraft.sound.SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, 4.0F, 0.5F);
        this.playSound(net.minecraft.sound.SoundEvents.BLOCK_ANVIL_PLACE, 2.0F, 0.6F);
        this.spawnParticles(new net.minecraft.particle.BlockStateParticleEffect(ParticleTypes.BLOCK,
                net.minecraft.block.Blocks.QUARTZ_BLOCK.getDefaultState()), this.getPos().add(0, this.getHeight() * 0.5, 0), 80, this.getWidth() * 0.5);
    }

    /** Cinder: a scalding blast of steam that throws back and burns everything around the body. */
    public void steamBlast() {
        double radius = 8.0 + this.getSize() * 0.4;
        this.playSound(com.colossalsiege.registry.ModSounds.STEAM_BURST, 8.0F, 0.5F);
        this.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getPos().add(0, this.getHeight() * 0.5, 0), 120, radius * 0.4);
        this.spawnParticles(ParticleTypes.CLOUD, this.getPos().add(0, this.getHeight() * 0.4, 0), 200, radius * 0.5);
        for (LivingEntity e : this.getWorld().getEntitiesByClass(LivingEntity.class, this.getBoundingBox().expand(radius),
                e -> e != this && !this.hasPassenger(e) && e.isAlive())) {
            Vec3d push = e.getPos().subtract(this.getPos()).multiply(1, 0, 1).normalize().multiply(2.2);
            e.addVelocity(push.x, 0.9, push.z);
            e.velocityModified = true;
            e.damage(com.colossalsiege.registry.ModDamageTypes.of(this.getWorld(), com.colossalsiege.registry.ModDamageTypes.STEAM, this), 12.0F);
            if (e instanceof PlayerEntity p) {
                com.colossalsiege.logic.GrappleLogic.releaseHook((ServerPlayerEntity) p);
            }
        }
    }

    /** Hurler: throws a boulder along the pilot's line of sight. */
    public void throwBoulder(PlayerEntity pilot) {
        this.swingHand(net.minecraft.util.Hand.MAIN_HAND);
        BoulderEntity rock = new BoulderEntity(com.colossalsiege.registry.ModEntities.BOULDER, this.getWorld());
        Vec3d look = pilot.getRotationVec(1.0F);
        Vec3d start = this.getPos().add(0, this.getHeight() * 0.85, 0).add(look.multiply(this.getWidth() * 0.7 + 1.5));
        rock.setOwner(this);
        rock.refreshPositionAndAngles(start.x, start.y, start.z, 0, 0);
        rock.setVelocity(look.x, look.y + 0.05, look.z, 2.6F, 1.0F);
        this.getWorld().spawnEntity(rock);
        this.playSound(net.minecraft.sound.SoundEvents.ENTITY_IRON_GOLEM_ATTACK, 3.0F, 0.5F);
    }

    /** Fang: launches forward and bites whatever it lands on. */
    public void pounce() {
        float yaw = this.getYaw() * MathHelper.RADIANS_PER_DEGREE;
        this.setVelocity(-MathHelper.sin(yaw) * 2.4, 0.9, MathHelper.cos(yaw) * 2.4);
        this.velocityDirty = true;
        this.velocityModified = true;
        this.pounceTicks = 30;
        this.playSound(net.minecraft.sound.SoundEvents.ENTITY_RAVAGER_ROAR, 3.0F, 1.2F);
    }

    private void tickPounce() {
        if (this.pounceTicks <= 0) {
            return;
        }
        this.pounceTicks--;
        float yaw = this.getYaw() * MathHelper.RADIANS_PER_DEGREE;
        Vec3d fwd = new Vec3d(-MathHelper.sin(yaw), 0, MathHelper.cos(yaw));
        net.minecraft.util.math.Box jaws = this.getBoundingBox().offset(fwd.multiply(this.getWidth() * 0.8)).expand(1.0);
        for (LivingEntity e : this.getWorld().getEntitiesByClass(LivingEntity.class, jaws, e -> e != this && !this.hasPassenger(e) && e.isAlive())) {
            float dmg = 30.0F;
            if (e instanceof AbstractColossusEntity c && c.isNapePoint(this.getEyePos())) {
                dmg *= 3.0F;
            }
            e.damage(this.getDamageSources().mobAttack(this), dmg);
            this.playSound(net.minecraft.sound.SoundEvents.ENTITY_EVOKER_FANGS_ATTACK, 3.0F, 0.6F);
            this.spawnParticles(new net.minecraft.particle.BlockStateParticleEffect(ParticleTypes.BLOCK,
                    net.minecraft.block.Blocks.REDSTONE_BLOCK.getDefaultState()), e.getPos().add(0, e.getHeight() * 0.6, 0), 30, 0.5);
            this.pounceTicks = 0;
            break;
        }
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
            double up = (this.getForm() == ShifterForm.FANG ? 1.0 : 0.7) + this.jumpStrength * 0.9;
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
        int hardened = this.dataTracker.get(HARDENED);
        if (hardened > 0) {
            this.dataTracker.set(HARDENED, hardened - 1);
            if (hardened == 1) {
                this.playSound(net.minecraft.sound.SoundEvents.BLOCK_GLASS_BREAK, 3.0F, 0.6F);
            }
        }
        int cd = this.getAbilityCooldown();
        if (cd > 0) {
            this.setAbilityCooldown(cd - 1);
        }
        this.tickPounce();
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
        if (this.isHardened()) {
            this.playSound(net.minecraft.sound.SoundEvents.BLOCK_AMETHYST_BLOCK_HIT, 2.0F, 0.6F);
            return source.isIn(DamageTypeTags.IS_EXPLOSION) ? amount * 0.05F : 0.0F;
        }
        float armor = this.getForm() == ShifterForm.BULWARK ? 0.4F : 1.0F;
        if (attacker instanceof AbstractColossusEntity) {
            return amount * armor;
        }
        if (attacker instanceof LivingEntity living && source.getSource() == attacker && this.isNapePoint(living.getEyePos())
                && this.getFirstPassenger() instanceof ServerPlayerEntity rider) {
            // Someone cut the pilot out of the nape.
            this.notify(rider, "message.colossalsiege.cut_out", Formatting.RED);
            rider.stopRiding();
            return amount * 4.0F * armor;
        }
        if (source.isIn(DamageTypeTags.IS_EXPLOSION)) {
            return amount * 0.5F * armor;
        }
        return amount * 0.3F * armor;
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
        nbt.putInt("MaxStamina", this.getMaxStamina());
        nbt.putInt("Form", this.getForm().ordinal());
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.containsUuid("Owner")) {
            this.owner = nbt.getUuid("Owner");
        }
        this.dataTracker.set(STAMINA, nbt.getInt("Stamina"));
        if (nbt.contains("MaxStamina")) {
            this.dataTracker.set(MAX_STAMINA_DATA, nbt.getInt("MaxStamina"));
        }
        this.dataTracker.set(FORM, nbt.getInt("Form"));
    }
}

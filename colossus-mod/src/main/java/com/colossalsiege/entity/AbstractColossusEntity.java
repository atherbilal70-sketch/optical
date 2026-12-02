package com.colossalsiege.entity;

import com.colossalsiege.logic.SpeedTracker;
import com.colossalsiege.registry.ModDamageTypes;
import com.colossalsiege.registry.ModItems;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * Shared behaviour of every colossus: giant size driven by the scale attribute, a weak point at the
 * nape of the neck, fast regeneration everywhere else, grabbing and devouring humans, and evaporating
 * into steam when slain.
 */
public abstract class AbstractColossusEntity extends HostileEntity {
    private static final TrackedData<Integer> GRABBED_ID = DataTracker.registerData(AbstractColossusEntity.class, TrackedDataHandlerRegistry.INTEGER);

    protected int attackCooldown;
    protected int grabTicks;
    protected float grabEscapeDamage;
    /** Client-side only: how long the current victim has been held (drives the jaw animation). */
    public int clientGrabTicks;

    @Nullable
    private final ServerBossBar bossBar;

    protected AbstractColossusEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
        this.experiencePoints = 20;
        this.bossBar = this.hasBossBar()
                ? new ServerBossBar(this.getDisplayName(), this.getBossBarColor(), BossBar.Style.NOTCHED_10)
                : null;
    }

    public static DefaultAttributeContainer.Builder createColossusAttributes() {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 100.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.25)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 10.0)
                .add(EntityAttributes.GENERIC_ATTACK_KNOCKBACK, 1.5)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 64.0)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 1.0)
                .add(EntityAttributes.GENERIC_ARMOR, 4.0)
                .add(EntityAttributes.GENERIC_STEP_HEIGHT, 3.0)
                .add(EntityAttributes.GENERIC_SAFE_FALL_DISTANCE, 64.0);
    }

    // ------------------------------------------------------------------ size

    /** Height of the colossus in blocks (roughly). */
    public float getSize() {
        return this.getScale() * 2.0F;
    }

    protected void setBase(net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.attribute.EntityAttribute> attr, double value) {
        EntityAttributeInstance inst = this.getAttributeInstance(attr);
        if (inst != null) {
            inst.setBaseValue(value);
        }
    }

    /** Applies a size (in blocks) together with the stats that scale with it. */
    public void applySize(float size, double health, double speed, double damage) {
        this.setBase(EntityAttributes.GENERIC_SCALE, size / 2.0);
        this.setBase(EntityAttributes.GENERIC_STEP_HEIGHT, Math.min(10.0, size * 0.45));
        this.setBase(EntityAttributes.GENERIC_MAX_HEALTH, health);
        this.setBase(EntityAttributes.GENERIC_MOVEMENT_SPEED, speed);
        this.setBase(EntityAttributes.GENERIC_ATTACK_DAMAGE, damage);
        this.setHealth((float) health);
        this.calculateDimensions();
    }

    // ------------------------------------------------------------------ data

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(GRABBED_ID, -1);
    }

    public int getGrabbedId() {
        return this.dataTracker.get(GRABBED_ID);
    }

    protected void setGrabbedId(int id) {
        this.dataTracker.set(GRABBED_ID, id);
    }

    // ------------------------------------------------------------------ AI

    @Override
    protected void initGoals() {
        this.goalSelector.add(0, new SwimGoal(this));
        this.goalSelector.add(2, new ColossusChaseGoal(this));
        this.goalSelector.add(6, new ColossusWanderGoal(this));
        this.goalSelector.add(7, new LookAtEntityGoal(this, PlayerEntity.class, 32.0F));
        this.goalSelector.add(8, new LookAroundGoal(this));

        this.targetSelector.add(1, new RevengeGoal(this, AbstractColossusEntity.class));
        this.targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, 10, true, false, e -> this.wantsTarget(e)));
        this.targetSelector.add(3, new ActiveTargetGoal<>(this, ShifterColossusEntity.class, 10, true, false, e -> this.wantsTarget(e)));
        this.targetSelector.add(4, new ActiveTargetGoal<>(this, MerchantEntity.class, 10, true, false, e -> this.wantsTarget(e)));
    }

    /** Colossi go dormant at night, only noticing prey that comes very close. */
    protected boolean wantsTarget(LivingEntity e) {
        return !this.isDormant() || this.squaredDistanceTo(e) < 12 * 12;
    }

    /** Common colossi get sluggish without sunlight. Special colossi override this. */
    public boolean isDormant() {
        World w = this.getWorld();
        return w.isNight() && w.getDimension().hasSkyLight() && w.isSkyVisible(this.getBlockPos().up((int) this.getHeight()));
    }

    public double getChaseSpeed() {
        return this.isDormant() ? 0.45 : 1.0;
    }

    public double getAttackReach() {
        return this.getWidth() * 0.5 + 1.4 + this.getSize() * 0.22;
    }

    /** Called when the colossus keeps walking into a wall while chasing. */
    public void onStuck(LivingEntity target) {
    }

    /**
     * Smashes through the blocks directly in front of the colossus (if mob griefing is on).
     * Used by the bigger, more destructive colossi.
     */
    protected void smashForward(float maxHardness, int limit) {
        World w = this.getWorld();
        if (!w.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING)) {
            return;
        }
        float yaw = this.getYaw() * MathHelper.RADIANS_PER_DEGREE;
        Vec3d fwd = new Vec3d(-MathHelper.sin(yaw), 0, MathHelper.cos(yaw));
        Box box = this.getBoundingBox().offset(fwd.multiply(1.2)).withMinY(this.getY() + 0.6);
        int broken = 0;
        for (BlockPos pos : BlockPos.iterate(MathHelper.floor(box.minX), MathHelper.floor(box.minY), MathHelper.floor(box.minZ),
                MathHelper.floor(box.maxX), MathHelper.floor(box.maxY), MathHelper.floor(box.maxZ))) {
            BlockState state = w.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            float hardness = state.getHardness(w, pos);
            if (hardness < 0 || hardness > maxHardness || state.hasBlockEntity()) {
                continue;
            }
            w.breakBlock(pos, this.random.nextInt(6) == 0, this);
            if (++broken >= limit) {
                break;
            }
        }
        if (broken > 0) {
            this.playSound(SoundEvents.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 2.0F, 0.5F);
        }
    }

    public boolean canGrab() {
        return true;
    }

    public int getAttackInterval() {
        return 30;
    }

    /** Called by the chase goal when the target is within reach. */
    public void performAttack(LivingEntity target) {
        if (this.attackCooldown > 0 || this.getGrabbedId() != -1) {
            return;
        }
        this.attackCooldown = this.getAttackInterval();
        this.swingHand(Hand.MAIN_HAND);

        LivingEntity victim = target;
        if (target.getVehicle() instanceof ShifterColossusEntity shifter) {
            victim = shifter;
        }

        if (this.canGrab() && this.isGrabbable(victim) && this.random.nextFloat() < 0.45F) {
            this.grab(victim);
            return;
        }

        this.tryAttack(victim);
        this.playSound(SoundEvents.ENTITY_RAVAGER_ATTACK, 1.5F, 0.6F);
        // Sweeping blow: hurt anything else standing next to the target.
        Box sweep = victim.getBoundingBox().expand(1.5 + this.getSize() * 0.08);
        for (LivingEntity other : this.getWorld().getEntitiesByClass(LivingEntity.class, sweep,
                e -> e != this && e != target && !(e instanceof AbstractColossusEntity) && e.isAlive())) {
            other.damage(this.getDamageSources().mobAttack(this), (float) this.getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE) * 0.5F);
        }
    }

    protected boolean isGrabbable(LivingEntity e) {
        if (e instanceof AbstractColossusEntity || e.hasVehicle() || !e.isAlive()) {
            return false;
        }
        if (e instanceof PlayerEntity p && (p.isCreative() || p.isSpectator())) {
            return false;
        }
        return e instanceof PlayerEntity || e instanceof MerchantEntity;
    }

    protected void grab(LivingEntity victim) {
        this.setGrabbedId(victim.getId());
        this.grabTicks = 0;
        this.grabEscapeDamage = 0;
        this.playSound(SoundEvents.ENTITY_RAVAGER_ROAR, 1.8F, 0.7F);
        if (victim instanceof PlayerEntity p) {
            p.sendMessage(Text.translatable("message.colossalsiege.grabbed").formatted(Formatting.RED), true);
        }
    }

    protected void releaseGrab() {
        this.setGrabbedId(-1);
        this.grabTicks = 0;
        this.attackCooldown = Math.max(this.attackCooldown, 40);
    }

    public Vec3d getHandHoldPos() {
        float yaw = this.bodyYaw * MathHelper.RADIANS_PER_DEGREE;
        Vec3d fwd = new Vec3d(-MathHelper.sin(yaw), 0, MathHelper.cos(yaw));
        return this.getPos().add(fwd.multiply(this.getWidth() * 0.5 + this.getSize() * 0.1)).add(0, this.getHeight() * 0.7, 0);
    }

    private void tickGrab() {
        int id = this.getGrabbedId();
        if (id == -1) {
            return;
        }
        Entity e = this.getWorld().getEntityById(id);
        if (!(e instanceof LivingEntity victim) || !victim.isAlive() || victim.isRemoved() || !this.isAlive()) {
            this.releaseGrab();
            return;
        }
        if (victim instanceof PlayerEntity p && (p.isCreative() || p.isSpectator())) {
            this.releaseGrab();
            return;
        }
        Vec3d hold = this.getHandHoldPos().subtract(0, victim.getHeight() * 0.5, 0);
        victim.setVelocity(Vec3d.ZERO);
        victim.fallDistance = 0;
        if (victim instanceof ServerPlayerEntity sp) {
            sp.networkHandler.requestTeleport(hold.x, hold.y, hold.z, sp.getYaw(), sp.getPitch());
        } else {
            victim.refreshPositionAndAngles(hold.x, hold.y, hold.z, victim.getYaw(), victim.getPitch());
        }
        this.getLookControl().lookAt(victim);

        this.grabTicks++;
        if (this.grabEscapeDamage >= 8.0F) {
            this.releaseGrab();
            if (victim instanceof PlayerEntity p) {
                p.sendMessage(Text.translatable("message.colossalsiege.escaped").formatted(Formatting.GREEN), true);
            }
            return;
        }
        if (this.grabTicks >= 60) {
            this.playSound(SoundEvents.ENTITY_GENERIC_EAT, 2.0F, 0.5F);
            this.playSound(SoundEvents.ENTITY_PLAYER_BURP, 1.5F, 0.4F);
            this.spawnParticles(ParticleTypes.DAMAGE_INDICATOR, hold.add(0, victim.getHeight() * 0.5, 0), 12, 0.4);
            victim.damage(ModDamageTypes.of(this.getWorld(), ModDamageTypes.DEVOURED, this), 40.0F);
            this.heal(this.getMaxHealth() * 0.1F);
            this.releaseGrab();
            this.attackCooldown = 60;
        }
    }

    // ------------------------------------------------------------------ ticking

    @Override
    public void tick() {
        super.tick();
        if (this.getWorld().isClient) {
            if (this.getGrabbedId() != -1) {
                this.clientGrabTicks++;
            } else {
                this.clientGrabTicks = 0;
            }
        }
    }

    @Override
    protected void mobTick() {
        super.mobTick();
        if (this.attackCooldown > 0) {
            this.attackCooldown--;
        }
        this.tickGrab();

        if (this.age % 20 == 0 && this.isAlive() && this.getHealth() < this.getMaxHealth()) {
            this.heal(this.getRegenPerSecond());
            this.spawnParticles(ParticleTypes.CLOUD, this.getPos().add(0, this.getHeight() * 0.6, 0), 3, this.getWidth() * 0.4);
        }

        if (this.age % 10 == 0 && this.getWorld().getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING)) {
            this.trampleFoliage();
        }

        if (this.bossBar != null) {
            this.bossBar.setPercent(this.getHealth() / this.getMaxHealth());
        }
    }

    protected float getRegenPerSecond() {
        return 1.0F + this.getSize() * 0.12F;
    }

    /** Giants crash through tree canopies. */
    protected void trampleFoliage() {
        Box box = this.getBoundingBox().expand(0.5);
        World w = this.getWorld();
        int broken = 0;
        for (BlockPos pos : BlockPos.iterate(MathHelper.floor(box.minX), MathHelper.floor(box.minY + 1), MathHelper.floor(box.minZ),
                MathHelper.floor(box.maxX), MathHelper.floor(box.maxY), MathHelper.floor(box.maxZ))) {
            BlockState state = w.getBlockState(pos);
            if (state.isIn(BlockTags.LEAVES) || state.isIn(BlockTags.REPLACEABLE_BY_TREES) && !state.isAir() && state.getFluidState().isEmpty()) {
                w.breakBlock(pos, false, this);
                if (++broken > 40) {
                    return;
                }
            }
        }
    }

    // ------------------------------------------------------------------ the nape

    /** Is the given point at the back of the neck? */
    public boolean isNapePoint(Vec3d p) {
        float yaw = this.bodyYaw * MathHelper.RADIANS_PER_DEGREE;
        Vec3d fwd = new Vec3d(-MathHelper.sin(yaw), 0, MathHelper.cos(yaw));
        Vec3d rel = p.subtract(this.getPos());
        double relY = rel.y / this.getHeight();
        if (relY < 0.6 || relY > 1.15) {
            return false;
        }
        double back = -(rel.x * fwd.x + rel.z * fwd.z);
        double side = Math.abs(rel.x * fwd.z - rel.z * fwd.x);
        return back > this.getWidth() * 0.05 && back < this.getWidth() * 0.5 + 4.0 && side < this.getWidth() * 0.6 + 1.5;
    }

    public Vec3d getNapePos() {
        float yaw = this.bodyYaw * MathHelper.RADIANS_PER_DEGREE;
        Vec3d fwd = new Vec3d(-MathHelper.sin(yaw), 0, MathHelper.cos(yaw));
        return this.getPos().add(fwd.multiply(-this.getWidth() * 0.35)).add(0, this.getHeight() * 0.8, 0);
    }

    protected boolean isLegPoint(Vec3d p) {
        return p.y - this.getY() < this.getHeight() * 0.3;
    }

    /**
     * Turns the raw damage into what the colossus actually suffers.
     * Return 0 or less to ignore the hit entirely.
     */
    protected float computeDamage(DamageSource source, float amount) {
        Entity attacker = source.getAttacker();
        if (attacker instanceof ShifterColossusEntity) {
            return amount;
        }
        if (source.isIn(DamageTypeTags.IS_EXPLOSION)) {
            return amount;
        }
        if (attacker instanceof LivingEntity living && source.getSource() == attacker) {
            ItemStack weapon = living.getMainHandStack();
            boolean blade = weapon.isOf(ModItems.SERRATED_BLADE);
            Vec3d eye = living.getEyePos();
            if (this.isNapePoint(eye)) {
                return this.napeStrike(living, weapon, blade, amount);
            }
            if (blade && this.isLegPoint(eye)) {
                this.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100, 3));
                this.notify(living, "message.colossalsiege.tendon", Formatting.YELLOW);
                return amount * 0.3F;
            }
        }
        return amount * 0.12F;
    }

    protected float napeStrike(LivingEntity attacker, ItemStack weapon, boolean blade, float amount) {
        // a gash opens and scalding steam gushes out of the wound
        this.spawnParticles(ParticleTypes.CLOUD, this.getNapePos(), 25, 0.6);
        this.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getNapePos(), 10, 0.4);
        this.spawnParticles(new net.minecraft.particle.BlockStateParticleEffect(ParticleTypes.BLOCK, net.minecraft.block.Blocks.REDSTONE_BLOCK.getDefaultState()), this.getNapePos(), 40, 0.5);
        this.playSound(com.colossalsiege.registry.ModSounds.NAPE_SLASH, 2.0F, 0.9F + this.random.nextFloat() * 0.2F);
        if (blade) {
            weapon.damage(2, attacker, EquipmentSlot.MAINHAND);
            double speed = SpeedTracker.getSpeed(attacker);
            if (speed > 0.45 || this.getSize() <= 6.0F) {
                this.notify(attacker, "message.colossalsiege.nape_kill", Formatting.GOLD);
                return this.getNapeKillDamage();
            }
            this.notify(attacker, "message.colossalsiege.nape_shallow", Formatting.YELLOW);
            return amount * 6.0F;
        }
        return amount * 2.0F;
    }

    /** Damage dealt by a clean, fast cut across the nape. */
    protected float getNapeKillDamage() {
        return this.getHealth() + 100.0F;
    }

    /** Called by Thunder Spears that detonate close to this colossus. */
    public void onThunderSpearBlast(Vec3d pos, @Nullable Entity owner) {
        if (this.isNapePoint(pos) || pos.distanceTo(this.getNapePos()) < 2.5 + this.getWidth() * 0.3) {
            if (owner instanceof LivingEntity living) {
                this.notify(living, "message.colossalsiege.spear_nape", Formatting.GOLD);
            }
            this.damage(this.getDamageSources().explosion(null, owner), this.getNapeKillDamage());
        }
    }

    protected void notify(Entity e, String key, Formatting color) {
        if (e instanceof PlayerEntity p) {
            p.sendMessage(Text.translatable(key).formatted(color), true);
        }
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        if (this.getWorld().isClient || this.isInvulnerableTo(source)) {
            return false;
        }
        if (source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.damage(source, amount);
        }
        if (source.isOf(DamageTypes.IN_WALL) || source.isOf(DamageTypes.CRAMMING) || source.isOf(DamageTypes.FALL)
                || source.isOf(DamageTypes.FLY_INTO_WALL)) {
            return false;
        }
        if (this.getGrabbedId() != -1) {
            Entity attacker = source.getAttacker();
            float credit = amount;
            if (attacker != null && attacker.getId() == this.getGrabbedId()) {
                credit *= 2.0F;
            }
            this.grabEscapeDamage += credit;
        }
        float real = this.computeDamage(source, amount);
        if (real <= 0.0F) {
            return false;
        }
        if (this.getGrabbedId() != -1 && real >= this.getMaxHealth() * 0.25F) {
            this.releaseGrab();
        }
        return super.damage(source, real);
    }

    // ------------------------------------------------------------------ death

    @Override
    protected void updatePostDeath() {
        this.deathTime++;
        if (this.deathTime % 2 == 0) {
            this.spawnParticles(ParticleTypes.CLOUD, this.getPos().add(0, this.getHeight() * 0.3, 0), 6 + (int) this.getSize(), this.getHeight() * 0.4);
            this.spawnParticles(ParticleTypes.LARGE_SMOKE, this.getPos().add(0, this.getHeight() * 0.3, 0), 2 + (int) (this.getSize() * 0.3), this.getHeight() * 0.4);
            this.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getPos().add(0, this.getHeight() * 0.4, 0), 1 + (int) (this.getSize() * 0.15), this.getHeight() * 0.35);
        }
        if (this.deathTime == 21) {
            this.playSound(com.colossalsiege.registry.ModSounds.STEAM_BURST, 3.0F, 0.8F);
        }
        if (this.deathTime >= 90 && !this.getWorld().isClient() && !this.isRemoved()) {
            this.remove(RemovalReason.KILLED);
        }
    }

    @Override
    public void onDeath(DamageSource source) {
        super.onDeath(source);
        this.setGrabbedId(-1);
    }

    // ------------------------------------------------------------------ misc behaviour

    protected void spawnParticles(ParticleEffect particle, Vec3d at, int count, double spread) {
        if (this.getWorld() instanceof ServerWorld sw) {
            sw.spawnParticles(particle, at.x, at.y, at.z, count, spread, spread * 0.6, spread, 0.02);
        }
    }

    @Override
    public boolean handleFallDamage(float fallDistance, float damageMultiplier, DamageSource damageSource) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void pushAway(Entity entity) {
        if (!(entity instanceof AbstractColossusEntity)) {
            super.pushAway(entity);
        }
    }

    @Override
    public boolean canUsePortals(boolean allowVehicles) {
        return false;
    }

    @Override
    protected boolean isDisallowedInPeaceful() {
        return true;
    }

    // ------------------------------------------------------------------ sounds

    @Override
    protected SoundEvent getAmbientSound() {
        return com.colossalsiege.registry.ModSounds.COLOSSUS_GROAN;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENTITY_RAVAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENTITY_RAVAGER_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 1.2F + this.getSize() * 0.12F;
    }

    @Override
    public float getSoundPitch() {
        return Math.max(0.3F, 0.85F - this.getSize() * 0.025F) + (this.random.nextFloat() - 0.5F) * 0.1F;
    }

    @Override
    public int getMinAmbientSoundDelay() {
        return 200;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        float size = this.getSize();
        this.playSound(com.colossalsiege.registry.ModSounds.COLOSSUS_STEP, 0.4F + size * 0.12F, 1.6F - Math.min(0.9F, size * 0.03F));
        if (this.getWorld() instanceof ServerWorld sw && size >= 6) {
            // dust and torn-up ground kicked from under each foot
            sw.spawnParticles(new net.minecraft.particle.BlockStateParticleEffect(ParticleTypes.BLOCK, state),
                    this.getX(), this.getY() + 0.1, this.getZ(), (int) (size * 2), this.getWidth() * 0.35, 0.1, this.getWidth() * 0.35, 0.15);
            sw.spawnParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.2, this.getZ(), (int) (size * 0.5), this.getWidth() * 0.4, 0.05, this.getWidth() * 0.4, 0.03);
        }
    }

    // ------------------------------------------------------------------ boss bar

    protected boolean hasBossBar() {
        return false;
    }

    protected BossBar.Color getBossBarColor() {
        return BossBar.Color.RED;
    }

    @Override
    public void onStartedTrackingBy(ServerPlayerEntity player) {
        super.onStartedTrackingBy(player);
        if (this.bossBar != null) {
            this.bossBar.addPlayer(player);
        }
    }

    @Override
    public void onStoppedTrackingBy(ServerPlayerEntity player) {
        super.onStoppedTrackingBy(player);
        if (this.bossBar != null) {
            this.bossBar.removePlayer(player);
        }
    }

    @Override
    public void setCustomName(@Nullable Text name) {
        super.setCustomName(name);
        if (this.bossBar != null) {
            this.bossBar.setName(this.getDisplayName());
        }
    }
}

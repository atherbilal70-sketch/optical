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
    /** Bit flags of current wounds: see {@link #WOUND_RIGHT_ARM}, {@link #WOUND_LEFT_ARM}, {@link #WOUND_BLIND}. */
    private static final TrackedData<Integer> WOUNDS = DataTracker.registerData(AbstractColossusEntity.class, TrackedDataHandlerRegistry.INTEGER);
    public static final int WOUND_RIGHT_ARM = 1;
    public static final int WOUND_LEFT_ARM = 2;
    public static final int WOUND_BLIND = 4;

    /** Ticks until each wound (indexed by bit number) has healed. */
    private final int[] woundTimers = new int[3];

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
        builder.add(WOUNDS, 0);
    }

    public int getWounds() {
        return this.dataTracker.get(WOUNDS);
    }

    public boolean hasWound(int flag) {
        return (this.getWounds() & flag) != 0;
    }

    public boolean isBlinded() {
        return this.hasWound(WOUND_BLIND);
    }

    /** Both arms gone: it can only stomp and bite. */
    public boolean isArmless() {
        return this.hasWound(WOUND_RIGHT_ARM) && this.hasWound(WOUND_LEFT_ARM);
    }

    public void inflictWound(int flag, int ticks) {
        this.dataTracker.set(WOUNDS, this.getWounds() | flag);
        this.woundTimers[Integer.numberOfTrailingZeros(flag)] = ticks;
        if (flag == WOUND_BLIND) {
            this.setTarget(null);
            this.getNavigation().stop();
        }
        if ((flag & (WOUND_RIGHT_ARM | WOUND_LEFT_ARM)) != 0 && this.getGrabbedId() != -1
                && (flag == WOUND_RIGHT_ARM || this.isArmless())) {
            // the hand holding the victim was cut off: they fall free
            Entity victim = this.getWorld().getEntityById(this.getGrabbedId());
            this.releaseGrab();
            if (victim instanceof PlayerEntity p) {
                p.sendMessage(Text.translatable("message.colossalsiege.freed_by_cut").formatted(Formatting.GREEN), true);
            }
        }
    }

    private void tickWounds() {
        int wounds = this.getWounds();
        if (wounds == 0) {
            return;
        }
        if ((wounds & WOUND_BLIND) != 0) {
            this.setTarget(null);
        }
        for (int bit = 0; bit < 3; bit++) {
            int flag = 1 << bit;
            if ((wounds & flag) == 0) {
                continue;
            }
            if (--this.woundTimers[bit] <= 0) {
                wounds &= ~flag;
                this.playSound(com.colossalsiege.registry.ModSounds.STEAM_BURST, 1.0F, 1.4F);
            } else if (this.age % 5 == 0) {
                // the wound steams while it knits back together
                this.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getWoundPos(flag), 1, this.getWidth() * 0.08);
                this.spawnParticles(ParticleTypes.CLOUD, this.getWoundPos(flag), 2, this.getWidth() * 0.1);
            }
        }
        this.dataTracker.set(WOUNDS, wounds);
    }

    public Vec3d getWoundPos(int flag) {
        float yaw = this.bodyYaw * MathHelper.RADIANS_PER_DEGREE;
        Vec3d fwd = new Vec3d(-MathHelper.sin(yaw), 0, MathHelper.cos(yaw));
        Vec3d right = new Vec3d(-fwd.z, 0, fwd.x);
        if (flag == WOUND_BLIND) {
            return this.getEyePos().add(fwd.multiply(this.getWidth() * 0.35));
        }
        double side = (flag == WOUND_RIGHT_ARM ? 1 : -1) * this.getSize() * 0.17;
        return this.getPos().add(right.multiply(side)).add(0, this.getHeight() * 0.72, 0);
    }

    /**
     * Where on the body a point is, from the colossus' own point of view: x = sideways (to its left
     * positive), y = height fraction, z = forward.
     */
    protected Vec3d toLocal(Vec3d p) {
        float yaw = this.bodyYaw * MathHelper.RADIANS_PER_DEGREE;
        Vec3d fwd = new Vec3d(-MathHelper.sin(yaw), 0, MathHelper.cos(yaw));
        Vec3d rel = p.subtract(this.getPos());
        double forward = rel.x * fwd.x + rel.z * fwd.z;
        double left = rel.x * fwd.z - rel.z * fwd.x;
        return new Vec3d(left, rel.y / this.getHeight(), forward);
    }

    /** Returns WOUND_RIGHT_ARM / WOUND_LEFT_ARM if the point is beside the shoulders/upper arm, else 0. */
    protected int armAt(Vec3d p) {
        Vec3d l = this.toLocal(p);
        double side = Math.abs(l.x);
        double scale = this.getSize() * 0.5;
        if (l.y < 0.3 || l.y > 0.82 || side < scale * 0.26 || side > scale * 0.5 + 2.0) {
            return 0;
        }
        // The model's right arm sits on the colossus' right, i.e. negative "left".
        return l.x < 0 ? WOUND_RIGHT_ARM : WOUND_LEFT_ARM;
    }

    protected boolean isEyePoint(Vec3d p) {
        Vec3d l = this.toLocal(p);
        return l.y > 0.82 && l.y < 1.1 && l.z > 0 && Math.abs(l.x) < this.getSize() * 0.25 + 1.0;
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
        if (this.isBlinded()) {
            return false;
        }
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
        if (this.attackCooldown > 0 || this.getGrabbedId() != -1 || this.isBlinded()) {
            return;
        }
        this.attackCooldown = this.getAttackInterval();
        this.swingHand(Hand.MAIN_HAND);

        LivingEntity victim = target;
        if (target.getVehicle() instanceof ShifterColossusEntity shifter) {
            victim = shifter;
        }

        if (this.isArmless()) {
            // no hands left: it lunges and bites instead
            this.playSound(SoundEvents.ENTITY_EVOKER_FANGS_ATTACK, 2.0F, 0.5F);
            if (victim.squaredDistanceTo(this.getEyePos()) < Math.pow(this.getWidth() + 2.0, 2) || victim.getY() < this.getY() + 2) {
                victim.damage(this.getDamageSources().mobAttack(this), (float) this.getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE) * 0.7F);
            }
            return;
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

    public void grab(LivingEntity victim) {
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
            victim.damage(ModDamageTypes.of(this.getWorld(), ModDamageTypes.DEVOURED, this), com.colossalsiege.ColossalSiegeConfig.get().devourDamage);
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
        this.tickWounds();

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
            if (blade && this.isEyePoint(eye) && !this.isBlinded()) {
                this.inflictWound(WOUND_BLIND, com.colossalsiege.ColossalSiegeConfig.get().blindSeconds * 20);
                this.spawnParticles(new net.minecraft.particle.BlockStateParticleEffect(ParticleTypes.BLOCK, net.minecraft.block.Blocks.REDSTONE_BLOCK.getDefaultState()), this.getWoundPos(WOUND_BLIND), 25, 0.4);
                this.playSound(SoundEvents.ENTITY_RAVAGER_ROAR, 2.5F, 1.3F);
                this.notify(living, "message.colossalsiege.blinded", Formatting.AQUA);
                return amount * 0.3F;
            }
            int arm = blade ? this.armAt(eye) : 0;
            if (arm != 0 && !this.hasWound(arm) && SpeedTracker.getSpeed(living) > com.colossalsiege.ColossalSiegeConfig.get().limbCutSpeed) {
                this.inflictWound(arm, com.colossalsiege.ColossalSiegeConfig.get().limbRegrowSeconds * 20);
                weapon.damage(1, living, EquipmentSlot.MAINHAND);
                Vec3d at = this.getWoundPos(arm);
                this.spawnParticles(new net.minecraft.particle.BlockStateParticleEffect(ParticleTypes.BLOCK, net.minecraft.block.Blocks.REDSTONE_BLOCK.getDefaultState()), at, 50, 0.6);
                this.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at, 8, 0.5);
                this.playSound(com.colossalsiege.registry.ModSounds.NAPE_SLASH, 2.0F, 0.7F);
                this.notify(living, "message.colossalsiege.arm_severed", Formatting.AQUA);
                return amount * 0.5F;
            }
            if (blade && this.isLegPoint(eye)) {
                this.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100, 3));
                this.notify(living, "message.colossalsiege.tendon", Formatting.YELLOW);
                return amount * 0.3F;
            }
        }
        return amount * com.colossalsiege.ColossalSiegeConfig.get().bodyDamageMultiplier;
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
            if (speed > com.colossalsiege.ColossalSiegeConfig.get().napeKillSpeed || this.getSize() <= 6.0F) {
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

    @Override
    public void writeCustomDataToNbt(net.minecraft.nbt.NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putInt("Wounds", this.getWounds());
        nbt.putIntArray("WoundTimers", this.woundTimers.clone());
    }

    @Override
    public void readCustomDataFromNbt(net.minecraft.nbt.NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        this.dataTracker.set(WOUNDS, nbt.getInt("Wounds"));
        int[] t = nbt.getIntArray("WoundTimers");
        System.arraycopy(t, 0, this.woundTimers, 0, Math.min(t.length, this.woundTimers.length));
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

package com.colossalsiege.logic;

import com.colossalsiege.entity.AbstractColossusEntity;
import com.colossalsiege.entity.ShifterColossusEntity;
import com.colossalsiege.registry.ModAttachments;
import com.colossalsiege.registry.ModEntities;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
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

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Transforming into, fighting as, and leaving a colossus body. */
public final class ShifterLogic {
    private static final Map<UUID, Long> COOLDOWN_UNTIL = new HashMap<>();
    private static final Map<UUID, Long> NEXT_PUNCH = new HashMap<>();
    private static final Map<UUID, Long> NEXT_ROAR = new HashMap<>();

    private ShifterLogic() {}

    public static boolean isShifter(PlayerEntity player) {
        return Boolean.TRUE.equals(player.getAttached(ModAttachments.SHIFTER));
    }

    public static com.colossalsiege.entity.ShifterForm getForm(PlayerEntity player) {
        Integer f = player.getAttached(ModAttachments.SHIFTER_FORM);
        return com.colossalsiege.entity.ShifterForm.byIndex(f == null ? 0 : f);
    }

    /** The ability key: what it does depends on the form. */
    public static void ability(ServerPlayerEntity player) {
        if (!(player.getVehicle() instanceof ShifterColossusEntity body) || body.getAbilityCooldown() > 0) {
            return;
        }
        int cooldown = com.colossalsiege.ColossalSiegeConfig.get().abilityCooldownSeconds * 20;
        switch (body.getForm()) {
            case VANGUARD -> {
                roar(player);
                cooldown = 200;
            }
            case BULWARK -> {
                int t = com.colossalsiege.ColossalSiegeConfig.get().hardenSeconds * 20;
                body.harden(t);
                cooldown += t;
            }
            case CINDER -> body.steamBlast();
            case HURLER -> {
                body.throwBoulder(player);
                cooldown = 60;
            }
            case FANG -> {
                body.pounce();
                cooldown = 80;
            }
        }
        body.setAbilityCooldown(cooldown);
    }

    public static void toggleTransform(ServerPlayerEntity player) {
        if (player.getVehicle() instanceof ShifterColossusEntity shifter) {
            shifter.dissolve(player);
            return;
        }
        if (!isShifter(player)) {
            player.sendMessage(Text.translatable("message.colossalsiege.not_shifter").formatted(Formatting.GRAY), true);
            return;
        }
        if (player.hasVehicle() || player.isSpectator() || !player.isAlive()) {
            return;
        }
        long now = player.getServerWorld().getTime();
        long until = COOLDOWN_UNTIL.getOrDefault(player.getUuid(), 0L);
        if (now < until) {
            player.sendMessage(Text.translatable("message.colossalsiege.cooldown", (until - now) / 20 + 1).formatted(Formatting.RED), true);
            return;
        }
        transform(player);
    }

    private static void transform(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        ShifterColossusEntity body = ModEntities.SHIFTER_COLOSSUS.create(world);
        if (body == null) {
            return;
        }
        body.refreshPositionAndAngles(player.getX(), player.getY(), player.getZ(), player.getYaw(), 0.0F);
        body.initShifter(player, getForm(player));
        body.setBodyYaw(player.getYaw());
        body.setHeadYaw(player.getYaw());

        // Clear room for the new body.
        if (world.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING)) {
            Box box = body.getBoundingBox();
            for (BlockPos pos : BlockPos.iterate(MathHelper.floor(box.minX), MathHelper.floor(box.minY + 0.5), MathHelper.floor(box.minZ),
                    MathHelper.floor(box.maxX), MathHelper.floor(box.maxY), MathHelper.floor(box.maxZ))) {
                BlockState state = world.getBlockState(pos);
                float hardness = state.getHardness(world, pos);
                if (!state.isAir() && hardness >= 0 && hardness < 20 && !state.hasBlockEntity()) {
                    world.breakBlock(pos, false);
                }
            }
        }

        world.spawnEntity(body);
        player.startRiding(body, true);

        LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(world);
        if (bolt != null) {
            bolt.setCosmetic(true);
            bolt.refreshPositionAfterTeleport(player.getX(), player.getY(), player.getZ());
            world.spawnEntity(bolt);
        }
        world.playSound(null, body.getBlockPos(), SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.PLAYERS, 6.0F, 0.6F);
        world.playSound(null, body.getBlockPos(), SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.PLAYERS, 4.0F, 0.5F);
        world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, body.getX(), body.getY() + 2, body.getZ(), 2, 1, 1, 1, 0);
        world.spawnParticles(ParticleTypes.CLOUD, body.getX(), body.getY() + body.getHeight() * 0.5, body.getZ(), 120, 3, body.getHeight() * 0.3, 3, 0.1);

        // Shockwave throws nearby creatures back; the giant Cinder form arrives like a bomb.
        boolean cinder = body.getForm() == com.colossalsiege.entity.ShifterForm.CINDER;
        double reach = cinder ? 24 : 6;
        for (LivingEntity e : world.getEntitiesByClass(LivingEntity.class, body.getBoundingBox().expand(reach), e -> e != player && e != body)) {
            Vec3d push = e.getPos().subtract(body.getPos()).multiply(1, 0, 1).normalize().multiply(cinder ? 3.0 : 1.6);
            e.addVelocity(push.x, cinder ? 1.2 : 0.6, push.z);
            e.velocityModified = true;
            e.damage(world.getDamageSources().explosion(body, player), cinder ? 20.0F : 6.0F);
        }
        if (cinder) {
            world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, body.getX(), body.getY() + 10, body.getZ(), 8, 8, 8, 8, 0);
            world.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, body.getX(), body.getY() + 20, body.getZ(), 300, 10, 15, 10, 0.05);
        }
        player.sendMessage(Text.translatable("message.colossalsiege.transformed", Text.keybind("key.colossalsiege.transform")).formatted(Formatting.GOLD), true);
    }

    /** Called when the player leaves (or is torn out of) their colossus body. */
    public static void onDetransform(ServerPlayerEntity player) {
        COOLDOWN_UNTIL.put(player.getUuid(), player.getServerWorld().getTime() + com.colossalsiege.ColossalSiegeConfig.get().shifterCooldownSeconds * 20L);
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.HUNGER, 600, 1));
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 600, 0));
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 200, 0));
        player.fallDistance = 0;
        player.sendMessage(Text.translatable("message.colossalsiege.detransformed").formatted(Formatting.GRAY), true);
    }

    public static void punch(ServerPlayerEntity player) {
        if (!(player.getVehicle() instanceof ShifterColossusEntity body)) {
            return;
        }
        long now = player.getServerWorld().getTime();
        if (now < NEXT_PUNCH.getOrDefault(player.getUuid(), 0L)) {
            return;
        }
        NEXT_PUNCH.put(player.getUuid(), now + 12);
        body.swingHand(Hand.MAIN_HAND);
        World world = body.getWorld();

        float yaw = body.getYaw() * MathHelper.RADIANS_PER_DEGREE;
        float pitch = MathHelper.clamp(player.getPitch(), -45, 60) * MathHelper.RADIANS_PER_DEGREE;
        Vec3d fwd = new Vec3d(-MathHelper.sin(yaw), 0, MathHelper.cos(yaw));
        double reach = body.getWidth() * 0.5 + 3.5;
        Vec3d center = body.getPos()
                .add(fwd.multiply(reach))
                .add(0, body.getHeight() * 0.6 - Math.sin(pitch) * reach * 1.5, 0);
        Box hitBox = new Box(center, center).expand(3.5);
        float damage = (float) body.getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE);
        boolean hitSomething = false;
        for (LivingEntity e : world.getEntitiesByClass(LivingEntity.class, hitBox, e -> e != body && e != player && e.isAlive())) {
            float dealt = damage;
            if (e instanceof AbstractColossusEntity colossus && colossus.isNapePoint(center)) {
                dealt *= 2.5F;
            }
            e.damage(world.getDamageSources().mobAttack(body), dealt);
            e.addVelocity(fwd.x * 1.2, 0.4, fwd.z * 1.2);
            e.velocityModified = true;
            hitSomething = true;
        }
        if (world.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING)) {
            int broken = 0;
            for (BlockPos pos : BlockPos.iterate(MathHelper.floor(hitBox.minX), MathHelper.floor(hitBox.minY), MathHelper.floor(hitBox.minZ),
                    MathHelper.floor(hitBox.maxX), MathHelper.floor(hitBox.maxY), MathHelper.floor(hitBox.maxZ))) {
                BlockState state = world.getBlockState(pos);
                float hardness = state.getHardness(world, pos);
                if (!state.isAir() && hardness >= 0 && hardness < 5 && !state.hasBlockEntity() && world.random.nextInt(3) != 0) {
                    world.breakBlock(pos, world.random.nextInt(8) == 0, body);
                    if (++broken > 40) {
                        break;
                    }
                }
            }
            hitSomething |= broken > 0;
        }
        world.playSound(null, body.getBlockPos(), hitSomething ? SoundEvents.ENTITY_IRON_GOLEM_ATTACK : SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,
                SoundCategory.PLAYERS, 2.5F, 0.5F);
    }

    public static void roar(ServerPlayerEntity player) {
        if (!(player.getVehicle() instanceof ShifterColossusEntity body)) {
            return;
        }
        long now = player.getServerWorld().getTime();
        if (now < NEXT_ROAR.getOrDefault(player.getUuid(), 0L)) {
            return;
        }
        NEXT_ROAR.put(player.getUuid(), now + 100);
        ServerWorld world = player.getServerWorld();
        world.playSound(null, body.getBlockPos(), SoundEvents.ENTITY_RAVAGER_ROAR, SoundCategory.PLAYERS, 8.0F, 0.45F);
        // A roar draws every colossus nearby toward the shifter and staggers small creatures.
        for (AbstractColossusEntity c : world.getEntitiesByClass(AbstractColossusEntity.class, body.getBoundingBox().expand(64), c -> c != body)) {
            c.setTarget(body);
        }
        for (LivingEntity e : world.getEntitiesByClass(LivingEntity.class, body.getBoundingBox().expand(10),
                e -> e != body && e != player && !(e instanceof AbstractColossusEntity))) {
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 2));
            Vec3d push = e.getPos().subtract(body.getPos()).multiply(1, 0, 1).normalize().multiply(0.8);
            e.addVelocity(push.x, 0.3, push.z);
            e.velocityModified = true;
        }
    }

    public static void tick(MinecraftServer server) {
        if (server.getTicks() % 1200 == 0) {
            long now = server.getOverworld().getTime();
            COOLDOWN_UNTIL.values().removeIf(t -> t < now);
        }
    }

    public static void registerEvents() {
        // The pilot is protected inside the nape while the body lives.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof PlayerEntity player && player.getVehicle() instanceof ShifterColossusEntity) {
                return source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY);
            }
            return true;
        });
    }
}

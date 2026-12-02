package com.colossalsiege.logic;

import com.colossalsiege.entity.GrappleHookEntity;
import com.colossalsiege.entity.ShifterColossusEntity;
import com.colossalsiege.item.GrappleHarnessItem;
import com.colossalsiege.mixin.ServerPlayNetworkHandlerAccessor;
import com.colossalsiege.registry.ModEntities;
import com.colossalsiege.registry.ModItems;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server side of the grapple harness: firing and anchoring hooks, gas accounting, fall protection. */
public final class GrappleLogic {
    public static final double RANGE = 48.0;
    public static final int BOOST_COST = 40;
    public static final int FALL_COST = 10;

    private static final Map<UUID, GrappleHookEntity> HOOKS = new HashMap<>();

    private GrappleLogic() {}

    public static ItemStack getHarness(PlayerEntity player) {
        ItemStack chest = player.getEquippedStack(EquipmentSlot.CHEST);
        return chest.isOf(ModItems.GRAPPLE_HARNESS) ? chest : ItemStack.EMPTY;
    }

    public static boolean isWearingHarness(PlayerEntity player) {
        return !getHarness(player).isEmpty();
    }

    /** Shared by client (for the crosshair indicator) and server (for the real hook). */
    @Nullable
    public static HitResult raycastHook(PlayerEntity player) {
        World world = player.getWorld();
        Vec3d eye = player.getEyePos();
        Vec3d look = player.getRotationVec(1.0F);
        Vec3d end = eye.add(look.multiply(RANGE));
        BlockHitResult blockHit = world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
        Vec3d limit = blockHit.getType() == HitResult.Type.MISS ? end : blockHit.getPos();
        Box box = player.getBoundingBox().stretch(look.multiply(RANGE)).expand(1.0);
        EntityHitResult entityHit = ProjectileUtil.raycast(player, eye, limit, box,
                e -> !e.isSpectator() && e.canHit() && !(e instanceof GrappleHookEntity) && e != player.getVehicle(),
                eye.squaredDistanceTo(limit));
        if (entityHit != null) {
            return entityHit;
        }
        return blockHit.getType() == HitResult.Type.MISS ? null : blockHit;
    }

    public static void fireHook(ServerPlayerEntity player) {
        releaseHook(player);
        if (player.getVehicle() instanceof ShifterColossusEntity) {
            return;
        }
        ItemStack harness = getHarness(player);
        if (harness.isEmpty()) {
            player.sendMessage(Text.translatable("message.colossalsiege.no_harness").formatted(Formatting.RED), true);
            return;
        }
        if (GrappleHarnessItem.getGas(harness) <= 0) {
            player.sendMessage(Text.translatable("message.colossalsiege.no_gas").formatted(Formatting.RED), true);
            return;
        }
        HitResult hit = raycastHook(player);
        ServerWorld world = player.getServerWorld();
        world.playSound(null, player.getBlockPos(), com.colossalsiege.registry.ModSounds.HOOK_FIRE, SoundCategory.PLAYERS, 0.9F, 0.95F + world.random.nextFloat() * 0.1F);
        if (hit == null) {
            return;
        }
        GrappleHookEntity hook = new GrappleHookEntity(ModEntities.GRAPPLE_HOOK, world);
        if (hit instanceof EntityHitResult eh) {
            Entity target = eh.getEntity();
            Vec3d at = target.getBoundingBox().raycast(player.getEyePos(), player.getEyePos().add(player.getRotationVec(1.0F).multiply(RANGE)))
                    .orElse(target.getBoundingBox().getCenter());
            hook.anchorToEntity(player, at, target);
        } else if (hit instanceof BlockHitResult bh) {
            hook.anchorToBlock(player, bh.getPos(), bh.getBlockPos());
        }
        world.spawnEntity(hook);
        HOOKS.put(player.getUuid(), hook);
        world.playSound(null, hook.getX(), hook.getY(), hook.getZ(), com.colossalsiege.registry.ModSounds.HOOK_ANCHOR, SoundCategory.PLAYERS, 1.0F, 1.0F);
    }

    public static void releaseHook(ServerPlayerEntity player) {
        GrappleHookEntity hook = HOOKS.remove(player.getUuid());
        if (hook != null && !hook.isRemoved()) {
            hook.discard();
        }
    }

    public static void boost(ServerPlayerEntity player) {
        ItemStack harness = getHarness(player);
        if (harness.isEmpty() || GrappleHarnessItem.getGas(harness) < BOOST_COST) {
            return;
        }
        GrappleHarnessItem.setGas(harness, GrappleHarnessItem.getGas(harness) - BOOST_COST);
        ServerWorld world = player.getServerWorld();
        world.playSound(null, player.getBlockPos(), com.colossalsiege.registry.ModSounds.GAS_BURST, SoundCategory.PLAYERS, 0.9F, 1.0F);
        world.spawnParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.8, player.getZ(), 8, 0.2, 0.2, 0.2, 0.05);
    }

    public static void tick(MinecraftServer server) {
        HOOKS.entrySet().removeIf(e -> e.getValue().isRemoved());
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            ItemStack harness = getHarness(player);
            if (harness.isEmpty()) {
                continue;
            }
            ((ServerPlayNetworkHandlerAccessor) player.networkHandler).colossalsiege$setFloatingTicks(0);
            GrappleHookEntity hook = HOOKS.get(player.getUuid());
            if (hook != null && !player.isCreative()) {
                int gas = GrappleHarnessItem.getGas(harness);
                if (gas > 0) {
                    GrappleHarnessItem.setGas(harness, gas - 1);
                }
                if (player.age % 4 == 0) {
                    player.getServerWorld().spawnParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.7, player.getZ(), 1, 0.1, 0.1, 0.1, 0.01);
                }
            }
            if (hook != null) {
                player.fallDistance = 0;
            }
        }
    }

    public static void registerEvents() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof PlayerEntity player && source.isOf(DamageTypes.FALL)) {
                ItemStack harness = getHarness(player);
                if (!harness.isEmpty() && GrappleHarnessItem.getGas(harness) >= FALL_COST) {
                    GrappleHarnessItem.setGas(harness, GrappleHarnessItem.getGas(harness) - FALL_COST);
                    player.getWorld().playSound(null, player.getBlockPos(), com.colossalsiege.registry.ModSounds.GAS_BURST, SoundCategory.PLAYERS, 0.6F, 1.2F);
                    return false;
                }
            }
            return true;
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> releaseHook(handler.player));
    }
}

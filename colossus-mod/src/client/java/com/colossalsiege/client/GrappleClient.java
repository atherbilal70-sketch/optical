package com.colossalsiege.client;

import com.colossalsiege.ColossalSiegeConfig;
import com.colossalsiege.entity.GrappleHookEntity;
import com.colossalsiege.entity.ShifterColossusEntity;
import com.colossalsiege.item.GrappleHarnessItem;
import com.colossalsiege.logic.GrappleLogic;
import com.colossalsiege.network.ActionPayload;
import com.colossalsiege.network.HookPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Client half of the grapple harness. Player movement is client-authoritative in Minecraft, so the
 * reel-in, orbit and swing physics run here, on the local player only.
 *
 * <ul>
 *   <li>Two launchers: left (Z) and right (R). Each line can be fired and held on its own; with both
 *       anchored you are pulled toward the point between them, much harder.</li>
 *   <li>Strafing (A/D) while hooked swings you around the anchor instead of straight in.</li>
 *   <li>Holding boost (V) while hooked burns extra gas for a much stronger pull; tapping it while free
 *       gives a short burst.</li>
 *   <li>After letting go, air drag is mostly cancelled for a few seconds so you keep your momentum.</li>
 * </ul>
 */
public final class GrappleClient {
    public static final double BOOST_SPEED = 1.15;

    private static final boolean[] hookHeld = new boolean[2];
    private static final GrappleHookEntity[] hooks = new GrappleHookEntity[2];
    private static boolean boostHeld;
    private static int boostCooldown;
    private static int momentumTicks;
    private static double ropeLength = -1;
    /** Updated every tick for the HUD: is there something to hook onto under the crosshair? */
    public static boolean targetInRange;
    /** Any anchored line (kept for the HUD and older code). */
    public static GrappleHookEntity activeHook;
    /** Current boost pull ramp, 0..1, for the HUD. */
    public static float boostRamp;

    private GrappleClient() {}

    public static boolean isHooked(int side) {
        return hooks[side] != null;
    }

    public static void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null) {
            hookHeld[0] = hookHeld[1] = false;
            hooks[0] = hooks[1] = null;
            activeHook = null;
            return;
        }
        if (boostCooldown > 0) {
            boostCooldown--;
        }

        while (ColossalSiegeClient.transformKey.wasPressed()) {
            ClientPlayNetworking.send(new ActionPayload(ActionPayload.TRANSFORM));
        }
        while (ColossalSiegeClient.roarKey.wasPressed()) {
            ClientPlayNetworking.send(new ActionPayload(ActionPayload.ROAR));
        }

        ItemStack harness = GrappleLogic.getHarness(player);
        boolean canGrapple = !harness.isEmpty() && !(player.getVehicle() instanceof ShifterColossusEntity) && !player.isSpectator();
        int gas = canGrapple ? GrappleHarnessItem.getGas(harness) : 0;
        boolean hasGas = gas > 0 || player.isCreative();

        targetInRange = canGrapple && GrappleLogic.raycastHook(player) != null;

        boolean wasHooked = hookHeld[0] || hookHeld[1];
        updateHookKey(client, player, 0, ColossalSiegeClient.hookLeftKey, canGrapple);
        updateHookKey(client, player, 1, ColossalSiegeClient.hookKey, canGrapple);

        // Held boost while on a line; a tap while free is a burst.
        boolean boostNow = canGrapple && ColossalSiegeClient.boostKey.isPressed() && (hookHeld[0] || hookHeld[1]) && hasGas;
        if (boostNow != boostHeld) {
            boostHeld = boostNow;
            ClientPlayNetworking.send(new ActionPayload(boostNow ? ActionPayload.BOOST_HOLD_START : ActionPayload.BOOST_HOLD_STOP));
        }
        boostRamp = boostHeld ? Math.min(1.0F, boostRamp + 0.06F) : Math.max(0.0F, boostRamp - 0.0125F);
        while (ColossalSiegeClient.boostKey.wasPressed()) {
            if (canGrapple && !(hookHeld[0] || hookHeld[1]) && boostCooldown == 0 && (gas >= GrappleLogic.boostCost() || player.isCreative())) {
                Vec3d look = player.getRotationVec(1.0F);
                Vec3d v = player.getVelocity().add(look.multiply(BOOST_SPEED)).add(0, 0.15, 0);
                player.setVelocity(clamp(v));
                player.fallDistance = 0;
                boostCooldown = 12;
                momentumTicks = ColossalSiegeConfig.get().momentumPreserveTicks;
                gasPuff(player, look.multiply(-1), 14, 0.35);
                ClientPlayNetworking.send(new ActionPayload(ActionPayload.BOOST));
            }
        }

        hooks[0] = hookHeld[0] ? findHook(client, player, 0) : null;
        hooks[1] = hookHeld[1] ? findHook(client, player, 1) : null;
        activeHook = hooks[1] != null ? hooks[1] : hooks[0];

        boolean hookedNow = hookHeld[0] || hookHeld[1];
        if (wasHooked && !hookedNow) {
            momentumTicks = ColossalSiegeConfig.get().momentumPreserveTicks;
        }
        if (activeHook != null) {
            applyHookPhysics(player, hasGas);
        } else {
            ropeLength = -1;
            preserveMomentum(player);
        }
        WindSound.update(client, player);
    }

    private static void updateHookKey(MinecraftClient client, ClientPlayerEntity player, int side, KeyBinding key, boolean canGrapple) {
        boolean held = canGrapple && key.isPressed() && client.currentScreen == null;
        if (held != hookHeld[side]) {
            hookHeld[side] = held;
            ropeLength = -1;
            ClientPlayNetworking.send(new HookPayload(side, held));
            if (held) {
                player.swingHand(side == 0 ? net.minecraft.util.Hand.OFF_HAND : net.minecraft.util.Hand.MAIN_HAND);
            }
        }
    }

    private static GrappleHookEntity findHook(MinecraftClient client, ClientPlayerEntity player, int side) {
        for (var e : client.world.getEntities()) {
            if (e instanceof GrappleHookEntity hook && hook.getOwnerId() == player.getId() && hook.getSide() == side && !hook.isRemoved()) {
                return hook;
            }
        }
        return null;
    }

    /** Vanilla bleeds 9% of horizontal speed every airborne tick; for a while after a swing most of that is undone. */
    private static void preserveMomentum(ClientPlayerEntity player) {
        if (momentumTicks <= 0) {
            return;
        }
        momentumTicks--;
        if (player.isOnGround() || player.isTouchingWater() || player.isFallFlying()) {
            momentumTicks = 0;
            return;
        }
        Vec3d v = player.getVelocity();
        double horizontal = Math.sqrt(v.x * v.x + v.z * v.z);
        if (horizontal < 0.25) {
            return;
        }
        double keep = 0.985 / 0.91;
        player.setVelocity(v.x * keep, v.y, v.z * keep);
        player.fallDistance = 0;
    }

    private static void applyHookPhysics(ClientPlayerEntity player, boolean hasGas) {
        ColossalSiegeConfig cfg = ColossalSiegeConfig.get();
        boolean dual = hooks[0] != null && hooks[1] != null;
        Vec3d anchor = dual ? hooks[0].getPos().add(hooks[1].getPos()).multiply(0.5) : activeHook.getPos();
        Vec3d body = player.getPos().add(0, player.getHeight() * 0.5, 0);
        Vec3d toAnchor = anchor.subtract(body);
        double dist = toAnchor.length();
        if (dist < 1.0E-3) {
            return;
        }
        Vec3d dir = toAnchor.multiply(1.0 / dist);
        Vec3d v = player.getVelocity();

        if (hasGas) {
            double pull = cfg.reelAcceleration * (dual ? cfg.dualHookPullMultiplier : 1.0) * (1.0 + (cfg.boostHoldMultiplier - 1.0) * boostRamp);
            // Strafing swings you around the anchor rather than straight at it.
            float strafe = player.input.movementSideways;
            Vec3d tangent = dir.crossProduct(new Vec3d(0, 1, 0));
            if (tangent.lengthSquared() > 1.0E-4) {
                tangent = tangent.normalize();
            }
            double orbit = cfg.orbitSpeed * (1.0 + boostRamp * 1.5);
            if (dist > 2.2) {
                double radialPull = Math.abs(strafe) > 0.1 ? pull * 0.45 : pull;
                v = v.add(dir.multiply(radialPull)).add(player.getRotationVec(1.0F).multiply(0.03)).add(0, 0.05, 0);
                v = v.add(tangent.multiply(-strafe * orbit));
                // Bleed off unwanted sideways drift so lines feel tight rather than floaty.
                double along = v.dotProduct(dir);
                Vec3d side = v.subtract(dir.multiply(along));
                v = dir.multiply(along).add(side.multiply(Math.abs(strafe) > 0.1 ? 0.99 : 0.96));
                if (player.age % 2 == 0) {
                    gasPuff(player, dir.multiply(-1), boostRamp > 0.2F ? 4 : 2, 0.12 + boostRamp * 0.2);
                }
            } else {
                // Close to the anchor: cling in place (ideal for cutting a nape), or circle it.
                v = v.multiply(0.5).add(dir.multiply(0.05)).add(0, 0.08, 0).add(tangent.multiply(-strafe * orbit * 2));
            }
        } else {
            // Out of gas: the line is just a rope you swing on.
            if (ropeLength < 0) {
                ropeLength = dist;
            }
            if (dist >= ropeLength) {
                double radial = v.dotProduct(dir);
                if (radial < 0) {
                    v = v.subtract(dir.multiply(radial));
                }
                v = v.add(dir.multiply((dist - ropeLength) * 0.2));
            }
        }
        player.setVelocity(clamp(v));
        player.fallDistance = 0;
    }

    /** White gas jetting backwards out of the hip tanks. */
    private static void gasPuff(ClientPlayerEntity player, Vec3d back, int count, double speed) {
        var world = player.clientWorld;
        float yaw = player.bodyYaw * MathHelper.RADIANS_PER_DEGREE;
        double sx = MathHelper.cos(yaw) * 0.3, sz = MathHelper.sin(yaw) * 0.3;
        for (int i = 0; i < count; i++) {
            double side = (i % 2 == 0) ? 1 : -1;
            double px = player.getX() + sx * side, py = player.getY() + 0.75, pz = player.getZ() + sz * side;
            Vec3d vel = back.multiply(speed * (0.6 + player.getRandom().nextDouble() * 0.6))
                    .add(player.getRandom().nextGaussian() * 0.02, player.getRandom().nextGaussian() * 0.02, player.getRandom().nextGaussian() * 0.02);
            world.addParticle(net.minecraft.particle.ParticleTypes.CLOUD, px, py, pz, vel.x, vel.y, vel.z);
        }
    }

    private static Vec3d clamp(Vec3d v) {
        double max = ColossalSiegeConfig.get().maxFlightSpeed;
        double len = v.length();
        return len > max ? v.multiply(max / len) : v;
    }
}

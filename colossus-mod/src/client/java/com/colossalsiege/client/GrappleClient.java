package com.colossalsiege.client;

import com.colossalsiege.entity.GrappleHookEntity;
import com.colossalsiege.entity.ShifterColossusEntity;
import com.colossalsiege.item.GrappleHarnessItem;
import com.colossalsiege.logic.GrappleLogic;
import com.colossalsiege.network.ActionPayload;
import com.colossalsiege.network.HookPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;

/**
 * Client half of the grapple harness. Player movement is client-authoritative in Minecraft, so the
 * reel-in and swing physics run here, on the local player only.
 */
public final class GrappleClient {
    public static final double REEL_ACCEL = 0.17;
    public static final double MAX_SPEED = 2.2;
    public static final double BOOST_SPEED = 1.15;

    private static boolean hookHeld;
    private static int boostCooldown;
    private static double ropeLength = -1;
    /** Updated every tick for the HUD: is there something to hook onto under the crosshair? */
    public static boolean targetInRange;
    public static GrappleHookEntity activeHook;

    private GrappleClient() {}

    public static void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null) {
            hookHeld = false;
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

        targetInRange = canGrapple && GrappleLogic.raycastHook(player) != null;

        boolean held = canGrapple && ColossalSiegeClient.hookKey.isPressed() && client.currentScreen == null;
        if (held != hookHeld) {
            hookHeld = held;
            ropeLength = -1;
            ClientPlayNetworking.send(new HookPayload(held));
            if (held) {
                player.swingHand(net.minecraft.util.Hand.OFF_HAND);
            }
        }

        while (ColossalSiegeClient.boostKey.wasPressed()) {
            if (canGrapple && boostCooldown == 0 && (gas >= GrappleLogic.BOOST_COST || player.isCreative())) {
                Vec3d look = player.getRotationVec(1.0F);
                Vec3d v = player.getVelocity().add(look.multiply(BOOST_SPEED)).add(0, 0.15, 0);
                player.setVelocity(clamp(v));
                player.fallDistance = 0;
                boostCooldown = 12;
                ClientPlayNetworking.send(new ActionPayload(ActionPayload.BOOST));
            }
        }

        activeHook = findHook(client, player);
        if (activeHook == null || !hookHeld) {
            return;
        }
        applyHookPhysics(player, activeHook, gas > 0 || player.isCreative());
    }

    private static GrappleHookEntity findHook(MinecraftClient client, ClientPlayerEntity player) {
        for (var e : client.world.getEntities()) {
            if (e instanceof GrappleHookEntity hook && hook.getOwnerId() == player.getId() && !hook.isRemoved()) {
                return hook;
            }
        }
        return null;
    }

    private static void applyHookPhysics(ClientPlayerEntity player, GrappleHookEntity hook, boolean hasGas) {
        Vec3d anchor = hook.getPos();
        Vec3d body = player.getPos().add(0, player.getHeight() * 0.5, 0);
        Vec3d toAnchor = anchor.subtract(body);
        double dist = toAnchor.length();
        if (dist < 1.0E-3) {
            return;
        }
        Vec3d dir = toAnchor.multiply(1.0 / dist);
        Vec3d v = player.getVelocity();

        if (hasGas) {
            if (dist > 2.2) {
                // Reel in, with a little steering from where the player is looking.
                v = v.add(dir.multiply(REEL_ACCEL)).add(player.getRotationVec(1.0F).multiply(0.03)).add(0, 0.05, 0);
                // Bleed off sideways drift a little so lines feel tight rather than floaty.
                double along = v.dotProduct(dir);
                Vec3d side = v.subtract(dir.multiply(along));
                v = dir.multiply(along).add(side.multiply(0.96));
            } else {
                // Close to the anchor: cling in place (ideal for cutting a nape).
                v = v.multiply(0.5).add(dir.multiply(0.05)).add(0, 0.08, 0);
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

    private static Vec3d clamp(Vec3d v) {
        double len = v.length();
        return len > MAX_SPEED ? v.multiply(MAX_SPEED / len) : v;
    }
}

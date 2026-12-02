package com.colossalsiege.logic;

import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Player movement is client-side, so the server's idea of a player's velocity is unreliable.
 * This measures how far each player actually travelled during the last tick.
 */
public final class SpeedTracker {
    private static final Map<UUID, Vec3d> LAST = new HashMap<>();
    private static final Map<UUID, Double> SPEED = new HashMap<>();

    private SpeedTracker() {}

    public static void tick(MinecraftServer server) {
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            Vec3d now = p.getPos();
            Vec3d last = LAST.put(p.getUuid(), now);
            double speed = last == null ? 0 : now.distanceTo(last);
            if (speed > 20) {
                speed = 0; // teleport
            }
            // Keep a short memory so a strike right after a fast swing still counts.
            double previous = SPEED.getOrDefault(p.getUuid(), 0.0);
            SPEED.put(p.getUuid(), Math.max(speed, previous * 0.8));
        }
        if (server.getTicks() % 200 == 0) {
            LAST.keySet().removeIf(id -> server.getPlayerManager().getPlayer(id) == null);
            SPEED.keySet().removeIf(id -> server.getPlayerManager().getPlayer(id) == null);
        }
    }

    public static double getSpeed(Entity e) {
        if (e instanceof ServerPlayerEntity) {
            return SPEED.getOrDefault(e.getUuid(), 0.0);
        }
        return e.getVelocity().length();
    }
}

package com.colossalsiege;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Every tunable number in the mod, stored in {@code config/colossalsiege.json}. Missing keys are filled with
 * defaults and written back, so the file always lists all options.
 */
public final class ColossalSiegeConfig {
    // ---- grapple harness
    public double hookRange = 80.0;
    public double reelAcceleration = 0.17;
    public double dualHookPullMultiplier = 1.6;
    public double orbitSpeed = 0.11;
    public double boostHoldMultiplier = 1.9;
    public double maxFlightSpeed = 2.6;
    public int momentumPreserveTicks = 90;
    public int gasPerHookTick = 1;
    public int gasPerBoostTick = 3;
    public int boostBurstCost = 40;

    // ---- colossi
    public double napeKillSpeed = 0.45;
    public float bodyDamageMultiplier = 0.12F;
    public int limbRegrowSeconds = 25;
    public int blindSeconds = 12;
    public double limbCutSpeed = 0.3;
    public int maxColossiNearby = 3;
    public int crawlerChance = 12;
    public int erraticChance = 7;
    public float devourDamage = 40.0F;

    // ---- shifters
    public int shifterCooldownSeconds = 60;
    public int shifterStaminaSeconds = 120;
    public int abilityCooldownSeconds = 12;
    public int hardenSeconds = 10;

    private static ColossalSiegeConfig instance = new ColossalSiegeConfig();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static ColossalSiegeConfig get() {
        return instance;
    }

    public static void load() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("colossalsiege.json");
        try {
            if (Files.exists(path)) {
                try (Reader r = Files.newBufferedReader(path)) {
                    ColossalSiegeConfig read = GSON.fromJson(r, ColossalSiegeConfig.class);
                    if (read != null) {
                        instance = read;
                    }
                }
            }
            Files.createDirectories(path.getParent());
            try (Writer w = Files.newBufferedWriter(path)) {
                GSON.toJson(instance, w);
            }
        } catch (Exception e) {
            ColossalSiege.LOGGER.warn("Could not read {}, using defaults", path, e);
            instance = new ColossalSiegeConfig();
        }
    }

    private ColossalSiegeConfig() {}
}

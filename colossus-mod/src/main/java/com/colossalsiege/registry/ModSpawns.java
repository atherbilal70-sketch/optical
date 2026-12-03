package com.colossalsiege.registry;

import com.colossalsiege.entity.AbstractColossusEntity;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnLocationTypes;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.SpawnRestriction;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Difficulty;
import net.minecraft.world.Heightmap;
import net.minecraft.world.ServerWorldAccess;

public final class ModSpawns {
    /** Never let more than this many colossi gather near one spot through natural spawning. */
    private static final double MAX_NEARBY_RADIUS = 128.0;

    private ModSpawns() {}

    public static void register() {
        var landBiomes = BiomeSelectors.foundInOverworld()
                .and(BiomeSelectors.tag(BiomeTags.IS_OCEAN).negate())
                .and(BiomeSelectors.tag(BiomeTags.IS_RIVER).negate())
                .and(BiomeSelectors.tag(BiomeTags.IS_BEACH).negate())
                .and(BiomeSelectors.tag(BiomeTags.WITHOUT_ZOMBIE_SIEGES).negate());

        BiomeModifications.addSpawn(landBiomes, SpawnGroup.MONSTER, ModEntities.COLOSSUS, 6, 1, 2);
        BiomeModifications.addSpawn(landBiomes.and(BiomeSelectors.tag(BiomeTags.IS_FOREST).negate()),
                SpawnGroup.MONSTER, ModEntities.IRONHIDE_COLOSSUS, 1, 1, 1);

        SpawnRestriction.register(ModEntities.COLOSSUS, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, ModSpawns::canColossusSpawn);
        SpawnRestriction.register(ModEntities.IRONHIDE_COLOSSUS, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, ModSpawns::canIronhideSpawn);
        SpawnRestriction.register(ModEntities.BEHEMOTH_COLOSSUS, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, ModSpawns::canColossusSpawn);
    }

    /** Colossi roam in daylight, out in the open. */
    private static boolean canColossusSpawn(EntityType<? extends AbstractColossusEntity> type, ServerWorldAccess world, SpawnReason reason, BlockPos pos, Random random) {
        if (world.getDifficulty() == Difficulty.PEACEFUL) {
            return false;
        }
        if (reason == SpawnReason.SPAWNER || reason == SpawnReason.SPAWN_EGG || reason == SpawnReason.COMMAND) {
            return true;
        }
        return world.toServerWorld().isDay()
                && random.nextInt(4) == 0
                && world.isSkyVisible(pos)
                && world.getBlockState(pos.down()).isOpaqueFullCube(world, pos.down())
                && world.getEntitiesByClass(AbstractColossusEntity.class, new Box(pos).expand(MAX_NEARBY_RADIUS), e -> true).size() < com.colossalsiege.ColossalSiegeConfig.get().maxColossiNearby;
    }

    private static boolean canIronhideSpawn(EntityType<? extends AbstractColossusEntity> type, ServerWorldAccess world, SpawnReason reason, BlockPos pos, Random random) {
        return canColossusSpawn(type, world, reason, pos, random) && random.nextInt(8) == 0;
    }
}

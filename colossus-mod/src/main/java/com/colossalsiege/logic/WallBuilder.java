package com.colossalsiege.logic;

import com.colossalsiege.registry.ModBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Builds a ring wall a few columns per tick so even a big wall doesn't freeze the server.
 * Tall enough that common colossi cannot step over it; the Behemoth can still kick it down.
 */
public final class WallBuilder {
    public static final int RADIUS = 40;
    public static final int THICKNESS = 3;
    public static final int HEIGHT = 30;
    private static final int GATE_HALF_WIDTH = 3;
    private static final int GATE_HEIGHT = 7;
    private static final int COLUMNS_PER_TICK = 48;

    private static final List<Job> JOBS = new ArrayList<>();

    private WallBuilder() {}

    private record Column(int x, int z, boolean outer, boolean gate, boolean crenel) {}

    private static final class Job {
        final ServerWorld world;
        final BlockPos center;
        final UUID player;
        final Iterator<Column> columns;
        final Random random;
        int placed;

        Job(ServerWorld world, BlockPos center, UUID player, List<Column> columns) {
            this.world = world;
            this.center = center;
            this.player = player;
            this.columns = columns.iterator();
            this.random = Random.create(center.asLong());
        }
    }

    public static void start(ServerWorld world, BlockPos center, PlayerEntity player) {
        float gateAngle = (float) Math.atan2(-MathHelper.sin(player.getYaw() * MathHelper.RADIANS_PER_DEGREE),
                MathHelper.cos(player.getYaw() * MathHelper.RADIANS_PER_DEGREE));
        List<Column> columns = new ArrayList<>();
        int outer = RADIUS + THICKNESS;
        for (int dx = -outer; dx <= outer; dx++) {
            for (int dz = -outer; dz <= outer; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d < RADIUS || d >= RADIUS + THICKNESS) {
                    continue;
                }
                double angle = Math.atan2(dx, dz);
                double diff = Math.abs(MathHelper.wrapDegrees(Math.toDegrees(angle - gateAngle)));
                boolean gate = diff * MathHelper.RADIANS_PER_DEGREE * RADIUS <= GATE_HALF_WIDTH;
                boolean isOuter = d >= RADIUS + THICKNESS - 1;
                boolean crenel = isOuter && ((int) Math.round(angle * RADIUS)) % 2 == 0;
                columns.add(new Column(center.getX() + dx, center.getZ() + dz, isOuter, gate, crenel));
            }
        }
        // Build in angular order so the wall visibly rises around the player.
        columns.sort((a, b) -> Double.compare(Math.atan2(a.x - center.getX(), a.z - center.getZ()),
                Math.atan2(b.x - center.getX(), b.z - center.getZ())));
        JOBS.add(new Job(world, center, player.getUuid(), columns));
        world.playSound(null, center, SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.BLOCKS, 2.0F, 0.6F);
        player.sendMessage(Text.translatable("message.colossalsiege.wall_started").formatted(Formatting.GOLD), true);

        // A supply crate just inside the gate.
        int sx = center.getX() + Math.round(-MathHelper.sin(player.getYaw() * MathHelper.RADIANS_PER_DEGREE) * (RADIUS - 4));
        int sz = center.getZ() + Math.round(MathHelper.cos(player.getYaw() * MathHelper.RADIANS_PER_DEGREE) * (RADIUS - 4));
        int sy = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, sx, sz);
        world.setBlockState(new BlockPos(sx, sy, sz), ModBlocks.SUPPLY_CRATE.getDefaultState());
    }

    public static void tick(MinecraftServer server) {
        Iterator<Job> it = JOBS.iterator();
        while (it.hasNext()) {
            Job job = it.next();
            for (int i = 0; i < COLUMNS_PER_TICK && job.columns.hasNext(); i++) {
                buildColumn(job, job.columns.next());
            }
            if (!job.columns.hasNext()) {
                it.remove();
                job.world.playSound(null, job.center, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.BLOCKS, 1.0F, 1.0F);
                PlayerEntity p = server.getPlayerManager().getPlayer(job.player);
                if (p != null) {
                    p.sendMessage(Text.translatable("message.colossalsiege.wall_done", job.placed).formatted(Formatting.GREEN), false);
                }
            }
        }
    }

    private static void buildColumn(Job job, Column c) {
        ServerWorld world = job.world;
        int ground = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, c.x, c.z);
        int bottom = Math.min(ground, job.center.getY()) - 3;
        int top = job.center.getY() + HEIGHT;
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int y = bottom; y < top; y++) {
            pos.set(c.x, y, c.z);
            BlockState state;
            if (c.gate && y >= Math.max(ground, job.center.getY()) && y < Math.max(ground, job.center.getY()) + GATE_HEIGHT) {
                state = Blocks.AIR.getDefaultState();
            } else {
                state = pickStone(job.random, y - bottom);
            }
            place(job, pos, state);
        }
        if (c.crenel && !c.gate) {
            pos.set(c.x, top, c.z);
            place(job, pos, Blocks.STONE_BRICK_WALL.getDefaultState());
        } else if (!c.outer) {
            pos.set(c.x, top, c.z);
            if (world.getBlockState(pos).isAir() && job.random.nextInt(24) == 0) {
                place(job, pos, Blocks.LANTERN.getDefaultState());
            }
        }
    }

    private static BlockState pickStone(Random random, int height) {
        if (height % 9 == 8) {
            return Blocks.POLISHED_ANDESITE.getDefaultState();
        }
        int r = random.nextInt(100);
        if (r < 12) {
            return Blocks.MOSSY_STONE_BRICKS.getDefaultState();
        }
        if (r < 18) {
            return Blocks.CRACKED_STONE_BRICKS.getDefaultState();
        }
        return Blocks.STONE_BRICKS.getDefaultState();
    }

    private static void place(Job job, BlockPos pos, BlockState state) {
        ServerWorld world = job.world;
        if (world.isOutOfHeightLimit(pos)) {
            return;
        }
        BlockState existing = world.getBlockState(pos);
        if (existing.equals(state) || existing.hasBlockEntity() || existing.getHardness(world, pos) < 0) {
            return;
        }
        if (state.isAir() && existing.isAir()) {
            return;
        }
        world.setBlockState(pos, state, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
        job.placed++;
    }
}

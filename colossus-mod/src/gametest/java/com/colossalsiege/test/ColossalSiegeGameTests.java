package com.colossalsiege.test;

import com.colossalsiege.entity.*;
import com.colossalsiege.logic.GrappleLogic;
import com.colossalsiege.logic.ShifterLogic;
import com.colossalsiege.logic.WallBuilder;
import com.colossalsiege.registry.ModAttachments;
import com.colossalsiege.registry.ModEntities;
import com.colossalsiege.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

@SuppressWarnings("UnstableApiUsage")
public class ColossalSiegeGameTests implements FabricGameTest {

    private static ColossusEntity frozenColossus(TestContext ctx, float size) {
        ColossusEntity c = ctx.spawnEntity(ModEntities.COLOSSUS, new Vec3d(4, 2, 4));
        c.setup(size, false, 0);
        c.setAiDisabled(true);
        c.setNoGravity(true);
        c.setYaw(0);
        c.setBodyYaw(0);
        c.setHeadYaw(0);
        return c;
    }

    private static PlayerEntity bladePlayerAt(TestContext ctx, Vec3d eye, double speed) {
        PlayerEntity p = ctx.createMockPlayer(GameMode.SURVIVAL);
        p.refreshPositionAndAngles(eye.x, eye.y - p.getStandingEyeHeight(), eye.z, 0, 0);
        p.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.SERRATED_BLADE));
        p.setVelocity(speed, 0, 0);
        return p;
    }

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void spawnEggColossusHasRandomGiantSize(TestContext ctx) {
        ServerWorld world = ctx.getWorld();
        ColossusEntity c = ModEntities.COLOSSUS.spawn(world, ctx.getAbsolutePos(new BlockPos(4, 2, 4)), SpawnReason.SPAWN_EGG);
        ctx.assertTrue(c != null, "colossus spawned");
        ctx.assertTrue(c.getSize() >= 4.0F && c.getSize() <= 15.01F, "size in range: " + c.getSize());
        ctx.assertTrue(c.getHeight() >= 4.0F, "hitbox scaled: " + c.getHeight());
        ctx.assertTrue(c.getMaxHealth() > 60, "health scaled: " + c.getMaxHealth());
        ctx.complete();
    }

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void fastNapeCutKills(TestContext ctx) {
        ColossusEntity c = frozenColossus(ctx, 12);
        Vec3d eye = c.getNapePos().add(0, 0, -1.0); // facing +z, so -z is behind
        PlayerEntity p = bladePlayerAt(ctx, eye, 1.0);
        c.damage(ctx.getWorld().getDamageSources().playerAttack(p), 7.0F);
        ctx.assertTrue(c.isDead(), "nape cut should kill, health=" + c.getHealth());
        ctx.complete();
    }

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void slowNapeCutOnlyWounds(TestContext ctx) {
        ColossusEntity c = frozenColossus(ctx, 12);
        PlayerEntity p = bladePlayerAt(ctx, c.getNapePos().add(0, 0, -1.0), 0.0);
        float before = c.getHealth();
        c.damage(ctx.getWorld().getDamageSources().playerAttack(p), 7.0F);
        ctx.assertTrue(!c.isDead() && c.getHealth() < before - 30, "slow nape cut should wound badly but not kill, health=" + c.getHealth());
        ctx.complete();
    }

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void bodyHitsBarelyHurt(TestContext ctx) {
        ColossusEntity c = frozenColossus(ctx, 12);
        Vec3d front = c.getPos().add(0, c.getHeight() * 0.5, c.getWidth() * 0.5 + 1.0);
        PlayerEntity p = bladePlayerAt(ctx, front, 1.0);
        float before = c.getHealth();
        c.damage(ctx.getWorld().getDamageSources().playerAttack(p), 7.0F);
        ctx.assertTrue(before - c.getHealth() < 1.5F, "front hit should be shrugged off, lost " + (before - c.getHealth()));
        ctx.complete();
    }

    @GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 120)
    public void thunderSpearToTheNapeKills(TestContext ctx) {
        ColossusEntity c = frozenColossus(ctx, 10);
        Vec3d start = c.getNapePos().add(0, 0, -4.0);
        ThunderSpearEntity spear = new ThunderSpearEntity(ModEntities.THUNDER_SPEAR, ctx.getWorld());
        spear.setPosition(start);
        spear.setVelocity(0, 0, 1.5);
        ctx.getWorld().spawnEntity(spear);
        ctx.waitAndRun(ThunderSpearEntity.FUSE + 30, () -> {
            ctx.assertTrue(spear.isRemoved(), "spear should have detonated");
            ctx.assertTrue(c.isDead(), "colossus should be dead, health=" + c.getHealth());
            ctx.complete();
        });
    }

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void ironhideArmorBlocksBladesUntilBlownOpen(TestContext ctx) {
        IronhideColossusEntity c = ctx.spawnEntity(ModEntities.IRONHIDE_COLOSSUS, new Vec3d(4, 2, 4));
        c.applySize(14, 360, 0.3, 22);
        c.setAiDisabled(true);
        c.setNoGravity(true);
        PlayerEntity p = bladePlayerAt(ctx, c.getNapePos().add(0, 0, -1.0), 1.0);
        float before = c.getHealth();
        c.damage(ctx.getWorld().getDamageSources().playerAttack(p), 7.0F);
        ctx.assertTrue(c.getHealth() == before, "armor should deflect the blade");
        for (int i = 0; i < 4; i++) {
            c.damage(ctx.getWorld().getDamageSources().explosion(null, null), 30.0F);
        }
        ctx.assertTrue(c.isArmorBroken(), "explosions should shatter the armor, integrity=" + c.getArmorIntegrity());
        ctx.complete();
    }

    @GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 500)
    public void colossusHuntsVillagers(TestContext ctx) {
        ColossusEntity c = ctx.spawnEntity(ModEntities.COLOSSUS, new Vec3d(1, 2, 1));
        c.setup(5, false, 1); // the test area has a barrier roof 8 blocks up
        VillagerEntity v = ctx.spawnEntity(EntityType.VILLAGER, new Vec3d(7, 2, 7));
        ctx.waitAndRun(1, () -> c.setTarget(v));
        ctx.runAtTick(480, () -> {
            ctx.assertTrue(v.isDead() || v.isRemoved(), "villager should have been eaten or crushed, health=" + v.getHealth());
            ctx.complete();
        });
    }

    @GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 320)
    public void behemothRunsItsAbilitiesWithoutCrashing(TestContext ctx) {
        BehemothColossusEntity b = ctx.spawnEntity(ModEntities.BEHEMOTH_COLOSSUS, new Vec3d(4, 2, 4));
        b.applySize(30, 1000, 0.17, 40);
        VillagerEntity v = ctx.spawnEntity(EntityType.VILLAGER, new Vec3d(4, 2, 20));
        b.setTarget(v);
        ctx.runAtTick(300, () -> {
            ctx.assertTrue(b.isAlive(), "behemoth alive");
            ctx.assertTrue(b.getHeight() > 25, "behemoth is huge: " + b.getHeight());
            ctx.complete();
        });
    }

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void grappleHookAnchorsToBlocks(TestContext ctx) {
        for (int y = 1; y <= 5; y++) {
            ctx.setBlockState(new BlockPos(4, y, 7), Blocks.STONE);
        }
        ServerPlayerEntity p = ctx.createMockCreativeServerPlayerInWorld();
        Vec3d at = ctx.getAbsolute(new Vec3d(4.5, 1, 1.5));
        p.refreshPositionAndAngles(at.x, at.y, at.z, 0, 0);
        p.equipStack(EquipmentSlot.CHEST, new ItemStack(ModItems.GRAPPLE_HARNESS));
        GrappleLogic.fireHook(p);
        Box search = new Box(at, at).expand(20);
        var hooks = ctx.getWorld().getEntitiesByClass(GrappleHookEntity.class, search, h -> h.getOwnerId() == p.getId());
        ctx.assertTrue(hooks.size() == 1, "one hook should be anchored, found " + hooks.size());
        GrappleHookEntity hook = hooks.get(0);
        ctx.assertTrue(Math.abs(hook.getZ() - ctx.getAbsolute(new Vec3d(0, 0, 7)).z) < 0.6, "hook on the wall face, z=" + hook.getZ());
        GrappleLogic.releaseHook(p);
        ctx.assertTrue(hook.isRemoved(), "released hook is removed");
        ctx.complete();
    }

    @GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 60)
    public void shifterTransformsPunchesAndLeaves(TestContext ctx) {
        ServerPlayerEntity p = ctx.createMockCreativeServerPlayerInWorld();
        Vec3d at = ctx.getAbsolute(new Vec3d(4.5, 1, 4.5));
        p.refreshPositionAndAngles(at.x, at.y, at.z, 0, 0);
        ShifterLogic.toggleTransform(p);
        ctx.assertTrue(p.getVehicle() == null, "cannot transform without the serum");
        p.setAttached(ModAttachments.SHIFTER, true);
        ShifterLogic.toggleTransform(p);
        ctx.assertTrue(p.getVehicle() instanceof ShifterColossusEntity, "player should be riding the shifter body");
        ShifterColossusEntity body = (ShifterColossusEntity) p.getVehicle();
        ctx.assertTrue(body.getHeight() > 14, "shifter body is giant: " + body.getHeight());

        VillagerEntity v = ctx.spawnEntity(EntityType.VILLAGER, new Vec3d(4.5, 1, 4.5 + body.getWidth() * 0.5 + 3.5));
        v.setNoGravity(true);
        v.setPosition(v.getX(), body.getY() + body.getHeight() * 0.6 - 1, v.getZ());
        ctx.waitAndRun(5, () -> {
            ShifterLogic.punch(p);
            ctx.assertTrue(v.isDead() || v.getHealth() < v.getMaxHealth(), "punch should hit the villager");
            ShifterLogic.toggleTransform(p);
            ctx.assertTrue(p.getVehicle() == null, "leaving the body dismounts");
            ctx.waitAndRun(3, () -> {
                ctx.assertTrue(body.isDead() || body.isRemoved(), "abandoned body evaporates");
                ctx.complete();
            });
        });
    }

    @GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 200, batchId = "walls")
    public void bastionWallRises(TestContext ctx) {
        ServerPlayerEntity p = ctx.createMockCreativeServerPlayerInWorld();
        BlockPos center = ctx.getAbsolutePos(new BlockPos(4, 1, 4));
        p.refreshPositionAndAngles(center.getX() + 0.5, center.getY(), center.getZ() + 0.5, 0, 0);
        WallBuilder.start(ctx.getWorld(), center, p);
        ctx.runAtTick(150, () -> {
            BlockPos side = center.add(WallBuilder.RADIUS + 1, 10, 0);
            ctx.assertTrue(!ctx.getWorld().getBlockState(side).isAir(), "wall block expected at " + side);
            BlockPos gate = center.add(0, 2, WallBuilder.RADIUS + 1);
            ctx.assertTrue(ctx.getWorld().getBlockState(gate).isAir(), "gate opening expected at " + gate);
            BlockPos top = center.add(WallBuilder.RADIUS + 1, WallBuilder.HEIGHT - 1, 0);
            ctx.assertTrue(!ctx.getWorld().getBlockState(top).isAir(), "wall reaches full height");
            ctx.complete();
        });
    }
}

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

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void dualHooksAnchorIndependently(TestContext ctx) {
        for (int x = 2; x <= 6; x++) {
            for (int y = 1; y <= 5; y++) {
                ctx.setBlockState(new BlockPos(x, y, 7), Blocks.STONE);
            }
        }
        ServerPlayerEntity p = ctx.createMockCreativeServerPlayerInWorld();
        Vec3d at = ctx.getAbsolute(new Vec3d(4.5, 1, 1.5));
        p.refreshPositionAndAngles(at.x, at.y, at.z, 0, 0);
        p.equipStack(EquipmentSlot.CHEST, new ItemStack(ModItems.GRAPPLE_HARNESS));
        GrappleLogic.fireHook(p, 0);
        GrappleLogic.fireHook(p, 1);
        ctx.assertTrue(GrappleLogic.activeHookCount(p) == 2, "both launchers anchored: " + GrappleLogic.activeHookCount(p));
        var hooks = ctx.getWorld().getEntitiesByClass(GrappleHookEntity.class, new Box(at, at).expand(20), h -> h.getOwnerId() == p.getId());
        ctx.assertTrue(hooks.stream().anyMatch(h -> h.getSide() == 0) && hooks.stream().anyMatch(h -> h.getSide() == 1), "one hook per side");
        GrappleLogic.releaseHook(p, 0);
        ctx.assertTrue(GrappleLogic.activeHookCount(p) == 1, "left released, right still holds");
        GrappleLogic.releaseHook(p);
        ctx.assertTrue(GrappleLogic.activeHookCount(p) == 0, "all released");
        ctx.complete();
    }

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void fastArmCutSeversAndFreesVictim(TestContext ctx) {
        ColossusEntity c = frozenColossus(ctx, 12);
        VillagerEntity v = ctx.spawnEntity(EntityType.VILLAGER, new Vec3d(4, 2, 7));
        c.grab(v);
        ctx.assertTrue(c.getGrabbedId() == v.getId(), "victim held");
        Vec3d shoulder = c.getWoundPos(AbstractColossusEntity.WOUND_RIGHT_ARM);
        PlayerEntity p = bladePlayerAt(ctx, shoulder, 1.0);
        c.damage(ctx.getWorld().getDamageSources().playerAttack(p), 7.0F);
        ctx.assertTrue(c.hasWound(AbstractColossusEntity.WOUND_RIGHT_ARM), "right arm severed, wounds=" + c.getWounds());
        ctx.assertTrue(c.getGrabbedId() == -1, "cutting the holding hand frees the victim");
        ctx.assertTrue(c.isAlive(), "arm cut does not kill");
        ctx.complete();
    }

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void slowArmHitDoesNotSever(TestContext ctx) {
        ColossusEntity c = frozenColossus(ctx, 12);
        PlayerEntity p = bladePlayerAt(ctx, c.getWoundPos(AbstractColossusEntity.WOUND_LEFT_ARM), 0.0);
        c.damage(ctx.getWorld().getDamageSources().playerAttack(p), 7.0F);
        ctx.assertTrue(c.getWounds() == 0, "standing still you cannot sever an arm");
        ctx.complete();
    }

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void eyeCutBlinds(TestContext ctx) {
        ColossusEntity c = frozenColossus(ctx, 12);
        PlayerEntity p = bladePlayerAt(ctx, c.getWoundPos(AbstractColossusEntity.WOUND_BLIND), 0.5);
        c.setTarget(p);
        c.damage(ctx.getWorld().getDamageSources().playerAttack(p), 7.0F);
        ctx.assertTrue(c.isBlinded(), "eyes cut -> blind");
        ctx.assertTrue(c.getTarget() == null, "blind colossus loses its target");
        ctx.complete();
    }

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void crawlerIsLowAndDiesToNapeCut(TestContext ctx) {
        ColossusEntity c = ctx.spawnEntity(ModEntities.COLOSSUS, new Vec3d(4, 2, 4));
        c.setupCrawler(8, 1);
        c.setAiDisabled(true);
        c.setNoGravity(true);
        c.setYaw(0);
        c.setBodyYaw(0);
        ctx.assertTrue(c.isCrawler() && c.getHeight() < 6.0F && c.getWidth() > 4.0F, "crawler hitbox " + c.getWidth() + "x" + c.getHeight());
        PlayerEntity p = bladePlayerAt(ctx, c.getNapePos().add(0, 1.0, 0), 1.0);
        c.damage(ctx.getWorld().getDamageSources().playerAttack(p), 7.0F);
        ctx.assertTrue(c.isDead(), "fast nape cut kills the crawler, health=" + c.getHealth());
        ctx.complete();
    }

    private static ShifterColossusEntity transformAs(TestContext ctx, ShifterForm form, Vec3d rel) {
        ServerPlayerEntity p = ctx.createMockCreativeServerPlayerInWorld();
        Vec3d at = ctx.getAbsolute(rel);
        p.refreshPositionAndAngles(at.x, at.y, at.z, 0, 0);
        p.setAttached(ModAttachments.SHIFTER, true);
        p.setAttached(ModAttachments.SHIFTER_FORM, form.ordinal());
        ShifterLogic.toggleTransform(p);
        ctx.assertTrue(p.getVehicle() instanceof ShifterColossusEntity, form + ": player rides the body");
        ShifterColossusEntity body = (ShifterColossusEntity) p.getVehicle();
        ctx.assertTrue(body.getForm() == form, "form " + body.getForm());
        ctx.assertTrue(Math.abs(body.getSize() - form.size) < 0.1, form + " size " + body.getSize());
        return body;
    }

    @GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 80)
    public void shifterFormsHaveWorkingAbilities(TestContext ctx) {
        // Bulwark: hardening makes it ignore blades
        ShifterColossusEntity bulwark = transformAs(ctx, ShifterForm.BULWARK, new Vec3d(4.5, 1, 4.5));
        ServerPlayerEntity bulwarkPilot = (ServerPlayerEntity) bulwark.getFirstPassenger();
        ShifterLogic.ability(bulwarkPilot);
        ctx.assertTrue(bulwark.isHardened(), "bulwark hardened");
        ctx.assertTrue(bulwark.getAbilityCooldown() > 0, "ability on cooldown");
        PlayerEntity attacker = bladePlayerAt(ctx, bulwark.getNapePos().add(0, 0, -1), 1.0);
        float before = bulwark.getHealth();
        bulwark.damage(ctx.getWorld().getDamageSources().playerAttack(attacker), 50.0F);
        ctx.assertTrue(bulwark.getHealth() == before && bulwark.hasPassengers(), "hardened nape cannot be cut");
        bulwarkPilot.stopRiding();

        // Hurler: throws a boulder
        ShifterColossusEntity hurler = transformAs(ctx, ShifterForm.HURLER, new Vec3d(4.5, 1, 4.5));
        ServerPlayerEntity hurlerPilot = (ServerPlayerEntity) hurler.getFirstPassenger();
        ShifterLogic.ability(hurlerPilot);
        var rocks = ctx.getWorld().getEntitiesByClass(BoulderEntity.class, hurler.getBoundingBox().expand(30), b -> true);
        ctx.assertTrue(rocks.size() == 1, "one boulder thrown, found " + rocks.size());
        hurlerPilot.stopRiding();

        // Fang: small, pounces forward
        ShifterColossusEntity fang = transformAs(ctx, ShifterForm.FANG, new Vec3d(4.5, 1, 4.5));
        ServerPlayerEntity fangPilot = (ServerPlayerEntity) fang.getFirstPassenger();
        ShifterLogic.ability(fangPilot);
        ctx.assertTrue(fang.getVelocity().horizontalLength() > 1.0, "fang leapt: " + fang.getVelocity());
        fangPilot.stopRiding();

        // Cinder: 40 blocks tall, steam blast throws people away
        ShifterColossusEntity cinder = transformAs(ctx, ShifterForm.CINDER, new Vec3d(4.5, 1, 4.5));
        ServerPlayerEntity cinderPilot = (ServerPlayerEntity) cinder.getFirstPassenger();
        VillagerEntity v = ctx.spawnEntity(EntityType.VILLAGER, new Vec3d(4.5, 2, 4.5 + cinder.getWidth() * 0.5 + 2));
        ctx.waitAndRun(2, () -> {
            float hp = v.getHealth();
            ShifterLogic.ability(cinderPilot);
            ctx.assertTrue(v.isDead() || v.getHealth() < hp, "steam burned the villager");
            cinderPilot.stopRiding();
            ctx.complete();
        });
    }

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void serumCanCarryAForm(TestContext ctx) {
        ServerPlayerEntity p = ctx.createMockCreativeServerPlayerInWorld();
        ItemStack serum = com.colossalsiege.item.ColossusSerumItem.withForm(ShifterForm.HURLER);
        serum.getItem().finishUsing(serum, ctx.getWorld(), p);
        ctx.assertTrue(ShifterLogic.isShifter(p) && ShifterLogic.getForm(p) == ShifterForm.HURLER, "serum grants the hurler form");
        ctx.complete();
    }
}

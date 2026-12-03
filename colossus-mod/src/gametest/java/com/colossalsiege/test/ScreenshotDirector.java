package com.colossalsiege.test;

import com.colossalsiege.entity.*;
import com.colossalsiege.logic.GrappleLogic;
import com.colossalsiege.registry.ModEntities;
import com.colossalsiege.registry.ModItems;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.impl.resource.loader.ModResourcePackUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.WorldPresets;
import net.minecraft.world.level.LevelInfo;

import java.util.ArrayList;
import java.util.List;

/** Dev-only showcase: builds a scene in a fresh flat world and saves screenshots. Off unless -Dcolossalsiege.screenshots=true. */
@SuppressWarnings("UnstableApiUsage")
public class ScreenshotDirector implements ClientModInitializer {
    private int stage = 0;
    private int ticks = 0;
    private final List<Runnable> serverSteps = new ArrayList<>();
    private ColossusEntity hero;
    private int observerId = -1;

    @Override
    public void onInitializeClient() {
        if (!Boolean.getBoolean("colossalsiege.screenshots")) {
            return;
        }
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(MinecraftClient client) {
        if (stage == 0 && (client.currentScreen instanceof TitleScreen || client.currentScreen instanceof net.minecraft.client.gui.screen.AccessibilityOnboardingScreen)) {
            stage = 1;
            client.options.getViewDistance().setValue(10);
            client.options.getFov().setValue(80);
            GameRules rules = new GameRules();
            rules.get(GameRules.DO_DAYLIGHT_CYCLE).set(false, null);
            rules.get(GameRules.DO_MOB_SPAWNING).set(false, null);
            rules.get(GameRules.DO_WEATHER_CYCLE).set(false, null);
            LevelInfo info = new LevelInfo("showcase", GameMode.CREATIVE, false, Difficulty.EASY, true, rules,
                    ModResourcePackUtil.createDefaultDataConfiguration());
            client.createIntegratedServerLoader().createAndStart("showcase", info, new GeneratorOptions(42L, false, false),
                    reg -> reg.get(RegistryKeys.WORLD_PRESET).entryOf(WorldPresets.FLAT).value().createDimensionsRegistryHolder(), new TitleScreen());
            return;
        }
        if (stage < 1 || client.world == null || client.player == null || client.getServer() == null) {
            return;
        }
        ticks++;
        var server = client.getServer();
        ServerWorld world = server.getOverworld();
        ServerPlayerEntity sp = server.getPlayerManager().getPlayer(client.player.getUuid());
        if (sp == null) {
            return;
        }
        double ground = -60;
        switch (ticks) {
            case 20 -> server.execute(() -> {
                world.setTimeOfDay(6000);
                spawnLine(world, ground);
                look(sp, 0, ground + 1, -14, 0, -18);
            });
            case 160 -> shot(client, "1_lineup");
            case 170 -> server.execute(() -> look(sp, 0, ground + 30, -40, 0, 8));
            case 260 -> shot(client, "2_behemoth_overview");
            case 270 -> server.execute(() -> look(sp, hero.getX() + 1, ground + 7.4, hero.getZ() - 6.5, -8, 0));
            case 330 -> shot(client, "3_face_closeup");
            case 340 -> server.execute(() -> {
                // Far behind the hero colossus, aiming at its nape.
                sp.equipStack(EquipmentSlot.CHEST, new ItemStack(ModItems.GRAPPLE_HARNESS));
                sp.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.SERRATED_BLADE));
                look(sp, hero.getX() + 3, ground, hero.getZ() + 22, 172, -14);
                sp.getAbilities().flying = false;
                sp.sendAbilitiesUpdate();
            });
            case 352 -> {
                client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
                com.colossalsiege.client.ColossalSiegeClient.hookKey.setPressed(true);
            }
            case 354 -> server.execute(() -> {
                // A side-on observer so the cable is visible.
                var stand = net.minecraft.entity.EntityType.ARMOR_STAND.create(world);
                stand.refreshPositionAndAngles(hero.getX() + 16, ground + 4, hero.getZ() + 12, 90, 5);
                stand.setInvisible(true);
                stand.setNoGravity(true);
                world.spawnEntity(stand);
                observerId = stand.getId();
            });
            case 357 -> {
                var observer = client.world.getEntityById(observerId);
                if (observer != null) {
                    client.setCameraEntity(observer);
                }
            }
            case 359 -> {
                shot(client, "4a_grapple_flight");
                client.setCameraEntity(client.player);
            }
            case 380 -> {
                shot(client, "4b_grapple_arrived");
                System.out.println("[shots] player->nape distance after reeling: " + client.player.getPos().distanceTo(hero.getNapePos())
                        + " hook=" + com.colossalsiege.client.GrappleClient.activeHook);
            }
            case 384 -> com.colossalsiege.client.ColossalSiegeClient.hookKey.setPressed(false);
            case 430 -> {
                client.options.setPerspective(Perspective.FIRST_PERSON);
                server.execute(() -> {
                    GrappleLogic.releaseHook(sp);
                    look(sp, -6, ground + 1, 10, 200, -10);
                });
            }
            case 450 -> client.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
            case 466 -> shot(client, "7_gear");
            case 468 -> client.options.setPerspective(Perspective.FIRST_PERSON);
            case 480 -> shot(client, "5_first_person_hud");
            case 490 -> server.execute(() -> {
                sp.setAttached(com.colossalsiege.registry.ModAttachments.SHIFTER, true);
                look(sp, -30, ground + 1, 0, 0, 0);
                com.colossalsiege.logic.ShifterLogic.toggleTransform(sp);
            });
            case 500 -> client.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
            case 580 -> shot(client, "6_shifter");
            case 590 -> server.execute(() -> com.colossalsiege.logic.ShifterLogic.toggleTransform(sp));
            case 600 -> {
                client.options.setPerspective(Perspective.FIRST_PERSON);
                server.execute(() -> {
                    spawnForms(world, ground);
                    look(sp, 0, ground + 10, -152, 0, -4);
                });
            }
            case 700 -> shot(client, "8_forms");
            case 710 -> server.execute(() -> {
                spawnWounded(world, ground);
                look(sp, 4, ground + 6, -226, 0, -6);
            });
            case 800 -> shot(client, "9_wounds");
            case 810 -> client.scheduleStop();
            default -> {
            }
        }
    }

    private void spawnLine(ServerWorld world, double ground) {
        float[][] commons = {{6, 0, -10}, {10, 1, -2}, {14, 3, 8}};
        for (float[] c : commons) {
            ColossusEntity e = ModEntities.COLOSSUS.create(world);
            e.setup(c[0], false, (int) c[1]);
            place(world, e, c[2], ground, 8);
            if (c[0] == 10) {
                hero = e;
            }
        }
        ColossusEntity erratic = ModEntities.COLOSSUS.create(world);
        erratic.setup(9, true, 0);
        place(world, erratic, -18, ground, 6);

        IronhideColossusEntity ironhide = ModEntities.IRONHIDE_COLOSSUS.create(world);
        ironhide.applySize(14, 360, 0.3, 22);
        place(world, ironhide, 20, ground, 14);

        BehemothColossusEntity behemoth = ModEntities.BEHEMOTH_COLOSSUS.create(world);
        behemoth.applySize(30, 1000, 0.17, 40);
        place(world, behemoth, 0, ground, 40);
    }

    private void spawnForms(ServerWorld world, double ground) {
        Object[][] forms = {{ShifterForm.FANG, -26.0, -104.0}, {ShifterForm.VANGUARD, -13.0, -104.0}, {ShifterForm.BULWARK, 0.0, -104.0},
                {ShifterForm.HURLER, 14.0, -104.0}, {ShifterForm.CINDER, 0.0, -70.0}};
        for (Object[] f : forms) {
            ShifterColossusEntity body = ModEntities.SHIFTER_COLOSSUS.create(world);
            body.initShifter(world.getPlayers().get(0), (ShifterForm) f[0]);
            place(world, body, (Double) f[1], ground, (Double) f[2]);
        }
        ShifterColossusEntity hardened = ModEntities.SHIFTER_COLOSSUS.create(world);
        hardened.initShifter(world.getPlayers().get(0), ShifterForm.BULWARK);
        hardened.harden(100000);
        place(world, hardened, 28, ground, -104);
    }

    private void spawnWounded(ServerWorld world, double ground) {
        ColossusEntity crawler = ModEntities.COLOSSUS.create(world);
        crawler.setupCrawler(9, 2);
        place(world, crawler, -10, ground, -205);
        ColossusEntity oneArm = ModEntities.COLOSSUS.create(world);
        oneArm.setup(11, false, 1);
        place(world, oneArm, 4, ground, -200);
        oneArm.inflictWound(AbstractColossusEntity.WOUND_RIGHT_ARM, 100000);
        ColossusEntity blind = ModEntities.COLOSSUS.create(world);
        blind.setup(10, false, 3);
        place(world, blind, 18, ground, -203);
        blind.inflictWound(AbstractColossusEntity.WOUND_BLIND, 100000);
    }

    private static void place(ServerWorld world, MobEntity e, double x, double y, double z) {
        e.refreshPositionAndAngles(x, y, z, 180, 0);
        e.setBodyYaw(180);
        e.setHeadYaw(180);
        e.setAiDisabled(true);
        e.setPersistent();
        world.spawnEntity(e);
    }

    private static void look(ServerPlayerEntity sp, double x, double y, double z, float yaw, float pitch) {
        sp.getAbilities().flying = true;
        sp.sendAbilitiesUpdate();
        sp.networkHandler.requestTeleport(x, y, z, yaw, pitch);
    }

    private static void shot(MinecraftClient client, String name) {
        ScreenshotRecorder.saveScreenshot(client.runDirectory, name + ".png", client.getFramebuffer(), msg -> {
        });
    }
}

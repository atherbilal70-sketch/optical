package com.colossalsiege;

import com.colossalsiege.logic.GrappleLogic;
import com.colossalsiege.logic.ShifterLogic;
import com.colossalsiege.logic.SpeedTracker;
import com.colossalsiege.logic.WallBuilder;
import com.colossalsiege.network.ModNetworking;
import com.colossalsiege.registry.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ColossalSiege implements ModInitializer {
    public static final String MOD_ID = "colossalsiege";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ColossalSiegeConfig.load();
        ModComponents.register();
        com.colossalsiege.registry.ModSounds.register();
        ModArmorMaterials.register();
        ModEntities.register();
        ModBlocks.register();
        ModItems.register();
        ModItemGroup.register();
        ModAttachments.register();
        ModSpawns.register();
        ModNetworking.registerServer();

        GrappleLogic.registerEvents();
        ShifterLogic.registerEvents();

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            SpeedTracker.tick(server);
            GrappleLogic.tick(server);
            ShifterLogic.tick(server);
            WallBuilder.tick(server);
        });

        LOGGER.info("Colossal Siege loaded: the walls will not hold forever.");
    }
}

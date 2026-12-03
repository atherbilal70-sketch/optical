package com.colossalsiege.client;

import com.colossalsiege.ColossalSiege;
import com.colossalsiege.client.render.ColossusModel;
import com.colossalsiege.client.render.ColossusRenderer;
import com.colossalsiege.client.render.GrappleHookRenderer;
import com.colossalsiege.client.render.ThunderSpearRenderer;
import com.colossalsiege.entity.ShifterColossusEntity;
import com.colossalsiege.network.ActionPayload;
import com.colossalsiege.registry.ModEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class ColossalSiegeClient implements ClientModInitializer {
    public static final EntityModelLayer COLOSSUS_LAYER = new EntityModelLayer(ColossalSiege.id("colossus"), "main");
    private static final String CATEGORY = "key.categories.colossalsiege";

    public static KeyBinding hookKey;
    public static KeyBinding hookLeftKey;
    public static KeyBinding boostKey;
    public static KeyBinding transformKey;
    public static KeyBinding roarKey;

    @Override
    public void onInitializeClient() {
        EntityModelLayerRegistry.registerModelLayer(COLOSSUS_LAYER, ColossusModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.COLOSSUS, ColossusRenderer::new);
        EntityRendererRegistry.register(ModEntities.IRONHIDE_COLOSSUS, ColossusRenderer::new);
        EntityRendererRegistry.register(ModEntities.BEHEMOTH_COLOSSUS, ColossusRenderer::new);
        EntityRendererRegistry.register(ModEntities.SHIFTER_COLOSSUS, ColossusRenderer::new);
        EntityRendererRegistry.register(ModEntities.GRAPPLE_HOOK, GrappleHookRenderer::new);
        EntityRendererRegistry.register(ModEntities.THUNDER_SPEAR, ThunderSpearRenderer::new);
        EntityRendererRegistry.register(ModEntities.BOULDER, com.colossalsiege.client.render.BoulderRenderer::new);

        hookKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.colossalsiege.hook", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY));
        hookLeftKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.colossalsiege.hook_left", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_Z, CATEGORY));
        boostKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.colossalsiege.boost", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY));
        transformKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.colossalsiege.transform", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_B, CATEGORY));
        roarKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.colossalsiege.roar", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, CATEGORY));

        ClientTickEvents.END_CLIENT_TICK.register(GrappleClient::tick);
        ClientTickEvents.END_CLIENT_TICK.register(CameraShake::tick);
        net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer.register(new com.colossalsiege.client.render.HarnessArmorRenderer(), com.colossalsiege.registry.ModItems.GRAPPLE_HARNESS);
        HudRenderCallback.EVENT.register(SiegeHud::render);

        // While inside a colossus body, attacking throws a giant punch instead of a normal hit.
        ClientPreAttackCallback.EVENT.register((client, player, clickCount) -> {
            if (player.getVehicle() instanceof ShifterColossusEntity) {
                if (clickCount > 0) {
                    ClientPlayNetworking.send(new ActionPayload(ActionPayload.PUNCH));
                }
                return true;
            }
            return false;
        });
    }
}

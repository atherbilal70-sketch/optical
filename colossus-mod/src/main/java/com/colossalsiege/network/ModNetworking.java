package com.colossalsiege.network;

import com.colossalsiege.logic.GrappleLogic;
import com.colossalsiege.logic.ShifterLogic;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public final class ModNetworking {
    private ModNetworking() {}

    public static void registerServer() {
        PayloadTypeRegistry.playC2S().register(HookPayload.ID, HookPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ActionPayload.ID, ActionPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(HookPayload.ID, (payload, ctx) -> {
            if (payload.pressed()) {
                GrappleLogic.fireHook(ctx.player());
            } else {
                GrappleLogic.releaseHook(ctx.player());
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(ActionPayload.ID, (payload, ctx) -> {
            switch (payload.action()) {
                case ActionPayload.BOOST -> GrappleLogic.boost(ctx.player());
                case ActionPayload.TRANSFORM -> ShifterLogic.toggleTransform(ctx.player());
                case ActionPayload.PUNCH -> ShifterLogic.punch(ctx.player());
                case ActionPayload.ROAR -> ShifterLogic.roar(ctx.player());
                default -> {
                }
            }
        });
    }
}

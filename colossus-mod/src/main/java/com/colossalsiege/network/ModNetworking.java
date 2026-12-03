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
            int side = payload.side() == 0 ? 0 : 1;
            if (payload.pressed()) {
                GrappleLogic.fireHook(ctx.player(), side);
            } else {
                GrappleLogic.releaseHook(ctx.player(), side);
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(ActionPayload.ID, (payload, ctx) -> {
            switch (payload.action()) {
                case ActionPayload.BOOST -> GrappleLogic.boost(ctx.player());
                case ActionPayload.TRANSFORM -> ShifterLogic.toggleTransform(ctx.player());
                case ActionPayload.PUNCH -> ShifterLogic.punch(ctx.player());
                case ActionPayload.ROAR -> ShifterLogic.ability(ctx.player());
                case ActionPayload.BOOST_HOLD_START -> GrappleLogic.setBoostHeld(ctx.player(), true);
                case ActionPayload.BOOST_HOLD_STOP -> GrappleLogic.setBoostHeld(ctx.player(), false);
                default -> {
                }
            }
        });
    }
}

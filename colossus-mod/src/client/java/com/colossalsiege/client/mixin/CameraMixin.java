package com.colossalsiege.client.mixin;

import com.colossalsiege.entity.ShifterColossusEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Pulls the third-person camera far enough back to see the whole colossus body you are piloting. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @ModifyArg(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/Camera;clipToSpace(F)F"))
    private float colossalsiege$shifterCameraDistance(float distance) {
        Entity camera = MinecraftClient.getInstance().getCameraEntity();
        if (camera != null && camera.getVehicle() instanceof ShifterColossusEntity body) {
            return Math.max(distance, body.getHeight() * 1.1F);
        }
        return distance;
    }
}

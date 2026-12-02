package com.colossalsiege.client.mixin;

import com.colossalsiege.client.CameraShake;
import com.colossalsiege.entity.ShifterColossusEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    public abstract float getYaw();

    @Shadow
    public abstract float getPitch();

    /** Pulls the third-person camera far enough back to see the whole colossus body you are piloting. */
    @ModifyArg(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/Camera;clipToSpace(F)F"))
    private float colossalsiege$shifterCameraDistance(float distance) {
        Entity camera = MinecraftClient.getInstance().getCameraEntity();
        if (camera != null && camera.getVehicle() instanceof ShifterColossusEntity body) {
            return Math.max(distance, body.getHeight() * 1.1F);
        }
        return distance;
    }

    /** Footfall tremor from nearby colossi. */
    @Inject(method = "update", at = @At("TAIL"))
    private void colossalsiege$shake(BlockView area, Entity focused, boolean thirdPerson, boolean inverseView, float tickDelta, CallbackInfo ci) {
        float p = CameraShake.pitchOffset(tickDelta);
        float y = CameraShake.yawOffset(tickDelta);
        if (p != 0 || y != 0) {
            this.setRotation(this.getYaw() + y, this.getPitch() + p);
        }
    }
}

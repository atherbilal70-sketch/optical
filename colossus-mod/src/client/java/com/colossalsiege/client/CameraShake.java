package com.colossalsiege.client;

import com.colossalsiege.entity.AbstractColossusEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;

/** The ground trembles under nearby colossi: every heavy footfall jolts the camera. */
public final class CameraShake {
    private static float intensity;
    private static float time;

    private CameraShake() {}

    public static void tick(MinecraftClient client) {
        intensity *= 0.82F;
        time += 1.0F;
        if (client.player == null || client.world == null) {
            return;
        }
        for (var e : client.world.getEntities()) {
            if (e instanceof AbstractColossusEntity c && c.isAlive() && c.getSize() >= 7) {
                double dist = Math.max(4.0, c.distanceTo(client.player));
                float moving = Math.min(1.0F, c.limbAnimator.getSpeed() * 1.5F);
                // one jolt per footfall: the walk cycle crosses zero twice per stride
                float stride = Math.max(1.0F, c.getScale() * 0.45F);
                float phase = MathHelper.sin(c.limbAnimator.getPos() / stride * 0.6662F);
                float footfall = 1.0F - Math.min(1.0F, Math.abs(phase) * 6.0F);
                float hit = (float) (c.getSize() * moving * footfall * 9.0 / dist);
                intensity = Math.max(intensity, Math.min(2.5F, hit));
            }
        }
    }

    public static float pitchOffset(float tickDelta) {
        return intensity < 0.01F ? 0 : MathHelper.sin((time + tickDelta) * 2.7F) * intensity;
    }

    public static float yawOffset(float tickDelta) {
        return intensity < 0.01F ? 0 : MathHelper.sin((time + tickDelta) * 3.9F + 1.3F) * intensity * 0.5F;
    }
}

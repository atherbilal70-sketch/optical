package com.colossalsiege.client;

import com.colossalsiege.registry.ModSounds;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.sound.SoundCategory;

/** Rushing air that swells with flight speed while wearing the harness. */
public final class WindSound extends MovingSoundInstance {
    private static WindSound current;
    private final ClientPlayerEntity player;

    private WindSound(ClientPlayerEntity player) {
        super(ModSounds.WIND, SoundCategory.PLAYERS, net.minecraft.util.math.random.Random.create());
        this.player = player;
        this.repeat = true;
        this.repeatDelay = 0;
        this.volume = 0.0F;
        this.relative = true;
    }

    static void update(MinecraftClient client, ClientPlayerEntity player) {
        double speed = player.getVelocity().length();
        boolean flying = !player.isOnGround() && speed > 0.45 && com.colossalsiege.logic.GrappleLogic.isWearingHarness(player);
        if (flying && (current == null || current.isDone()) ) {
            current = new WindSound(player);
            client.getSoundManager().play(current);
        }
    }

    @Override
    public void tick() {
        if (this.player.isRemoved()) {
            this.setDone();
            return;
        }
        double speed = this.player.getVelocity().length();
        float target = this.player.isOnGround() ? 0.0F : (float) Math.min(1.0, Math.max(0.0, (speed - 0.3) / 1.6));
        this.volume += (target - this.volume) * 0.15F;
        this.pitch = 0.7F + (float) Math.min(0.8, speed * 0.3);
        if (this.volume < 0.01F && target == 0.0F) {
            this.setDone();
        }
    }
}

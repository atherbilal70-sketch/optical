package com.colossalsiege.registry;

import com.colossalsiege.ColossalSiege;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

@SuppressWarnings("UnstableApiUsage")
public final class ModAttachments {
    /** True once a player has taken the Colossus Serum and can transform. Survives death. */
    public static final AttachmentType<Boolean> SHIFTER = AttachmentRegistry.<Boolean>builder()
            .persistent(Codec.BOOL)
            .copyOnDeath()
            .buildAndRegister(ColossalSiege.id("shifter"));

    private ModAttachments() {}

    public static void register() {}
}

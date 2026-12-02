package com.colossalsiege.network;

import com.colossalsiege.ColossalSiege;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Client -> server: the hook key was pressed (fire) or released (detach). */
public record HookPayload(boolean pressed) implements CustomPayload {
    public static final Id<HookPayload> ID = new Id<>(ColossalSiege.id("hook"));
    public static final PacketCodec<RegistryByteBuf, HookPayload> CODEC = PacketCodec.tuple(PacketCodecs.BOOL, HookPayload::pressed, HookPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}

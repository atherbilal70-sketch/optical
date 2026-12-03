package com.colossalsiege.network;

import com.colossalsiege.ColossalSiege;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Client -> server: a hook key was pressed (fire) or released (detach). side 0 = left launcher, 1 = right. */
public record HookPayload(int side, boolean pressed) implements CustomPayload {
    public static final Id<HookPayload> ID = new Id<>(ColossalSiege.id("hook"));
    public static final PacketCodec<RegistryByteBuf, HookPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, HookPayload::side, PacketCodecs.BOOL, HookPayload::pressed, HookPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}

package com.colossalsiege.network;

import com.colossalsiege.ColossalSiege;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Client -> server: a one-shot action. */
public record ActionPayload(int action) implements CustomPayload {
    public static final int BOOST = 0;
    public static final int TRANSFORM = 1;
    public static final int PUNCH = 2;
    public static final int ROAR = 3;
    public static final int BOOST_HOLD_START = 4;
    public static final int BOOST_HOLD_STOP = 5;

    public static final Id<ActionPayload> ID = new Id<>(ColossalSiege.id("action"));
    public static final PacketCodec<RegistryByteBuf, ActionPayload> CODEC = PacketCodec.tuple(PacketCodecs.VAR_INT, ActionPayload::action, ActionPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}

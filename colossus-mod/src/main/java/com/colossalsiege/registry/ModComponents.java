package com.colossalsiege.registry;

import com.colossalsiege.ColossalSiege;
import net.minecraft.component.ComponentType;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.dynamic.Codecs;

public final class ModComponents {
    /** Remaining gas stored inside a Grapple Harness. */
    public static final ComponentType<Integer> GAS = Registry.register(
            Registries.DATA_COMPONENT_TYPE,
            ColossalSiege.id("gas"),
            ComponentType.<Integer>builder().codec(Codecs.NONNEGATIVE_INT).packetCodec(PacketCodecs.VAR_INT).build());

    /** Which shifter form a serum carries; -1 means a random one is inherited when drunk. */
    public static final ComponentType<Integer> SERUM_FORM = Registry.register(
            Registries.DATA_COMPONENT_TYPE,
            ColossalSiege.id("serum_form"),
            ComponentType.<Integer>builder().codec(com.mojang.serialization.Codec.INT).packetCodec(PacketCodecs.VAR_INT).build());

    private ModComponents() {}

    public static void register() {}
}

package com.colossalsiege.registry;

import com.colossalsiege.ColossalSiege;
import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.world.World;

public final class ModDamageTypes {
    public static final RegistryKey<DamageType> DEVOURED = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, ColossalSiege.id("devoured"));
    public static final RegistryKey<DamageType> STEAM = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, ColossalSiege.id("steam"));

    public static DamageSource of(World world, RegistryKey<DamageType> key, Entity attacker) {
        return new DamageSource(world.getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(key), attacker);
    }

    private ModDamageTypes() {}
}

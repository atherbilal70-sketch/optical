package com.colossalsiege.registry;

import com.colossalsiege.ColossalSiege;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;

/** Custom synthesized sounds (see tools/sound_gen.py). */
public final class ModSounds {
    public static final SoundEvent GAS_BURST = register("gas_burst");
    public static final SoundEvent HOOK_FIRE = register("hook_fire");
    public static final SoundEvent HOOK_ANCHOR = register("hook_anchor");
    public static final SoundEvent COLOSSUS_STEP = register("colossus_step");
    public static final SoundEvent NAPE_SLASH = register("nape_slash");
    public static final SoundEvent COLOSSUS_GROAN = register("colossus_groan");
    public static final SoundEvent STEAM_BURST = register("steam_burst");
    public static final SoundEvent WIND = register("wind");

    private static SoundEvent register(String name) {
        return Registry.register(Registries.SOUND_EVENT, ColossalSiege.id(name), SoundEvent.of(ColossalSiege.id(name)));
    }

    private ModSounds() {}

    public static void register() {}
}

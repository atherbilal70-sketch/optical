package com.colossalsiege.entity;

import net.minecraft.util.math.MathHelper;

/**
 * The different colossus bodies a shifter can inherit. Each serum carries one of them; the form decides the
 * body's size and strength and what the ability key (G) does.
 */
public enum ShifterForm {
    /** Balanced fighter. Ability: a war roar that staggers people and draws every colossus to it. */
    VANGUARD("vanguard", 15.0F, 300.0, 0.32, 24.0, 1.0F),
    /** Heavily built. Takes far less damage. Ability: harden its whole skin, nape included, for a while. */
    BULWARK("bulwark", 15.0F, 450.0, 0.27, 26.0, 1.0F),
    /** A towering 32-block body (the largest the game allows) that tires fast. Ability: a blast of scalding steam around it. */
    CINDER("cinder", 32.0F, 900.0, 0.22, 45.0, 0.5F),
    /** Long-armed. Ability: hurls a boulder wherever its pilot looks. */
    HURLER("hurler", 17.0F, 320.0, 0.30, 22.0, 1.0F),
    /** Small, fast and vicious. Ability: pounce and bite whatever it lands on. */
    FANG("fang", 7.0F, 200.0, 0.42, 20.0, 1.3F);

    public final String id;
    public final float size;
    public final double health;
    public final double speed;
    public final double damage;
    public final float staminaFactor;

    ShifterForm(String id, float size, double health, double speed, double damage, float staminaFactor) {
        this.id = id;
        this.size = size;
        this.health = health;
        this.speed = speed;
        this.damage = damage;
        this.staminaFactor = staminaFactor;
    }

    public static ShifterForm byIndex(int i) {
        ShifterForm[] all = values();
        return all[MathHelper.clamp(i, 0, all.length - 1)];
    }

    public String translationKey() {
        return "shifter_form.colossalsiege." + this.id;
    }
}

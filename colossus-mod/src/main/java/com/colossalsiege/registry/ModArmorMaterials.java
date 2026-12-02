package com.colossalsiege.registry;

import com.colossalsiege.ColossalSiege;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ArmorMaterial;
import net.minecraft.item.Items;
import net.minecraft.recipe.Ingredient;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundEvents;

import java.util.EnumMap;
import java.util.List;

public final class ModArmorMaterials {
    public static final RegistryEntry<ArmorMaterial> GRAPPLE_HARNESS = Registry.registerReference(
            Registries.ARMOR_MATERIAL,
            ColossalSiege.id("grapple_harness"),
            new ArmorMaterial(
                    make(),
                    12,
                    SoundEvents.ITEM_ARMOR_EQUIP_LEATHER,
                    () -> Ingredient.ofItems(Items.LEATHER),
                    List.of(new ArmorMaterial.Layer(ColossalSiege.id("grapple_harness"))),
                    0.0F,
                    0.0F));

    private static EnumMap<ArmorItem.Type, Integer> make() {
        EnumMap<ArmorItem.Type, Integer> map = new EnumMap<>(ArmorItem.Type.class);
        map.put(ArmorItem.Type.BOOTS, 1);
        map.put(ArmorItem.Type.LEGGINGS, 2);
        map.put(ArmorItem.Type.CHESTPLATE, 3);
        map.put(ArmorItem.Type.HELMET, 1);
        map.put(ArmorItem.Type.BODY, 3);
        return map;
    }

    private ModArmorMaterials() {}

    public static void register() {}
}

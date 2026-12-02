package com.colossalsiege.registry;

import com.colossalsiege.ColossalSiege;
import com.colossalsiege.item.*;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Rarity;

public final class ModItems {
    public static final Item GRAPPLE_HARNESS = register("grapple_harness", new GrappleHarnessItem(new Item.Settings()));
    public static final Item SERRATED_BLADE = register("serrated_blade", new SerratedBladeItem(new Item.Settings()));
    public static final Item GAS_CANISTER = register("gas_canister", new GasCanisterItem(new Item.Settings().maxCount(16)));
    public static final Item THUNDER_SPEAR = register("thunder_spear", new ThunderSpearItem(new Item.Settings().maxCount(4)));
    public static final Item COLOSSUS_ESSENCE = register("colossus_essence", new Item(new Item.Settings().rarity(Rarity.UNCOMMON)));
    public static final Item COLOSSUS_SERUM = register("colossus_serum", new ColossusSerumItem(new Item.Settings().maxCount(1).rarity(Rarity.EPIC)));
    public static final Item BASTION_WALL_KIT = register("bastion_wall_kit", new BastionWallKitItem(new Item.Settings().maxCount(1).rarity(Rarity.RARE)));
    public static final Item SUPPLY_CRATE = register("supply_crate", new BlockItem(ModBlocks.SUPPLY_CRATE, new Item.Settings()));

    public static final Item COLOSSUS_SPAWN_EGG = register("colossus_spawn_egg",
            new SpawnEggItem(ModEntities.COLOSSUS, 0xD9A383, 0x7A3E2B, new Item.Settings()));
    public static final Item IRONHIDE_COLOSSUS_SPAWN_EGG = register("ironhide_colossus_spawn_egg",
            new SpawnEggItem(ModEntities.IRONHIDE_COLOSSUS, 0xCFCFC4, 0x5B6672, new Item.Settings()));
    public static final Item BEHEMOTH_COLOSSUS_SPAWN_EGG = register("behemoth_colossus_spawn_egg",
            new SpawnEggItem(ModEntities.BEHEMOTH_COLOSSUS, 0x9B2B22, 0x3A0E0B, new Item.Settings()));

    private static Item register(String name, Item item) {
        return Registry.register(Registries.ITEM, ColossalSiege.id(name), item);
    }

    private ModItems() {}

    public static void register() {}
}

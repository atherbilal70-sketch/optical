package com.colossalsiege.registry;

import com.colossalsiege.ColossalSiege;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;

public final class ModItemGroup {
    public static final ItemGroup GROUP = Registry.register(Registries.ITEM_GROUP, ColossalSiege.id("main"),
            FabricItemGroup.builder()
                    .icon(() -> new ItemStack(ModItems.SERRATED_BLADE))
                    .displayName(Text.translatable("itemGroup.colossalsiege.main"))
                    .entries((ctx, entries) -> {
                        entries.add(ModItems.GRAPPLE_HARNESS);
                        entries.add(ModItems.SERRATED_BLADE);
                        entries.add(ModItems.GAS_CANISTER);
                        entries.add(ModItems.THUNDER_SPEAR);
                        entries.add(ModItems.SUPPLY_CRATE);
                        entries.add(ModItems.BASTION_WALL_KIT);
                        entries.add(ModItems.COLOSSUS_ESSENCE);
                        entries.add(ModItems.COLOSSUS_SERUM);
                        for (com.colossalsiege.entity.ShifterForm form : com.colossalsiege.entity.ShifterForm.values()) {
                            entries.add(com.colossalsiege.item.ColossusSerumItem.withForm(form));
                        }
                        entries.add(ModItems.COLOSSUS_SPAWN_EGG);
                        entries.add(ModItems.IRONHIDE_COLOSSUS_SPAWN_EGG);
                        entries.add(ModItems.BEHEMOTH_COLOSSUS_SPAWN_EGG);
                    })
                    .build());

    private ModItemGroup() {}

    public static void register() {}
}

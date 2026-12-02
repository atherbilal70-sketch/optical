package com.colossalsiege.registry;

import com.colossalsiege.ColossalSiege;
import com.colossalsiege.block.SupplyCrateBlock;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;

public final class ModBlocks {
    public static final Block SUPPLY_CRATE = Registry.register(Registries.BLOCK, ColossalSiege.id("supply_crate"),
            new SupplyCrateBlock(AbstractBlock.Settings.create().mapColor(MapColor.OAK_TAN).strength(2.5F, 6.0F).sounds(BlockSoundGroup.WOOD)));

    private ModBlocks() {}

    public static void register() {}
}

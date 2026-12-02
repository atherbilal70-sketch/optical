package com.colossalsiege.item;

import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SwordItem;
import net.minecraft.item.ToolMaterials;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

/** Light, brittle blades made for one thing: carving the nape out of a colossus. */
public class SerratedBladeItem extends SwordItem {
    public SerratedBladeItem(Settings settings) {
        super(ToolMaterials.IRON, settings.maxDamage(160).attributeModifiers(SwordItem.createAttributeModifiers(ToolMaterials.IRON, 4, -2.0F)));
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("tooltip.colossalsiege.blade.1").formatted(Formatting.GOLD));
        tooltip.add(Text.translatable("tooltip.colossalsiege.blade.2").formatted(Formatting.GRAY));
    }
}

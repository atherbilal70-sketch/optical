package com.colossalsiege.item;

import com.colossalsiege.registry.ModArmorMaterials;
import com.colossalsiege.registry.ModComponents;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;

import java.util.List;

/** Worn in the chest slot. Holds the gas that powers the grapple lines and the boost jets. */
public class GrappleHarnessItem extends ArmorItem {
    public static final int MAX_GAS = 1200;

    public GrappleHarnessItem(Settings settings) {
        super(ModArmorMaterials.GRAPPLE_HARNESS, Type.CHESTPLATE, settings.maxCount(1).component(ModComponents.GAS, MAX_GAS));
    }

    public static int getGas(ItemStack stack) {
        Integer gas = stack.get(ModComponents.GAS);
        return gas == null ? 0 : gas;
    }

    public static void setGas(ItemStack stack, int gas) {
        stack.set(ModComponents.GAS, MathHelper.clamp(gas, 0, MAX_GAS));
    }

    @Override
    public boolean isItemBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getItemBarStep(ItemStack stack) {
        return Math.round(13.0F * getGas(stack) / MAX_GAS);
    }

    @Override
    public int getItemBarColor(ItemStack stack) {
        return 0x6FD3FF;
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("tooltip.colossalsiege.gas", getGas(stack) * 100 / MAX_GAS).formatted(Formatting.AQUA));
        tooltip.add(Text.translatable("tooltip.colossalsiege.harness.1", Text.keybind("key.colossalsiege.hook")).formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("tooltip.colossalsiege.harness.2", Text.keybind("key.colossalsiege.boost")).formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("tooltip.colossalsiege.harness.3").formatted(Formatting.GRAY));
    }
}

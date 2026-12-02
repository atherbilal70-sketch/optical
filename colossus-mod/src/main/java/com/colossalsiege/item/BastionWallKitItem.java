package com.colossalsiege.item;

import com.colossalsiege.logic.WallBuilder;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;

import java.util.List;

/** Raises a ring of stone ramparts around the block you use it on. */
public class BastionWallKitItem extends Item {
    public BastionWallKitItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        if (context.getPlayer() == null) {
            return ActionResult.PASS;
        }
        if (context.getWorld() instanceof ServerWorld world) {
            WallBuilder.start(world, context.getBlockPos().up(), context.getPlayer());
            context.getStack().decrementUnlessCreative(1, context.getPlayer());
        }
        return ActionResult.success(context.getWorld().isClient);
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("tooltip.colossalsiege.wall.1", WallBuilder.RADIUS * 2, WallBuilder.HEIGHT).formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("tooltip.colossalsiege.wall.2").formatted(Formatting.RED));
    }
}

package com.colossalsiege.item;

import com.colossalsiege.logic.GrappleLogic;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

import java.util.List;

/** Refills half of the gas in the harness you are wearing. */
public class GasCanisterItem extends Item {
    public static final int REFILL = GrappleHarnessItem.MAX_GAS / 2;

    public GasCanisterItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        ItemStack harness = GrappleLogic.getHarness(user);
        if (harness.isEmpty()) {
            if (!world.isClient) {
                user.sendMessage(Text.translatable("message.colossalsiege.no_harness").formatted(Formatting.RED), true);
            }
            return TypedActionResult.fail(stack);
        }
        if (GrappleHarnessItem.getGas(harness) >= GrappleHarnessItem.MAX_GAS) {
            return TypedActionResult.fail(stack);
        }
        if (!world.isClient) {
            GrappleHarnessItem.setGas(harness, GrappleHarnessItem.getGas(harness) + REFILL);
            world.playSound(null, user.getBlockPos(), SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.PLAYERS, 0.8F, 1.8F);
            stack.decrementUnlessCreative(1, user);
            user.getItemCooldownManager().set(this, 10);
        }
        return TypedActionResult.success(stack, world.isClient);
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("tooltip.colossalsiege.canister").formatted(Formatting.GRAY));
    }
}

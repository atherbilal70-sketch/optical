package com.colossalsiege.block;

import com.colossalsiege.item.GrappleHarnessItem;
import com.colossalsiege.logic.GrappleLogic;
import com.colossalsiege.registry.ModItems;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** A resupply point: refills harness gas and re-sharpens every blade in your inventory. */
public class SupplyCrateBlock extends Block {
    public SupplyCrateBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient) {
            return ActionResult.SUCCESS;
        }
        int repaired = 0;
        for (int i = 0; i < player.getInventory().size(); i++) {
            ItemStack stack = player.getInventory().getStack(i);
            if (stack.isOf(ModItems.SERRATED_BLADE) && stack.isDamaged()) {
                stack.setDamage(0);
                repaired++;
            }
        }
        ItemStack harness = GrappleLogic.getHarness(player);
        boolean refilled = false;
        if (!harness.isEmpty() && GrappleHarnessItem.getGas(harness) < GrappleHarnessItem.MAX_GAS) {
            GrappleHarnessItem.setGas(harness, GrappleHarnessItem.MAX_GAS);
            refilled = true;
        }
        if (refilled || repaired > 0) {
            world.playSound(null, pos, SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.BLOCKS, 0.8F, 1.6F);
            world.playSound(null, pos, SoundEvents.BLOCK_GRINDSTONE_USE, SoundCategory.BLOCKS, 0.8F, 1.2F);
            player.sendMessage(Text.translatable("message.colossalsiege.resupplied", repaired).formatted(Formatting.AQUA), true);
        } else {
            player.sendMessage(Text.translatable("message.colossalsiege.nothing_to_resupply").formatted(Formatting.GRAY), true);
        }
        return ActionResult.CONSUME;
    }
}

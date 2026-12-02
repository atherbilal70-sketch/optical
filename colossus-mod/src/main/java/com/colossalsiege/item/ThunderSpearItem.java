package com.colossalsiege.item;

import com.colossalsiege.entity.ThunderSpearEntity;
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

public class ThunderSpearItem extends Item {
    public ThunderSpearItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (!world.isClient) {
            ThunderSpearEntity spear = new ThunderSpearEntity(world, user, stack.copyWithCount(1));
            spear.setVelocity(user, user.getPitch(), user.getYaw(), 0.0F, 3.0F, 0.5F);
            world.spawnEntity(spear);
            world.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.ITEM_CROSSBOW_SHOOT, SoundCategory.PLAYERS, 1.0F, 0.6F);
            world.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, SoundCategory.PLAYERS, 1.0F, 0.8F);
        }
        user.getItemCooldownManager().set(this, 20);
        stack.decrementUnlessCreative(1, user);
        return TypedActionResult.success(stack, world.isClient);
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("tooltip.colossalsiege.spear.1").formatted(Formatting.GOLD));
        tooltip.add(Text.translatable("tooltip.colossalsiege.spear.2").formatted(Formatting.RED));
    }
}

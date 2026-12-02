package com.colossalsiege.item;

import com.colossalsiege.registry.ModAttachments;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsage;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.world.World;

import java.util.List;

/** Drinking it grants the power to transform into a colossus. */
@SuppressWarnings("UnstableApiUsage")
public class ColossusSerumItem extends Item {
    public ColossusSerumItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        return ItemUsage.consumeHeldItem(world, user, hand);
    }

    @Override
    public UseAction getUseAction(ItemStack stack) {
        return UseAction.DRINK;
    }

    @Override
    public int getMaxUseTime(ItemStack stack, LivingEntity user) {
        return 40;
    }

    @Override
    public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
        if (!world.isClient && user instanceof PlayerEntity player) {
            if (Boolean.TRUE.equals(player.getAttached(ModAttachments.SHIFTER))) {
                player.sendMessage(Text.translatable("message.colossalsiege.already_shifter").formatted(Formatting.GRAY), false);
            } else {
                player.setAttached(ModAttachments.SHIFTER, true);
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 200, 0));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 1200, 1));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 400, 1));
                world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.PLAYERS, 0.6F, 1.4F);
                player.sendMessage(Text.translatable("message.colossalsiege.became_shifter", Text.keybind("key.colossalsiege.transform"))
                        .formatted(Formatting.GOLD), false);
            }
            if (!player.isCreative()) {
                stack.decrement(1);
                if (stack.isEmpty()) {
                    return new ItemStack(Items.GLASS_BOTTLE);
                }
                player.getInventory().insertStack(new ItemStack(Items.GLASS_BOTTLE));
            }
        }
        return stack;
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("tooltip.colossalsiege.serum.1").formatted(Formatting.DARK_PURPLE));
        tooltip.add(Text.translatable("tooltip.colossalsiege.serum.2", Text.keybind("key.colossalsiege.transform")).formatted(Formatting.GRAY));
    }
}

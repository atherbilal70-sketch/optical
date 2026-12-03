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

    public static ItemStack withForm(com.colossalsiege.entity.ShifterForm form) {
        ItemStack stack = new ItemStack(com.colossalsiege.registry.ModItems.COLOSSUS_SERUM);
        stack.set(com.colossalsiege.registry.ModComponents.SERUM_FORM, form.ordinal());
        return stack;
    }

    private static int formOf(ItemStack stack) {
        Integer f = stack.get(com.colossalsiege.registry.ModComponents.SERUM_FORM);
        return f == null ? -1 : f;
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
            int carried = formOf(stack);
            boolean already = Boolean.TRUE.equals(player.getAttached(ModAttachments.SHIFTER));
            if (already && (carried < 0 || player.getVehicle() instanceof com.colossalsiege.entity.ShifterColossusEntity)) {
                player.sendMessage(Text.translatable("message.colossalsiege.already_shifter").formatted(Formatting.GRAY), false);
            } else {
                com.colossalsiege.entity.ShifterForm form = carried >= 0
                        ? com.colossalsiege.entity.ShifterForm.byIndex(carried)
                        : com.colossalsiege.entity.ShifterForm.values()[world.random.nextInt(com.colossalsiege.entity.ShifterForm.values().length)];
                player.setAttached(ModAttachments.SHIFTER, true);
                player.setAttached(ModAttachments.SHIFTER_FORM, form.ordinal());
                player.sendMessage(Text.translatable("message.colossalsiege.inherited_form", Text.translatable(form.translationKey()))
                        .formatted(Formatting.LIGHT_PURPLE), false);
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
        int form = formOf(stack);
        tooltip.add(Text.translatable("tooltip.colossalsiege.serum.form",
                form < 0 ? Text.translatable("shifter_form.colossalsiege.random") : Text.translatable(com.colossalsiege.entity.ShifterForm.byIndex(form).translationKey()))
                .formatted(Formatting.LIGHT_PURPLE));
        if (form >= 0) {
            tooltip.add(Text.translatable(com.colossalsiege.entity.ShifterForm.byIndex(form).translationKey() + ".desc").formatted(Formatting.GRAY));
        }
        tooltip.add(Text.translatable("tooltip.colossalsiege.serum.2", Text.keybind("key.colossalsiege.transform")).formatted(Formatting.GRAY));
    }
}

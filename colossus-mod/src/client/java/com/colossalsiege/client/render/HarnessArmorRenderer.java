package com.colossalsiege.client.render;

import com.colossalsiege.ColossalSiege;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;

/** Draws the grapple harness as real 3D gear instead of a flat armour layer. */
public class HarnessArmorRenderer implements ArmorRenderer {
    private static final Identifier TEXTURE = ColossalSiege.id("textures/entity/harness_3d.png");
    private HarnessModel model;

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, ItemStack stack, LivingEntity entity,
                       EquipmentSlot slot, int light, BipedEntityModel<LivingEntity> contextModel) {
        if (slot != EquipmentSlot.CHEST) {
            return;
        }
        if (this.model == null) {
            this.model = new HarnessModel(HarnessModel.getTexturedModelData().createModel());
        }
        this.model.follow(contextModel);
        ArmorRenderer.renderPart(matrices, vertexConsumers, light, stack, this.model, TEXTURE);
    }
}

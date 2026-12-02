package com.colossalsiege.client.render;

import com.colossalsiege.ColossalSiege;
import com.colossalsiege.entity.ThunderSpearEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.ProjectileEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

public class ThunderSpearRenderer extends ProjectileEntityRenderer<ThunderSpearEntity> {
    private static final Identifier TEXTURE = ColossalSiege.id("textures/entity/thunder_spear.png");

    public ThunderSpearRenderer(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(ThunderSpearEntity entity, float yaw, float tickDelta, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light) {
        matrices.push();
        matrices.scale(1.6F, 1.6F, 1.6F);
        super.render(entity, yaw, tickDelta, matrices, vertexConsumers, light);
        matrices.pop();
    }

    @Override
    public Identifier getTexture(ThunderSpearEntity entity) {
        return TEXTURE;
    }
}

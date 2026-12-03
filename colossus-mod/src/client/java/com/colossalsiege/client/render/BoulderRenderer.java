package com.colossalsiege.client.render;

import com.colossalsiege.entity.BoulderEntity;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

/** A tumbling lump of rock: three overlapping blocks of stone turned against each other. */
public class BoulderRenderer extends EntityRenderer<BoulderEntity> {
    private static final BlockState[] PIECES = {
            Blocks.COBBLESTONE.getDefaultState(), Blocks.STONE.getDefaultState(), Blocks.ANDESITE.getDefaultState()
    };
    private final BlockRenderManager blocks;

    public BoulderRenderer(EntityRendererFactory.Context ctx) {
        super(ctx);
        this.blocks = ctx.getBlockRenderManager();
        this.shadowRadius = 0.8F;
    }

    @Override
    public void render(BoulderEntity entity, float yaw, float tickDelta, MatrixStack matrices, VertexConsumerProvider consumers, int light) {
        float spin = (entity.age + tickDelta) * 14.0F;
        matrices.push();
        matrices.translate(0, 0.8, 0);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(spin));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(spin * 0.6F));
        for (int i = 0; i < PIECES.length; i++) {
            matrices.push();
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * 37.0F));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(i * 29.0F));
            float s = 1.6F - i * 0.2F;
            matrices.scale(s, s, s);
            matrices.translate(-0.5, -0.5, -0.5);
            this.blocks.renderBlockAsEntity(PIECES[i], matrices, consumers, light, OverlayTexture.DEFAULT_UV);
            matrices.pop();
        }
        matrices.pop();
        super.render(entity, yaw, tickDelta, matrices, consumers, light);
    }

    @Override
    public Identifier getTexture(BoulderEntity entity) {
        return SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE;
    }
}

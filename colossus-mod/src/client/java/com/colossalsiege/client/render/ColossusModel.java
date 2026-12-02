package com.colossalsiege.client.render;

import com.colossalsiege.entity.AbstractColossusEntity;
import com.colossalsiege.entity.ColossusEntity;
import net.minecraft.client.model.*;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModelPartNames;
import net.minecraft.util.math.MathHelper;

/**
 * A lanky humanoid with an oversized head and a hinged jaw. 34 px tall at scale 1 (about 2 blocks);
 * the scale attribute blows it up to full colossus size.
 */
public class ColossusModel extends BipedEntityModel<AbstractColossusEntity> {
    private final ModelPart jaw;

    public ColossusModel(ModelPart root) {
        super(root);
        this.jaw = this.head.getChild("jaw");
    }

    public static TexturedModelData getTexturedModelData() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();

        ModelPartData head = root.addChild(EntityModelPartNames.HEAD,
                ModelPartBuilder.create().uv(0, 0).cuboid(-5.0F, -10.0F, -4.5F, 10.0F, 8.0F, 9.0F),
                ModelTransform.pivot(0.0F, 0.0F, 0.0F));
        head.addChild("jaw",
                ModelPartBuilder.create().uv(40, 0).cuboid(-4.0F, 0.0F, -5.6F, 8.0F, 2.0F, 6.0F),
                ModelTransform.pivot(0.0F, -2.0F, 1.0F));
        root.addChild(EntityModelPartNames.HAT, ModelPartBuilder.create(), ModelTransform.pivot(0.0F, 0.0F, 0.0F));

        root.addChild(EntityModelPartNames.BODY,
                ModelPartBuilder.create().uv(0, 18).cuboid(-4.5F, 0.0F, -2.5F, 9.0F, 12.0F, 5.0F),
                ModelTransform.pivot(0.0F, 0.0F, 0.0F));
        root.addChild(EntityModelPartNames.RIGHT_ARM,
                ModelPartBuilder.create().uv(32, 18).cuboid(-3.0F, -2.0F, -2.0F, 4.0F, 14.0F, 4.0F),
                ModelTransform.pivot(-5.5F, 2.0F, 0.0F));
        root.addChild(EntityModelPartNames.LEFT_ARM,
                ModelPartBuilder.create().uv(48, 18).cuboid(-1.0F, -2.0F, -2.0F, 4.0F, 14.0F, 4.0F),
                ModelTransform.pivot(5.5F, 2.0F, 0.0F));
        root.addChild(EntityModelPartNames.RIGHT_LEG,
                ModelPartBuilder.create().uv(64, 18).cuboid(-2.0F, 0.0F, -2.5F, 4.0F, 12.0F, 5.0F),
                ModelTransform.pivot(-2.25F, 12.0F, 0.0F));
        root.addChild(EntityModelPartNames.LEFT_LEG,
                ModelPartBuilder.create().uv(84, 18).cuboid(-2.0F, 0.0F, -2.5F, 4.0F, 12.0F, 5.0F),
                ModelTransform.pivot(2.25F, 12.0F, 0.0F));
        return TexturedModelData.of(data, 128, 64);
    }

    @Override
    public void setAngles(AbstractColossusEntity entity, float limbAngle, float limbDistance, float animationProgress, float headYaw, float headPitch) {
        // Giants take slow, heavy strides: stretch the walk cycle with size.
        float stride = Math.max(1.0F, entity.getScale() * 0.45F);
        super.setAngles(entity, limbAngle / stride, limbDistance, animationProgress, headYaw, headPitch);

        // Arms dangle forward, slightly apart.
        this.rightArm.roll += 0.08F;
        this.leftArm.roll -= 0.08F;

        float jawOpen = 0.05F + MathHelper.sin(animationProgress * 0.05F) * 0.04F;
        if (entity.getGrabbedId() != -1) {
            float t = entity.clientGrabTicks;
            this.rightArm.pitch = -1.6F + MathHelper.sin(t * 0.15F) * 0.08F;
            this.rightArm.yaw = -0.35F;
            this.rightArm.roll = 0.0F;
            this.head.pitch = 0.25F;
            jawOpen = t > 35 ? 0.6F + MathHelper.sin(t * 0.6F) * 0.25F : 0.25F;
        } else if (this.handSwingProgress > 0) {
            jawOpen = 0.45F;
        }
        this.jaw.pitch = jawOpen;

        if (entity instanceof ColossusEntity c && c.isErratic()) {
            this.head.roll = MathHelper.sin(animationProgress * 0.9F) * 0.25F + MathHelper.sin(animationProgress * 0.23F) * 0.3F;
            this.rightArm.pitch += MathHelper.sin(animationProgress * 0.7F) * 0.4F;
            this.leftArm.pitch -= MathHelper.sin(animationProgress * 0.6F) * 0.4F;
        }
    }
}

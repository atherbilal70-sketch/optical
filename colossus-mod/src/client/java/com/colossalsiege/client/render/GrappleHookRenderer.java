package com.colossalsiege.client.render;

import com.colossalsiege.entity.GrappleHookEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** Draws the steel hook and the cable back to its owner's hip. */
public class GrappleHookRenderer extends EntityRenderer<GrappleHookEntity> {
    private static final ItemStack HOOK = new ItemStack(Items.TRIPWIRE_HOOK);
    private final ItemRenderer itemRenderer;

    public GrappleHookRenderer(EntityRendererFactory.Context ctx) {
        super(ctx);
        this.itemRenderer = ctx.getItemRenderer();
    }

    @Override
    public boolean shouldRender(GrappleHookEntity entity, Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    public void render(GrappleHookEntity entity, float yaw, float tickDelta, MatrixStack matrices, VertexConsumerProvider consumers, int light) {
        matrices.push();
        matrices.multiply(this.dispatcher.getRotation());
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F));
        this.itemRenderer.renderItem(HOOK, ModelTransformationMode.GROUND, light, OverlayTexture.DEFAULT_UV, matrices, consumers, entity.getWorld(), entity.getId());
        matrices.pop();

        PlayerEntity owner = entity.getOwnerPlayer();
        if (owner == null) {
            return;
        }
        Vec3d hand = this.getCableStart(owner, tickDelta);
        Vec3d hook = entity.getLerpedPos(tickDelta);
        float dx = (float) (hand.x - hook.x);
        float dy = (float) (hand.y - hook.y);
        float dz = (float) (hand.z - hook.z);
        float len = MathHelper.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1.0E-4F) {
            return;
        }
        // A thin steel cable drawn as two crossed ribbons so it reads from every angle.
        VertexConsumer vc = consumers.getBuffer(RenderLayer.getLeash());
        Matrix4f m = matrices.peek().getPositionMatrix();
        float w = 0.045F;
        float hx = -dz, hz = dx;
        float hl = MathHelper.sqrt(hx * hx + hz * hz);
        if (hl < 1.0E-4F) {
            hx = 1.0F;
            hz = 0.0F;
            hl = 1.0F;
        }
        strip(vc, m, dx, dy, dz, hx / hl * w, 0.0F, hz / hl * w, light);
        strip(vc, m, dx, dy, dz, 0.0F, w, 0.0F, light);
    }

    private static void strip(VertexConsumer vc, Matrix4f m, float dx, float dy, float dz, float ox, float oy, float oz, int light) {
        int segments = 16;
        for (int i = 0; i <= segments; i++) {
            float t = i / (float) segments;
            float x = dx * t, y = dy * t, z = dz * t;
            int c = i % 2 == 0 ? 52 : 92;
            if (i == 0) {
                vc.vertex(m, x - ox, y - oy, z - oz).color(c, c, c + 8, 255).light(light);
            }
            vc.vertex(m, x - ox, y - oy, z - oz).color(c, c, c + 8, 255).light(light);
            vc.vertex(m, x + ox, y + oy, z + oz).color(c, c, c + 8, 255).light(light);
            if (i == segments) {
                vc.vertex(m, x + ox, y + oy, z + oz).color(c, c, c + 8, 255).light(light);
            }
        }
    }

    private Vec3d getCableStart(PlayerEntity player, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        int side = player.getMainArm() == Arm.RIGHT ? 1 : -1;
        if (this.dispatcher.gameOptions.getPerspective().isFirstPerson() && player == client.player) {
            double m = 960.0 / this.dispatcher.gameOptions.getFov().getValue().intValue();
            Vec3d v = this.dispatcher.camera.getProjection().getPosition(side * 0.4F, -0.6F).multiply(m);
            return player.getCameraPosVec(tickDelta).add(v);
        }
        float bodyYaw = MathHelper.lerp(tickDelta, player.prevBodyYaw, player.bodyYaw) * MathHelper.RADIANS_PER_DEGREE;
        double sin = MathHelper.sin(bodyYaw);
        double cos = MathHelper.cos(bodyYaw);
        double sideOff = side * 0.3;
        return player.getLerpedPos(tickDelta).add(-cos * sideOff, 0.85, -sin * sideOff);
    }

    @Override
    public Identifier getTexture(GrappleHookEntity entity) {
        return Identifier.ofVanilla("textures/item/tripwire_hook.png");
    }
}

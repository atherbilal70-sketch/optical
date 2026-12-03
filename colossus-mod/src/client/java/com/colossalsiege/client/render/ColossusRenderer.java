package com.colossalsiege.client.render;

import com.colossalsiege.ColossalSiege;
import com.colossalsiege.client.ColossalSiegeClient;
import com.colossalsiege.entity.*;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

public class ColossusRenderer extends MobEntityRenderer<AbstractColossusEntity, ColossusModel> {
    private static final Identifier[] COMMON = {
            tex("colossus_0"), tex("colossus_1"), tex("colossus_2"), tex("colossus_3")
    };
    private static final Identifier ERRATIC = tex("colossus_erratic");
    private static final Identifier IRONHIDE = tex("ironhide");
    private static final Identifier IRONHIDE_BROKEN = tex("ironhide_broken");
    private static final Identifier BEHEMOTH = tex("behemoth");
    private static final Identifier SHIFTER = tex("shifter");
    private static final Identifier HARDENED = tex("shifter_hardened");
    private static final Identifier[] FORMS = {
            SHIFTER, tex("shifter_bulwark"), tex("shifter_cinder"), tex("shifter_hurler"), tex("shifter_fang")
    };

    private static Identifier tex(String name) {
        return ColossalSiege.id("textures/entity/" + name + ".png");
    }

    public ColossusRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new ColossusModel(ctx.getPart(ColossalSiegeClient.COLOSSUS_LAYER)), 0.45F);
    }

    @Override
    public Identifier getTexture(AbstractColossusEntity entity) {
        if (entity instanceof ColossusEntity c) {
            return c.isErratic() ? ERRATIC : COMMON[c.getVariant() % COMMON.length];
        }
        if (entity instanceof IronhideColossusEntity i) {
            return i.isArmorBroken() ? IRONHIDE_BROKEN : IRONHIDE;
        }
        if (entity instanceof BehemothColossusEntity) {
            return BEHEMOTH;
        }
        if (entity instanceof ShifterColossusEntity s) {
            return s.isHardened() ? HARDENED : FORMS[s.getForm().ordinal() % FORMS.length];
        }
        return SHIFTER;
    }

    @Override
    protected void scale(AbstractColossusEntity entity, MatrixStack matrices, float tickDelta) {
        // Bodies shrink away into steam after they fall.
        if (entity.deathTime > 20) {
            float t = Math.min(1.0F, (entity.deathTime - 20 + tickDelta) / 70.0F);
            float s = 1.0F - t * 0.85F;
            matrices.scale(s, s, s);
        }
    }
}

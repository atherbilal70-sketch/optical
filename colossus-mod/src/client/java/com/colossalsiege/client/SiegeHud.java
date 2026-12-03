package com.colossalsiege.client;

import com.colossalsiege.entity.ShifterColossusEntity;
import com.colossalsiege.item.GrappleHarnessItem;
import com.colossalsiege.logic.GrappleLogic;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

/** Gas gauge, hook-range marker and the shifter stamina/health bars. */
public final class SiegeHud {
    private SiegeHud() {}

    public static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player == null || client.options.hudHidden) {
            return;
        }
        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();

        if (player.getVehicle() instanceof ShifterColossusEntity body) {
            renderShifter(ctx, client, body, w, h);
            return;
        }

        ItemStack harness = GrappleLogic.getHarness(player);
        if (harness.isEmpty()) {
            return;
        }
        int gas = GrappleHarnessItem.getGas(harness);
        float pct = gas / (float) GrappleHarnessItem.MAX_GAS;
        int x = w / 2 + 98;
        int y = h - 20;
        int barW = 64;
        ctx.drawTextWithShadow(client.textRenderer, Text.translatable("hud.colossalsiege.gas"), x, y - 10, 0xBFEFFF);
        ctx.fill(x - 1, y - 1, x + barW + 1, y + 7, 0xC0000000);
        int color = pct > 0.5F ? 0xFF55D7FF : pct > 0.2F ? 0xFFFFC94A : 0xFFFF4A4A;
        ctx.fill(x, y, x + Math.round(barW * pct), y + 6, color);
        ctx.drawTextWithShadow(client.textRenderer, Math.round(pct * 100) + "%", x + barW + 4, y - 1, 0xFFFFFF);

        // Hook marker around the crosshair.
        int cx = w / 2;
        int cy = h / 2;
        int idle = GrappleClient.targetInRange ? 0xFF55D7FF : 0x60FFFFFF;
        int left = GrappleClient.isHooked(0) ? 0xFF55FF55 : idle;
        int right = GrappleClient.isHooked(1) ? 0xFF55FF55 : idle;
        ctx.fill(cx - 9, cy - 1, cx - 6, cy + 1, left);
        ctx.fill(cx + 6, cy - 1, cx + 9, cy + 1, right);
        if (GrappleClient.boostRamp > 0.01F) {
            int len = Math.round(GrappleClient.boostRamp * 12);
            ctx.fill(cx - len, cy + 7, cx + len, cy + 8, 0xFFFFC94A);
        }
    }

    private static void renderShifter(DrawContext ctx, MinecraftClient client, ShifterColossusEntity body, int w, int h) {
        int barW = 182;
        int x = w / 2 - barW / 2;
        int y = h - 96; // above the vanilla mount-health hearts
        float stamina = body.getStamina() / (float) body.getMaxStamina();
        float health = body.getHealth() / body.getMaxHealth();

        ctx.fill(x - 1, y - 1, x + barW + 1, y + 5, 0xC0000000);
        ctx.fill(x, y, x + Math.round(barW * health), y + 4, 0xFFD23A3A);
        ctx.fill(x - 1, y + 6, x + barW + 1, y + 11, 0xC0000000);
        ctx.fill(x, y + 7, x + Math.round(barW * stamina), y + 10, 0xFFF2C14E);
        Text label = Text.translatable("hud.colossalsiege.shifter", Math.round(body.getHealth()), body.getStamina() / 20);
        ctx.drawCenteredTextWithShadow(client.textRenderer, label, w / 2, y - 11, 0xFFE9C9);
        // form and ability state
        int cd = body.getAbilityCooldown();
        Text ability = cd > 0
                ? Text.translatable("hud.colossalsiege.ability_wait", (cd + 19) / 20)
                : Text.translatable("hud.colossalsiege.ability_ready", Text.keybind("key.colossalsiege.roar"));
        Text form = Text.translatable(body.getForm().translationKey()).append(" — ").append(ability);
        ctx.drawCenteredTextWithShadow(client.textRenderer, form, w / 2, y - 22, cd > 0 ? 0xAAAAAA : 0x7CFFB2);
        if (body.isHardened()) {
            ctx.drawCenteredTextWithShadow(client.textRenderer, Text.translatable("hud.colossalsiege.hardened"), w / 2, y - 33, 0xBFE8FF);
        }
    }
}

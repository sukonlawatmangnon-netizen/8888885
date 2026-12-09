package com.crimsonshadow.mod.client;

import com.crimsonshadow.mod.CSConfig;
import com.crimsonshadow.mod.entity.CrimsonShadowBoss;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/** HUD: ขอบจอแดง, แถบดำบนล่าง, ชื่อบอส/เฟสกลางจอ, ซับไตเติลบทพูด, บอสบาร์กรอบทอง-แดง */
public final class FxOverlay {
    private static float shownHp = 1f, trailHp = 1f;

    private FxOverlay() {
    }

    private static int argb(float a, int r, int g, int b) {
        return ((int) (Mth.clamp(a, 0f, 1f) * 255) << 24) | (r << 16) | (g << 8) | b;
    }

    public static void renderFx(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui) {
            return;
        }
        Font font = mc.font;
        // vignette (ขอบจอแดง) - ความแรงตามเฟส + เหตุการณ์
        float vig = CSConfig.FX_VIGNETTE.get() ? ClientFx.currentVignette() : 0f;
        if (CSConfig.FX_SKY_TINT.get()) {
            vig = Math.max(vig, ClientFx.sky * 0.28f);
        }
        if (vig > 0.01f) {
            int steps = 26;
            for (int i = 0; i < steps; i++) {
                float k = 1f - i / (float) steps;
                int col = argb(vig * k * k * 0.85f, 150, 0, 8);
                int sx = (int) (w * 0.16f * i / steps), sy = (int) (h * 0.2f * i / steps);
                int tw = Math.max(1, (int) (w * 0.16f / steps) + 1), th = Math.max(1, (int) (h * 0.2f / steps) + 1);
                g.fill(sx, 0, sx + tw, h, col);
                g.fill(w - sx - tw, 0, w - sx, h, col);
                g.fill(0, sy, w, sy + th, col);
                g.fill(0, h - sy - th, w, h - sy, col);
            }
        }
        float fl = ClientFx.currentFlash();
        if (fl > 0.01f) {
            g.fill(0, 0, w, h, argb(fl * 0.55f, 255, 40, 30));
        }
        // cinematic bars
        if (ClientFx.barsAnim > 0.01f) {
            int bh = (int) (h * 0.13f * ClientFx.barsAnim);
            g.fill(0, 0, w, bh, 0xFF000000);
            g.fill(0, h - bh, w, h, 0xFF000000);
        }
        // title
        if (ClientFx.titleT > 0 && ClientFx.titleKind >= 0) {
            float life = ClientFx.titleT;
            float a = Math.min(1f, Math.min(life / 25f, (130f - life) / 15f));
            Component top, bottom;
            if (ClientFx.titleKind == 3) {
                top = Component.translatable("crimsonshadow.phase.3");
                bottom = Component.literal("PHASE III");
            } else {
                top = Component.translatable("crimsonshadow.boss.name");
                bottom = Component.translatable("crimsonshadow.boss.title");
            }
            g.pose().pushPose();
            g.pose().translate(w / 2f, h * 0.30f, 0);
            g.pose().scale(2.6f, 2.6f, 1f);
            g.drawCenteredString(font, top, 0, 0, argb(a, 255, 205, 80));
            g.pose().popPose();
            g.pose().pushPose();
            g.pose().translate(w / 2f, h * 0.30f + 34, 0);
            g.pose().scale(1.5f, 1.5f, 1f);
            g.drawCenteredString(font, bottom, 0, 0, argb(a, 230, 40, 40));
            g.pose().popPose();
        }
        // boss speech subtitle
        if (ClientFx.lineT > 0 && ClientFx.lineId >= 0) {
            String[] keys = {"start", "rush", "barrage", "p2", "legion", "p3", "ult", "death"};
            String key = "crimsonshadow.line." + keys[Mth.clamp(ClientFx.lineId, 0, keys.length - 1)];
            float a = Math.min(1f, Math.min(ClientFx.lineT / 12f, (ClientFx.lineMax - ClientFx.lineT) / 6f + 0.2f));
            Component line = Component.translatable(key);
            Component who = Component.translatable("crimsonshadow.boss.name").append(Component.literal(": "));
            int tw = font.width(who) + font.width(line);
            int x = (w - tw) / 2, y = h - 92 - (int) (ClientFx.barsAnim * h * 0.1f);
            g.fill(x - 8, y - 5, x + tw + 8, y + 14, argb(a * 0.6f, 12, 0, 4));
            g.fill(x - 8, y - 5, x + tw + 8, y - 4, argb(a, 214, 168, 52));
            g.fill(x - 8, y + 13, x + tw + 8, y + 14, argb(a, 214, 168, 52));
            g.drawString(font, who, x, y, argb(a, 255, 190, 60), true);
            g.drawString(font, line, x + font.width(who), y, argb(a, 255, 255, 255), true);
        }
    }

    public static void renderBossBar(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        if (!CSConfig.FX_BOSSBAR.get()) {
            return;
        }
        CrimsonShadowBoss b = ClientFx.boss;
        Minecraft mc = Minecraft.getInstance();
        if (b == null || b.isRemoved() || mc.options.hideGui || mc.player == null || b.distanceToSqr(mc.player) > 128 * 128) {
            return;
        }
        float hp = Mth.clamp(b.getHealth() / b.getMaxHealth(), 0f, 1f);
        shownHp += (hp - shownHp) * 0.2f;
        trailHp += (hp - trailHp) * 0.04f;
        if (trailHp < shownHp) {
            trailHp = shownHp;
        }
        Font font = mc.font;
        int bw = Math.min(320, w - 40), bh = 12;
        int x = (w - bw) / 2, y = 24 + (int) (ClientFx.barsAnim * h * 0.13f);
        // frame (gold)
        g.fill(x - 4, y - 4, x + bw + 4, y + bh + 4, 0xFF1A0508);
        g.fill(x - 4, y - 4, x + bw + 4, y - 2, 0xFFD6A834);
        g.fill(x - 4, y + bh + 2, x + bw + 4, y + bh + 4, 0xFFD6A834);
        g.fill(x - 4, y - 4, x - 2, y + bh + 4, 0xFFD6A834);
        g.fill(x + bw + 2, y - 4, x + bw + 4, y + bh + 4, 0xFFD6A834);
        g.fill(x - 2, y - 2, x + bw + 2, y + bh + 2, 0xFF3A0A10);
        // trail (white-pink) + fill (red gradient)
        g.fill(x, y, x + (int) (bw * trailHp), y + bh, 0xFFE8B0A0);
        int fw = (int) (bw * shownHp);
        int ph = b.getPhase();
        int top = ph >= 3 ? 0xFFFF3A1E : (ph == 2 ? 0xFFE01820 : 0xFFC81420);
        int bot = ph >= 3 ? 0xFF7A0808 : 0xFF5A0A12;
        g.fillGradient(x, y, x + fw, y + bh, top, bot);
        g.fill(x, y, x + fw, y + 1, 0x66FFFFFF);
        // notches + phase dividers (60% / 25%)
        for (int i = 1; i < 10; i++) {
            g.fill(x + bw * i / 10, y, x + bw * i / 10 + 1, y + bh, 0x55000000);
        }
        for (float pc : new float[]{0.60f, 0.25f}) {
            int px = x + (int) (bw * pc);
            g.fill(px - 1, y - 6, px + 1, y + bh + 6, 0xFFFFD25A);
            g.fill(px - 3, y - 6, px + 3, y - 4, 0xFFD6A834);
        }
        // names (TH + EN) and phase
        g.drawCenteredString(font, Component.translatable("crimsonshadow.boss.name"), w / 2, y - 18, 0xFFFFD25A);
        g.drawCenteredString(font, Component.literal("Crimson Shadow Guardian  -  ").append(Component.translatable("crimsonshadow.boss.title")), w / 2, y + bh + 8, 0xFFE0B0A0);
        g.drawCenteredString(font, Component.literal("[" + ph + "/3] ").append(Component.translatable("crimsonshadow.phase." + ph)), w / 2, y + bh + 19, ph >= 3 ? 0xFFFF5A3C : 0xFFCC7060);
    }
}

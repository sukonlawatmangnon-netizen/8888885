package com.crimsonshadow.mod.client;

import com.crimsonshadow.mod.CSConfig;
import com.crimsonshadow.mod.entity.CrimsonShadowBoss;
import com.crimsonshadow.mod.net.Fx;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** วาดสัญญาณเตือนบนพื้น (วงแดง/เส้น) ริบบิ้น เทรล และขอบอาณาเขตเงาแดง - วาดหลังพาร์ติเคิลเสมอ จึงไม่ถูกบัง */
public final class WorldFxRenderer {
    private WorldFxRenderer() {
    }

    public static void render(RenderLevelStageEvent e) {
        boolean domain = ClientFx.boss != null && ClientFx.boss.isDomainActive() && !ClientFx.boss.isDeadOrDying();
        if (ClientFx.circles.isEmpty() && ClientFx.lines.isEmpty() && !domain && TrailManager.TRAILS.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        PoseStack ps = e.getPoseStack();
        Vec3 cam = e.getCamera().getPosition();
        float pt = e.getPartialTick();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = ps.last().pose();
        MultiBufferSource.BufferSource bs = mc.renderBuffers().bufferSource();
        VertexConsumer vc = bs.getBuffer(RenderType.lightning());

        for (ClientFx.Circle c : ClientFx.circles) {
            circle(vc, m, c, (c.age + pt) / c.dur);
        }
        for (ClientFx.Line l : ClientFx.lines) {
            line(vc, m, l, (l.age + pt) / l.dur, cam);
        }
        if (domain) {
            domainRing(vc, m, ClientFx.boss, pt);
        }
        trails(vc, m, cam);
        bs.endBatch(RenderType.lightning());
        ps.popPose();
    }

    // ------------------------------------------------------------ primitives
    private static void quad(VertexConsumer vc, Matrix4f m, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3,
                             float x4, float y4, float z4, float r, float g, float b, float a1, float a2, float a3, float a4) {
        vc.vertex(m, x1, y1, z1).color(r, g, b, a1).endVertex();
        vc.vertex(m, x2, y2, z2).color(r, g, b, a2).endVertex();
        vc.vertex(m, x3, y3, z3).color(r, g, b, a3).endVertex();
        vc.vertex(m, x4, y4, z4).color(r, g, b, a4).endVertex();
    }

    private static void ring(VertexConsumer vc, Matrix4f m, double cx, double cy, double cz, float rIn, float rOut, int seg, float r, float g, float b, float a,
                             float dash) {
        for (int i = 0; i < seg; i++) {
            if (dash > 0 && (i % 4) >= 2) {
                continue;
            }
            float a0 = (float) (i * Math.PI * 2 / seg), a1 = (float) ((i + 1) * Math.PI * 2 / seg);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0), c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            quad(vc, m, (float) cx + c0 * rOut, (float) cy, (float) cz + s0 * rOut, (float) cx + c1 * rOut, (float) cy, (float) cz + s1 * rOut,
                    (float) cx + c1 * rIn, (float) cy, (float) cz + s1 * rIn, (float) cx + c0 * rIn, (float) cy, (float) cz + s0 * rIn, r, g, b, a, a, a, a);
        }
    }

    private static void disc(VertexConsumer vc, Matrix4f m, double cx, double cy, double cz, float rad, int seg, float r, float g, float b, float aCenter, float aEdge) {
        for (int i = 0; i < seg; i++) {
            float a0 = (float) (i * Math.PI * 2 / seg), a1 = (float) ((i + 1) * Math.PI * 2 / seg);
            quad(vc, m, (float) cx, (float) cy, (float) cz, (float) cx + Mth.cos(a0) * rad, (float) cy, (float) cz + Mth.sin(a0) * rad,
                    (float) cx + Mth.cos(a1) * rad, (float) cy, (float) cz + Mth.sin(a1) * rad, (float) cx, (float) cy, (float) cz, r, g, b, aCenter, aEdge, aEdge, aCenter);
        }
    }

    private static void wall(VertexConsumer vc, Matrix4f m, double cx, double cy, double cz, float rad, float h, int seg, float r, float g, float b, float aBottom,
                             float aTop) {
        for (int i = 0; i < seg; i++) {
            float a0 = (float) (i * Math.PI * 2 / seg), a1 = (float) ((i + 1) * Math.PI * 2 / seg);
            float x0 = (float) cx + Mth.cos(a0) * rad, z0 = (float) cz + Mth.sin(a0) * rad, x1 = (float) cx + Mth.cos(a1) * rad, z1 = (float) cz + Mth.sin(a1) * rad;
            quad(vc, m, x0, (float) cy, z0, x1, (float) cy, z1, x1, (float) cy + h, z1, x0, (float) cy + h, z0, r, g, b, aBottom, aBottom, aTop, aTop);
        }
    }

    // ------------------------------------------------------------ circles
    private static void circle(VertexConsumer vc, Matrix4f m, ClientFx.Circle c, float f) {
        float y = (float) c.y + 0.07f;
        int seg = Math.max(24, Math.min(72, (int) (c.r * 6)));
        float pulse = 0.75f + 0.25f * Mth.sin((ClientFx.tick + c.age) * 0.7f);
        switch (c.style) {
            case Fx.C_WHITE_EXPAND -> {
                float rr = Math.max(0.3f, c.r * Mth.sqrt(f));
                float a = (1f - f) * 0.9f;
                ring(vc, m, c.x, y, c.z, Math.max(0, rr - 0.55f), rr, seg, 1f, 0.95f, 0.9f, a, 0);
                ring(vc, m, c.x, y, c.z, Math.max(0, rr - 1.6f), Math.max(0, rr - 0.55f), seg, 1f, 0.2f, 0.15f, a * 0.35f, 0);
            }
            case Fx.C_ULT -> {
                float grow = Mth.clamp(f / 0.55f, 0.15f, 1f);
                float rr = c.r * grow;
                float bright = 0.35f + 0.6f * f;
                disc(vc, m, c.x, y, c.z, rr, seg, 0.9f, 0.04f, 0.04f, 0.10f + 0.28f * f, 0.05f + 0.2f * f);
                ring(vc, m, c.x, y, c.z, rr - 0.45f, rr, seg, 1f, 0.12f, 0.1f, bright * pulse, 0);
                float spin = (ClientFx.tick + c.age) * 0.05f;
                ring(vc, m, c.x, y + 0.01, c.z, rr * 0.55f - 0.25f, rr * 0.55f, seg, 1f, 0.3f, 0.2f, 0.35f * bright, 1f);
                wall(vc, m, c.x, y, c.z, rr, 1.2f + 1.2f * f, seg, 1f, 0.1f, 0.08f, 0.55f * bright, 0f);
                ring(vc, m, c.x, y + 0.02, c.z, rr * Math.max(0.05f, 1f - f) - 0.2f + 0.1f * Mth.sin(spin), rr * Math.max(0.05f, 1f - f), seg, 1f, 0.8f, 0.5f, 0.3f, 0);
            }
            case Fx.C_FOOT -> {
                float a = (1f - f) * 0.55f;
                ring(vc, m, c.x, y, c.z, c.r * 0.55f, c.r, 16, 0.9f, 0.05f, 0.05f, a, 0);
                disc(vc, m, c.x, y, c.z, c.r * 0.55f, 16, 0.6f, 0.02f, 0.03f, a * 0.5f, a * 0.5f);
            }
            default -> { // C_RED : วงเตือน ค่อย ๆ เต็มและสว่างขึ้น
                float a = 0.45f + 0.5f * f;
                disc(vc, m, c.x, y, c.z, c.r, seg, 1f, 0.05f, 0.05f, 0.08f + 0.10f * f, 0.07f + 0.08f * f);
                disc(vc, m, c.x, y + 0.01, c.z, c.r * Math.max(0.05f, f), seg, 1f, 0.12f, 0.08f, 0.10f + 0.28f * f, 0.12f + 0.3f * f);
                ring(vc, m, c.x, y + 0.02, c.z, c.r - 0.28f, c.r, seg, 1f, 0.12f, 0.1f, a * pulse, 0);
                wall(vc, m, c.x, y, c.z, c.r, 0.6f, seg, 1f, 0.1f, 0.08f, 0.35f * a, 0f);
            }
        }
    }

    // ------------------------------------------------------------ lines
    private static void line(VertexConsumer vc, Matrix4f m, ClientFx.Line l, float f, Vec3 cam) {
        Vec3 a = new Vec3(l.x, l.y, l.z), b = new Vec3(l.x2, l.y2, l.z2);
        switch (l.style) {
            case Fx.L_TELEGRAPH -> {
                Vec3 dir = b.subtract(a);
                Vec3 side = new Vec3(-dir.z, 0, dir.x).normalize().scale(l.w * 0.5);
                float y = 0.07f;
                float fa = 0.12f + 0.28f * f;
                float pulse = 0.8f + 0.2f * Mth.sin((ClientFx.tick) * 0.8f);
                quad(vc, m, (float) (a.x - side.x), (float) a.y + y, (float) (a.z - side.z), (float) (a.x + side.x), (float) a.y + y, (float) (a.z + side.z),
                        (float) (b.x + side.x), (float) b.y + y, (float) (b.z + side.z), (float) (b.x - side.x), (float) b.y + y, (float) (b.z - side.z),
                        1f, 0.06f, 0.05f, fa + 0.1f, fa + 0.1f, fa * 0.5f, fa * 0.5f);
                Vec3 e1 = side.normalize().scale(0.13);
                for (int s = -1; s <= 1; s += 2) {
                    Vec3 o = side.scale(s);
                    quad(vc, m, (float) (a.x + o.x - e1.x), (float) a.y + y + 0.01f, (float) (a.z + o.z - e1.z), (float) (a.x + o.x + e1.x), (float) a.y + y + 0.01f, (float) (a.z + o.z + e1.z),
                            (float) (b.x + o.x + e1.x), (float) b.y + y + 0.01f, (float) (b.z + o.z + e1.z), (float) (b.x + o.x - e1.x), (float) b.y + y + 0.01f, (float) (b.z + o.z - e1.z),
                            1f, 0.15f, 0.1f, (0.6f + 0.35f * f) * pulse, (0.6f + 0.35f * f) * pulse, 0.25f * pulse, 0.25f * pulse);
                }
            }
            case Fx.L_PILLAR -> {
                float aa = (1f - f) * 0.85f;
                float w = l.w * (0.6f + 0.6f * f) * 0.5f;
                quad(vc, m, (float) (a.x - w), (float) a.y, (float) a.z, (float) (a.x + w), (float) a.y, (float) a.z, (float) (b.x + w * 0.5), (float) b.y, (float) b.z,
                        (float) (b.x - w * 0.5), (float) b.y, (float) b.z, 1f, 0.1f, 0.08f, aa, aa, 0f, 0f);
                quad(vc, m, (float) a.x, (float) a.y, (float) (a.z - w), (float) a.x, (float) a.y, (float) (a.z + w), (float) b.x, (float) b.y, (float) (b.z + w * 0.5),
                        (float) b.x, (float) b.y, (float) (b.z - w * 0.5), 1f, 0.1f, 0.08f, aa, aa, 0f, 0f);
                float w2 = w * 0.35f;
                quad(vc, m, (float) (a.x - w2), (float) a.y, (float) a.z, (float) (a.x + w2), (float) a.y, (float) a.z, (float) (b.x + w2), (float) b.y, (float) b.z,
                        (float) (b.x - w2), (float) b.y, (float) b.z, 1f, 0.85f, 0.75f, aa, aa, 0f, 0f);
            }
            case Fx.L_WHITE -> ribbon(vc, m, a, b, l.w, cam, 1f, 1f, 1f, (1f - f) * 0.9f, (1f - f) * 0.2f);
            case Fx.L_EXTEND -> {
                Vec3 end = a.add(b.subtract(a).scale(Math.min(1f, f * 1.7f)));
                ribbon(vc, m, a, end, l.w, cam, 1f, 0.1f, 0.08f, 0.85f, 0.95f);
                ribbon(vc, m, a, end, l.w * 0.4f, cam, 1f, 0.7f, 0.6f, 0.7f, 0.9f);
            }
            default -> { // L_RIBBON : เส้นหมัด
                ribbon(vc, m, a, b, l.w, cam, 1f, 0.12f, 0.1f, (1f - f) * 0.95f, (1f - f) * 0.15f);
                ribbon(vc, m, a, b, l.w * 0.35f, cam, 1f, 0.8f, 0.7f, (1f - f), (1f - f) * 0.3f);
            }
        }
    }

    private static void ribbon(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, float w, Vec3 cam, float r, float g, float bl, float aa, float ab) {
        Vec3 dir = b.subtract(a);
        Vec3 mid = a.add(b).scale(0.5);
        Vec3 side = dir.cross(cam.subtract(mid));
        if (side.lengthSqr() < 1e-8) {
            return;
        }
        side = side.normalize().scale(w * 0.5);
        quad(vc, m, (float) (a.x - side.x), (float) (a.y - side.y), (float) (a.z - side.z), (float) (a.x + side.x), (float) (a.y + side.y), (float) (a.z + side.z),
                (float) (b.x + side.x), (float) (b.y + side.y), (float) (b.z + side.z), (float) (b.x - side.x), (float) (b.y - side.y), (float) (b.z - side.z),
                r, g, bl, aa, aa, ab, ab);
    }

    // ------------------------------------------------------------ domain
    private static void domainRing(VertexConsumer vc, Matrix4f m, CrimsonShadowBoss b, float pt) {
        Vec3 c = b.domainCenter();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.distanceToSqr(c.x, c.y, c.z) > 140 * 140) {
            return;
        }
        float R = CrimsonShadowBoss.DOMAIN_RADIUS;
        float y = (float) c.y + 0.08f;
        float pulse = 0.7f + 0.3f * Mth.sin((ClientFx.tick + pt) * 0.12f);
        int seg = 120;
        ring(vc, m, c.x, y, c.z, R - 0.5f, R, seg, 1f, 0.08f, 0.07f, 0.75f * pulse, 0);
        ring(vc, m, c.x, y, c.z, R - 1.4f, R - 0.9f, seg, 1f, 0.3f, 0.2f, 0.35f, 1f);
        wall(vc, m, c.x, y, c.z, R, 3.0f, seg, 1f, 0.06f, 0.05f, 0.30f * pulse, 0f);
        disc(vc, m, c.x, y - 0.01, c.z, R, seg, 0.8f, 0.03f, 0.04f, 0.05f, 0.09f);
    }

    // ------------------------------------------------------------ trails
    private static void trails(VertexConsumer vc, Matrix4f m, Vec3 cam) {
        if (!CSConfig.FX_TRAILS.get()) {
            return;
        }
        for (Map.Entry<Integer, TrailManager.Trail> en : TrailManager.TRAILS.entrySet()) {
            TrailManager.Trail t = en.getValue();
            if (t.pts.size() < 2) {
                continue;
            }
            List<Vec3> pts = new ArrayList<>(t.pts);
            int n = pts.size();
            for (int i = 0; i < n - 1; i++) {
                Vec3 p0 = pts.get(i), p1 = pts.get(i + 1);
                float f0 = (float) i / (n - 1), f1 = (float) (i + 1) / (n - 1);
                if (t.boss) {
                    float h = 4.8f;
                    quad(vc, m, (float) p0.x, (float) p0.y + 0.2f, (float) p0.z, (float) p1.x, (float) p1.y + 0.2f, (float) p1.z, (float) p1.x, (float) p1.y + 0.2f + h * f1,
                            (float) p1.z, (float) p0.x, (float) p0.y + 0.2f + h * f0, (float) p0.z, 1f, 0.06f, 0.06f, 0.55f * f0, 0.55f * f1, 0.0f, 0.0f);
                    ribbon(vc, m, p0.add(0, 3.5, 0), p1.add(0, 3.5, 0), 0.4f * f1, cam, 1f, 0.5f, 0.4f, 0.6f * f0, 0.7f * f1);
                } else {
                    ribbon(vc, m, p0, p1, 0.9f * f1, cam, 1f, 0.08f, 0.08f, 0.8f * f0, 0.9f * f1);
                    ribbon(vc, m, p0, p1, 0.3f * f1, cam, 1f, 0.7f, 0.6f, 0.6f * f0, 0.8f * f1);
                }
            }
        }
    }
}

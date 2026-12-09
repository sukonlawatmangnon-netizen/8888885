package com.crimsonshadow.mod.client;

import com.crimsonshadow.mod.CSConfig;
import com.crimsonshadow.mod.ModRegistry;
import com.crimsonshadow.mod.entity.CrimsonShadowBoss;
import com.crimsonshadow.mod.net.Fx;
import com.crimsonshadow.mod.net.FxPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** สถานะเอฟเฟกต์ฝั่งไคลเอนต์ทั้งหมด + ตัวรับแพ็กเก็ต + งบพาร์ติเคิล (กันแล็ก) */
public final class ClientFx {
    public static class Circle {
        public double x, y, z;
        public float r;
        public int dur, age, style;
    }

    public static class Line {
        public double x, y, z, x2, y2, z2;
        public float w;
        public int dur, age, style;
    }

    public static int tick;
    public static final List<Circle> circles = new ArrayList<>();
    public static final List<Line> lines = new ArrayList<>();

    private static float shakeT, shakeMax, shakeAmp;
    private static float vigT, vigMax, vigA;
    private static float flashT, flashMax, flashA;
    private static float fovT, fovMax, fovAdd;
    private static float zoomT, zoomMax, zoomD;
    public static float shockT, shockMax, shockStr;
    public static boolean barsOn;
    public static float barsAnim;
    public static int titleKind = -1, titleT;
    public static int lineId = -1, lineT, lineMax;
    public static float sky, skyTarget;
    public static CrimsonShadowBoss boss;

    private static float budget;
    private static float autoFactor = 1f;
    private static int fpsLowTicks, fpsHighTicks;

    private ClientFx() {
    }

    // ---------------------------------------------------------------- packets
    public static void handle(FxPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        double dist = mc.player.distanceToSqr(p.x, p.y, p.z);
        switch (p.type) {
            case Fx.SHAKE -> {
                float fall = (float) Mth.clamp(1.0 - Math.sqrt(dist) / 64.0, 0, 1);
                float amp = p.a * fall;
                if (amp > currentShake() * 0.6f || shakeT <= 0) {
                    shakeAmp = Math.max(amp, currentShake());
                    shakeMax = shakeT = p.b * 20f;
                }
            }
            case Fx.VIGNETTE -> {
                vigA = Math.max(p.a, vigA * (vigT / Math.max(1, vigMax)));
                vigMax = vigT = p.b * 20f;
            }
            case Fx.FLASH -> {
                flashA = p.a;
                flashMax = flashT = p.b * 20f;
            }
            case Fx.FOV -> {
                fovAdd = p.a;
                fovMax = fovT = p.b * 20f;
            }
            case Fx.ZOOM -> {
                if (dist < 80 * 80) {
                    zoomD = p.a;
                    zoomMax = zoomT = p.b * 20f;
                }
            }
            case Fx.HITSTOP -> {
                if (CSConfig.FX_HITSTOP.get()) {
                    try {
                        Thread.sleep((long) Math.min(90, p.a));
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
            case Fx.BARS -> barsOn = p.a > 0.5f && CSConfig.FX_BARS.get();
            case Fx.TITLE -> {
                if (CSConfig.FX_TITLE.get()) {
                    titleKind = p.c;
                    titleT = 130;
                }
            }
            case Fx.SUBTITLE -> {
                if (CSConfig.FX_SUBTITLE.get() && dist < 90 * 90) {
                    lineId = p.c;
                    lineMax = lineT = (int) (p.a * 20);
                }
            }
            case Fx.CIRCLE -> {
                Circle c = new Circle();
                c.x = p.x;
                c.y = p.y;
                c.z = p.z;
                c.r = p.a;
                c.dur = (int) p.b;
                c.style = p.c;
                if (circles.size() < 120) {
                    circles.add(c);
                }
            }
            case Fx.LINE -> {
                Line l = new Line();
                l.x = p.x;
                l.y = p.y;
                l.z = p.z;
                l.x2 = p.x2;
                l.y2 = p.y2;
                l.z2 = p.z2;
                l.w = p.a;
                l.dur = (int) p.b;
                l.style = p.c;
                if (lines.size() < 80) {
                    lines.add(l);
                }
            }
            case Fx.BURST -> burst(p);
            case Fx.SHOCK -> {
                if (dist < 70 * 70) {
                    shockStr = p.a;
                    shockMax = shockT = p.b * 20f;
                }
            }
            default -> {
            }
        }
    }

    private static void burst(FxPacket p) {
        int n = Math.round(p.a * qualityFactor());
        RandomSource r = Minecraft.getInstance().level.random;
        for (int i = 0; i < n; i++) {
            double sp = p.x2;
            double ox = (r.nextDouble() - 0.5) * 2 * sp * 0.5, oz = (r.nextDouble() - 0.5) * 2 * sp * 0.5;
            double oy = r.nextDouble() * 0.8;
            double ang = r.nextDouble() * Math.PI * 2;
            double v = 0.05 + r.nextDouble() * 0.25;
            switch (p.c) {
                case Fx.B_CUBE -> spawn(ModRegistry.P_CUBE.get(), p.x + ox, p.y + oy, p.z + oz, Math.cos(ang) * v, p.y2 * (0.4 + r.nextDouble()), Math.sin(ang) * v);
                case Fx.B_GOLD -> spawn(ModRegistry.P_GOLD.get(), p.x + ox, p.y + oy, p.z + oz, Math.cos(ang) * v * 1.2, p.y2 * (0.3 + r.nextDouble() * 1.2), Math.sin(ang) * v * 1.2);
                case Fx.B_SMOKE -> spawn(ModRegistry.P_SMOKE.get(), p.x + ox, p.y + oy, p.z + oz, Math.cos(ang) * v * 0.3, 0.02 + p.y2 * r.nextDouble(), Math.sin(ang) * v * 0.3);
                default -> spawn(ModRegistry.P_RUBBLE.get(), p.x + ox, p.y + oy, p.z + oz, Math.cos(ang) * v * 1.3, p.y2 * (0.5 + r.nextDouble()), Math.sin(ang) * v * 1.3);
            }
        }
    }

    // ---------------------------------------------------------------- particle budget
    public static float qualityFactor() {
        return autoFactor * (CSConfig.QUALITY.get().particlesPerSecond / 1200f > 1f ? 1f : Math.max(0.25f, CSConfig.QUALITY.get().particlesPerSecond / 1200f));
    }

    public static void spawn(SimpleParticleType t, double x, double y, double z, double vx, double vy, double vz) {
        if (!CSConfig.FX_PARTICLES.get()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel lv = mc.level;
        Player pl = mc.player;
        if (lv == null || pl == null || budget < 1f) {
            return;
        }
        double md = CSConfig.QUALITY.get().maxDistance * Math.max(0.5, autoFactor);
        double d2 = pl.distanceToSqr(x, y, z);
        if (d2 > md * md) {
            return;
        }
        if (d2 > (md * 0.5) * (md * 0.5) && lv.random.nextFloat() < 0.5f) {
            return;
        }
        budget -= 1f;
        lv.addParticle(t, x, y, z, vx, vy, vz);
    }

    // ---------------------------------------------------------------- values for other client code
    public static float currentShake() {
        return shakeT > 0 ? shakeAmp * (shakeT / shakeMax) * (shakeT / shakeMax) : 0f;
    }

    public static float currentVignette() {
        return vigT > 0 ? vigA * (vigT / vigMax) : 0f;
    }

    public static float currentFlash() {
        return flashT > 0 ? flashA * (flashT / flashMax) : 0f;
    }

    public static float currentFov() {
        float v = 0;
        if (fovT > 0) {
            v += fovAdd * (fovT / fovMax);
        }
        if (zoomT > 0) {
            float k = zoomT / zoomMax;
            v += zoomD * Mth.sin(k * Mth.PI);
        }
        return v;
    }

    public static float currentShock() {
        return shockT > 0 ? shockStr : 0f;
    }

    public static float shockRadius(float pt) {
        if (shockT <= 0) {
            return 0;
        }
        float f = 1f - (shockT - pt) / shockMax;
        return Mth.clamp(f, 0f, 1f) * 0.8f;
    }

    public static float shockFade() {
        return shockT > 0 ? shockT / shockMax : 0f;
    }

    // ---------------------------------------------------------------- tick
    public static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        tick++;
        if (mc.level == null || mc.player == null) {
            reset();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        shakeT = Math.max(0, shakeT - 1);
        vigT = Math.max(0, vigT - 1);
        flashT = Math.max(0, flashT - 1);
        fovT = Math.max(0, fovT - 1);
        zoomT = Math.max(0, zoomT - 1);
        shockT = Math.max(0, shockT - 1);
        titleT = Math.max(0, titleT - 1);
        lineT = Math.max(0, lineT - 1);
        barsAnim += ((barsOn ? 1f : 0f) - barsAnim) * 0.12f;
        for (Iterator<Circle> it = circles.iterator(); it.hasNext(); ) {
            Circle c = it.next();
            if (++c.age >= c.dur) {
                it.remove();
            }
        }
        for (Iterator<Line> it = lines.iterator(); it.hasNext(); ) {
            Line l = it.next();
            if (++l.age >= l.dur) {
                it.remove();
            }
        }
        // particle budget refill
        float pps = CSConfig.QUALITY.get().particlesPerSecond * autoFactor;
        budget = Math.min(pps * 0.4f, budget + pps / 20f);
        // adaptive quality: ลดเองเมื่อ FPS ตก
        if (CSConfig.AUTO_REDUCE.get() && tick % 20 == 0) {
            int fps = fps(mc);
            if (fps > 0 && fps < 24) {
                fpsLowTicks++;
                fpsHighTicks = 0;
                if (fpsLowTicks >= 2) {
                    autoFactor = Math.max(0.2f, autoFactor * 0.7f);
                    fpsLowTicks = 0;
                }
            } else if (fps > 50) {
                fpsHighTicks++;
                fpsLowTicks = 0;
                if (fpsHighTicks >= 4) {
                    autoFactor = Math.min(1f, autoFactor * 1.15f);
                    fpsHighTicks = 0;
                }
            }
        } else if (!CSConfig.AUTO_REDUCE.get()) {
            autoFactor = 1f;
        }
        // nearest boss + sky tint
        if (tick % 5 == 0) {
            CrimsonShadowBoss best = null;
            double bd = 200 * 200;
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e instanceof CrimsonShadowBoss b && !b.isRemoved()) {
                    double d = b.distanceToSqr(mc.player);
                    if (d < bd) {
                        bd = d;
                        best = b;
                    }
                }
            }
            boss = best;
            skyTarget = 0f;
            if (best != null && !best.isDeadOrDying()) {
                int ph = best.getPhase();
                skyTarget = ph >= 3 ? 0.9f : (ph == 2 ? 0.5f : 0.14f);
                float dd = (float) Math.sqrt(bd);
                skyTarget *= Mth.clamp(1.4f - dd / 150f, 0f, 1f);
            }
            if (best == null && barsOn) {
                barsOn = false;
            }
        }
        sky += (skyTarget - sky) * 0.04f;
        TrailManager.tick(mc.level);
        ShaderFx.tick();
    }

    private static int fps(Minecraft mc) {
        try {
            String s = mc.fpsString;
            int sp = s.indexOf(' ');
            return sp > 0 ? Integer.parseInt(s.substring(0, sp)) : 60;
        } catch (Exception e) {
            return 60;
        }
    }

    public static void reset() {
        circles.clear();
        lines.clear();
        shakeT = vigT = flashT = fovT = zoomT = shockT = 0;
        barsOn = false;
        barsAnim = 0;
        titleT = lineT = 0;
        sky = skyTarget = 0;
        boss = null;
        TrailManager.clear();
    }
}

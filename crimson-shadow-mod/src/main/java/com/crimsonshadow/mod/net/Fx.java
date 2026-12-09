package com.crimsonshadow.mod.net;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** ตัวช่วยฝั่งเซิร์ฟเวอร์สำหรับส่งเอฟเฟกต์ไปยังผู้เล่นใกล้เคียง */
public final class Fx {
    public static final int SHAKE = 0, VIGNETTE = 1, FOV = 2, HITSTOP = 3, BARS = 4, TITLE = 5, SUBTITLE = 6, CIRCLE = 7, LINE = 8, BURST = 9,
            SHOCK = 10, FLASH = 11, ZOOM = 12;
    // circle styles
    public static final int C_RED = 0, C_WHITE_EXPAND = 1, C_ULT = 2, C_FOOT = 3, C_GOLD = 4;
    // line styles
    public static final int L_TELEGRAPH = 0, L_RIBBON = 1, L_PILLAR = 2, L_WHITE = 3, L_EXTEND = 4;
    // burst kinds
    public static final int B_CUBE = 0, B_GOLD = 1, B_SMOKE = 2, B_RUBBLE = 3;
    public static final double RANGE = 96;

    private Fx() {
    }

    private static void send(Level l, Vec3 p, FxPacket pk) {
        Net.near(l, p, RANGE, pk);
    }

    public static void shake(Level l, Vec3 p, float amp, float sec) {
        send(l, p, new FxPacket(SHAKE, p.x, p.y, p.z, 0, 0, 0, amp, sec, 0));
    }

    public static void vignette(Level l, Vec3 p, float alpha, float sec) {
        send(l, p, new FxPacket(VIGNETTE, p.x, p.y, p.z, 0, 0, 0, alpha, sec, 0));
    }

    public static void flash(Level l, Vec3 p, float alpha, float sec) {
        send(l, p, new FxPacket(FLASH, p.x, p.y, p.z, 0, 0, 0, alpha, sec, 0));
    }

    public static void zoom(Level l, Vec3 p, float fovDelta, float sec) {
        send(l, p, new FxPacket(ZOOM, p.x, p.y, p.z, 0, 0, 0, fovDelta, sec, 0));
    }

    public static void fovPunch(Entity victim, float add, float sec) {
        if (victim instanceof ServerPlayer sp) {
            Net.to(sp, new FxPacket(FOV, 0, 0, 0, 0, 0, 0, add, sec, 0));
        }
    }

    public static void hitstop(Entity victim, int ms) {
        if (victim instanceof ServerPlayer sp) {
            Net.to(sp, new FxPacket(HITSTOP, 0, 0, 0, 0, 0, 0, ms, 0, 0));
        }
    }

    public static void bars(Level l, Vec3 p, boolean on) {
        send(l, p, new FxPacket(BARS, p.x, p.y, p.z, 0, 0, 0, on ? 1 : 0, 0, 0));
    }

    /** kind: 0 = ชื่อบอสตอนเริ่ม, 2/3 = ชื่อเฟส */
    public static void title(Level l, Vec3 p, int kind) {
        send(l, p, new FxPacket(TITLE, p.x, p.y, p.z, 0, 0, 0, 0, 0, kind));
    }

    public static void subtitle(Level l, Vec3 p, int line, float sec) {
        send(l, p, new FxPacket(SUBTITLE, p.x, p.y, p.z, 0, 0, 0, sec, 0, line));
    }

    public static void circle(Level l, Vec3 c, float radius, int ticks, int style) {
        send(l, c, new FxPacket(CIRCLE, c.x, c.y, c.z, 0, 0, 0, radius, Math.max(1, ticks), style));
    }

    public static void line(Level l, Vec3 a, Vec3 b, float width, int ticks, int style) {
        send(l, a.add(b).scale(0.5), new FxPacket(LINE, a.x, a.y, a.z, b.x, b.y, b.z, width, Math.max(1, ticks), style));
    }

    public static void burst(Level l, Vec3 p, int kind, int count, float spread, float up) {
        send(l, p, new FxPacket(BURST, p.x, p.y, p.z, spread, up, 0, count, 0, kind));
    }

    public static void shock(Level l, Vec3 p, float strength, float sec) {
        send(l, p, new FxPacket(SHOCK, p.x, p.y, p.z, 0, 0, 0, strength, sec, 0));
    }
}

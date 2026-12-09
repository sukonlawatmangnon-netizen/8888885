package com.crimsonshadow.mod.client;

import com.crimsonshadow.mod.ModRegistry;
import com.crimsonshadow.mod.entity.CrimsonShadowBoss;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** เอฟเฟกต์บรรยากาศรอบตัวบอส (เรียกจาก CrimsonShadowBoss.tick ฝั่งไคลเอนต์เท่านั้น) */
public final class ClientHooks {
    private ClientHooks() {
    }

    public static void bossTick(CrimsonShadowBoss b) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.isPaused()) {
            return;
        }
        RandomSource r = b.getRandom();
        int t = b.tickCount;
        int ph = b.getPhase();
        // ลูกบาศก์แดงลอยรอบตัว
        if (t % (ph >= 3 ? 2 : 3) == 0) {
            double a = r.nextDouble() * Math.PI * 2;
            double rad = 1.8 + r.nextDouble() * 1.8;
            ClientFx.spawn(ModRegistry.P_CUBE.get(), b.getX() + Math.cos(a) * rad, b.getY() + 0.5 + r.nextDouble() * 5.5, b.getZ() + Math.sin(a) * rad,
                    0, 0.01 + r.nextDouble() * 0.02, 0);
        }
        // เขาทองวาบ = ประกายทอง (สัญญาณเตือนของท่า)
        if (b.getFlash() > 0) {
            float yaw = b.yBodyRot * Mth.DEG_TO_RAD;
            for (int s = -1; s <= 1; s += 2) {
                double hx = s * 1.1, hy = 5.7;
                double wx = b.getX() + hx * Math.cos(yaw), wz = b.getZ() + hx * Math.sin(yaw);
                ClientFx.spawn(ModRegistry.P_GOLD.get(), wx, b.getY() + hy, wz, (r.nextDouble() - 0.5) * 0.06, 0.04 + r.nextDouble() * 0.05, (r.nextDouble() - 0.5) * 0.06);
            }
        }
        // ควันแดงจากแขนเงา
        if (ph >= 2 && t % 4 == 0) {
            float yaw = b.yBodyRot * Mth.DEG_TO_RAD;
            double back = 1.4;
            double bx = b.getX() + Math.sin(yaw) * back + (r.nextDouble() - 0.5) * 3.5;
            double bz = b.getZ() - Math.cos(yaw) * back + (r.nextDouble() - 0.5) * 3.5;
            ClientFx.spawn(ModRegistry.P_SMOKE.get(), bx, b.getY() + 1.5 + r.nextDouble() * 3.5, bz, 0, 0.02, 0);
        }
        // ขอบอาณาเขตเงาแดง
        if (b.isDomainActive() && t % 3 == 0) {
            Vec3 c = b.domainCenter();
            double a = r.nextDouble() * Math.PI * 2;
            double x = c.x + Math.cos(a) * CrimsonShadowBoss.DOMAIN_RADIUS, z = c.z + Math.sin(a) * CrimsonShadowBoss.DOMAIN_RADIUS;
            ClientFx.spawn(ModRegistry.P_CUBE.get(), x, c.y + 0.2, z, 0, 0.05 + r.nextDouble() * 0.05, 0);
        }
    }
}

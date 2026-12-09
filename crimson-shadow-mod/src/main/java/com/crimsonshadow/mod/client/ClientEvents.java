package com.crimsonshadow.mod.client;

import com.crimsonshadow.mod.CSConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.Mth;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;

/** อีเวนต์ฝั่งไคลเอนต์ (Forge bus): กล้อง จอสั่น FOV สีหมอก เรนเดอร์เอฟเฟกต์โลก */
public class ClientEvents {
    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase == TickEvent.Phase.END) {
            ClientFx.clientTick();
        }
    }

    @SubscribeEvent
    public void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        ClientFx.reset();
        ShaderFx.close();
    }

    @SubscribeEvent
    public void onCamera(ViewportEvent.ComputeCameraAngles e) {
        if (!CSConfig.FX_SCREEN_SHAKE.get()) {
            return;
        }
        float s = ClientFx.currentShake() * CSConfig.SHAKE_SCALE.get().floatValue();
        if (s <= 0.001f) {
            return;
        }
        float t = ClientFx.tick + (float) e.getPartialTick();
        e.setYaw(e.getYaw() + Mth.sin(t * 2.7f) * s * 1.6f);
        e.setPitch(e.getPitch() + Mth.sin(t * 3.3f + 1.7f) * s * 1.3f);
        e.setRoll(e.getRoll() + Mth.sin(t * 2.1f + 0.4f) * s * 1.0f);
    }

    @SubscribeEvent
    public void onFov(ViewportEvent.ComputeFov e) {
        if (!CSConfig.FX_FOV.get()) {
            return;
        }
        float f = ClientFx.currentFov();
        if (Math.abs(f) > 0.01f) {
            e.setFOV(e.getFOV() + f);
        }
    }

    /** สีหมอก/ท้องฟ้าในพื้นที่ต่อสู้เปลี่ยนเป็นแดงตามเฟส */
    @SubscribeEvent
    public void onFogColor(ViewportEvent.ComputeFogColor e) {
        if (!CSConfig.FX_SKY_TINT.get() || ClientFx.sky < 0.01f) {
            return;
        }
        float k = ClientFx.sky;
        e.setRed(Mth.lerp(k, e.getRed(), 0.62f));
        e.setGreen(Mth.lerp(k, e.getGreen(), 0.04f));
        e.setBlue(Mth.lerp(k, e.getBlue(), 0.05f));
    }

    @SubscribeEvent
    public void onRenderStage(RenderLevelStageEvent e) {
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            WorldFxRenderer.render(e);
        } else if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            ShaderFx.render(e.getPartialTick());
        }
    }

    /** ซ่อนบอสบาร์วานิลลาของบอสตัวนี้ (ใช้บอสบาร์กรอบทอง-แดงของมอดแทน) */
    @SubscribeEvent
    public void onBossBar(CustomizeGuiOverlayEvent.BossEventProgress e) {
        if (CSConfig.FX_BOSSBAR.get() && e.getBossEvent().getName().getContents() instanceof TranslatableContents tc
                && tc.getKey().equals("entity.crimsonshadow.crimson_shadow")) {
            e.setCanceled(true);
            e.setIncrement(0);
        }
    }
}

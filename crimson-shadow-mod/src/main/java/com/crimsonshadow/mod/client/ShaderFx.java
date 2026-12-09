package com.crimsonshadow.mod.client;

import com.crimsonshadow.mod.CSConfig;
import com.crimsonshadow.mod.CrimsonShadowMod;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.ModList;

/**
 * post-processing แบบวานิลลา (PostChain): คลื่นบิดภาพ + แสงแตกสีเล็กน้อยตอนกระแทกพื้น
 * ปิดอัตโนมัติเมื่อมี Iris/Oculus หรือเมื่อเกิดข้อผิดพลาดใด ๆ (ห้ามทำให้เกมคราช)
 */
public final class ShaderFx {
    private static PostChain chain;
    private static PostPass pass;
    private static boolean failed;
    private static int lastW = -1, lastH = -1;
    private static final boolean SHADER_MOD = ModList.get() != null && (ModList.get().isLoaded("oculus") || ModList.get().isLoaded("iris"));

    private ShaderFx() {
    }

    private static boolean enabled() {
        return !failed && !SHADER_MOD && CSConfig.FX_POST_SHADER.get();
    }

    public static void tick() {
        if (chain != null && !enabled()) {
            close();
        }
    }

    public static void close() {
        if (chain != null) {
            try {
                chain.close();
            } catch (Exception ignored) {
            }
            chain = null;
            pass = null;
        }
    }

    public static void render(float partial) {
        if (!enabled() || ClientFx.currentShock() <= 0f) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        try {
            RenderTarget main = mc.getMainRenderTarget();
            if (chain == null) {
                chain = new PostChain(mc.getTextureManager(), mc.getResourceManager(), main,
                        new ResourceLocation(CrimsonShadowMod.MODID, "shaders/post/crimson_shock.json"));
                int w0 = mc.getWindow().getWidth(), h0 = mc.getWindow().getHeight();
                chain.addTempTarget("swap", w0, h0);
                pass = chain.addPass(CrimsonShadowMod.MODID + ":crimson_shock", main, chain.getTempTarget("swap"));
                chain.addPass("blit", chain.getTempTarget("swap"), main);
                lastW = lastH = -1;
            }
            int w = mc.getWindow().getWidth(), h = mc.getWindow().getHeight();
            if (w != lastW || h != lastH) {
                chain.resize(w, h);
                lastW = w;
                lastH = h;
            }
            float fade = ClientFx.shockFade();
            pass.getEffect().safeGetUniform("Strength").set(ClientFx.currentShock() * fade);
            pass.getEffect().safeGetUniform("Radius").set(ClientFx.shockRadius(partial));
            pass.getEffect().safeGetUniform("Aberration").set(6f * ClientFx.currentShock() * fade);
            RenderSystem.disableBlend();
            RenderSystem.disableDepthTest();
            RenderSystem.resetTextureMatrix();
            chain.process(partial);
            main.bindWrite(false);
            RenderSystem.enableDepthTest();
        } catch (Throwable t) {
            failed = true;
            CrimsonShadowMod.LOGGER.warn("Crimson Shadow post shader disabled: {}", t.toString());
            close();
        }
    }
}

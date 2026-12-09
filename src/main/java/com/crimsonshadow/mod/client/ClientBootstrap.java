package com.crimsonshadow.mod.client;

import com.crimsonshadow.mod.ModRegistry;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/** ลงทะเบียนทุกอย่างฝั่งไคลเอนต์ (เรียกผ่าน DistExecutor เท่านั้น) */
public final class ClientBootstrap {
    private ClientBootstrap() {
    }

    public static void init() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        bus.addListener(ClientBootstrap::onRenderers);
        bus.addListener(ClientBootstrap::onParticles);
        bus.addListener(ClientBootstrap::onOverlays);
        MinecraftForge.EVENT_BUS.register(new ClientEvents());
    }

    private static void onRenderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(ModRegistry.BOSS.get(), ModRenderers.BossRenderer::new);
        e.registerEntityRenderer(ModRegistry.CLONE.get(), ModRenderers.CloneRenderer::new);
        e.registerEntityRenderer(ModRegistry.AFTERIMAGE.get(), ModRenderers.AfterimageRenderer::new);
        e.registerEntityRenderer(ModRegistry.CLAW.get(), ModRenderers.ClawRenderer::new);
    }

    private static void onParticles(RegisterParticleProvidersEvent e) {
        e.registerSpriteSet(ModRegistry.P_CUBE.get(), s -> new FxParticle.Provider(s, 0));
        e.registerSpriteSet(ModRegistry.P_GOLD.get(), s -> new FxParticle.Provider(s, 1));
        e.registerSpriteSet(ModRegistry.P_SMOKE.get(), s -> new FxParticle.Provider(s, 2));
        e.registerSpriteSet(ModRegistry.P_RUBBLE.get(), s -> new FxParticle.Provider(s, 3));
    }

    private static void onOverlays(RegisterGuiOverlaysEvent e) {
        e.registerAboveAll("crimson_fx", FxOverlay::renderFx);
        e.registerAboveAll("crimson_bossbar", FxOverlay::renderBossBar);
    }
}

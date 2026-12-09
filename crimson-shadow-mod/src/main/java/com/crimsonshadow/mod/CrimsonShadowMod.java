package com.crimsonshadow.mod;

import com.crimsonshadow.mod.client.ClientBootstrap;
import com.crimsonshadow.mod.entity.AfterimageEntity;
import com.crimsonshadow.mod.entity.CrimsonShadowBoss;
import com.crimsonshadow.mod.entity.ShadowCloneEntity;
import com.crimsonshadow.mod.net.Net;
import com.mojang.logging.LogUtils;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * Crimson Shadow Guardian (ผู้พิทักษ์เงาแดงแห่งโลกบล็อก)
 * entity id: crimsonshadow:crimson_shadow
 */
@Mod(CrimsonShadowMod.MODID)
public class CrimsonShadowMod {
    public static final String MODID = "crimsonshadow";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CrimsonShadowMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        CSConfig.register();
        ModRegistry.register(bus);
        Net.init();
        bus.addListener(this::onAttributes);
        MinecraftForge.EVENT_BUS.register(new ServerEvents());
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientBootstrap::init);
    }

    private void onAttributes(EntityAttributeCreationEvent e) {
        e.put(ModRegistry.BOSS.get(), CrimsonShadowBoss.createAttributes().build());
        e.put(ModRegistry.CLONE.get(), ShadowCloneEntity.createAttributes().build());
    }
}

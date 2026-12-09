package com.crimsonshadow.mod;

import com.crimsonshadow.mod.world.BlockRestorer;
import com.crimsonshadow.mod.world.DebrisManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class ServerEvents {
    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) {
            return;
        }
        DebrisManager.tick();
        for (ServerLevel level : e.getServer().getAllLevels()) {
            BlockRestorer.get(level).tick(level);
        }
    }

    /** เศษบล็อกที่ค้างในเซฟ (ไม่ได้อยู่ในรายการใช้งาน) ให้ลบทิ้งทันที */
    @SubscribeEvent
    public void onJoin(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide()) {
            return;
        }
        if (e.getEntity() instanceof Display.BlockDisplay d && d.getTags().contains(DebrisManager.TAG) && !DebrisManager.isLive(d.getUUID())) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onStopping(ServerStoppingEvent e) {
        DebrisManager.clearAll();
        for (ServerLevel level : e.getServer().getAllLevels()) {
            BlockRestorer.get(level).restoreAllNow(level);
        }
    }
}

package com.crimsonshadow.mod.client;

import com.crimsonshadow.mod.CSConfig;
import com.crimsonshadow.mod.entity.ClawProjectileEntity;
import com.crimsonshadow.mod.entity.CrimsonShadowBoss;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/** เก็บตำแหน่งย้อนหลังของบอสตอนพุ่งและกรงเล็บ เพื่อวาดเป็นแถบสีแดงที่จางลง */
public final class TrailManager {
    public static class Trail {
        public final ArrayDeque<Vec3> pts = new ArrayDeque<>();
        public boolean boss;
    }

    public static final Map<Integer, Trail> TRAILS = new HashMap<>();

    private TrailManager() {
    }

    public static void clear() {
        TRAILS.clear();
    }

    public static void tick(ClientLevel level) {
        if (!CSConfig.FX_TRAILS.get()) {
            TRAILS.clear();
            return;
        }
        Set<Integer> fed = new HashSet<>();
        for (Entity e : level.entitiesForRendering()) {
            if (e instanceof CrimsonShadowBoss b && b.isTrailing()) {
                add(e, true, 18, fed);
            } else if (e instanceof ClawProjectileEntity) {
                add(e, false, 14, fed);
            }
        }
        for (Iterator<Map.Entry<Integer, Trail>> it = TRAILS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Trail> en = it.next();
            if (!fed.contains(en.getKey())) {
                en.getValue().pts.pollFirst();
                en.getValue().pts.pollFirst();
                if (en.getValue().pts.isEmpty()) {
                    it.remove();
                }
            }
        }
    }

    private static void add(Entity e, boolean boss, int max, Set<Integer> fed) {
        Trail t = TRAILS.computeIfAbsent(e.getId(), k -> new Trail());
        t.boss = boss;
        t.pts.addLast(e.position());
        while (t.pts.size() > max) {
            t.pts.pollFirst();
        }
        fed.add(e.getId());
    }
}

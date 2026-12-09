package com.crimsonshadow.mod.world;

import com.crimsonshadow.mod.CSConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * เศษบล็อกลอยด้วย Display Entity (BlockDisplay) - ควบคุมการเคลื่อนที่ฝั่งเซิร์ฟเวอร์ มีอายุสั้น
 * ถ้าเอนทิตีหลงเหลือในเซฟ (เช่นคราช) จะถูกลบตอนโหลดเข้าโลกผ่าน ServerEvents
 */
public final class DebrisManager {
    public static final String TAG = "crimson_debris";
    private static final Set<UUID> LIVE = ConcurrentHashMap.newKeySet();
    private static final List<Debris> ACTIVE = new ArrayList<>();

    private static class Debris {
        Display.BlockDisplay entity;
        Vec3 vel;
        double gravity;
        int life;
        double killY;
    }

    private DebrisManager() {
    }

    public static boolean isLive(UUID id) {
        return LIVE.contains(id);
    }

    private static ListTag floats(float... v) {
        ListTag l = new ListTag();
        for (float f : v) {
            l.add(FloatTag.valueOf(f));
        }
        return l;
    }

    public static void spawn(ServerLevel level, BlockState state, Vec3 pos, Vec3 vel, float sx, float sy, float sz, int life, double gravity, double killY) {
        if (!CSConfig.DEBRIS_ENTITIES.get() || ACTIVE.size() >= CSConfig.MAX_DEBRIS.get() || state.isAir()) {
            return;
        }
        Display.BlockDisplay d = EntityType.BLOCK_DISPLAY.create(level);
        if (d == null) {
            return;
        }
        CompoundTag tag = new CompoundTag();
        tag.put("block_state", NbtUtils.writeBlockState(state));
        CompoundTag tr = new CompoundTag();
        tr.put("translation", floats(-sx / 2f, 0f, -sz / 2f));
        tr.put("left_rotation", floats(0f, 0f, 0f, 1f));
        tr.put("scale", floats(sx, sy, sz));
        tr.put("right_rotation", floats(0f, 0f, 0f, 1f));
        tag.put("transformation", tr);
        tag.putInt("interpolation_duration", 0);
        d.load(tag);
        d.setPos(pos.x, pos.y, pos.z);
        d.setNoGravity(true);
        d.addTag(TAG);
        Debris deb = new Debris();
        deb.entity = d;
        deb.vel = vel;
        deb.gravity = gravity;
        deb.life = life;
        deb.killY = killY;
        LIVE.add(d.getUUID());
        level.addFreshEntity(d);
        ACTIVE.add(deb);
    }

    public static void tick() {
        Iterator<Debris> it = ACTIVE.iterator();
        while (it.hasNext()) {
            Debris d = it.next();
            Entity e = d.entity;
            d.life--;
            if (e.isRemoved() || d.life <= 0 || e.getY() < d.killY) {
                kill(d);
                it.remove();
                continue;
            }
            d.vel = new Vec3(d.vel.x * 0.98, d.vel.y - d.gravity, d.vel.z * 0.98);
            e.setPos(e.getX() + d.vel.x, e.getY() + d.vel.y, e.getZ() + d.vel.z);
        }
    }

    private static void kill(Debris d) {
        LIVE.remove(d.entity.getUUID());
        if (!d.entity.isRemoved()) {
            d.entity.discard();
        }
    }

    public static void clearAll() {
        for (Debris d : ACTIVE) {
            kill(d);
        }
        ACTIVE.clear();
    }

    public static int count() {
        return ACTIVE.size();
    }
}

package com.crimsonshadow.mod;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.RegistryObject;

/**
 * เสียงของบอส: แต่ละเสียงมี 3 ชั้น (name, name_b, name_c) ผสมเสียงวานิลลาแบบทุ้มหนัก
 * ตั้งค่าใน assets/crimsonshadow/sounds.json  (แทนด้วยไฟล์ .ogg ของตัวเองได้ ดู sounds/README_replace_with_ogg.txt)
 */
public final class Sfx {
    public static final String[] NAMES = {
            "spawn", "rush_charge", "rush_dash", "rush_explode", "barrage_raise", "punch", "grasp_extend", "grasp_slam", "slam_jump", "slam_impact",
            "storm_step", "claw_throw", "claw_catch", "legion_summon", "legion_strike", "lash", "spear_warn", "spear_impact", "domain_open",
            "ult_charge", "ult_teleport", "ult_final", "phase2", "phase3", "hurt", "death",
            "voice_start", "voice_rush", "voice_barrage", "voice_p2", "voice_legion", "voice_p3", "voice_ult", "voice_death"};
    public static final String[] SUFFIX = {"", "_b", "_c"};

    private Sfx() {
    }

    public static void play(Level level, Vec3 p, String name, float vol, float pitch) {
        if (level.isClientSide) {
            return;
        }
        for (String s : SUFFIX) {
            RegistryObject<SoundEvent> ro = ModRegistry.SOUND_MAP.get(name + s);
            if (ro != null) {
                level.playSound(null, p.x, p.y, p.z, ro.get(), SoundSource.HOSTILE, vol, pitch * (0.96f + level.random.nextFloat() * 0.08f));
            }
        }
    }

    public static void play(Level level, Vec3 p, String name) {
        play(level, p, name, 2.5f, 1.0f);
    }
}

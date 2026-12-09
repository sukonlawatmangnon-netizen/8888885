package com.crimsonshadow.mod;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

/** ไฟล์คอนฟิกทั้งหมด: config/crimsonshadow-common.toml (เซิร์ฟเวอร์) และ crimsonshadow-client.toml (ฝั่งผู้เล่น) */
public final class CSConfig {
    public static final ForgeConfigSpec COMMON_SPEC;
    public static final ForgeConfigSpec CLIENT_SPEC;

    // ---- common (server)
    public static final ForgeConfigSpec.DoubleValue HEALTH_MULT, DAMAGE_MULT;
    public static final ForgeConfigSpec.DoubleValue BASE_HEALTH, ARMOR, TOUGHNESS, WALK_SPEED, RUN_SPEED, PUNCH_DAMAGE;
    public static final ForgeConfigSpec.BooleanValue HIT_CAP_ENABLED;
    public static final ForgeConfigSpec.DoubleValue CAP_P1, CAP_P2, CAP_P3;
    public static final ForgeConfigSpec.BooleanValue BREAK_BLOCKS, DEBRIS_ENTITIES, LIGHT_BLOCKS, AFTERIMAGE_ENTITIES, DOMAIN_ECHO, ENABLE_ULTIMATE, ENABLE_DOMAIN;
    public static final ForgeConfigSpec.IntValue MAX_BLOCK_CHANGES, RESTORE_SECONDS, MAX_DEBRIS, MAX_AFTERIMAGES, XP_REWARD, CRYSTAL_MIN, CRYSTAL_MAX;

    // ---- client
    public enum Quality {
        LOW(120, 40), MEDIUM(420, 56), HIGH(1200, 80), ULTRA(3200, 112);
        public final int particlesPerSecond;
        public final int maxDistance;

        Quality(int pps, int dist) {
            this.particlesPerSecond = pps;
            this.maxDistance = dist;
        }
    }

    public static final ForgeConfigSpec.EnumValue<Quality> QUALITY;
    public static final ForgeConfigSpec.BooleanValue AUTO_REDUCE, FX_PARTICLES, FX_TRAILS, FX_AFTERIMAGE_RENDER, FX_SCREEN_SHAKE, FX_VIGNETTE, FX_FOV, FX_HITSTOP,
            FX_BARS, FX_SKY_TINT, FX_POST_SHADER, FX_SUBTITLE, FX_BOSSBAR, FX_TITLE;
    public static final ForgeConfigSpec.DoubleValue SHAKE_SCALE;

    static {
        ForgeConfigSpec.Builder c = new ForgeConfigSpec.Builder();
        c.comment("Crimson Shadow Guardian - server settings").push("boss");
        HEALTH_MULT = c.comment("Health multiplier (x BaseHealth)").defineInRange("healthMultiplier", 1.0, 0.05, 1000.0);
        DAMAGE_MULT = c.comment("Damage multiplier for every boss attack").defineInRange("damageMultiplier", 1.0, 0.0, 100.0);
        BASE_HEALTH = c.defineInRange("baseHealth", 6000.0, 20.0, 1.0E7);
        ARMOR = c.defineInRange("armor", 20.0, 0.0, 30.0);
        TOUGHNESS = c.defineInRange("armorToughness", 12.0, 0.0, 20.0);
        WALK_SPEED = c.comment("Walk speed (boss units, 0.45 = default)").defineInRange("walkSpeed", 0.45, 0.05, 3.0);
        RUN_SPEED = c.comment("Run speed used by Shadow Storm Step").defineInRange("runSpeed", 0.7, 0.05, 4.0);
        PUNCH_DAMAGE = c.comment("Single punch damage (melee fallback / attribute)").defineInRange("punchDamage", 35.0, 0.0, 10000.0);
        c.pop();
        c.comment("Per-hit damage cap, percent of max health").push("hitCap");
        HIT_CAP_ENABLED = c.define("enabled", true);
        CAP_P1 = c.defineInRange("phase1Percent", 2.0, 0.01, 100.0);
        CAP_P2 = c.defineInRange("phase2Percent", 1.5, 0.01, 100.0);
        CAP_P3 = c.defineInRange("phase3Percent", 1.0, 0.01, 100.0);
        c.pop();
        c.comment("World / effects (server side)").push("world");
        BREAK_BLOCKS = c.comment("true = boss attacks really break blocks (restored after the fight). false = effects only.").define("breakBlocks", true);
        MAX_BLOCK_CHANGES = c.comment("Max blocks changed at the same time").defineInRange("maxBlockChanges", 3000, 0, 100000);
        RESTORE_SECONDS = c.comment("Seconds before a damaged block is restored").defineInRange("restoreSeconds", 25, 1, 3600);
        DEBRIS_ENTITIES = c.comment("Flying debris using Display entities").define("debrisEntities", true);
        MAX_DEBRIS = c.defineInRange("maxDebris", 90, 0, 1000);
        LIGHT_BLOCKS = c.comment("Temporary light blocks during flashes").define("lightBlocks", true);
        AFTERIMAGE_ENTITIES = c.comment("Visual afterimage entities").define("afterimages", true);
        MAX_AFTERIMAGES = c.defineInRange("maxAfterimages", 18, 0, 200);
        DOMAIN_ECHO = c.comment("Phase 3 domain: afterimage echo attacks").define("domainEcho", true);
        ENABLE_DOMAIN = c.define("enableDomain", true);
        ENABLE_ULTIMATE = c.define("enableUltimate", true);
        c.pop();
        c.push("drops");
        XP_REWARD = c.defineInRange("xp", 12000, 0, 10000000);
        CRYSTAL_MIN = c.defineInRange("crystalMin", 3, 0, 64);
        CRYSTAL_MAX = c.defineInRange("crystalMax", 5, 0, 64);
        c.pop();
        COMMON_SPEC = c.build();

        ForgeConfigSpec.Builder k = new ForgeConfigSpec.Builder();
        k.comment("Crimson Shadow Guardian - client effects").push("effects");
        QUALITY = k.comment("LOW / MEDIUM / HIGH / ULTRA : limits particles per second and distance").defineEnum("quality", Quality.HIGH);
        AUTO_REDUCE = k.comment("Automatically reduce effects when FPS drops").define("autoReduceOnLowFps", true);
        FX_PARTICLES = k.define("particles", true);
        FX_TRAILS = k.define("trails", true);
        FX_AFTERIMAGE_RENDER = k.define("afterimageRender", true);
        FX_SCREEN_SHAKE = k.define("screenShake", true);
        SHAKE_SCALE = k.defineInRange("screenShakeScale", 1.0, 0.0, 3.0);
        FX_VIGNETTE = k.define("redVignette", true);
        FX_FOV = k.define("fovPunch", true);
        FX_HITSTOP = k.define("hitStop", true);
        FX_BARS = k.define("cinematicBars", true);
        FX_SKY_TINT = k.define("skyFogTint", true);
        FX_POST_SHADER = k.comment("Post shader (auto disabled with Iris/Oculus)").define("postShader", true);
        FX_SUBTITLE = k.define("bossSubtitles", true);
        FX_BOSSBAR = k.define("customBossBar", true);
        FX_TITLE = k.define("titleText", true);
        k.pop();
        CLIENT_SPEC = k.build();
    }

    private CSConfig() {
    }

    public static void register() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, COMMON_SPEC, "crimsonshadow-common.toml");
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, CLIENT_SPEC, "crimsonshadow-client.toml");
    }
}

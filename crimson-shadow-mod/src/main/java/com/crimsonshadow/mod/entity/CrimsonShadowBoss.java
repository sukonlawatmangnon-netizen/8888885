package com.crimsonshadow.mod.entity;

import com.crimsonshadow.mod.CSConfig;
import com.crimsonshadow.mod.ModRegistry;
import com.crimsonshadow.mod.Sfx;
import com.crimsonshadow.mod.client.ClientHooks;
import com.crimsonshadow.mod.net.Fx;
import com.crimsonshadow.mod.world.BlockRestorer;
import com.crimsonshadow.mod.world.DebrisManager;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * ผู้พิทักษ์เงาแดงแห่งโลกบล็อก (Crimson Shadow Guardian) - "ราชันหมัดเงา"
 * ตรรกะการต่อสู้ทั้งหมดทำงานฝั่งเซิร์ฟเวอร์ใน customServerAiStep (state machine) ไม่ใช้ vanilla goal
 */
public class CrimsonShadowBoss extends Monster implements GeoEntity {
    public static final EntityDataAccessor<Integer> D_PHASE = SynchedEntityData.defineId(CrimsonShadowBoss.class, EntityDataSerializers.INT);
    public static final EntityDataAccessor<Integer> D_STATE = SynchedEntityData.defineId(CrimsonShadowBoss.class, EntityDataSerializers.INT);
    public static final EntityDataAccessor<Integer> D_FLASH = SynchedEntityData.defineId(CrimsonShadowBoss.class, EntityDataSerializers.INT);
    public static final EntityDataAccessor<Integer> D_MOVE = SynchedEntityData.defineId(CrimsonShadowBoss.class, EntityDataSerializers.INT);
    public static final EntityDataAccessor<Boolean> D_TRAIL = SynchedEntityData.defineId(CrimsonShadowBoss.class, EntityDataSerializers.BOOLEAN);
    public static final EntityDataAccessor<Boolean> D_DOMAIN = SynchedEntityData.defineId(CrimsonShadowBoss.class, EntityDataSerializers.BOOLEAN);
    public static final EntityDataAccessor<BlockPos> D_DOMAIN_POS = SynchedEntityData.defineId(CrimsonShadowBoss.class, EntityDataSerializers.BLOCK_POS);

    public static final int ST_NORMAL = 0, ST_DEAD = 30;
    public static final float DOMAIN_RADIUS = 25f;
    public static final float ULT_RADIUS = 12f;
    public static final String ANIM_PREFIX = "animation.crimson_shadow.";
    public static final String[] ANIMS = {"idle", "walk", "run", "dash", "flurry", "grab", "ground_slam", "whip", "claw_throw", "summon_clones",
            "sky_spears", "domain_cast", "phase2_transform", "phase3_transform", "ultimate_charge", "ultimate_strike", "death"};

    // subtitle line ids (ตรงกับ lang crimsonshadow.line.*)
    public static final int L_START = 0, L_RUSH = 1, L_BARRAGE = 2, L_P2 = 3, L_LEGION = 4, L_P3 = 5, L_ULT = 6, L_DEATH = 7;

    public enum Atk {
        RUSH("dash", 18, 14, 120, 1), BARRAGE("flurry", 32, 8, 160, 1), GRASP("grab", 28, 14, 240, 1), SLAM("ground_slam", 34, 18, 200, 1),
        STORM(null, 120, 20, 320, 2), CLAW("claw_throw", 32, 12, 240, 2), LEGION("summon_clones", 24, 12, 360, 2), LASH("whip", 22, 8, 140, 2),
        SPEARS("sky_spears", 40, 14, 400, 2), DOMAIN("domain_cast", 48, 0, 99999, 3), ULT(null, 112, 24, 900, 3);
        public final String anim;
        public final int len, recovery, cooldown, minPhase;

        Atk(String anim, int len, int recovery, int cooldown, int minPhase) {
            this.anim = anim;
            this.len = len;
            this.recovery = recovery;
            this.cooldown = cooldown;
            this.minPhase = minPhase;
        }
    }

    private static final Map<Atk, Atk[]> COMBO = new HashMap<>();

    static {
        COMBO.put(Atk.RUSH, new Atk[]{Atk.BARRAGE, Atk.LASH});
        COMBO.put(Atk.GRASP, new Atk[]{Atk.SLAM});
        COMBO.put(Atk.CLAW, new Atk[]{Atk.RUSH});
        COMBO.put(Atk.LEGION, new Atk[]{Atk.SPEARS});
        COMBO.put(Atk.LASH, new Atk[]{Atk.BARRAGE, Atk.RUSH});
        COMBO.put(Atk.SLAM, new Atk[]{Atk.LASH, Atk.CLAW});
        COMBO.put(Atk.BARRAGE, new Atk[]{Atk.GRASP, Atk.RUSH});
        COMBO.put(Atk.SPEARS, new Atk[]{Atk.STORM, Atk.RUSH});
        COMBO.put(Atk.STORM, new Atk[]{Atk.SLAM, Atk.CLAW});
    }

    private static class Task {
        int t;
        final Runnable r;

        Task(int t, Runnable r) {
            this.t = t;
            this.r = r;
        }
    }

    private static class Wave {
        Vec3 origin, dir;
        int tick;
        final Set<UUID> hit = new HashSet<>();
    }

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossEvent = new ServerBossEvent(Component.translatable("entity.crimsonshadow.crimson_shadow"),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);

    // runtime state (server)
    private Atk atk;
    private Atk last;
    private float atkT;
    private int t = 0, prevT = -1;
    private int recovery, gap, pullCd, ultRollCd, voiceCd, effectResist, hurtSfxCd, idleNoPlayer;
    private final int[] cd = new int[Atk.values().length];
    private final List<Task> tasks = new ArrayList<>();
    private final List<Wave> waves = new ArrayList<>();
    private final Set<UUID> hitSet = new HashSet<>();
    private final Map<UUID, Integer> hitCd = new HashMap<>();
    private final Map<UUID, Float> dmgMap = new HashMap<>();
    private final List<LivingEntity> grabbed = new ArrayList<>();
    private final List<Vec3> spearPts = new ArrayList<>();
    private final List<AfterimageEntity> afterimages = new ArrayList<>();
    private final List<ShadowCloneEntity> clones = new ArrayList<>();
    private final List<ClawProjectileEntity> claws = new ArrayList<>();
    private UUID targetId;
    private Vec3 aim = new Vec3(0, 0, 1), aimPos = Vec3.ZERO, stormCenter = Vec3.ZERO, ultCenter = Vec3.ZERO;
    private double lockDist;
    private boolean pullGrasp, slamDove, slamLanded, domainCast, ultDone, introDone;
    private int stormDir = 1, chargeFrom = -1, chargeTo = -1;
    private Vec3 chargeDir = Vec3.ZERO;
    private float ultMark = -1f;
    private int ultCd;
    private int transformTo, transformT, invulTicks;
    private String lastAnim = "idle";

    public CrimsonShadowBoss(EntityType<? extends CrimsonShadowBoss> type, Level level) {
        super(type, level);
        this.xpReward = 0;
        this.setMaxUpStep(1.5f);
        this.setPersistenceRequired();
        if (!level.isClientSide) {
            applyConfigAttributes();
            setHealth(getMaxHealth());
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 6000.0)
                .add(Attributes.ARMOR, 20.0)
                .add(Attributes.ARMOR_TOUGHNESS, 12.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.16)
                .add(Attributes.ATTACK_DAMAGE, 35.0)
                .add(Attributes.FOLLOW_RANGE, 64.0);
    }

    /** ค่าจากคอนฟิก (สเกลความเร็ว: 0.45 ในคอนฟิก = 0.1575 attribute ~ 5 บล็อก/วินาที) */
    private void applyConfigAttributes() {
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(CSConfig.BASE_HEALTH.get() * CSConfig.HEALTH_MULT.get());
        getAttribute(Attributes.ARMOR).setBaseValue(CSConfig.ARMOR.get());
        getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(CSConfig.TOUGHNESS.get());
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(CSConfig.PUNCH_DAMAGE.get());
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        updateSpeedAttribute();
    }

    private void updateSpeedAttribute() {
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(CSConfig.WALK_SPEED.get() * 0.35 * speed());
    }

    // ------------------------------------------------------------------ data
    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(D_PHASE, 1);
        entityData.define(D_STATE, ST_NORMAL);
        entityData.define(D_FLASH, 0);
        entityData.define(D_MOVE, 0);
        entityData.define(D_TRAIL, false);
        entityData.define(D_DOMAIN, false);
        entityData.define(D_DOMAIN_POS, BlockPos.ZERO);
    }

    public int getPhase() {
        return entityData.get(D_PHASE);
    }

    public int getFlash() {
        return entityData.get(D_FLASH);
    }

    public boolean isDomainActive() {
        return entityData.get(D_DOMAIN);
    }

    public Vec3 domainCenter() {
        BlockPos p = entityData.get(D_DOMAIN_POS);
        return new Vec3(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
    }

    public boolean isTrailing() {
        return entityData.get(D_TRAIL);
    }

    public boolean isInvulnerableNow() {
        return invulTicks > 0;
    }

    public float speed() {
        int p = getPhase();
        return p >= 3 ? 1.5f : (p == 2 ? 1.2f : 1.0f);
    }

    private int rt(int baseTicks) {
        return Math.max(1, Math.round(baseTicks / speed()));
    }

    private void flash(int ticks) {
        entityData.set(D_FLASH, ticks);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Phase", getPhase());
        tag.putBoolean("Intro", introDone);
        tag.putBoolean("Domain", isDomainActive());
        tag.putLong("DomainPos", entityData.get(D_DOMAIN_POS).asLong());
        tag.putBoolean("DomainCast", domainCast);
        tag.putBoolean("UltDone", ultDone);
        tag.putFloat("UltMark", ultMark);
        tag.putInt("UltCd", ultCd);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(D_PHASE, Math.max(1, Math.min(3, tag.getInt("Phase"))));
        introDone = tag.getBoolean("Intro");
        entityData.set(D_DOMAIN, tag.getBoolean("Domain"));
        entityData.set(D_DOMAIN_POS, BlockPos.of(tag.getLong("DomainPos")));
        domainCast = tag.getBoolean("DomainCast");
        ultDone = tag.getBoolean("UltDone");
        ultMark = tag.contains("UltMark") ? tag.getFloat("UltMark") : -1f;
        ultCd = tag.getInt("UltCd");
        if (hasCustomName()) {
            bossEvent.setName(getDisplayName());
        }
        updateSpeedAttribute();
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        bossEvent.setName(getDisplayName());
    }

    @Override
    public void startSeenByPlayer(ServerPlayer p) {
        super.startSeenByPlayer(p);
        bossEvent.addPlayer(p);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer p) {
        super.stopSeenByPlayer(p);
        bossEvent.removePlayer(p);
    }

    // ------------------------------------------------------------------ misc overrides
    @Override
    protected void registerGoals() {
    }

    @Override
    public void checkDespawn() {
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canChangeDimensions() {
        return false;
    }

    @Override
    public boolean canBeLeashed(Player p) {
        return false;
    }

    @Override
    protected boolean canRide(Entity e) {
        return false;
    }

    @Override
    public boolean isSensitiveToWater() {
        return false;
    }

    @Override
    public boolean causeFallDamage(float f, float m, DamageSource s) {
        return false;
    }

    @Override
    public boolean canBeAffected(MobEffectInstance eff) {
        return false;
    }

    /** ภูมิต้านสถานะ: พิษ/วิเธอร์/มืด/เสียสติ ฯลฯ ใช้ไม่ได้, สถานะหน่วงใช้ได้สั้น ๆ แล้วติดต้านต่อ ไม่ให้ล็อกตลอด */
    @Override
    public boolean addEffect(MobEffectInstance eff, @Nullable Entity source) {
        MobEffect m = eff.getEffect();
        if (m == MobEffects.MOVEMENT_SLOWDOWN || m == MobEffects.DIG_SLOWDOWN || m == MobEffects.WEAKNESS || m == MobEffects.GLOWING) {
            if (effectResist > 0) {
                return false;
            }
            effectResist = 160;
            return super.addEffect(new MobEffectInstance(m, Math.min(eff.getDuration(), 30), 0), source);
        }
        return false;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource s) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return null;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.WARDEN_STEP, 1.0f, 0.6f);
    }

    @Override
    public int getExperienceReward() {
        return 0;
    }

    @Override
    public boolean shouldDropExperience() {
        return false;
    }

    // ------------------------------------------------------------------ damage
    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide) {
            return false;
        }
        boolean bypass = src.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        if (!bypass) {
            if (invulTicks > 0 || isDeadOrDying()) {
                return false;
            }
            if (src.is(DamageTypeTags.IS_FIRE) || src.is(DamageTypeTags.IS_DROWNING) || src.is(DamageTypeTags.IS_FALL) || src.is(DamageTypes.IN_WALL)
                    || src.is(DamageTypes.CACTUS) || src.is(DamageTypes.WITHER) || src.is(DamageTypes.FREEZE) || src.is(DamageTypes.SWEET_BERRY_BUSH)
                    || src.is(DamageTypes.MAGIC) && src.getEntity() == null || src.is(DamageTypes.STALAGMITE) || src.is(DamageTypes.FALLING_BLOCK)) {
                return false;
            }
            if (src.is(DamageTypeTags.IS_EXPLOSION)) {
                amount *= 0.5f;
            }
            if (CSConfig.HIT_CAP_ENABLED.get()) {
                double pct = getPhase() >= 3 ? CSConfig.CAP_P3.get() : (getPhase() == 2 ? CSConfig.CAP_P2.get() : CSConfig.CAP_P1.get());
                amount = Math.min(amount, (float) (getMaxHealth() * pct / 100.0));
            }
            // ไม่ให้ข้ามเฟส: เลือดค้างเหนือเส้นเปลี่ยนเฟสเล็กน้อยจนกว่าฉากเปลี่ยนร่างจะเริ่ม
            float floor = getPhase() == 1 ? getMaxHealth() * 0.60f : (getPhase() == 2 ? getMaxHealth() * 0.25f : 0f);
            if (floor > 0 && getHealth() - amount < floor) {
                amount = Math.max(0f, getHealth() - floor + 0.5f);
            }
        }
        Entity atker = src.getEntity();
        if (atker instanceof Player p) {
            dmgMap.merge(p.getUUID(), amount, Float::sum);
        }
        if (hurtSfxCd <= 0 && amount > 0) {
            hurtSfxCd = 12;
            Sfx.play(level(), position().add(0, 3, 0), "hurt", 1.2f, 1.0f);
        }
        return super.hurt(src, amount);
    }

    @Override
    public void die(DamageSource src) {
        if (!level().isClientSide && !isDeadOrDying()) {
            entityData.set(D_STATE, ST_DEAD);
            entityData.set(D_TRAIL, false);
            setNoGravity(false);
            atk = null;
            tasks.clear();
            waves.clear();
            discardMinions();
            triggerAnim("main", "death" + (getPhase() >= 2 ? "_p2" : ""));
            Vec3 p = position();
            Sfx.play(level(), p.add(0, 3, 0), "voice_death", 3f, 1f);
            Fx.subtitle(level(), p, L_DEATH, 4f);
            Fx.shake(level(), p, 1.2f, 1.5f);
            Fx.vignette(level(), p, 0.5f, 2f);
        }
        super.die(src);
    }

    @Override
    protected void tickDeath() {
        ++deathTime;
        if (level().isClientSide) {
            return;
        }
        Vec3 p = position();
        if (deathTime == 20) {
            Sfx.play(level(), p.add(0, 3, 0), "death", 3f, 1f);
            Fx.burst(level(), p.add(0, 4.5, 0), Fx.B_CUBE, 120, 4f, 0.45f);
            Fx.burst(level(), p.add(0, 3, 0), Fx.B_SMOKE, 30, 3f, 0.2f);
            Fx.shake(level(), p, 1.5f, 1.5f);
        }
        if (deathTime == 45) {
            Fx.burst(level(), p.add(0, 2, 0), Fx.B_CUBE, 80, 3f, 0.5f);
            Fx.shake(level(), p, 1.0f, 1f);
        }
        if (deathTime == 55) {
            Fx.burst(level(), p.add(0, 1, 0), Fx.B_RUBBLE, 20, 2.5f, 0.2f);
            Fx.shake(level(), p, 2.2f, 0.8f);
            Sfx.play(level(), p, "slam_impact", 2.5f, 0.6f);
        }
        if (deathTime >= 80) {
            Fx.shake(level(), p, 2.8f, 1.2f);
            Fx.burst(level(), p.add(0, 3, 0), Fx.B_CUBE, 100, 4f, 0.6f);
            Fx.burst(level(), p.add(0, 3, 0), Fx.B_GOLD, 80, 4f, 0.5f);
            Sfx.play(level(), p, "ult_final", 2.5f, 0.7f);
            int n = CSConfig.CRYSTAL_MIN.get() + random.nextInt(Math.max(1, CSConfig.CRYSTAL_MAX.get() - CSConfig.CRYSTAL_MIN.get() + 1));
            if (n > 0) {
                spawnAtLocation(new ItemStack(ModRegistry.CRYSTAL.get(), n), 1.5f);
            }
            if (level() instanceof ServerLevel sl && CSConfig.XP_REWARD.get() > 0) {
                ExperienceOrb.award(sl, p.add(0, 1, 0), CSConfig.XP_REWARD.get());
            }
            discard();
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide && reason.shouldDestroy()) {
            cleanupArena();
        }
        super.remove(reason);
    }

    private void discardMinions() {
        for (ShadowCloneEntity c : clones) {
            if (!c.isRemoved()) {
                c.discard();
            }
        }
        for (ClawProjectileEntity c : claws) {
            if (!c.isRemoved()) {
                c.discard();
            }
        }
        for (AfterimageEntity a : afterimages) {
            if (!a.isRemoved()) {
                a.discard();
            }
        }
        clones.clear();
        claws.clear();
        afterimages.clear();
    }

    private void cleanupArena() {
        discardMinions();
        bossEvent.removeAllPlayers();
        if (level() instanceof ServerLevel sl) {
            BlockRestorer.get(sl).restoreSoon(sl);
        }
    }

    // ------------------------------------------------------------------ minion bookkeeping / helpers for other entities
    public int afterimageCount() {
        afterimages.removeIf(Entity::isRemoved);
        return afterimages.size();
    }

    public void trackAfterimage(AfterimageEntity a) {
        afterimages.add(a);
    }

    public void trackClaw(ClawProjectileEntity c) {
        claws.add(c);
    }

    @Nullable
    public LivingEntity getCurrentTarget() {
        return level() instanceof ServerLevel ? target() : null;
    }

    public boolean isVictim(LivingEntity e) {
        if (e == this || !e.isAlive() || e instanceof CrimsonShadowBoss || e instanceof ShadowCloneEntity || e instanceof Enemy) {
            return false;
        }
        return !(e instanceof Player p) || (!p.isCreative() && !p.isSpectator());
    }

    public List<LivingEntity> victimsIn(AABB box) {
        return level().getEntitiesOfClass(LivingEntity.class, box, this::isVictim);
    }

    public boolean hurtVictim(LivingEntity e, float base, boolean ignoreIframes) {
        float dmg = base * CSConfig.DAMAGE_MULT.get().floatValue();
        if (ignoreIframes) {
            e.invulnerableTime = 0;
        }
        boolean ok = e.hurt(damageSources().mobAttack(this), dmg);
        if (ok && dmg >= 45f) {
            Fx.hitstop(e, 70);
        }
        return ok;
    }

    public void launch(LivingEntity e, Vec3 v) {
        e.setDeltaMovement(v);
        e.hurtMarked = true;
        e.fallDistance = 0;
    }

    // ------------------------------------------------------------------ target
    @Nullable
    private LivingEntity target() {
        if (targetId == null || !(level() instanceof ServerLevel sl)) {
            return null;
        }
        Entity e = sl.getEntity(targetId);
        return e instanceof LivingEntity l && l.isAlive() && isVictim(l) ? l : null;
    }

    private void updateTarget() {
        if (tickCount % 10 != 0 && target() != null) {
            return;
        }
        List<Player> ps = level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(52), p -> isVictim(p));
        dmgMap.replaceAll((k, v) -> v * 0.97f);
        Player best = null;
        double bs = -1e9;
        for (Player p : ps) {
            double s = dmgMap.getOrDefault(p.getUUID(), 0f) * 6.0 - distanceTo(p);
            if (s > bs) {
                bs = s;
                best = p;
            }
        }
        targetId = best == null ? null : best.getUUID();
        idleNoPlayer = ps.isEmpty() ? idleNoPlayer + 10 : 0;
    }

    // ------------------------------------------------------------------ geometry helpers
    private static Vec3 hdir(Vec3 from, Vec3 to) {
        Vec3 d = new Vec3(to.x - from.x, 0, to.z - from.z);
        return d.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : d.normalize();
    }

    private void face(Vec3 dir) {
        float yaw = (float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG);
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
        yBodyRotO = yaw;
        yHeadRotO = yaw;
    }

    private void stopMove() {
        setDeltaMovement(0, getDeltaMovement().y, 0);
        getNavigation().stop();
    }

    private double groundY(double x, double z, double refY) {
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        for (int y = (int) Math.floor(refY) + 4; y > Math.floor(refY) - 10; y--) {
            mp.set(Mth.floor(x), y, Mth.floor(z));
            if (!level().getBlockState(mp).getCollisionShape(level(), mp).isEmpty()) {
                return y + 1.0;
            }
        }
        return refY;
    }

    private void schedule(int ticks, Runnable r) {
        tasks.add(new Task(ticks, r));
    }

    private boolean at(int n) {
        return prevT < n && t >= n;
    }

    private void say(int line, String sound, boolean force) {
        if (!force && voiceCd > 0) {
            return;
        }
        voiceCd = 260;
        Vec3 p = position();
        Sfx.play(level(), p.add(0, 4, 0), sound, 3f, 1f);
        Fx.subtitle(level(), p, line, 4f);
    }

    public void softBreak(Vec3 center, float radius, int maxHardness10) {
        if (!CSConfig.BREAK_BLOCKS.get() || !(level() instanceof ServerLevel sl)) {
            return;
        }
        BlockRestorer br = BlockRestorer.get(sl);
        int r = (int) Math.ceil(radius);
        int cx = Mth.floor(center.x), cz = Mth.floor(center.z), cy = Mth.floor(center.y);
        long delay = CSConfig.RESTORE_SECONDS.get() * 20L;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > radius * radius) {
                    continue;
                }
                BlockPos below = new BlockPos(cx + dx, cy - 1, cz + dz);
                BlockPos above = below.above();
                BlockState up = sl.getBlockState(above);
                if (!up.isAir() && up.getCollisionShape(sl, above).isEmpty()) {
                    br.replace(sl, above, Blocks.AIR.defaultBlockState(), delay, 10);
                }
                BlockState bs = sl.getBlockState(below);
                if (!bs.isAir() && !bs.getCollisionShape(sl, below).isEmpty()) {
                    BlockState rep = BlockRestorer.damagedVariant(bs);
                    if (rep.getBlock() != bs.getBlock()) {
                        br.replace(sl, below, rep, delay, maxHardness10);
                    }
                }
            }
        }
    }

    private void debris(Vec3 c, int count, double speed) {
        if (!(level() instanceof ServerLevel sl)) {
            return;
        }
        BlockPos below = BlockPos.containing(c.x, c.y - 0.5, c.z);
        BlockState st = sl.getBlockState(below);
        if (st.isAir()) {
            st = Blocks.STONE.defaultBlockState();
        }
        for (int i = 0; i < count; i++) {
            float s = 0.25f + random.nextFloat() * 0.3f;
            Vec3 v = new Vec3((random.nextDouble() - 0.5) * speed, 0.35 + random.nextDouble() * speed, (random.nextDouble() - 0.5) * speed);
            DebrisManager.spawn(sl, st, c.add((random.nextDouble() - 0.5) * 1.5, 0.3, (random.nextDouble() - 0.5) * 1.5), v, s, s, s,
                    28 + random.nextInt(18), 0.05, c.y - 2);
        }
    }

    private void playAnim(String name) {
        lastAnim = name + (getPhase() >= 2 ? "_p2" : "");
        triggerAnim("main", lastAnim);
    }

    private void domainEcho(Vec3 at) {
        if (isDomainActive() && CSConfig.DOMAIN_ECHO.get() && getPhase() >= 3) {
            LivingEntity tg = target();
            if (tg != null && horizDist(tg.position(), domainCenter()) <= DOMAIN_RADIUS) {
                Vec3 g = new Vec3(at.x, groundY(at.x, at.z, at.y), at.z);
                AfterimageEntity.spawn(this, g, getYRot(), AfterimageEntity.ECHO, 12, 2.5f, 20f, lastAnim);
                Fx.circle(level(), g, 2.5f, 12, Fx.C_RED);
            }
        }
    }

    private static double horizDist(Vec3 a, Vec3 b) {
        double dx = a.x - b.x, dz = a.z - b.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    // ------------------------------------------------------------------ main loop
    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            ClientHooks.bossTick(this);
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bossEvent.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0f, 1f));
        if (entityData.get(D_FLASH) > 0) {
            entityData.set(D_FLASH, entityData.get(D_FLASH) - 1);
        }
        if (hurtSfxCd > 0) hurtSfxCd--;
        if (voiceCd > 0) voiceCd--;
        if (effectResist > 0) effectResist--;
        if (pullCd > 0) pullCd--;
        if (ultRollCd > 0) ultRollCd--;
        if (ultCd > 0) ultCd--;
        if (invulTicks > 0) invulTicks--;
        for (int i = 0; i < cd.length; i++) {
            if (cd[i] > 0) cd[i]--;
        }
        hitCd.replaceAll((k, v) -> v - 1);
        hitCd.values().removeIf(v -> v <= 0);
        tickTasks();
        tickWaves();
        if (isDeadOrDying()) {
            return;
        }
        updateTarget();
        if (!introDone) {
            if (target() != null) {
                introDone = true;
                Vec3 p = position();
                Sfx.play(level(), p.add(0, 3, 0), "spawn", 3f, 1f);
                Fx.title(level(), p, 0);
                Fx.shake(level(), p, 1.2f, 1.5f);
                schedule(24, () -> say(L_START, "voice_start", true));
                gap = 70;
            } else {
                stopMove();
                return;
            }
        }
        if (transformTo > 0) {
            tickTransform();
            updateMoveState();
            return;
        }
        int ph = getPhase();
        float hp = getHealth();
        if (ph == 1 && hp <= getMaxHealth() * 0.60f + 1f) {
            startTransform(2);
            return;
        }
        if (ph == 2 && hp <= getMaxHealth() * 0.25f + 1f) {
            startTransform(3);
            return;
        }
        if (idleNoPlayer > 400 && tickCount % 20 == 0 && getHealth() < getMaxHealth()) {
            heal(getMaxHealth() * 0.01f);
        }
        if (atk != null) {
            runAttack();
        } else {
            idleLogic();
        }
        updateMoveState();
    }

    private void updateMoveState() {
        double dx = getX() - xo, dz = getZ() - zo;
        double sp = Math.sqrt(dx * dx + dz * dz);
        int mv = (atk == Atk.STORM && t >= 10) ? 2 : (sp > 0.30 ? 2 : (sp > 0.04 ? 1 : 0));
        if (atk != null && atk != Atk.STORM) {
            mv = 0;
        }
        if (entityData.get(D_MOVE) != mv) {
            entityData.set(D_MOVE, mv);
        }
    }

    private void tickTasks() {
        Iterator<Task> it = tasks.iterator();
        List<Runnable> due = new ArrayList<>();
        while (it.hasNext()) {
            Task k = it.next();
            if (--k.t <= 0) {
                due.add(k.r);
                it.remove();
            }
        }
        for (Runnable r : due) {
            r.run();
        }
    }

    // ------------------------------------------------------------------ idle / selection
    private void idleLogic() {
        LivingEntity tg = target();
        entityData.set(D_TRAIL, false);
        if (tg == null) {
            getNavigation().stop();
            return;
        }
        getLookControl().setLookAt(tg, 40f, 40f);
        double d = distanceTo(tg);
        if (recovery > 0) {
            recovery--;
            getNavigation().stop();
            return;
        }
        if (gap > 0) {
            gap--;
        }
        if (getPhase() >= 3 && isDomainActive() && pullCd <= 0 && horizDist(tg.position(), domainCenter()) > DOMAIN_RADIUS + 1.0) {
            pullCd = 100;
            pullGrasp = true;
            startAttack(Atk.GRASP);
            return;
        }
        if (gap <= 0) {
            Atk a = chooseAttack(d);
            if (a != null) {
                pullGrasp = false;
                startAttack(a);
                return;
            }
        }
        // เคลื่อนที่: ไม่ยืนนิ่งให้ตีฝ่ายเดียว คุมระยะ 4-8 บล็อกและเดินวน
        if (d > 14) {
            getNavigation().moveTo(tg, 1.7);
        } else if (d > 8) {
            getNavigation().moveTo(tg, 1.15);
        } else if (d < 3.5) {
            Vec3 away = hdir(tg.position(), position());
            Vec3 g = position().add(away.scale(4));
            getNavigation().moveTo(g.x, g.y, g.z, 1.1);
        } else {
            Vec3 away = hdir(tg.position(), position());
            Vec3 side = new Vec3(-away.z, 0, away.x).scale(((tickCount / 60) % 2 == 0) ? 1 : -1);
            Vec3 g = position().add(side.scale(4)).add(away.scale(0.5));
            getNavigation().moveTo(g.x, g.y, g.z, 0.9);
        }
    }

    private Atk chooseAttack(double d) {
        int ph = getPhase();
        Atk[] all = Atk.values();
        double[] w = new double[all.length];
        Atk[] combo = last == null ? null : COMBO.get(last);
        double sum = 0;
        for (Atk a : all) {
            int i = a.ordinal();
            if (a.minPhase > ph || cd[i] > 0 || a == last) {
                continue;
            }
            double v;
            switch (a) {
                case RUSH -> v = d > 8 ? 4 : (d > 4 ? 2.5 : 1);
                case BARRAGE -> v = d < 10 ? 3 : 1;
                case GRASP -> v = d > 4 && d < 13 ? 3 : 1;
                case SLAM -> v = d > 3 && d < 14 ? 3 : 1;
                case STORM -> v = d > 6 ? 3 : 1.2;
                case CLAW -> v = d > 5 && d < 16 ? 3 : 0.8;
                case LEGION -> v = 2;
                case LASH -> v = d < 4 ? 14 : (d < 6.5 ? 6 : 0);
                case SPEARS -> v = d > 3 ? 2.5 : 1;
                case DOMAIN -> v = (ph == 3 && !domainCast && CSConfig.ENABLE_DOMAIN.get()) ? 1000 : 0;
                case ULT -> v = (ph == 3 && CSConfig.ENABLE_ULTIMATE.get() && ultReady()) ? 600 : 0;
                default -> v = 1;
            }
            if (combo != null) {
                for (Atk c : combo) {
                    if (c == a && v > 0) {
                        v += 4;
                    }
                }
            }
            w[i] = v;
            sum += v;
        }
        if (sum <= 0) {
            return null;
        }
        double r = random.nextDouble() * sum;
        for (Atk a : all) {
            r -= w[a.ordinal()];
            if (r <= 0 && w[a.ordinal()] > 0) {
                return a;
            }
        }
        return null;
    }

    private boolean ultReady() {
        if (!ultDone) {
            return ultMark > 0 && getHealth() <= ultMark - getMaxHealth() * 0.10f;
        }
        if (ultCd > 0 || ultRollCd > 0) {
            return false;
        }
        ultRollCd = 40;
        return random.nextFloat() < 0.5f;
    }

    private void startAttack(Atk a) {
        atk = a;
        atkT = 0;
        t = 0;
        prevT = -1;
        last = a;
        hitSet.clear();
        grabbed.clear();
        slamDove = false;
        slamLanded = false;
        chargeFrom = chargeTo = -1;
        cd[a.ordinal()] = Math.round(a.cooldown / speed());
        stopMove();
        if (a.anim != null) {
            playAnim(a.anim);
        }
    }

    private void endAttack() {
        Atk a = atk;
        atk = null;
        entityData.set(D_TRAIL, false);
        setNoGravity(false);
        recovery = getPhase() >= 3 ? 0 : Math.round(a.recovery / speed());
        gap = Math.round((getPhase() >= 3 ? 0 : (getPhase() == 2 ? 10 : 22)) / speed());
    }

    private void runAttack() {
        t = (int) atkT;
        LivingEntity tg = target();
        switch (atk) {
            case RUSH -> rush(tg);
            case BARRAGE -> barrage(tg);
            case GRASP -> grasp(tg);
            case SLAM -> slam(tg);
            case STORM -> storm(tg);
            case CLAW -> claw(tg);
            case LEGION -> legion(tg);
            case LASH -> lash(tg);
            case SPEARS -> spears(tg);
            case DOMAIN -> domain();
            case ULT -> ult(tg);
        }
        prevT = t;
        atkT += speed();
        if (atk != null && atkT >= atk.len) {
            endAttack();
        }
    }

    // ------------------------------------------------------------------ 1) Shadow Rush
    private void rush(LivingEntity tg) {
        if (at(0)) {
            aim = tg != null ? hdir(position(), tg.position()) : Vec3.directionFromRotation(0, getYRot()).multiply(1, 0, 1).normalize();
            aimPos = position();
            face(aim);
            flash(rt(14));
            Sfx.play(level(), position().add(0, 3, 0), "rush_charge");
            if (random.nextFloat() < 0.5f) {
                say(L_RUSH, "voice_rush", false);
            }
            Vec3 g = position().add(0, 0.1, 0);
            Fx.line(level(), g, g.add(aim.scale(15)), 1.4f, rt(8) + 2, Fx.L_TELEGRAPH);
            Fx.circle(level(), aimPos, 3f, rt(8) + rt(6) + rt(10), Fx.C_RED);
            AfterimageEntity.spawn(this, aimPos, getYRot(), AfterimageEntity.EXPLODE, rt(8) + rt(6) + rt(10), 3f, 25f, "dash" + (getPhase() >= 2 ? "_p2" : ""));
        }
        if (t < 8) {
            stopMove();
            face(aim);
            return;
        }
        if (at(8)) {
            entityData.set(D_TRAIL, true);
            Sfx.play(level(), position().add(0, 3, 0), "rush_dash");
            Fx.shake(level(), position(), 0.5f, 0.3f);
            domainEcho(position());
        }
        if (t < 14) {
            dashStep(aim, 2.5 * speed(), true);
        }
        if (at(14)) {
            entityData.set(D_TRAIL, false);
            stopMove();
            Fx.burst(level(), position().add(0, 1, 0), Fx.B_SMOKE, 10, 1.5f, 0.05f);
            domainEcho(position());
        }
    }

    private void dashStep(Vec3 dir, double dist, boolean damage) {
        double moved = 0;
        while (moved < dist) {
            double s = Math.min(0.5, dist - moved);
            Vec3 step = dir.scale(s);
            AABB bb = getBoundingBox().move(step);
            if (level().noCollision(this, bb)) {
                setPos(getX() + step.x, getY(), getZ() + step.z);
            } else if (level().noCollision(this, bb.move(0, 1, 0))) {
                setPos(getX() + step.x, getY() + 1, getZ() + step.z);
            } else {
                break;
            }
            moved += s;
            if (damage) {
                for (LivingEntity e : victimsIn(getBoundingBox().inflate(0.9, 0, 0.9))) {
                    if (hitSet.add(e.getUUID())) {
                        if (hurtVictim(e, 35f, true)) {
                            launch(e, new Vec3(dir.x * 0.8, 0.35, dir.z * 0.8));
                            Fx.fovPunch(e, 10f, 0.3f);
                            Fx.burst(level(), e.position().add(0, 1, 0), Fx.B_CUBE, 14, 0.8f, 0.2f);
                        }
                    }
                }
            }
        }
        setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
        if (damage && tickCount % 1 == 0) {
            Fx.burst(level(), position().add(0, 1.5, 0), Fx.B_SMOKE, 2, 0.8f, 0.02f);
        }
    }

    // ------------------------------------------------------------------ 2) Crimson Barrage
    private void barrage(LivingEntity tg) {
        if (at(0)) {
            flash(rt(14));
            Sfx.play(level(), position().add(0, 3, 0), "barrage_raise");
            say(L_BARRAGE, "voice_barrage", false);
            Fx.circle(level(), position(), 8f, rt(10) + 2, Fx.C_RED);
        }
        if (t < 10) {
            stopMove();
            if (tg != null) {
                face(hdir(position(), tg.position()));
            }
            return;
        }
        for (int k = 0; k < 6; k++) {
            if (at(10 + 3 * k)) {
                punch(k, tg);
            }
        }
    }

    private void punch(int k, LivingEntity tg) {
        if (tg == null) {
            return;
        }
        Vec3 dirH = hdir(position(), tg.position());
        face(dirH);
        double dist = horizDist(position(), tg.position());
        if (dist > 7.0) {
            dashStep(dirH, Math.min(dist - 3.0, 4.0), false);
        }
        Vec3 chest = position().add(0, 3.7, 0);
        Vec3 side = new Vec3(-dirH.z, 0, dirH.x).scale((k % 2 == 0 ? 1.7 : -1.7));
        Vec3 fist = chest.add(side);
        Vec3 aimPt = tg.position().add(0, tg.getBbHeight() * 0.5, 0);
        Vec3 dir = aimPt.subtract(chest).normalize();
        Vec3 end = chest.add(dir.scale(8));
        Fx.line(level(), fist, end, 0.7f, 5, Fx.L_RIBBON);
        Fx.burst(level(), end.subtract(dir.scale(1)), Fx.B_GOLD, 6, 0.5f, 0.1f);
        Fx.burst(level(), fist, Fx.B_CUBE, 5, 0.6f, 0.1f);
        Sfx.play(level(), chest, "punch", 1.6f, 0.9f + k * 0.04f);
        Fx.shake(level(), chest, 0.35f, 0.15f);
        for (LivingEntity e : victimsIn(new AABB(chest, end).inflate(1.6))) {
            Vec3 p = e.position().add(0, e.getBbHeight() * 0.5, 0);
            Vec3 ap = p.subtract(chest);
            double proj = Mth.clamp(ap.dot(dir), 0, 8);
            if (ap.subtract(dir.scale(proj)).length() <= 1.5 + e.getBbWidth() * 0.5) {
                if (hurtVictim(e, 20f, true)) {
                    launch(e, new Vec3(dir.x * 0.35, 0.18, dir.z * 0.35));
                    Fx.fovPunch(e, 7f, 0.2f);
                }
            }
        }
        domainEcho(position());
    }

    // ------------------------------------------------------------------ 3) Soul Grasp
    private void grasp(LivingEntity tg) {
        double reach = pullGrasp ? 30 : 13;
        if (at(0)) {
            if (tg == null) {
                atkT = atk.len;
                return;
            }
            Vec3 d = tg.position().subtract(position());
            double len = Math.min(d.length(), reach);
            aimPos = position().add(d.normalize().scale(len));
            face(hdir(position(), tg.position()));
            flash(rt(10));
            Sfx.play(level(), position().add(0, 3, 0), "grasp_extend");
            Vec3 l = position().add(0, 4.2, 0);
            Fx.line(level(), l.add(-1.5, 0, 0), aimPos.add(0, 0.6, 0), 0.5f, rt(10) + 2, Fx.L_EXTEND);
            Fx.line(level(), l.add(1.5, 0, 0), aimPos.add(0, 0.6, 0), 0.5f, rt(10) + 2, Fx.L_EXTEND);
            Fx.circle(level(), new Vec3(aimPos.x, tg.getY() + 0.05, aimPos.z), 2.0f, rt(10) + 2, Fx.C_RED);
        }
        if (t < 10) {
            stopMove();
            return;
        }
        if (at(10)) {
            grabbed.clear();
            AABB box = new AABB(aimPos.x - 2.2, aimPos.y - 3, aimPos.z - 2.2, aimPos.x + 2.2, aimPos.y + 4, aimPos.z + 2.2);
            for (LivingEntity e : victimsIn(box)) {
                if (horizDist(e.position(), aimPos) <= 2.2) {
                    grabbed.add(e);
                }
            }
            Fx.burst(level(), aimPos.add(0, 1, 0), Fx.B_CUBE, 14, 1f, 0.2f);
            if (!grabbed.isEmpty()) {
                Sfx.play(level(), aimPos, "claw_catch", 1.8f, 0.7f);
            }
        }
        if (t >= 10 && t < 16) {
            Vec3 f = hdir(position(), aimPos);
            Vec3 goal = position().add(f.scale(2.6));
            for (LivingEntity e : grabbed) {
                Vec3 v = goal.subtract(e.position()).scale(0.4);
                launch(e, new Vec3(v.x, Math.max(-0.1, Math.min(0.3, v.y * 0.3)), v.z));
            }
        }
        if (at(16)) {
            Vec3 f = hdir(position(), aimPos);
            Sfx.play(level(), position(), "grasp_slam", 2.5f, 1f);
            for (LivingEntity e : grabbed) {
                if (hurtVictim(e, 60f, true)) {
                    launch(e, new Vec3(f.x * 0.25, 1.0, f.z * 0.25));
                    Fx.fovPunch(e, 12f, 0.35f);
                }
                Fx.burst(level(), e.position(), Fx.B_RUBBLE, 16, 1.2f, 0.3f);
            }
            Vec3 sp = position().add(f.scale(2.6));
            debris(sp, 8, 0.5);
            softBreak(sp, 2.5f, 30);
            Fx.shake(level(), position(), 1.1f, 0.5f);
            Fx.circle(level(), sp.add(0, 0.05, 0), 4f, 6, Fx.C_WHITE_EXPAND);
        }
    }

    // ------------------------------------------------------------------ 4) World Shaker
    private void slam(LivingEntity tg) {
        if (at(0)) {
            aim = tg != null ? hdir(position(), tg.position()) : aim;
            lockDist = tg != null ? horizDist(position(), tg.position()) : 6;
            face(aim);
            flash(rt(10));
            Vec3 g = position().add(0, 0.1, 0);
            Fx.line(level(), g, g.add(aim.scale(15)), 3.0f, rt(20) + 3, Fx.L_TELEGRAPH);
        }
        if (t < 8) {
            stopMove();
            face(aim);
            return;
        }
        if (at(8)) {
            Sfx.play(level(), position().add(0, 3, 0), "slam_jump");
            double hd = Math.min(lockDist, 12.0) / 7.5;
            setDeltaMovement(aim.x * hd, 0.95, aim.z * hd);
            hasImpulse = true;
        }
        if (!slamDove && at(15)) {
            slamDove = true;
            Vec3 m = getDeltaMovement();
            setDeltaMovement(m.x * 0.3, -2.4, m.z * 0.3);
        }
        if (slamDove && !slamLanded && (onGround() || t >= 26)) {
            slamLanded = true;
            slamImpact();
        }
    }

    private void slamImpact() {
        Vec3 o = position();
        Sfx.play(level(), o, "slam_impact", 3f, 1f);
        Fx.shake(level(), o, 2.0f, 0.9f);
        Fx.shock(level(), o, 1.0f, 0.8f);
        Fx.burst(level(), o.add(0, 0.3, 0), Fx.B_RUBBLE, 40, 3.0f, 0.35f);
        Fx.burst(level(), o.add(0, 0.5, 0), Fx.B_SMOKE, 12, 2.5f, 0.08f);
        Fx.circle(level(), o.add(0, 0.05, 0), 6f, 8, Fx.C_WHITE_EXPAND);
        debris(o, 14, 0.9);
        softBreak(o, 3.5f, 30);
        Wave w = new Wave();
        w.origin = o;
        w.dir = aim;
        waves.add(w);
        for (LivingEntity e : victimsIn(getBoundingBox().inflate(2.5, 0.5, 2.5))) {
            Vec3 away = hdir(o, e.position());
            launch(e, new Vec3(away.x * 0.6, 0.4, away.z * 0.6));
        }
        domainEcho(o);
    }

    private void tickWaves() {
        Iterator<Wave> it = waves.iterator();
        while (it.hasNext()) {
            Wave w = it.next();
            w.tick++;
            Vec3 c = w.origin.add(w.dir.scale(1.0 + w.tick));
            double gy = groundY(c.x, c.z, w.origin.y);
            c = new Vec3(c.x, gy, c.z);
            if (w.tick > 15) {
                it.remove();
                continue;
            }
            Vec3 side = new Vec3(-w.dir.z, 0, w.dir.x);
            AABB box = new AABB(c.x - 1.8, w.origin.y - 0.6, c.z - 1.8, c.x + 1.8, w.origin.y + 0.9, c.z + 1.8);
            for (LivingEntity e : victimsIn(box)) {
                if (w.hit.add(e.getUUID())) {
                    if (hurtVictim(e, 50f, true)) {
                        launch(e, new Vec3(w.dir.x * 0.5, 0.55, w.dir.z * 0.5));
                        Fx.fovPunch(e, 12f, 0.3f);
                    }
                }
            }
            Fx.burst(level(), c.add(0, 0.2, 0), Fx.B_RUBBLE, 6, 1.4f, 0.3f);
            if (w.tick % 2 == 0) {
                debris(c, 2, 0.6);
                softBreak(c, 1.8f, 20);
                Fx.shake(level(), c, 0.3f, 0.15f);
            }
            if (w.tick % 3 == 0) {
                Fx.burst(level(), c.add(side.scale(1.2)).add(0, 0.3, 0), Fx.B_SMOKE, 2, 0.6f, 0.05f);
            }
        }
    }

    // ------------------------------------------------------------------ 5) Shadow Storm Step
    private void storm(LivingEntity tg) {
        if (at(0)) {
            stormCenter = tg != null ? tg.position() : position();
            stormDir = random.nextBoolean() ? 1 : -1;
            flash(rt(12));
            Sfx.play(level(), position().add(0, 3, 0), "rush_charge");
            Fx.circle(level(), stormCenter.add(0, 0.05, 0), 12f, rt(10) + 2, Fx.C_RED);
        }
        if (t < 10) {
            stopMove();
            if (tg != null) {
                face(hdir(position(), tg.position()));
            }
            return;
        }
        if (at(10)) {
            entityData.set(D_TRAIL, true);
            Sfx.play(level(), position().add(0, 3, 0), "rush_dash", 2f, 0.8f);
        }
        if (tg != null) {
            stormCenter = stormCenter.lerp(tg.position(), 0.02);
        }
        if (at(45) || at(80)) {
            if (tg != null) {
                chargeDir = hdir(position(), tg.position());
                chargeFrom = t + 7;
                chargeTo = t + 7 + 12;
                Vec3 g = position().add(0, 0.1, 0);
                Fx.line(level(), g, g.add(chargeDir.scale(14)), 1.6f, rt(7) + 1, Fx.L_TELEGRAPH);
                flash(rt(8));
            }
        }
        double v = CSConfig.RUN_SPEED.get() * 0.55 * speed();
        Vec3 vel;
        if (chargeFrom > 0 && t >= chargeFrom - 7 && t < chargeFrom) {
            vel = Vec3.ZERO;
            face(chargeDir);
        } else if (chargeFrom > 0 && t >= chargeFrom && t < chargeTo) {
            vel = chargeDir.scale(v * 2.0);
            face(chargeDir);
        } else {
            if (chargeTo > 0 && t >= chargeTo) {
                stormDir = -stormDir;
                chargeTo = chargeFrom = -1;
            }
            Vec3 rel = position().subtract(stormCenter);
            rel = new Vec3(rel.x, 0, rel.z);
            double R = 9.0;
            double ang = rel.lengthSqr() < 1 ? 0 : Math.atan2(rel.z, rel.x);
            ang += stormDir * (v / R) * 1.4;
            Vec3 goal = stormCenter.add(Math.cos(ang) * R, 0, Math.sin(ang) * R);
            Vec3 dir = hdir(position(), goal);
            vel = dir.scale(v);
            face(dir);
        }
        setDeltaMovement(vel.x, getDeltaMovement().y, vel.z);
        // damage / footprints
        for (LivingEntity e : victimsIn(getBoundingBox().inflate(0.8, 0, 0.8))) {
            if (!hitCd.containsKey(e.getUUID())) {
                hitCd.put(e.getUUID(), 30);
                if (hurtVictim(e, 45f, true)) {
                    Vec3 p = hdir(position(), e.position());
                    launch(e, new Vec3(p.x * 0.9, 0.4, p.z * 0.9));
                    Fx.fovPunch(e, 10f, 0.3f);
                }
            }
        }
        if (t % 2 == 0 && onGround()) {
            Fx.circle(level(), position().add(0, 0.05, 0), 1.1f, 28, Fx.C_FOOT);
            Fx.burst(level(), position().add(0, 0.3, 0), Fx.B_CUBE, 3, 0.6f, 0.15f);
            softBreak(position(), 1.6f, 6);
            if (t % 8 == 0) {
                Fx.shake(level(), position(), 0.25f, 0.15f);
            }
        }
        if (t % 4 == 0) {
            Sfx.play(level(), position(), "storm_step", 1.6f, 1f);
        }
        if (at(110)) {
            entityData.set(D_TRAIL, false);
            stopMove();
        }
    }

    // ------------------------------------------------------------------ 6) Crimson Claw Cyclone
    private void claw(LivingEntity tg) {
        if (at(0)) {
            if (tg == null) {
                atkT = atk.len;
                return;
            }
            aim = hdir(position(), tg.position());
            face(aim);
            flash(rt(10));
            Sfx.play(level(), position().add(0, 3, 0), "barrage_raise", 2f, 1f);
            Vec3 g = position().add(0, 0.1, 0);
            Fx.line(level(), g, g.add(aim.scale(Math.min(18, horizDist(position(), tg.position()) + 4))), 1.4f, rt(8) + 1, Fx.L_TELEGRAPH);
        }
        if (t < 8) {
            stopMove();
            if (tg != null) {
                aim = hdir(position(), tg.position());
                face(aim);
            }
            return;
        }
        if (at(8)) {
            Sfx.play(level(), position().add(0, 3, 0), "claw_throw");
            Vec3 chest = position().add(0, 3.8, 0);
            double dist = tg != null ? horizDist(position(), tg.position()) : 10;
            Vec3 end = chest.add(aim.scale(Math.min(dist + 4, 20)));
            if (tg != null) {
                end = new Vec3(end.x, tg.getY() + 1.0, end.z);
            }
            ClawProjectileEntity.launch(this, chest.add(-aim.z * 1.5, 0, aim.x * 1.5), end, 1f);
            ClawProjectileEntity.launch(this, chest.add(aim.z * 1.5, 0, -aim.x * 1.5), end, -1f);
            domainEcho(position());
        }
        if (t >= 10 && t < 24 && tg != null) {
            double d = horizDist(position(), tg.position());
            if (d > 3.0) {
                Vec3 dir = hdir(position(), tg.position());
                face(dir);
                setDeltaMovement(dir.x * 0.5 * speed(), getDeltaMovement().y, dir.z * 0.5 * speed());
            } else {
                stopMove();
            }
        }
    }

    // ------------------------------------------------------------------ 7) Shadow Legion
    private void legion(LivingEntity tg) {
        if (at(0)) {
            Sfx.play(level(), position().add(0, 3, 0), "legion_summon");
            say(L_LEGION, "voice_legion", false);
            flash(rt(14));
        }
        if (t < 24) {
            stopMove();
        }
        if (at(4) && tg != null && level() instanceof ServerLevel sl) {
            double base = random.nextDouble() * Math.PI * 2;
            for (int i = 0; i < 3; i++) {
                double a = base + i * Math.PI * 2 / 3;
                double x = tg.getX() + Math.cos(a) * 5, z = tg.getZ() + Math.sin(a) * 5;
                double y = groundY(x, z, tg.getY());
                ShadowCloneEntity c = new ShadowCloneEntity(ModRegistry.CLONE.get(), sl);
                c.moveTo(x, y, z, 0f, 0f);
                c.setup(this, rt(12));
                sl.addFreshEntity(c);
                clones.add(c);
                Vec3 p = new Vec3(x, y + 0.05, z);
                Fx.circle(level(), p, 1.7f, rt(12) + 1, Fx.C_RED);
                Fx.burst(level(), p.add(0, 1, 0), Fx.B_CUBE, 10, 0.8f, 0.15f);
            }
            clones.removeIf(Entity::isRemoved);
        }
    }

    // ------------------------------------------------------------------ 8) White Mane Lash
    private void lash(LivingEntity tg) {
        if (at(0)) {
            flash(rt(10));
            Fx.circle(level(), position().add(0, 0.05, 0), 8f, rt(8) + 2, Fx.C_RED);
            Sfx.play(level(), position().add(0, 3, 0), "barrage_raise", 1.6f, 0.8f);
        }
        if (t < 8) {
            stopMove();
            if (tg != null) {
                face(hdir(position(), tg.position()));
            }
            return;
        }
        if (at(8)) {
            Vec3 o = position();
            Sfx.play(level(), o.add(0, 3, 0), "lash");
            Fx.circle(level(), o.add(0, 0.05, 0), 8f, 6, Fx.C_WHITE_EXPAND);
            Fx.shake(level(), o, 0.9f, 0.4f);
            for (int i = 0; i < 4; i++) {
                double a = i * Math.PI / 2 + 0.4;
                Vec3 s = o.add(0, 4.5, 0);
                Fx.line(level(), s, o.add(Math.cos(a) * 8, 1.5, Math.sin(a) * 8), 0.45f, 7, Fx.L_WHITE);
            }
            Fx.burst(level(), o.add(0, 1, 0), Fx.B_GOLD, 30, 6f, 0.05f);
            AABB box = new AABB(o.x - 8, o.y - 3, o.z - 8, o.x + 8, o.y + 5, o.z + 8);
            for (LivingEntity e : victimsIn(box)) {
                if (horizDist(e.position(), o) <= 8.0 && hurtVictim(e, 40f, true)) {
                    Vec3 away = hdir(o, e.position());
                    launch(e, new Vec3(away.x * 1.5, 0.5, away.z * 1.5));
                    Fx.fovPunch(e, 10f, 0.3f);
                }
            }
            softBreak(o, 4f, 10);
            domainEcho(o);
        }
    }

    // ------------------------------------------------------------------ 9) Crimson Spear Rain
    private void spears(LivingEntity tg) {
        if (at(0)) {
            if (tg == null) {
                atkT = atk.len;
                return;
            }
            Sfx.play(level(), position().add(0, 3, 0), "spear_warn");
            flash(rt(12));
            spearPts.clear();
            int n = 8 + random.nextInt(5);
            for (int i = 0; i < n; i++) {
                double r = i < 2 ? random.nextDouble() * 1.2 : 1.5 + random.nextDouble() * 6.5;
                double a = random.nextDouble() * Math.PI * 2;
                double x = tg.getX() + Math.cos(a) * r, z = tg.getZ() + Math.sin(a) * r;
                double y = groundY(x, z, tg.getY());
                Vec3 p = new Vec3(x, y, z);
                spearPts.add(p);
                Fx.circle(level(), p.add(0, 0.05, 0), 2.5f, rt(20) + 2, Fx.C_RED);
            }
        }
        if (t < 20) {
            stopMove();
            if (tg != null) {
                face(hdir(position(), tg.position()));
            }
            return;
        }
        if (at(20)) {
            for (Vec3 p : new ArrayList<>(spearPts)) {
                if (level() instanceof ServerLevel sl) {
                    DebrisManager.spawn(sl, Blocks.RED_NETHER_BRICKS.defaultBlockState(), p.add(0, 16, 0), new Vec3(0, -3.2, 0), 0.7f, 6f, 0.7f, 6, 0.0, p.y - 1);
                }
                schedule(5, () -> spearImpact(p));
            }
        }
    }

    private void spearImpact(Vec3 p) {
        if (isRemoved()) {
            return;
        }
        Sfx.play(level(), p, "spear_impact", 1.8f, 1f + random.nextFloat() * 0.2f);
        Fx.line(level(), p, p.add(0, 12, 0), 2.6f, 10, Fx.L_PILLAR);
        Fx.burst(level(), p.add(0, 1, 0), Fx.B_CUBE, 12, 1.3f, 0.5f);
        Fx.burst(level(), p.add(0, 0.5, 0), Fx.B_SMOKE, 6, 1.2f, 0.2f);
        Fx.shake(level(), p, 0.5f, 0.25f);
        AABB box = new AABB(p.x - 2.5, p.y - 1, p.z - 2.5, p.x + 2.5, p.y + 5, p.z + 2.5);
        for (LivingEntity e : victimsIn(box)) {
            if (horizDist(e.position(), p) <= 2.5 && hurtVictim(e, 55f, true)) {
                launch(e, new Vec3(0, 0.7, 0));
                Fx.fovPunch(e, 9f, 0.3f);
            }
        }
        debris(p, 3, 0.7);
        softBreak(p, 2.2f, 30);
    }

    // ------------------------------------------------------------------ 10) Crimson Domain
    private void domain() {
        if (at(0)) {
            flash(rt(20));
            stopMove();
            domainCast = true;
        }
        if (t < 48) {
            stopMove();
        }
        if (at(14)) {
            Vec3 p = position();
            entityData.set(D_DOMAIN_POS, blockPosition());
            entityData.set(D_DOMAIN, true);
            Sfx.play(level(), p.add(0, 3, 0), "domain_open", 3f, 1f);
            Fx.shake(level(), p, 2.0f, 1.2f);
            Fx.shock(level(), p, 0.8f, 1.0f);
            Fx.circle(level(), p.add(0, 0.05, 0), DOMAIN_RADIUS, 24, Fx.C_WHITE_EXPAND);
            Fx.burst(level(), p.add(0, 1, 0), Fx.B_CUBE, 80, 6f, 0.3f);
            Fx.burst(level(), p.add(0, 0.5, 0), Fx.B_SMOKE, 30, 10f, 0.05f);
            debris(p, 12, 0.9);
            softBreak(p, 4f, 30);
        }
    }

    // ------------------------------------------------------------------ 11) Crimson Eclipse (ultimate)
    private void ult(LivingEntity tg) {
        if (at(0)) {
            ultCenter = tg != null ? tg.position() : position();
            setNoGravity(true);
            say(L_ULT, "voice_ult", true);
            Sfx.play(level(), position().add(0, 3, 0), "ult_charge", 3f, 1f);
            Fx.vignette(level(), position(), 0.7f, 3.2f);
            Fx.circle(level(), ultCenter.add(0, 0.05, 0), ULT_RADIUS, 112, Fx.C_ULT);
            flash(rt(60));
            triggerAnim("main", "ultimate_charge" + (getPhase() >= 2 ? "_p2" : ""));
        }
        if (t < 60) {
            setDeltaMovement(0, t < 15 ? 0.16 : 0.0, 0);
            getNavigation().stop();
            if (tg != null) {
                face(hdir(position(), tg.position()));
            }
            if (at(30)) {
                Sfx.play(level(), position().add(0, 3, 0), "ult_charge", 3f, 1.2f);
                Fx.shake(level(), position(), 0.6f, 1.0f);
            }
            if (t % 4 == 0) {
                Fx.burst(level(), position().add(0, 3, 0), Fx.B_CUBE, 4, 2.2f, 0.05f);
            }
            return;
        }
        if (at(60)) {
            triggerAnim("main", "ultimate_strike" + (getPhase() >= 2 ? "_p2" : ""));
            entityData.set(D_TRAIL, true);
        }
        setDeltaMovement(Vec3.ZERO);
        for (int k = 0; k < 12; k++) {
            if (at(60 + (int) (k * 40 / 12.0))) {
                ultStrike(tg);
            }
        }
        if (at(100)) {
            ultFinal();
        }
    }

    private boolean inUltCircle(Vec3 p) {
        return horizDist(p, ultCenter) <= ULT_RADIUS;
    }

    private void ultStrike(LivingEntity tg) {
        Vec3 base = (tg != null && inUltCircle(tg.position())) ? tg.position() : ultCenter;
        Vec3 old = position();
        AfterimageEntity.spawn(this, old, getYRot(), AfterimageEntity.VISUAL, 10, 1f, 0f, "ultimate_strike" + (getPhase() >= 2 ? "_p2" : ""));
        double a = random.nextDouble() * Math.PI * 2;
        double r = 2.5 + random.nextDouble() * 1.5;
        double x = base.x + Math.cos(a) * r, z = base.z + Math.sin(a) * r;
        double y = groundY(x, z, base.y);
        moveTo(x, y + 0.2, z, getYRot(), 0f);
        setDeltaMovement(Vec3.ZERO);
        Vec3 look = hdir(position(), base);
        face(look);
        Vec3 p = position();
        Sfx.play(level(), p.add(0, 3, 0), "ult_teleport", 2.2f, 0.9f + random.nextFloat() * 0.3f);
        Fx.burst(level(), old.add(0, 2, 0), Fx.B_CUBE, 8, 1.2f, 0.1f);
        Fx.burst(level(), p.add(0, 2, 0), Fx.B_GOLD, 10, 1.4f, 0.1f);
        Fx.circle(level(), p.add(0, 0.05, 0), 4.5f, 5, Fx.C_WHITE_EXPAND);
        Fx.shake(level(), p, 0.45f, 0.2f);
        if (level() instanceof ServerLevel sl) {
            BlockRestorer.get(sl).placeLight(sl, blockPosition().above(2), 15, 6);
        }
        AABB box = new AABB(p.x - 4.5, p.y - 2, p.z - 4.5, p.x + 4.5, p.y + 6, p.z + 4.5);
        for (LivingEntity e : victimsIn(box)) {
            if (horizDist(e.position(), p) <= 4.5 && inUltCircle(e.position())) {
                if (hurtVictim(e, 25f, true)) {
                    Vec3 away = hdir(p, e.position());
                    launch(e, new Vec3(away.x * 0.25, 0.2, away.z * 0.25));
                    Fx.fovPunch(e, 8f, 0.2f);
                }
            }
        }
    }

    private void ultFinal() {
        entityData.set(D_TRAIL, false);
        setNoGravity(false);
        double gy = groundY(ultCenter.x, ultCenter.z, ultCenter.y);
        moveTo(ultCenter.x, gy, ultCenter.z, getYRot(), 0f);
        setDeltaMovement(0, -0.5, 0);
        Vec3 o = position();
        ultDone = true;
        ultCd = 900;
        Sfx.play(level(), o.add(0, 3, 0), "ult_final", 3.5f, 1f);
        Fx.shake(level(), o, 3.2f, 2.0f);
        Fx.shock(level(), o, 1.4f, 1.2f);
        Fx.vignette(level(), o, 0.9f, 1.5f);
        Fx.flash(level(), o, 0.8f, 0.6f);
        Fx.circle(level(), o.add(0, 0.05, 0), ULT_RADIUS, 10, Fx.C_WHITE_EXPAND);
        Fx.burst(level(), o.add(0, 1, 0), Fx.B_CUBE, 160, 9f, 0.4f);
        Fx.burst(level(), o.add(0, 0.5, 0), Fx.B_SMOKE, 60, 9f, 0.1f);
        Fx.burst(level(), o.add(0, 1, 0), Fx.B_RUBBLE, 60, 8f, 0.5f);
        debris(o, 30, 1.2);
        softBreak(o, ULT_RADIUS, 30);
        AABB box = new AABB(o.x - ULT_RADIUS, o.y - 6, o.z - ULT_RADIUS, o.x + ULT_RADIUS, o.y + 8, o.z + ULT_RADIUS);
        for (LivingEntity e : victimsIn(box)) {
            if (horizDist(e.position(), o) <= ULT_RADIUS && hurtVictim(e, 100f, true)) {
                Vec3 away = hdir(o, e.position());
                launch(e, new Vec3(away.x * 2.0, 0.8, away.z * 2.0));
                Fx.fovPunch(e, 16f, 0.5f);
            }
        }
    }

    // ------------------------------------------------------------------ phase transitions
    private void startTransform(int to) {
        transformTo = to;
        transformT = 0;
        invulTicks = 80;
        atk = null;
        recovery = 0;
        stopMove();
        entityData.set(D_TRAIL, false);
        playAnim(to == 2 ? "phase2_transform" : "phase3_transform");
        if (to == 3) {
            ultMark = getHealth();
        }
    }

    private void tickTransform() {
        transformT++;
        stopMove();
        Vec3 p = position();
        int n = transformT;
        if (transformTo == 2) {
            if (n == 1) {
                say(L_P2, "voice_p2", true);
                Fx.zoom(level(), p, -22f, 2.4f);
                Fx.shake(level(), p, 0.5f, 3f);
                flash(30);
            }
            if (n == 30) {
                Sfx.play(level(), p.add(0, 4, 0), "phase2", 3.5f, 1f);
                Fx.shake(level(), p, 3.0f, 1.2f);
                Fx.shock(level(), p, 1.0f, 1.0f);
                Fx.vignette(level(), p, 0.7f, 1.2f);
                Fx.burst(level(), p.add(0, 4, 0), Fx.B_CUBE, 90, 3.5f, 0.5f);
                Fx.burst(level(), p.add(0, 3, 0), Fx.B_SMOKE, 25, 3f, 0.15f);
                debris(p, 10, 0.8);
                flash(60);
            }
            if (n >= 60) {
                finishTransform(2);
            }
        } else {
            if (n == 1) {
                say(L_P3, "voice_p3", true);
                Fx.bars(level(), p, true);
                Fx.title(level(), p, 3);
                Fx.shake(level(), p, 0.8f, 3f);
                flash(60);
            }
            if (n == 30) {
                Sfx.play(level(), p.add(0, 4, 0), "phase3", 3.5f, 1f);
                Fx.shake(level(), p, 3.5f, 1.5f);
                Fx.shock(level(), p, 1.2f, 1.2f);
                Fx.flash(level(), p, 0.6f, 0.6f);
                Fx.burst(level(), p.add(0, 4, 0), Fx.B_GOLD, 80, 4f, 0.5f);
                Fx.burst(level(), p.add(0, 3, 0), Fx.B_CUBE, 70, 4f, 0.5f);
            }
            if (n >= 66) {
                finishTransform(3);
            }
        }
    }

    private void finishTransform(int to) {
        entityData.set(D_PHASE, to);
        transformTo = 0;
        invulTicks = 0;
        updateSpeedAttribute();
        gap = 10;
        if (to == 3) {
            Fx.bars(level(), position(), false);
            for (int i = 0; i < cd.length; i++) {
                cd[i] = 0;
            }
        }
    }

    // ------------------------------------------------------------------ GeckoLib
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar reg) {
        AnimationController<CrimsonShadowBoss> main = new AnimationController<>(this, "main", 3, this::predicate);
        for (String n : ANIMS) {
            for (String suf : new String[]{"", "_p2"}) {
                main.triggerableAnim(n + suf, RawAnimation.begin().thenPlay(ANIM_PREFIX + n + suf));
            }
        }
        main.setAnimationSpeedHandler(b -> (double) b.speed());
        reg.add(main);
    }

    private PlayState predicate(AnimationState<CrimsonShadowBoss> st) {
        if (st.getController().isPlayingTriggeredAnimation()) {
            return PlayState.CONTINUE;
        }
        String suf = getPhase() >= 2 ? "_p2" : "";
        if (entityData.get(D_STATE) == ST_DEAD) {
            return st.setAndContinue(RawAnimation.begin().thenPlayAndHold(ANIM_PREFIX + "death" + suf));
        }
        int mv = entityData.get(D_MOVE);
        String a = mv == 2 ? "run" : (mv == 1 ? "walk" : "idle");
        return st.setAndContinue(RawAnimation.begin().thenLoop(ANIM_PREFIX + a + suf));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public boolean isNoGravity() {
        return super.isNoGravity();
    }
}

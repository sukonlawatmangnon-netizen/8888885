package com.crimsonshadow.mod.entity;

import com.crimsonshadow.mod.ModRegistry;
import com.crimsonshadow.mod.Sfx;
import com.crimsonshadow.mod.net.Fx;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * ร่างเงา (Shadow Legion): ตายด้วยหนึ่งฮิต, พุ่งโจมตีหลังเตือน 0.6 วินาที (25 ดาเมจ),
 * ถ้าไม่ถูกฆ่าครบ 4 วินาทีจะระเบิดเป็นวงแดง (30 ดาเมจ)
 */
public class ShadowCloneEntity extends PathfinderMob implements GeoEntity {
    private static final EntityDataAccessor<Integer> D_LUNGE = SynchedEntityData.defineId(ShadowCloneEntity.class, EntityDataSerializers.INT);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private CrimsonShadowBoss owner;
    private int age;
    private int strikeAt = 12;
    private int explodeAt = 80;
    private Vec3 from, to;
    private boolean struck;
    private final Set<UUID> hit = new HashSet<>();

    public ShadowCloneEntity(EntityType<? extends ShadowCloneEntity> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 4.0).add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.FOLLOW_RANGE, 48.0);
    }

    public void setup(CrimsonShadowBoss owner, int strikeDelay) {
        this.owner = owner;
        this.strikeAt = strikeDelay;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(D_LUNGE, 0);
    }

    public boolean isLunging() {
        return entityData.get(D_LUNGE) == 1;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            return;
        }
        if (owner == null || owner.isRemoved() || !owner.isAlive()) {
            discard();
            return;
        }
        age++;
        LivingEntity tg = owner.getCurrentTarget();
        if (tg != null && !isLunging()) {
            Vec3 d = tg.position().subtract(position());
            float yaw = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG);
            setYRot(yaw);
            yBodyRot = yaw;
            yHeadRot = yaw;
        }
        if (age == strikeAt && tg != null) {
            from = position();
            Vec3 d = tg.position().subtract(from);
            double len = Math.min(d.length(), 14.0);
            to = from.add(d.normalize().scale(len));
            entityData.set(D_LUNGE, 1);
            Sfx.play(level(), position(), "legion_strike", 1.3f, 1.0f);
        }
        if (isLunging() && to != null && age >= strikeAt && age < strikeAt + 5) {
            double t = (age - strikeAt + 1) / 5.0;
            Vec3 p = from.lerp(to, t);
            setPos(p.x, p.y, p.z);
            for (LivingEntity e : owner.victimsIn(getBoundingBox().inflate(0.9, 0.2, 0.9))) {
                if (hit.add(e.getUUID())) {
                    owner.hurtVictim(e, 25f, true);
                    Fx.fovPunch(e, 6f, 0.2f);
                }
            }
            if (age == strikeAt + 4) {
                struck = true;
            }
        }
        if (age == strikeAt + 6) {
            entityData.set(D_LUNGE, 0);
        }
        if (age == explodeAt - 30) {
            Fx.circle(level(), position(), 4f, 30, Fx.C_RED);
        }
        if (age >= explodeAt) {
            explode();
        }
    }

    private void explode() {
        Vec3 c = position();
        Sfx.play(level(), c, "rush_explode", 1.6f, 0.9f);
        Fx.burst(level(), c.add(0, 1, 0), Fx.B_CUBE, 36, 2.2f, 0.3f);
        Fx.burst(level(), c.add(0, 0.5, 0), Fx.B_SMOKE, 14, 2f, 0.1f);
        Fx.shake(level(), c, 1.0f, 0.4f);
        AABB box = new AABB(c.x - 4, c.y - 1.5, c.z - 4, c.x + 4, c.y + 3.5, c.z + 4);
        for (LivingEntity e : owner.victimsIn(box)) {
            double dx = e.getX() - c.x, dz = e.getZ() - c.z;
            if (dx * dx + dz * dz <= 16.0 && owner.hurtVictim(e, 30f, true)) {
                Vec3 away = new Vec3(dx, 0, dz).normalize();
                owner.launch(e, new Vec3(away.x * 0.8, 0.5, away.z * 0.8));
                Fx.fovPunch(e, 8f, 0.25f);
            }
        }
        discard();
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide) {
            return true;
        }
        if (src.is(net.minecraft.tags.DamageTypeTags.IS_FALL) || src.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) {
            return false;
        }
        Fx.burst(level(), position().add(0, 1.2, 0), Fx.B_CUBE, 18, 0.9f, 0.2f);
        Sfx.play(level(), position(), "claw_catch", 0.8f, 1.4f);
        discard();
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void registerGoals() {
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar reg) {
        reg.add(new AnimationController<>(this, "main", 2, this::predicate));
    }

    private PlayState predicate(AnimationState<ShadowCloneEntity> st) {
        String a = isLunging() ? "dash_p2" : "idle_p2";
        return st.setAndContinue(RawAnimation.begin().thenLoop("animation.crimson_shadow." + a));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}

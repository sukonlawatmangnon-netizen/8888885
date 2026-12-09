package com.crimsonshadow.mod.entity;

import com.crimsonshadow.mod.CSConfig;
import com.crimsonshadow.mod.ModRegistry;
import com.crimsonshadow.mod.Sfx;
import com.crimsonshadow.mod.net.Fx;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * ภาพติดตา: เรนเดอร์ด้วย GeckoLib ด้วยท่าล่าสุดของบอส สีแดงโปร่งใส จางหายตามอายุ
 * mode 0 = ภาพอย่างเดียว, 1 = ระเบิดเมื่อหมดเวลา (Shadow Rush), 2 = echo ของอาณาเขตเงาแดง
 */
public class AfterimageEntity extends Entity implements GeoEntity {
    public static final int VISUAL = 0, EXPLODE = 1, ECHO = 2;
    private static final EntityDataAccessor<String> D_ANIM = SynchedEntityData.defineId(AfterimageEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> D_LIFE = SynchedEntityData.defineId(AfterimageEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> D_MODE = SynchedEntityData.defineId(AfterimageEntity.class, EntityDataSerializers.INT);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private CrimsonShadowBoss owner;
    private float radius = 3f, damage = 25f;

    public AfterimageEntity(EntityType<? extends AfterimageEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static AfterimageEntity spawn(CrimsonShadowBoss owner, Vec3 pos, float yaw, int mode, int life, float radius, float damage, String anim) {
        if (mode == VISUAL && !CSConfig.AFTERIMAGE_ENTITIES.get()) {
            return null;
        }
        if (owner.afterimageCount() >= CSConfig.MAX_AFTERIMAGES.get() + (mode == VISUAL ? 0 : 24)) {
            return null;
        }
        AfterimageEntity e = new AfterimageEntity(ModRegistry.AFTERIMAGE.get(), owner.level());
        e.owner = owner;
        e.radius = radius;
        e.damage = damage;
        e.setPos(pos.x, pos.y, pos.z);
        e.setYRot(yaw);
        e.yRotO = yaw;
        e.entityData.set(D_ANIM, anim == null ? "idle" : anim);
        e.entityData.set(D_LIFE, life);
        e.entityData.set(D_MODE, mode);
        owner.level().addFreshEntity(e);
        owner.trackAfterimage(e);
        return e;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(D_ANIM, "idle");
        entityData.define(D_LIFE, 10);
        entityData.define(D_MODE, VISUAL);
    }

    public String animKey() {
        return entityData.get(D_ANIM);
    }

    public int life() {
        return Math.max(1, entityData.get(D_LIFE));
    }

    public int mode() {
        return entityData.get(D_MODE);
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
        if (tickCount >= life()) {
            if (mode() != VISUAL) {
                explode();
            }
            discard();
        }
    }

    private void explode() {
        Vec3 c = position();
        boolean big = mode() == EXPLODE;
        Sfx.play(level(), c, big ? "rush_explode" : "punch", big ? 2.0f : 1.0f, big ? 1.0f : 1.2f);
        Fx.burst(level(), c.add(0, 1, 0), Fx.B_CUBE, big ? 40 : 14, radius * 0.6f, 0.25f);
        Fx.burst(level(), c.add(0, 0.5, 0), Fx.B_SMOKE, big ? 18 : 6, radius * 0.5f, 0.1f);
        Fx.shake(level(), c, big ? 1.2f : 0.5f, 0.4f);
        Fx.circle(level(), c, radius, 5, Fx.C_WHITE_EXPAND);
        AABB box = new AABB(c.x - radius, c.y - 1.5, c.z - radius, c.x + radius, c.y + 3.5, c.z + radius);
        for (LivingEntity e : owner.victimsIn(box)) {
            double dx = e.getX() - c.x, dz = e.getZ() - c.z;
            if (dx * dx + dz * dz <= radius * radius) {
                if (owner.hurtVictim(e, damage, true)) {
                    Vec3 away = new Vec3(dx, 0, dz).normalize();
                    owner.launch(e, new Vec3(away.x * 0.7, 0.45, away.z * 0.7));
                    Fx.fovPunch(e, 8f, 0.25f);
                }
            }
        }
        if (big) {
            owner.softBreak(c, radius, 30);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar reg) {
        reg.add(new AnimationController<>(this, "main", 0, this::predicate));
    }

    private PlayState predicate(AnimationState<AfterimageEntity> st) {
        return st.setAndContinue(RawAnimation.begin().thenPlayAndHold("animation.crimson_shadow." + animKey()));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}

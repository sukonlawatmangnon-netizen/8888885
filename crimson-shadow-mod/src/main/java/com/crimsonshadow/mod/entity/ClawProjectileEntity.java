package com.crimsonshadow.mod.entity;

import com.crimsonshadow.mod.ModRegistry;
import com.crimsonshadow.mod.Sfx;
import com.crimsonshadow.mod.net.Fx;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** จักรกรงเล็บแดง: แขนเงาที่ปาไปแบบบูมเมอแรง โดนได้ขาไป 1 ครั้ง ขากลับ 1 ครั้ง (รวม 2 ครั้ง ครั้งละ 30) */
public class ClawProjectileEntity extends Entity {
    private static final int OUT_TICKS = 14;
    private CrimsonShadowBoss owner;
    private Vec3 start = Vec3.ZERO, end = Vec3.ZERO;
    private float lateral = 1f;
    private int age;
    private final Set<UUID> hitOut = new HashSet<>();
    private final Set<UUID> hitBack = new HashSet<>();

    public ClawProjectileEntity(EntityType<? extends ClawProjectileEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static ClawProjectileEntity launch(CrimsonShadowBoss owner, Vec3 from, Vec3 to, float lateral) {
        ClawProjectileEntity c = new ClawProjectileEntity(ModRegistry.CLAW.get(), owner.level());
        c.owner = owner;
        c.start = from;
        c.end = to;
        c.lateral = lateral;
        c.setPos(from.x, from.y, from.z);
        owner.level().addFreshEntity(c);
        owner.trackClaw(c);
        return c;
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    public void tick() {
        super.tick();
        age++;
        if (level().isClientSide) {
            return;
        }
        if (owner == null || owner.isRemoved() || !owner.isAlive()) {
            discard();
            return;
        }
        Vec3 ownerChest = owner.position().add(0, 3.8, 0);
        boolean outbound = age <= OUT_TICKS;
        if (outbound) {
            float t = age / (float) OUT_TICKS;
            Vec3 dir = end.subtract(start);
            Vec3 side = new Vec3(-dir.z, 0, dir.x).normalize().scale(lateral * 3.2 * Mth.sin(t * Mth.PI));
            Vec3 p = start.lerp(end, t).add(side);
            setPos(p.x, p.y, p.z);
        } else {
            Vec3 to = ownerChest.subtract(position());
            double dist = to.length();
            if (dist < 1.9 || age > OUT_TICKS + 45) {
                Sfx.play(level(), position(), "claw_catch", 1.2f, 1.0f);
                discard();
                return;
            }
            Vec3 step = to.normalize().scale(Math.min(dist, 1.7));
            setPos(getX() + step.x, getY() + step.y, getZ() + step.z);
        }
        AABB box = new AABB(getX() - 1.5, getY() - 1.5, getZ() - 1.5, getX() + 1.5, getY() + 1.5, getZ() + 1.5);
        Set<UUID> set = outbound ? hitOut : hitBack;
        for (LivingEntity e : owner.victimsIn(box)) {
            if (set.add(e.getUUID())) {
                if (owner.hurtVictim(e, 30f, true)) {
                    Vec3 push = e.position().subtract(position()).multiply(1, 0, 1).normalize().scale(0.5);
                    owner.launch(e, new Vec3(push.x, 0.3, push.z));
                    Fx.burst(level(), position(), Fx.B_CUBE, 12, 0.8f, 0.2f);
                    Fx.fovPunch(e, 6f, 0.2f);
                    Fx.shake(level(), position(), 0.5f, 0.2f);
                }
            }
        }
        if (age % 3 == 0) {
            Fx.burst(level(), position(), Fx.B_SMOKE, 2, 0.3f, 0.02f);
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
}

package com.crimsonshadow.mod.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import org.jetbrains.annotations.Nullable;

/** พาร์ติเคิลของมอด 4 ชนิด: 0 = ลูกบาศก์แดง, 1 = ประกายทอง, 2 = ควันแดง, 3 = เศษหิน */
public class FxParticle extends TextureSheetParticle {
    private final int kind;
    private final float baseSize;

    protected FxParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites, int kind) {
        super(level, x, y, z);
        this.kind = kind;
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.pickSprite(sprites);
        switch (kind) {
            case 0 -> {
                this.lifetime = 30 + random.nextInt(24);
                this.quadSize = 0.1f + random.nextFloat() * 0.1f;
                this.gravity = 0.0f;
                this.friction = 0.97f;
            }
            case 1 -> {
                this.lifetime = 12 + random.nextInt(12);
                this.quadSize = 0.08f + random.nextFloat() * 0.08f;
                this.gravity = 0.01f;
                this.friction = 0.92f;
            }
            case 2 -> {
                this.lifetime = 24 + random.nextInt(18);
                this.quadSize = 0.35f + random.nextFloat() * 0.35f;
                this.gravity = -0.002f;
                this.friction = 0.95f;
            }
            default -> {
                this.lifetime = 28 + random.nextInt(20);
                this.quadSize = 0.09f + random.nextFloat() * 0.07f;
                this.gravity = 0.9f;
                this.friction = 0.96f;
            }
        }
        this.baseSize = this.quadSize;
        this.hasPhysics = kind == 3;
    }

    @Override
    public void tick() {
        super.tick();
        float f = (float) age / lifetime;
        if (kind == 2) {
            this.quadSize = baseSize * (1f + f * 1.6f);
            this.alpha = 0.7f * (1f - f);
        } else if (kind == 1) {
            this.alpha = 1f - f;
            this.quadSize = baseSize * (1f - f * 0.5f);
        } else if (kind == 0) {
            this.alpha = f > 0.7f ? (1f - f) / 0.3f : 1f;
        } else {
            this.alpha = f > 0.8f ? (1f - f) / 0.2f : 1f;
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    protected int getLightColor(float partialTick) {
        return (kind == 0 || kind == 1) ? 15728880 : super.getLightColor(partialTick);
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        private final int kind;

        public Provider(SpriteSet sprites, int kind) {
            this.sprites = sprites;
            this.kind = kind;
        }

        @Nullable
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            return new FxParticle(level, x, y, z, vx, vy, vz, sprites, kind);
        }
    }
}

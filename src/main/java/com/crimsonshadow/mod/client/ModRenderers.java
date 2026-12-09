package com.crimsonshadow.mod.client;

import com.crimsonshadow.mod.CSConfig;
import com.crimsonshadow.mod.CrimsonShadowMod;
import com.crimsonshadow.mod.entity.AfterimageEntity;
import com.crimsonshadow.mod.entity.ClawProjectileEntity;
import com.crimsonshadow.mod.entity.CrimsonShadowBoss;
import com.crimsonshadow.mod.entity.ShadowCloneEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Blocks;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.object.Color;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

public final class ModRenderers {
    static final ResourceLocation GEO = new ResourceLocation(CrimsonShadowMod.MODID, "geo/entity/crimson_shadow.geo.json");
    static final ResourceLocation TEX = new ResourceLocation(CrimsonShadowMod.MODID, "textures/entity/crimson_shadow.png");
    static final ResourceLocation ANIM = new ResourceLocation(CrimsonShadowMod.MODID, "animations/entity/crimson_shadow.animation.json");
    static final ResourceLocation GLOW = new ResourceLocation(CrimsonShadowMod.MODID, "textures/entity/crimson_shadow_glowmask.png");
    static final ResourceLocation HAIR = new ResourceLocation(CrimsonShadowMod.MODID, "textures/entity/crimson_shadow_hairglow.png");

    private ModRenderers() {
    }

    /** โมเดลเดียวใช้ร่วมกันทั้งบอส ร่างเงา และภาพติดตา */
    public static class CrimsonModel<T extends GeoAnimatable> extends GeoModel<T> {
        @Override
        public ResourceLocation getModelResource(T a) {
            return GEO;
        }

        @Override
        public ResourceLocation getTextureResource(T a) {
            return TEX;
        }

        @Override
        public ResourceLocation getAnimationResource(T a) {
            return ANIM;
        }
    }

    /** เลเยอร์เรืองแสง: ดวงตา รอยแตก ลายปลอกแขน เขาทอง - เต้นเป็นจังหวะและสว่างขึ้นตามเฟส/สัญญาณเตือน */
    static class GlowLayer extends GeoRenderLayer<CrimsonShadowBoss> {
        private final boolean hair;

        GlowLayer(software.bernie.geckolib.renderer.GeoRenderer<CrimsonShadowBoss> r, boolean hair) {
            super(r);
            this.hair = hair;
        }

        @Override
        public void render(PoseStack ps, CrimsonShadowBoss e, BakedGeoModel model, RenderType rt, MultiBufferSource buf, VertexConsumer vc, float pt, int light,
                           int overlay) {
            float age = e.tickCount + pt;
            int ph = e.getPhase();
            float pulse = 0.5f + 0.5f * Mth.sin(age * (0.16f + 0.06f * ph));
            float alpha;
            if (hair) {
                alpha = ph >= 3 ? 0.45f + 0.45f * pulse : (ph == 2 ? 0.12f + 0.08f * pulse : 0f);
            } else {
                alpha = 0.5f + 0.12f * (ph - 1) + 0.3f * pulse + Math.min(1f, e.getFlash() / 8f) * 0.8f;
            }
            if (alpha <= 0.01f) {
                return;
            }
            RenderType glow = RenderType.eyes(hair ? HAIR : GLOW);
            getRenderer().reRender(getDefaultBakedModel(e), ps, buf, e, glow, buf.getBuffer(glow), pt, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    1f, 1f, 1f, Math.min(1f, alpha));
        }
    }

    public static class BossRenderer extends GeoEntityRenderer<CrimsonShadowBoss> {
        public BossRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new CrimsonModel<>());
            this.shadowRadius = 1.8f;
            addRenderLayer(new GlowLayer(this, false));
            addRenderLayer(new GlowLayer(this, true));
        }

        @Override
        protected float getDeathMaxRotation(CrimsonShadowBoss e) {
            return 0f;
        }

        @Override
        public boolean shouldShowName(CrimsonShadowBoss e) {
            return false;
        }
    }

    public static class CloneRenderer extends GeoEntityRenderer<ShadowCloneEntity> {
        public CloneRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new CrimsonModel<>());
            this.shadowRadius = 0.6f;
        }

        @Override
        public RenderType getRenderType(ShadowCloneEntity e, ResourceLocation tex, MultiBufferSource buf, float pt) {
            return RenderType.entityTranslucent(tex);
        }

        @Override
        public Color getRenderColor(ShadowCloneEntity e, float pt, int light) {
            return Color.ofRGBA(0.55f, 0.06f, 0.09f, 0.72f);
        }

        @Override
        public void scaleModelForRender(float w, float h, PoseStack ps, ShadowCloneEntity e, BakedGeoModel m, boolean re, float pt, int light, int overlay) {
            super.scaleModelForRender(w * 0.48f, h * 0.48f, ps, e, m, re, pt, light, overlay);
        }

        @Override
        protected float getDeathMaxRotation(ShadowCloneEntity e) {
            return 0f;
        }
    }

    public static class AfterimageRenderer extends GeoEntityRenderer<AfterimageEntity> {
        public AfterimageRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new CrimsonModel<>());
            this.shadowRadius = 0f;
        }

        @Override
        public void render(AfterimageEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
            if (!CSConfig.FX_AFTERIMAGE_RENDER.get()) {
                return;
            }
            super.render(e, yaw, pt, ps, buf, light);
        }

        @Override
        public RenderType getRenderType(AfterimageEntity e, ResourceLocation tex, MultiBufferSource buf, float pt) {
            return RenderType.entityTranslucent(tex);
        }

        @Override
        public Color getRenderColor(AfterimageEntity e, float pt, int light) {
            float life = e.life();
            float f = Mth.clamp((e.tickCount + pt) / life, 0f, 1f);
            float a = e.mode() == AfterimageEntity.VISUAL ? 0.55f * (1f - f) : 0.25f + 0.3f * (0.5f + 0.5f * Mth.sin((e.tickCount + pt) * 0.8f));
            return Color.ofRGBA(0.95f, 0.08f, 0.1f, a);
        }

        @Override
        public boolean shouldShowName(AfterimageEntity e) {
            return false;
        }
    }

    /** กรงเล็บแดงหมุน: บล็อกแดงหมุนเร็ว (ริบบิ้นเทรลวาดโดย WorldFxRenderer) */
    public static class ClawRenderer extends EntityRenderer<ClawProjectileEntity> {
        public ClawRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
        }

        @Override
        public void render(ClawProjectileEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
            float t = (e.tickCount + pt);
            ps.pushPose();
            ps.translate(0, 0.45, 0);
            ps.mulPose(Axis.YP.rotationDegrees(t * 55f));
            ps.mulPose(Axis.XP.rotationDegrees(t * 21f));
            ps.scale(0.9f, 0.9f, 0.9f);
            ps.translate(-0.5, -0.5, -0.5);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Blocks.RED_NETHER_BRICKS.defaultBlockState(), ps, buf, LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY);
            ps.popPose();
            ps.pushPose();
            ps.translate(0, 0.45, 0);
            ps.mulPose(Axis.YP.rotationDegrees(-t * 80f));
            ps.mulPose(Axis.ZP.rotationDegrees(t * 33f));
            ps.scale(0.5f, 0.5f, 0.5f);
            ps.translate(-0.5, -0.5, -0.5);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Blocks.REDSTONE_BLOCK.defaultBlockState(), ps, buf, LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY);
            ps.popPose();
        }

        @Override
        public ResourceLocation getTextureLocation(ClawProjectileEntity e) {
            return InventoryMenu.BLOCK_ATLAS;
        }
    }
}

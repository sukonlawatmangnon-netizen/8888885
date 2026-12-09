package com.crimsonshadow.mod.item;

import com.crimsonshadow.mod.ModRegistry;
import com.crimsonshadow.mod.entity.CrimsonShadowBoss;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.ChatFormatting;
import net.minecraft.world.entity.player.Player;

import java.util.List;

/** ตราเรียกเงาแดง - ใช้คลิกขวาบนพื้นเพื่อเรียกบอส */
public class SummonSigilItem extends Item {
    public SummonSigilItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (level.isClientSide || !(level instanceof ServerLevel sl)) {
            return InteractionResult.SUCCESS;
        }
        Player player = ctx.getPlayer();
        BlockPos base = ctx.getClickedPos().relative(ctx.getClickedFace());
        if (!sl.getEntities(ModRegistry.BOSS.get(), e -> true).isEmpty()) {
            fail(player);
            return InteractionResult.FAIL;
        }
        Vec3 spawn = null;
        for (int up = 0; up <= 3 && spawn == null; up++) {
            Vec3 p = new Vec3(base.getX() + 0.5, base.getY() + up, base.getZ() + 0.5);
            AABB box = ModRegistry.BOSS.get().getDimensions().makeBoundingBox(p);
            if (sl.noCollision(box)) {
                spawn = p;
            }
        }
        if (spawn == null) {
            fail(player);
            return InteractionResult.FAIL;
        }
        CrimsonShadowBoss boss = ModRegistry.BOSS.get().create(sl);
        if (boss == null) {
            return InteractionResult.FAIL;
        }
        boss.moveTo(spawn.x, spawn.y, spawn.z, player != null ? player.getYRot() + 180f : 0f, 0f);
        boss.finalizeSpawn(sl, sl.getCurrentDifficultyAt(base), MobSpawnType.MOB_SUMMONED, null, null);
        sl.addFreshEntity(boss);
        LightningBolt bolt = net.minecraft.world.entity.EntityType.LIGHTNING_BOLT.create(sl);
        if (bolt != null) {
            bolt.moveTo(spawn);
            bolt.setVisualOnly(true);
            sl.addFreshEntity(bolt);
        }
        if (player == null || !player.getAbilities().instabuild) {
            ctx.getItemInHand().shrink(1);
        }
        return InteractionResult.CONSUME;
    }

    private static void fail(Player p) {
        if (p != null) {
            p.displayClientMessage(Component.translatable("crimsonshadow.sigil.fail").withStyle(ChatFormatting.RED), true);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tips, TooltipFlag flag) {
        tips.add(Component.translatable("item.crimsonshadow.shadow_sigil.tooltip").withStyle(ChatFormatting.GOLD));
        tips.add(Component.translatable("item.crimsonshadow.shadow_sigil.tooltip2").withStyle(ChatFormatting.DARK_RED));
    }
}

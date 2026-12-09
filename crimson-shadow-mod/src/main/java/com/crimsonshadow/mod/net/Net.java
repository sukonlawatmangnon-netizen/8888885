package com.crimsonshadow.mod.net;

import com.crimsonshadow.mod.CrimsonShadowMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public final class Net {
    private static final String PV = "1";
    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(new ResourceLocation(CrimsonShadowMod.MODID, "main"),
            () -> PV, PV::equals, PV::equals);

    private Net() {
    }

    public static void init() {
        CH.registerMessage(0, FxPacket.class, FxPacket::encode, FxPacket::decode, FxPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void near(Level level, Vec3 p, double range, FxPacket pk) {
        if (level instanceof ServerLevel sl) {
            CH.send(PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(p.x, p.y, p.z, range, sl.dimension())), pk);
        }
    }

    public static void to(ServerPlayer sp, FxPacket pk) {
        CH.send(PacketDistributor.PLAYER.with(() -> sp), pk);
    }
}

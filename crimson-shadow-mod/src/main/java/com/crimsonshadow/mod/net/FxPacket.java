package com.crimsonshadow.mod.net;

import com.crimsonshadow.mod.client.ClientFx;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** แพ็กเก็ตเอฟเฟกต์ทั่วไป server -> client (จอสั่น วงเตือน ริบบิ้น พาร์ติเคิล ฯลฯ) */
public class FxPacket {
    public final int type;
    public final double x, y, z, x2, y2, z2;
    public final float a, b;
    public final int c;

    public FxPacket(int type, double x, double y, double z, double x2, double y2, double z2, float a, float b, int c) {
        this.type = type;
        this.x = x;
        this.y = y;
        this.z = z;
        this.x2 = x2;
        this.y2 = y2;
        this.z2 = z2;
        this.a = a;
        this.b = b;
        this.c = c;
    }

    public static void encode(FxPacket p, FriendlyByteBuf buf) {
        buf.writeVarInt(p.type);
        buf.writeDouble(p.x);
        buf.writeDouble(p.y);
        buf.writeDouble(p.z);
        buf.writeDouble(p.x2);
        buf.writeDouble(p.y2);
        buf.writeDouble(p.z2);
        buf.writeFloat(p.a);
        buf.writeFloat(p.b);
        buf.writeVarInt(p.c);
    }

    public static FxPacket decode(FriendlyByteBuf buf) {
        return new FxPacket(buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(), buf.readFloat(), buf.readVarInt());
    }

    public static void handle(FxPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientFx.handle(p)));
        ctx.get().setPacketHandled(true);
    }
}

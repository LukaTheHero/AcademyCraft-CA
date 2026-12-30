package dev.canalpa.academy;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Clients request actions only. Energy, movement, hits and timing belong to the server. */
public final class Protocol {
    public static final String ID = "academycraft_ca";
    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ID, path); }

    public static final int ARC=1, MAGNET=2, CHARGE=3, FIRE=4, CANCEL=5, ABORT=6;
    public static final int STATS=0, BOLT=1, LATCH=2, MOVE=3, BEAM=4, CHARGING=5, CLEAR=6, STOP=7;

    public record Action(int action) implements CustomPacketPayload {
        public static final Type<Action> TYPE = new Type<>(id("action"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Action> CODEC =
            StreamCodec.of((b,p) -> b.writeByte(p.action), b -> new Action(b.readUnsignedByte()));
        @Override public Type<Action> type() { return TYPE; }
    }

    public record Pulse(int kind, int owner, Vec3 from, Vec3 to, int data) implements CustomPacketPayload {
        public static final Type<Pulse> TYPE = new Type<>(id("field"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Pulse> CODEC =
            StreamCodec.of((b,p) -> {
                b.writeByte(p.kind);
                b.writeVarInt(p.owner);
                b.writeVec3(p.from);
                b.writeVec3(p.to);
                b.writeInt(p.data);
            }, b -> new Pulse(b.readUnsignedByte(), b.readVarInt(), b.readVec3(), b.readVec3(), b.readInt()));
        @Override public Type<Pulse> type() { return TYPE; }
    }
}

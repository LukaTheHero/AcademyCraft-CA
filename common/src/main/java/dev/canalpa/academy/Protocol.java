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

    public static final int ARC=1, MAGNET=2, CHARGE=3, FIRE=4, CANCEL=5, ABORT=6,
        AUX=7, REFRESH=8, TOSS=9, LEARN=40, EQUIP=60, POWER=100;
    public static final int STATS=0, BOLT=1, LATCH=2, MOVE=3, BEAM=4, CHARGING=5, CLEAR=6, STOP=7,
        LINK=8, DEVELOP=9, FLIP=10, DETECT=11, RADAR=12, SURGE=13, PULL=14,
        LIGHTNING=15, TEMPEST=16, WARNING=17, DISMISS=18, DISCONNECT=19, FINISH=20, ARC_FLASH=21, CONDUCT=22, FORK=23;

    public record Notice(String message) implements CustomPacketPayload {
        public static final Type<Notice> TYPE=new Type<>(id("notice"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Notice> CODEC=StreamCodec.of(
            (b,msg) -> b.writeUtf(msg.message,256),b -> new Notice(b.readUtf(256)));
        @Override public Type<Notice> type() {return TYPE;}
    }

    public record Tree(int[] proficiency,int equipped,int cooldown,int energy,int study,int remaining,
                       boolean creative,int output) implements CustomPacketPayload {
        public static final Type<Tree> TYPE=new Type<>(id("tree"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Tree> CODEC=StreamCodec.of((b,t) -> {
            for(int percent:t.proficiency) b.writeByte(percent);
            b.writeByte(t.equipped);
            b.writeVarInt(t.cooldown);
            b.writeByte(t.energy);
            b.writeByte(t.study);
            b.writeVarInt(t.remaining);
            b.writeBoolean(t.creative);
            b.writeByte(t.output);
        },b -> {
            int[] levels=new int[Skill.ALL.length];
            for(int i=0;i<levels.length;i++) levels[i]=b.readByte();
            return new Tree(levels,b.readUnsignedByte(),b.readVarInt(),b.readByte(),b.readByte(),b.readVarInt(),b.readBoolean(),b.readUnsignedByte());
        });
        @Override public Type<Tree> type() { return TYPE; }
    }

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

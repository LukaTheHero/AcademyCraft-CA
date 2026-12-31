package dev.canalpa.academy;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

final class Progress extends SavedData {
    private final Map<UUID,Record> records=new HashMap<>();
    private static final Factory<Progress> FACTORY=new Factory<>(Progress::new,Progress::load,null);
    private static Progress get(ServerPlayer p) {
        return p.serverLevel().getServer().overworld().getDataStorage().computeIfAbsent(FACTORY,Protocol.ID+"_training");
    }
    record Cargo(BlockPos source,BlockState state,String dimension) {}
    static final class Record {
        long nodes=Node.START;
        int xp,output=20,count=1;
        boolean nova,follow;
        int discipline,apps;
        final int[] ranks=new int[5],safe=new int[5];
        int rank(){return discipline==0?0:Math.max(1,ranks[discipline]);}
        boolean breaks(Skill k){return (safe[discipline] & (1<<k.ordinal()))==0;}
        int[] tuning=Tuning.defaults();
        long[] trees=new long[5];
        int[] earned=new int[5];
        void select(int id) {
            trees[discipline]=nodes; earned[discipline]=xp;
            discipline=id; nodes=trees[id]|Node.START;xp=earned[id];
        }
        final List<Cargo> cargo=new ArrayList<>();
        boolean available(Node n) {return n.reachable(nodes,discipline) && Node.points(nodes,xp)>0;}
    }
    static Record record(ServerPlayer p) {
        return get(p).records.computeIfAbsent(p.getUUID(),id -> new Record());
    }
    static long nodes(ServerPlayer p) {var r=record(p);return r.discipline==0?0:Electromaster.boosted(p)?Node.FULL:r.nodes;}
    static boolean knows(ServerPlayer p,Skill k) {return k.node().has(nodes(p));}
    static boolean has(ServerPlayer p,Node n) {return n.has(nodes(p));}
    static boolean unlock(ServerPlayer p,Node n) {
        Record r=record(p);
        if(r.discipline==0 || Electromaster.boosted(p) || !r.available(n)) return false;
        r.nodes|=n.bit();
        dirty(p);return true;
    }
    static void dirty(ServerPlayer p) {get(p).setDirty();}
    static void train(ServerPlayer p,Skill k) {
        if(record(p).discipline!=0 && !Electromaster.boosted(p)) grant(p,Math.max(10,k.tier*5));
    }
    static void grant(ServerPlayer p,int amount) {
        Record r=record(p);
        if(r.discipline==0) return; int before=r.xp;
        r.xp=Math.clamp((long)before+amount,0,Node.MAX_XP);
        if(before!=r.xp) {
            if(r.xp==Node.MAX_XP)AimCommands.award(p,"ac_exp_full");
            dirty(p);
            if(before/Node.PER_POINT<r.xp/Node.PER_POINT)
                Electromaster.hint(p,Discipline.names[r.discipline]+"   /   "+Node.points(r.nodes,r.xp)+" points available");
        }
    }
    private static long route(Node n) {
        return n==null?0:n.bit()|route(n.parent);
    }
    static Progress load(CompoundTag tag,HolderLookup.Provider provider) {
        Progress result=new Progress();
        int version=tag.getInt("version");
        CompoundTag entries=tag.getCompound(version==1?"magnet":"players");
        for(String key:entries.getAllKeys()) {
            try {
                UUID id=UUID.fromString(key);
                Record r=new Record();
                CompoundTag t=entries.getCompound(key);
                r.discipline=version>=4?Math.clamp(t.getInt("class"),0,4):1;
                r.apps=t.getInt("apps")&15;
                r.follow=t.getBoolean("follow");
                for(int j=1;j<=4;j++) {
                    r.ranks[j]=Math.clamp(t.getInt("rank"+j),0,5);r.safe[j]=t.getInt("terrain"+j)&511;
                    r.trees[j]=t.getLong("tree"+j)&Node.FULL;
                    r.earned[j]=Math.clamp(t.getInt("xp"+j),0,Node.MAX_XP);
                }
                for(Tuning knob:Tuning.values()) if(t.contains(knob.name()))
                    r.tuning[knob.ordinal()]=Math.clamp(t.getInt(knob.name()),knob.min(),knob.max);
                if(t.contains("output")) r.output=Math.clamp(t.getInt("output"),0,100);
                if(version>=3) {
                    CompoundTag nodes=t.getCompound("nodes");
                    for(Node n:Node.ALL) if(nodes.getBoolean(n.name())) r.nodes|=n.bit();
                    r.xp=Math.clamp(t.getInt("xp"),0,Node.MAX_XP);
                    r.nova=t.getBoolean("nova");
                    r.count=Math.clamp(t.getInt("count"),1,4);
                    ListTag cargo=t.getList("cargo",Tag.TAG_COMPOUND);
                    for(int i=0;i<cargo.size();i++) {
                        var c=cargo.getCompound(i);
                        var state=NbtUtils.readBlockState(provider.lookupOrThrow(Registries.BLOCK),c.getCompound("state"));
                        if(!state.isAir()) r.cargo.add(new Cargo(BlockPos.of(c.getLong("pos")),state,c.getString("dim")));
                    }
                } else {
                    // Import known abilities and convert past practice to shared experience.
                    int moves=version==1?entries.getInt(key):t.getInt("placements");
                    if(moves>0) r.nodes|=route(Node.MOVE);
                    if(moves>=8) r.nodes|=route(Node.SAND);
                    for(Skill k:Skill.ALL) if(t.contains(k.key())) {
                        r.nodes|=route(k.node());
                        r.xp+=Math.clamp(t.getInt(k.key()),0,100);
                    }
                    r.xp=Math.max(r.xp,(Long.bitCount(r.nodes)-2)*Node.PER_POINT);
                }
                if(version<5)for(int j=1;j<5;j++){
                    long learned=j==r.discipline?r.nodes:r.trees[j];
                    if(learned==0)continue;
                    r.ranks[j]=Node.level(learned);
                    for(Skill k:Skill.ALL)if(k.node().has(learned))r.ranks[j]=Math.max(r.ranks[j],k.tier);
                }
                result.records.put(id,r);
            } catch(IllegalArgumentException ignored) { /* Skip invalid UUIDs. */ }
        }
        return result;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider provider) {
        CompoundTag entries=new CompoundTag();
        records.forEach((id,r) -> {
            CompoundTag t=new CompoundTag(),nodes=new CompoundTag();
            for(Node n:Node.ALL) if(n.has(r.nodes)) nodes.putBoolean(n.name(),true);
            t.put("nodes",nodes);
            t.putInt("apps",r.apps);t.putInt("class",r.discipline);t.putBoolean("follow",r.follow);
            for(int j=1;j<=4;j++){t.putInt("rank"+j,r.ranks[j]);t.putInt("terrain"+j,r.safe[j]);t.putLong("tree"+j,r.trees[j]);t.putInt("xp"+j,r.earned[j]);}
            for(Tuning key:Tuning.values()) t.putInt(key.name(),r.tuning[key.ordinal()]);
            t.putInt("xp",r.xp);t.putInt("output",r.output);t.putInt("count",r.count);
            t.putBoolean("nova",r.nova);
            ListTag cargo=new ListTag();
            for(Cargo entry:r.cargo) {
                CompoundTag c=new CompoundTag();
                c.putLong("pos",entry.source.asLong());c.putString("dim",entry.dimension);
                c.put("state",NbtUtils.writeBlockState(entry.state));cargo.add(c);
            }
            t.put("cargo",cargo);
            entries.put(id.toString(),t);
        });
        tag.put("players",entries);tag.putInt("version",5);
        return tag;
    }
}

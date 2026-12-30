package dev.canalpa.academy;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

/** World-scoped mastery survives death, dimension travel and reconnects. */
final class Progress extends SavedData {
    private final Map<UUID,Record> records=new HashMap<>();
    private static final Factory<Progress> FACTORY=new Factory<>(Progress::new,Progress::load,null);
    private static Progress get(ServerPlayer p) {
        return p.serverLevel().getServer().overworld().getDataStorage().computeIfAbsent(FACTORY,Protocol.ID+"_training");
    }
    static final class Record {
        final int[] xp=new int[Skill.ALL.length];
        Skill equipped=Skill.CURRENT;
        int moves,output=20;
        Record() {
            java.util.Arrays.fill(xp,-1);
            xp[Skill.ARC.ordinal()]=0;
        }
        void placements(int n) {
            moves=Math.clamp(n,0,Flux.MAX_MOVES);
            if(moves>0) xp[Skill.MOVE.ordinal()]=moves*100/Flux.MAX_MOVES;
        }
    }
    static Record record(ServerPlayer p) {
        return get(p).records.computeIfAbsent(p.getUUID(),id -> new Record());
    }
    static boolean knows(ServerPlayer p,Skill k) { return p.isCreative() || record(p).xp[k.ordinal()]>=0; }
    static int count(ServerPlayer p) { return p.isCreative()?Flux.MAX_MOVES:record(p).moves; }
    static boolean learn(ServerPlayer p,Skill k) {
        Record r=record(p);
        if(p.isCreative() || !k.available(r.xp)) return false;
        r.xp[k.ordinal()]=0;
        if(k.auxiliary()) r.equipped=k;
        get(p).setDirty();
        return true;
    }
    static void output(ServerPlayer p,int output) {
        record(p).output=Math.clamp(output,0,100);
        get(p).setDirty();
    }
    static void equip(ServerPlayer p,Skill k) {
        if(k.auxiliary() && knows(p,k)) {
            record(p).equipped=k;
            get(p).setDirty();
        }
    }
    static void train(ServerPlayer p,Skill k) {
        if(p.isCreative() || !knows(p,k)) return;
        Record r=record(p);
        if(r.xp[k.ordinal()]>=100) return;
        if(k==Skill.MOVE) r.placements(r.moves+1);
        else r.xp[k.ordinal()]=Math.min(100,r.xp[k.ordinal()]+10);
        get(p).setDirty();
    }
    static Progress load(CompoundTag tag,HolderLookup.Provider provider) {
        Progress result=new Progress();
        boolean legacy=tag.getInt("version")==1;
        CompoundTag entries=tag.getCompound(legacy?"magnet":"players");
        for(String key:entries.getAllKeys()) {
            try {
                Record r=new Record();
                CompoundTag t=entries.getCompound(key);
                if(!legacy) for(Skill k:Skill.ALL) {
                    if(t.contains(k.key())) r.xp[k.ordinal()]=Math.clamp(t.getInt(k.key()),0,100);
                    if(k.auxiliary() && k.key().equals(t.getString("equipped"))) r.equipped=k;
                }
                if(t.contains("output")) r.output=Math.clamp(t.getInt("output"),0,100);
                r.placements(legacy?entries.getInt(key):t.getInt("placements"));
                result.records.put(UUID.fromString(key),r);
            } catch(IllegalArgumentException ignored) { /* Ignore a corrupt UUID. */ }
        }
        return result;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider provider) {
        CompoundTag entries=new CompoundTag();
        records.forEach((id,r) -> {
            CompoundTag t=new CompoundTag();
            for(Skill k:Skill.ALL) if(r.xp[k.ordinal()]>=0) t.putInt(k.key(),r.xp[k.ordinal()]);
            t.putInt("output",r.output);
            t.putInt("placements",r.moves);
            t.putString("equipped",r.equipped.key());
            entries.put(id.toString(),t);
        });
        tag.put("players",entries);
        tag.putInt("version",2);
        return tag;
    }
}

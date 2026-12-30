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
    final Map<UUID,Integer> placements = new HashMap<>();
    private static final Factory<Progress> FACTORY = new Factory<>(Progress::new, Progress::load, null);
    private static Progress get(ServerPlayer p) {
        return p.serverLevel().getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, Protocol.ID+"_training");
    }
    static int count(ServerPlayer p) {
        return p.isCreative() ? Flux.MAX_MOVES : get(p).placements.getOrDefault(p.getUUID(),0);
    }
    static void earn(ServerPlayer p) {
        int n=count(p);
        if (n<Flux.MAX_MOVES) {
            Progress progress=get(p);
            progress.placements.put(p.getUUID(),n+1);
            progress.setDirty();
        }
    }
    private static Progress load(CompoundTag tag, HolderLookup.Provider provider) {
        Progress progress=new Progress();
        CompoundTag entries=tag.getCompound("magnet");
        for(String key:entries.getAllKeys()) {
            try { progress.placements.put(UUID.fromString(key), Math.clamp(entries.getInt(key),0,Flux.MAX_MOVES)); }
            catch(IllegalArgumentException ignored) { /* Skip a malformed entry without losing other players. */ }
        }
        return progress;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        CompoundTag entries=new CompoundTag();
        placements.forEach((id,n) -> entries.putInt(id.toString(),n));
        tag.put("magnet",entries);
        tag.putInt("version",1);
        return tag;
    }
}

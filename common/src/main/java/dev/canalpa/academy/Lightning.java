package dev.canalpa.academy;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.EventHooks;
import java.util.*;

/** Use NeoForge's lightning hook and vanilla thunderHit. No second damage roll or forest fires. */
final class Lightning {
    final LightningBolt bolt;
    final ServerPlayer caster;
    final Set<Integer> seen=new HashSet<>();
    Lightning(ServerPlayer p){
        caster=p;bolt=new LightningBolt(EntityType.LIGHTNING_BOLT,p.level());
        bolt.setCause(p);bolt.setDamage(0);
    }
    void touch(Entity e){
        if(e==caster || e.isSpectator() || !e.isAlive() || !seen.add(e.getId()))return;
        if(e instanceof net.minecraft.world.entity.player.Player other && !caster.canHarmPlayer(other))return;
        bolt.setPos(e.position());
        if(EventHooks.onEntityStruckByLightning(e,bolt))return;
        int fire=e.getRemainingFireTicks();
        e.thunderHit(caster.serverLevel(),bolt);
        e.setRemainingFireTicks(fire);
    }
    void impact(Vec3 at) {
        var w=caster.serverLevel(); bolt.setPos(at);
        w.gameEvent(bolt,GameEvent.LIGHTNING_STRIKE,at);
        for(var entity:w.getEntitiesOfClass(LivingEntity.class,new AABB(at,at).inflate(2),
            e->e.getBoundingBox().distanceToSqr(at)<=4))touch(entity);
        var center=BlockPos.containing(at);
        for(BlockPos pos:BlockPos.betweenClosed(center.offset(-1,-1,-1),center.offset(1,1,1))) {
            if(!w.hasChunkAt(pos) || !caster.mayInteract(w,pos) || !w.mayInteract(caster,pos))continue;
            var state=w.getBlockState(pos);
            if(state.getBlock() instanceof LightningRodBlock rod) rod.onLightningStrike(state,w,pos.immutable());
            if(state.getBlock() instanceof WeatheringCopper && Electromaster.valid(caster,pos,80)) {
                var clean=WeatheringCopper.getFirst(state);
                if(state!=clean && Electromaster.guard.before(caster,pos.immutable(),state)) w.setBlockAndUpdate(pos,clean);
            }
        }
    }
}

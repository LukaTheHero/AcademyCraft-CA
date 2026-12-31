package dev.canalpa.academy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.CollisionContext;
import static dev.canalpa.academy.Electromaster.*;
import static dev.canalpa.academy.Protocol.*;

final class Magnet {
    static final TagKey<Block> SLUG=TagKey.create(Registries.BLOCK,id("mass_driver"));
    static final TagKey<Block> ROCK=TagKey.create(Registries.BLOCK,id("excavatable"));
    static boolean ammo(ServerPlayer p) {
        var items=Progress.record(p).cargo;
        return Progress.has(p,Node.SIEGE) && !items.isEmpty() &&
            items.stream().allMatch(c -> c.state().is(SLUG) && !c.state().is(SOIL));
    }
    static void activate(ServerPlayer p,Session s) {
        var r=Progress.record(p);
        if(!r.cargo.isEmpty()) {
            int n=r.cargo.size();
            for(int i=0;i<n;i++) s.flight.add(new Projectile(p,r.cargo.get(i),i,n));
            fx(p,CLEAR,Vec3.ZERO,Vec3.ZERO,0);
            sound(p,p.position(),Audio.WAVE,.75f,1.17f);
            s.flux.moveCD=CastRules.ticks(1,Skill.MOVE,s.flux.nodes);
            Progress.train(p,Skill.MOVE);
            return;
        }
        int range=Node.range(Progress.nodes(p),12);
        if(!(p.pick(range,1,false) instanceof BlockHitResult hit) || hit.getType()!=HitResult.Type.BLOCK) {
            hint(p,"Aim at a conductor within "+range+" blocks");return;
        }
        lift(p,s,hit.getBlockPos());
    }
    static void lift(ServerPlayer p,Session s,BlockPos pos) {
        var w=p.serverLevel();var r=Progress.record(p);
        long nodes=Progress.nodes(p);
        int limit=Math.min(Node.capacity(nodes),r.count);
        if(!r.cargo.isEmpty() || !valid(p,pos)) return;
        BlockState first=w.getBlockState(pos);
        if(!allowed(first,Node.SAND.has(nodes))) {
            hint(p,first.is(SOIL)?"Unlock Iron Sand to lift traces of metal in earth.":"No response • try an iron or copper block.");
            return;
        }
        int cost=first.is(SOIL)?Flux.ROCK_COST:Flux.MOVE_COST;
        if(!ready(p,s.flux,cost,s.flux.moveCD)) return;
        var queue=new ArrayDeque<BlockPos>();queue.add(pos);
        var seen=new HashSet<BlockPos>();
        while(!queue.isEmpty() && r.cargo.size()<limit) {
            var at=queue.removeFirst();
            if(!seen.add(at) || !valid(p,at)) continue;
            BlockState state=w.getBlockState(at);
            if(!allowed(state,Node.SAND.has(nodes)) || state.is(SOIL)!=first.is(SOIL) ||
                state.is(SLUG)!=first.is(SLUG) || state.getDestroySpeed(w,at)<0) continue;
            int next=cost+r.cargo.size()*45;
            if(!s.flux.ready(next)) break;
            if(!guard.before(p,at,state) || w.getBlockState(at)!=state ||
                !w.setBlock(at,Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL)) continue;
            r.cargo.add(new Progress.Cargo(at.immutable(),state,w.dimension().location().toString()));
            Progress.dirty(p);
            for(Direction dir:new Direction[]{Direction.NORTH,Direction.SOUTH,Direction.WEST,Direction.EAST,Direction.UP,Direction.DOWN})
                queue.add(at.relative(dir));
        }
        if(r.cargo.isEmpty()) {hint(p,"Cannot lift a protected block");return;}
        s.flux.spend(cost+(r.cargo.size()-1)*45,12+4*r.cargo.size());
        broadcast(p);
        sound(p,pos.getCenter(),Audio.LIFT,.7f,1f);
    }
    private static void broadcast(ServerPlayer p) {
        var cargo=Progress.record(p).cargo;
        for(int i=0;i<cargo.size();i++) {
            var c=cargo.get(i);
            fx(p,LATCH,c.source().getCenter(),new Vec3(i,cargo.size(),0),Block.getId(c.state()));
        }
    }
    static void consume(ServerPlayer p) {
        Progress.record(p).cargo.clear();Progress.dirty(p);fx(p,CLEAR,Vec3.ZERO,Vec3.ZERO,0);
    }
    static void recover(ServerPlayer p,Session s) {
        s.flight.clear();
        var r=Progress.record(p);
        if(r.cargo.isEmpty()) return;
        for(var c:r.cargo) restore(p,c);
        consume(p);
    }
    static void restore(ServerPlayer p,Progress.Cargo c) {
        var w=p.serverLevel();
        if(c.dimension().equals(w.dimension().location().toString()) && place(p,c,c.source(),Direction.UP)) return;
        // A blocked source must never overwrite a player's build.
        var drop=new net.minecraft.world.entity.item.ItemEntity(w,p.getX(),p.getY()+.25,p.getZ(),new ItemStack(c.state().getBlock()));
        drop.setDefaultPickUpDelay();
        w.addFreshEntity(drop);
    }
    static boolean place(ServerPlayer p,Progress.Cargo c,BlockPos dest,Direction face) {
        var w=p.serverLevel();BlockState state=c.state();
        if(!valid(p,dest,96) || !w.getBlockState(dest).isAir() || !state.canSurvive(w,dest) ||
            !w.isUnobstructed(state,dest,CollisionContext.empty()) || !guard.place(p,dest,state,face)) return false;
        w.updateNeighborsAt(dest,state.getBlock());
        return true;
    }
    static void tick(ServerPlayer p,Session s) {
        if(s.flight.isEmpty()) {
            if(p.tickCount%40==0 && !Progress.record(p).cargo.isEmpty()) broadcast(p);
            return;
        }
        for(var it=s.flight.iterator();it.hasNext();) {
            var shot=it.next();
            if(!shot.advance(p)) continue;
            it.remove();
            Progress.record(p).cargo.remove(shot.cargo);Progress.dirty(p);
        }
    }
    static final class Projectile {
        final Progress.Cargo cargo;
        final Set<Integer> hit=new HashSet<>();
        Vec3 at,velocity;
        int age;
        double behind;
        Projectile(ServerPlayer p,Progress.Cargo cargo,int i,int n) {
            this.cargo=cargo;
            Vec3 aim=p.getLookAngle(),side=new Vec3(aim.z,0,-aim.x).normalize();
            double offset=i-(n-1)*.5;
            at=p.getEyePosition();
            velocity=aim.add(side.scale(.042*offset)).normalize().scale(Progress.has(p,Node.IMPACT)?2.15:1.55);
        }
        boolean advance(ServerPlayer p) {
            var w=p.serverLevel();
            Vec3 next=at.add(velocity);
            if(++age>52 || !w.hasChunkAt(BlockPos.containing(next)) || p.position().distanceToSqr(next)>90*90) {
                restore(p,cargo);return true;
            }
            var wall=w.clip(new ClipContext(at,next,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
            boolean solid=wall.getType()==HitResult.Type.BLOCK;
            if(solid) next=wall.getLocation();
            behind-=at.distanceTo(next);
            for(var e:w.getEntitiesOfClass(LivingEntity.class,new AABB(at,next).inflate(.65),
                    e -> combatTarget(p,e) && !hit.contains(e.getId()))) {
                var clip=e.getBoundingBox().inflate(.32).clip(at,next);
                if(clip.isEmpty() && !e.getBoundingBox().inflate(.32).contains(at)) continue;
                hit.add(e.getId());
                float base=cargo.state().is(SOIL)?9:14;
                if(Progress.has(p,Node.IMPACT)) base*=1.6f;
                e.hurt(p.damageSources().playerAttack(p),Node.damage(Progress.nodes(p),session(p).flux.cp,base));
                e.push(velocity.x*.13,.18,velocity.z*.13);
                // Signed distance remaining. Take the target's far side even when a step ends in front of it.
                behind=Math.max(behind,1.15+e.getBbWidth()*.5+
                    e.getBoundingBox().getCenter().subtract(next).dot(velocity.normalize()));
                fx(p,BOLT,at,e.getBoundingBox().getCenter(),1);
            }
            fx(p,FLIGHT,at,next,Block.getId(cargo.state()));
            at=next;
            velocity=velocity.scale(.994).add(0,-.071,0);
            if(!solid && (hit.isEmpty() || behind>0)) return false;
            BlockPos place=solid?wall.getBlockPos().relative(wall.getDirection()):BlockPos.containing(at);
            if(!solid) {
                for(int i=0;i<3 && w.getBlockState(place.below()).isAir();i++) place=place.below();
                if(w.getBlockState(place.below()).isAir()) return false;
            }
            Direction face=solid?wall.getDirection():Direction.UP;
            for(BlockPos candidate:List.of(place,place.east(),place.west(),place.south(),place.north(),place.above(),place.above(2))) {
                if(!solid && w.getBlockState(candidate.below()).isAir()) continue;
                if(!place(p,cargo,candidate,face)) continue;
                fx(p,LAND,candidate.getCenter(),at,0);
                sound(p,candidate.getCenter(),SoundEvents.IRON_GOLEM_REPAIR,.64f,.86f);
                return true;
            }
            if(!solid) return false;
            restore(p,cargo);return true;
        }
    }

    // Only natural terrain is eligible. Protected or non-terrain center voxels stop the shot.
    static Vec3 tunnel(ServerPlayer p,int count) {
        var w=p.serverLevel();Vec3 a=p.getEyePosition(),dir=p.getLookAngle(),last=a;
        int length=Node.range(Progress.nodes(p),50+count*12);
        double radius=2.75+count*.67;
        int r=(int)Math.ceil(radius);
        Set<BlockPos> visited=new HashSet<>();
        for(double t=.5;t<=length;t+=.5) {
            Vec3 center=a.add(dir.scale(t));BlockPos middle=BlockPos.containing(center);
            if(!valid(p,middle,128)) break;
            var core=w.getBlockState(middle);
            if(!core.isAir() && !core.canBeReplaced() && (core.hasBlockEntity() || !core.getCollisionShape(w,middle).isEmpty()) && !remove(p,middle,core)) break;
            last=center;
            if(t<2) continue;
            for(BlockPos raw:BlockPos.betweenClosed(middle.offset(-r,-r,-r),middle.offset(r,r,r))) {
                if(!raw.closerToCenterThan(center,radius) || raw.getCenter().subtract(a).dot(dir)<1.5) continue;
                BlockPos pos=raw.immutable();
                if(!visited.add(pos) || !valid(p,pos,128)) continue;
                BlockState state=w.getBlockState(pos);
                if(!state.isAir()) remove(p,pos,state);
            }
        }
        return last;
    }
    private static boolean remove(ServerPlayer p,BlockPos pos,BlockState state) {
        var w=p.serverLevel();
        return (state.is(ROCK) || state.canBeReplaced()) && !state.hasBlockEntity() && state.getFluidState().isEmpty() &&
            state.getDestroySpeed(w,pos)>=0 && guard.before(p,pos,state) && w.getBlockState(pos)==state &&
            w.destroyBlock(pos,false,p);
    }
}

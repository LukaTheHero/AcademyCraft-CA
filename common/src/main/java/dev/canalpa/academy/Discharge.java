package dev.canalpa.academy;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import static dev.canalpa.academy.Electromaster.*;
import static dev.canalpa.academy.Protocol.*;

final class Discharge {
    record Setting(int output,long nodes,int cp,int distance) {
        Setting(int output,long nodes,int cp) {this(output,nodes,cp,10+Math.max(0,Math.clamp(output,0,100)-20)/8);}
        Setting(int output) {this(output,Node.START,1000);}
        Setting { output=Math.clamp(output,0,100); }
        int cost() { return 40+(output*5+1)/2; }
        int damage() { return Math.round(Node.damage(nodes,cp,4+(output*15+50)/100)); }
        int range() { return Node.range(nodes,10+output/4); }
        int spread() { return Math.clamp(distance,0,Tuning.SPREAD.limit(nodes)); }
        int jumps() { return 1+output/25+(Node.FORK.has(nodes)?2:0); }
        int heat() { return 12+output/4; }
    }
    static void cast(ServerPlayer p,Session s) {
        var r=Progress.record(p);
        Setting power=new Setting(r.output,s.flux.nodes,s.flux.cp,Tuning.SPREAD.get(r.tuning,s.flux.nodes));
        if(!ready(p,s.flux,power.cost(),s.flux.arcCD)) return;
        Vec3 a=p.getEyePosition();
        BlockHitResult block=p.level().clip(new ClipContext(a,a.add(p.getLookAngle().scale(power.range())),
            ClipContext.Block.OUTLINE,ClipContext.Fluid.ANY,p));
        Vec3 b=block.getLocation();
        EntityHitResult hit=ProjectileUtil.getEntityHitResult(p.level(),p,a,b,new AABB(a,b).inflate(1),
            e -> e instanceof LivingEntity l && combatTarget(p,l),.22f);
        if(hit!=null) b=hit.getLocation();
        Progress.train(p,Skill.ARC);
        s.flux.spend(power.cost(),power.heat());
        s.flux.arcCD=Node.cooldown(s.flux.nodes,Skill.ARC.cooldown);
        fx(p,ARC_FLASH,a,b,power.output());
        sound(p,a,Audio.ARC,.72f,1.15f-power.output()*.003f);
        var lightning=new Lightning(p);
        var wet=waterAt(p,b);
        if(wet!=null) conduct(p,wet,6+power.output()*14/100,power.damage(),lightning);
        else lightning.impact(b);
        LivingEntity first=hit!=null?(LivingEntity)hit.getEntity():null;
        if(first==null && wet==null && block.getType()==HitResult.Type.BLOCK) {
            Vec3 origin=b.add(a.subtract(b).normalize().scale(.06));
            first=p.level().getEntitiesOfClass(LivingEntity.class,new AABB(origin,origin).inflate(2),
                e->combatTarget(p,e) && e.getBoundingBox().distanceToSqr(origin)<=4 &&
                p.level().clip(new ClipContext(origin,e.getBoundingBox().getCenter(),ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS)
                .stream().min(Comparator.comparingDouble(e->e.getBoundingBox().distanceToSqr(origin))).orElse(null);
            if(first!=null)fx(p,FORK,b,first.getBoundingBox().getCenter(),power.output());
        }
        if(first!=null) chain(p,first,power,lightning,(from,to)->{
            if(Node.RESERVE.has(s.flux.nodes))s.flux.cp=Math.min(s.flux.max(),s.flux.cp+60);
            fx(p,FORK,from,to,power.output());
            var water=waterAt(p,to);
            if(water!=null && wet==null) conduct(p,water,6+power.output()*14/100,power.damage(),lightning);
        });
    }
    static BlockPos waterAt(ServerPlayer p,Vec3 at) {
        for(double y:new double[]{0,-.08,-.72}) {
            BlockPos pos=BlockPos.containing(at.add(0,y,0));
            if(p.level().getFluidState(pos).is(FluidTags.WATER))return pos;
        }
        return null;
    }
    static void conduct(ServerPlayer p,BlockPos start,int radius,float damage,Lightning lightning) {
        lightning.impact(start.getCenter());
        fx(p,CONDUCT,start.getCenter(),start.getCenter(),radius);
        flood(p,start,start.getCenter(),radius,damage,lightning);
    }
    static void chain(ServerPlayer p,LivingEntity first,Setting power,Lightning lightning,
            java.util.function.BiConsumer<Vec3,Vec3> spark) {
        var level=p.serverLevel();
        var visited=new HashSet<Integer>();
        LivingEntity target=first;
        double radius=power.spread();
        for(int i=0;i<=power.jumps();i++) {
            visited.add(target.getId());
            Vec3 origin=target.getBoundingBox().getCenter();
            lightning.touch(target);
            target.hurt(p.damageSources().playerAttack(p),i==0?power.damage():Math.max(2,power.damage()*.75f));
            if(i==power.jumps() || radius<=0) return;
            var options=level.getEntitiesOfClass(LivingEntity.class,new AABB(origin,origin).inflate(radius),
                e -> !visited.contains(e.getId()) && combatTarget(p,e) &&
                    e.getBoundingBox().getCenter().distanceToSqr(origin)<=radius*radius);
            options.sort(Comparator.comparingDouble(e -> e.distanceToSqr(origin)));
            LivingEntity next=null;
            for(var candidate:options) {
                Vec3 end=candidate.getBoundingBox().getCenter();
                if(level.clip(new ClipContext(origin,end,ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE,p)).getType()!=HitResult.Type.MISS) continue;
                next=candidate;
                spark.accept(origin,end);
                break;
            }
            if(next==null) return;
            target=next;
        }
    }

    // One cast visits each cell at most once. No chunk loads or searches outside the impact area.
    static final int R=20, WIDTH=2*R+3, CENTER=R+1;
    private static int index(int x,int y,int z) {return (x*WIDTH+y)*WIDTH+z;}
    static final class Water {
        final BlockPos origin;
        final BitSet wet=new BitSet(WIDTH*WIDTH*WIDTH);
        Water(net.minecraft.world.level.Level level,BlockPos start,Vec3 impact) {this(level,start,impact,R);}
        Water(net.minecraft.world.level.Level level,BlockPos start,Vec3 impact,int radius) {
            origin=start;
            BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
            BitSet seen=new BitSet(WIDTH*WIDTH*WIDTH);
            int[] queue=new int[WIDTH*WIDTH*WIDTH];
            int read=0,write=0;
            int seed=index(CENTER,CENTER,CENTER);
            queue[write++]=seed;
            seen.set(seed);
            int[] steps={1,-1,WIDTH,-WIDTH,WIDTH*WIDTH,-WIDTH*WIDTH};
            while(read<write) {
                int n=queue[read++];
                int x=n/(WIDTH*WIDTH)-CENTER,y=n/WIDTH%WIDTH-CENTER,z=n%WIDTH-CENTER;
                if(Math.abs(x)>R || Math.abs(y)>R || Math.abs(z)>R) continue;
                pos.setWithOffset(start,x,y,z);
                if(!pos.closerToCenterThan(impact,radius+.01) || !level.hasChunkAt(pos) ||
                    !level.getFluidState(pos).is(FluidTags.WATER)) continue;
                wet.set(n);
                for(int offset:steps) if(!seen.get(n+offset)) {
                    seen.set(n+offset);
                    queue[write++]=n+offset;
                }
            }
        }
        boolean touches(ServerLevel level,AABB box) {
            for(BlockPos pos:BlockPos.betweenClosed(BlockPos.containing(box.minX,box.minY-.001,box.minZ),
                    BlockPos.containing(box.maxX,box.maxY,box.maxZ))) {
                int x=pos.getX()-origin.getX(),y=pos.getY()-origin.getY(),z=pos.getZ()-origin.getZ();
                if(Math.abs(x)>R || Math.abs(y)>R || Math.abs(z)>R || !wet.get(index(x+CENTER,y+CENTER,z+CENTER))) continue;
                double top=pos.getY()+level.getFluidState(pos).getHeight(level,pos);
                if(box.minY<=top+.001 && box.maxY>pos.getY() && box.maxX>pos.getX() && box.minX<pos.getX()+1
                        && box.maxZ>pos.getZ() && box.minZ<pos.getZ()+1) return true;
            }
            return false;
        }
    }
    static void flood(ServerPlayer p,BlockPos start,Vec3 impact,int radius,float damage,Lightning lightning) {
        ServerLevel level=p.serverLevel();
        Water connected=new Water(level,start,impact,radius);

        for(var e:level.getEntitiesOfClass(LivingEntity.class,new AABB(impact,impact).inflate(radius),
                e -> e.isAlive() && !e.isSpectator() && e.getBoundingBox().distanceToSqr(impact)<=radius*radius)) {
            if(e instanceof Player other && e!=p && !p.canHarmPlayer(other)) continue;
            if(!connected.touches(level,e.getBoundingBox())) continue;
            lightning.touch(e);
            e.hurt(p.damageSources().playerAttack(p),damage);
        }
    }
}

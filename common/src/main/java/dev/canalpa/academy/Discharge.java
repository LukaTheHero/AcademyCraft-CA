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
    record Setting(int output,long nodes,int cp) {
        Setting(int output) {this(output,Node.START,1000);}
        Setting { output=Math.clamp(output,0,100); }
        int cost() { return 40+(output*5+1)/2; }
        int damage() { return Math.round(Node.damage(nodes,cp,4+(output*15+50)/100)); }
        int range() { return Node.range(nodes,10+output/4); }
        int chance() { return Math.min(100,20+output*3/4+(Node.ION.has(nodes)?10:0)); }
        int spread() { return 10+Math.max(0,output-20)/8+(Node.ION.has(nodes)?4:0); }
        int jumps() { return 1+output/25+(Node.FORK.has(nodes)?2:0); }
        int heat() { return 12+output/4; }
    }
    static void cast(ServerPlayer p,Session s) {
        Setting power=new Setting(Progress.record(p).output,s.flux.nodes,s.flux.cp);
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
        sound(p,a,SoundEvents.TRIDENT_THROW.value(),.6f,1.85f-power.output()*.006f);
        sound(p,b,SoundEvents.RESPAWN_ANCHOR_CHARGE,.5f,1.8f-power.output()*.008f);
        if(power.output()>=70) sound(p,b,SoundEvents.TRIDENT_THUNDER.value(),.45f,1.8f);
        if(hit!=null) chain(p,(LivingEntity)hit.getEntity(),power,() -> p.getRandom().nextInt(100),
            (from,to) -> {
                if(Node.RESERVE.has(s.flux.nodes)) s.flux.cp=Math.min(s.flux.max(),s.flux.cp+60);
                fx(p,FORK,from,to,power.output());
            });
        else if(block.getType()==HitResult.Type.BLOCK && p.level().getFluidState(block.getBlockPos()).is(FluidTags.WATER))
        {
            Vec3 impact=b;
            fx(p,CONDUCT,impact,impact.add(0,1,0),power.output());
            flood(p,block.getBlockPos(),impact,power,point -> fx(p,FORK,impact,point,power.output()));
        }
    }
    static void chain(ServerPlayer p,LivingEntity first,Setting power,java.util.function.IntSupplier roll,
            java.util.function.BiConsumer<Vec3,Vec3> spark) {
        var level=p.serverLevel();
        var visited=new HashSet<Integer>();
        LivingEntity target=first;
        double radius=power.spread();
        for(int i=0;i<=power.jumps();i++) {
            visited.add(target.getId());
            Vec3 origin=target.getBoundingBox().getCenter();
            target.hurt(p.damageSources().playerAttack(p),i==0?power.damage():Math.max(2,power.damage()*.75f));
            if(i==power.jumps() || roll.getAsInt()>=power.chance()) return;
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
        Water(ServerLevel level,BlockPos start,Vec3 impact) {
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
                if(!pos.closerToCenterThan(impact,R+1) || !level.hasChunkAt(pos) ||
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
    static void flood(ServerPlayer p,BlockPos start,Vec3 impact,Setting power,java.util.function.Consumer<Vec3> spark) {
        ServerLevel level=p.serverLevel();
        Water connected=new Water(level,start,impact);
        int visual=0;
        for(var e:level.getEntitiesOfClass(LivingEntity.class,new AABB(impact,impact).inflate(R),
                e -> e.isAlive() && !e.isSpectator() && e.getBoundingBox().distanceToSqr(impact)<=R*R)) {
            if(e instanceof Player other && e!=p && !p.canHarmPlayer(other)) continue;
            if(!connected.touches(level,e.getBoundingBox())) continue;
            if(visual++<32) spark.accept(e.getBoundingBox().getCenter());
            e.hurt(p.damageSources().playerAttack(p),power.damage());
        }
    }
}

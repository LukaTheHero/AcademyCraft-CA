package dev.canalpa.academy;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import static dev.canalpa.academy.Electromaster.*;
import static dev.canalpa.academy.Protocol.*;

final class Legacy {
    static final Map<LivingEntity,Integer> irradiated=new WeakHashMap<>();
    static boolean clear(ServerPlayer p,LivingEntity e,Vec3 dest) {
        var w=p.serverLevel();var pos=BlockPos.containing(dest);
        return w.isInWorldBounds(pos) && w.getWorldBorder().isWithinBounds(pos) && w.hasChunkAt(pos) &&
            !e.isPassenger() && !e.isVehicle() && w.noCollision(e,e.getBoundingBox().move(dest.subtract(e.position())));
    }
    static boolean blink(ServerPlayer p,Vec3 dest) {
        if(dest==null || !clear(p,p,dest)){hint(p,"No clear arrival space");return false;}
        fx(p,RIFT,p.getEyePosition(),dest.add(0,1,0),0);
        p.teleportTo(dest.x,dest.y,dest.z);p.fallDistance=0;return true;
    }
    static void tick(ServerPlayer p,Session s) {
        if(s.wing>0){
            --s.wing;p.fallDistance=0;
            p.setDeltaMovement(p.getLookAngle().scale(1.17));p.hurtMarked=true;
            if(s.wing%5==0)fx(p,VECTORIAL,p.getEyePosition(),p.position().subtract(p.getLookAngle().scale(2)),0);
        }
        if(s.shield<=0)return;
        --s.shield;
        for(var shot:p.level().getEntitiesOfClass(Projectile.class,p.getBoundingBox().inflate(3),
                e->e.getOwner()!=p && e.getDeltaMovement().dot(p.position().subtract(e.position()))>0)){
            fx(p,s.shieldType==2?MOLTEN:VECTORIAL,p.getEyePosition(),shot.position(),0);
            if(s.shieldType==2)shot.discard();
            else {shot.setOwner(p);shot.setDeltaMovement(s.shieldType==4?p.getLookAngle().scale(2.4):new Vec3(0,-.65,0));shot.hurtMarked=true;}
        }
    }
    static void mine(ServerPlayer p,BlockPos pos,boolean luck) {
        var w=p.serverLevel();
        if(!valid(p,pos,80))return;
        var state=w.getBlockState(pos);
        if(state.isAir() || state.hasBlockEntity() || state.getDestroySpeed(w,pos)<0 || !state.getFluidState().isEmpty())return;
        var hand=p.getMainHandItem().copy();
        if(p.gameMode.destroyBlock(pos) && luck && !p.isCreative() && state.is(net.minecraft.tags.BlockTags.create(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c","ores"))) && p.getRandom().nextFloat()<.28f && hand.isCorrectToolForDrops(state))
            Block.dropResources(state,w,pos,null,p,hand);
    }
    static void use(ServerPlayer p,Session s,int id,Skill k) {
        int i=k.ordinal(),bonuses=0,discount=0;
        long bits=s.flux.nodes;
        for(Node n:Node.ALL) if(n.skill==null && Discipline.root(n)==k.node() && n.has(bits)){
            if(n==Node.MOTOR || n==Node.IMPACT || n==Node.SAND)discount++;
            else if(n!=Node.ROAM && n!=Node.FRAME && n!=Node.SUSTAIN && !(id==2 && n==Node.DRAW))
                bonuses|=n.parent.skill!=null?1:2;
        }
        int cost=k.cost*(100-discount*20)/100;
        if(!ready(p,s.flux,cost,s.cooldowns[i]))return;
        int reach=Node.range(bits,(int)((id==4 && (i==0 || i==6)?6:14+4*k.tier)*((bonuses&1)!=0?1.3:1)));
        int time=(bonuses&1)!=0?156:120;
        int kind=id==2?MOLTEN:id==3?RIFT:VECTORIAL;
        var w=p.serverLevel();Vec3 a=p.getEyePosition(),dir=p.getLookAngle();
        var hit=(BlockHitResult)p.pick(reach,1,false);
        Vec3 end=hit.getLocation();
        var trace=ProjectileUtil.getEntityHitResult(w,p,a,end,new AABB(a,end).inflate(1),
            e->e instanceof LivingEntity l && combatTarget(p,l),.36f);
        LivingEntity target=trace==null?null:(LivingEntity)trace.getEntity();
        if(target!=null)end=target.getBoundingBox().getCenter();
        int code=id*10+i;
        int radius=Node.ROAM.has(bits) && i==8?14:7;
        var affected=new ArrayList<LivingEntity>();
        switch(code) {
            case 21,26 -> {
                if(!Progress.record(p).breaks(k)){hint(p,"Block destruction disabled in Quick Tune");return;}
                if(hit.getType()!=HitResult.Type.BLOCK){hint(p,"Aim at terrain");return;}
                int size=i==1?0:1;var axis=hit.getDirection().getAxis();
                for(int x=-size;x<=size;x++)for(int y=-size;y<=size;y++)
                    mine(p,hit.getBlockPos().offset(axis==Direction.Axis.X?0:x,axis==Direction.Axis.Y?0:y,
                        axis==Direction.Axis.X?x:axis==Direction.Axis.Y?y:0),Node.DRAW.has(bits));
            }
            case 23,43,47 -> {s.shield=time;s.shieldType=id==2?2:i==7?4:3;end=p.position();}
            case 24,42 -> {p.setDeltaMovement(dir.scale(reach*.075).add(0,code==24?1.1:.45,0));p.hurtMarked=true;end=p.position();}
            case 45 -> {s.wing=time+(Node.FRAME.has(bits)?80:0);end=p.position();}
            case 30 -> {
                if(target==null || p.getOffhandItem().isEmpty()){hint(p,"Aim at a mob with an item in your offhand");return;}
                if(!s.flux.infinite && !p.isCreative()){
                    var item=p.drop(p.getOffhandItem().split(1),false);
                    if(item!=null)item.setPos(target.position());
                }
                affected.add(target);
            }
            case 31,32,35 -> {
                Vec3 dest=null;
                if(code==31){
                    if(hit.getType()==HitResult.Type.BLOCK)
                        for(double d=a.distanceTo(end)+.5;d<=reach;d+=.5){
                            var tryPos=p.position().add(dir.scale(d));if(clear(p,p,tryPos)){dest=tryPos;break;}
                        }
                } else if(code==32)dest=Vec3.atBottomCenterOf(hit.getBlockPos().relative(hit.getDirection()));
                else dest=p.position().add(dir.scale(Math.min(reach*.45,Math.max(0,a.distanceTo(end)-.6))));
                if(!blink(p,dest))return; end=p.getEyePosition();
            }
            case 33 -> {
                var from=hit.getBlockPos();var to=from.relative(p.getDirection());
                if(hit.getType()!=HitResult.Type.BLOCK || !valid(p,from,reach+2) || !valid(p,to,reach+2) || !w.isEmptyBlock(to))return;
                var state=w.getBlockState(from);
                if(state.isAir() || state.hasBlockEntity() || state.getDestroySpeed(w,from)<0 ||
                    !state.getFluidState().isEmpty() || !state.isCollisionShapeFullBlock(w,from) || !state.canSurvive(w,to)
                    || !guard.before(p,from,state) || w.getBlockState(from)!=state)return;
                if(!guard.place(p,to,state,p.getDirection()))return;
                if(!w.removeBlock(from,false)) w.removeBlock(to,false);
                end=to.getCenter();
            }
            case 34 -> {
                if(p.isShiftKeyDown()){
                    s.mark=p.position();s.markWorld=w.dimension();hint(p,"Return point saved");end=p.position();
                } else {if(s.markWorld!=w.dimension() || !blink(p,s.mark))return;end=p.getEyePosition();}
            }
            case 37 -> {
                if(target==null || !clear(p,p,target.position()) || !clear(p,target,p.position())){hint(p,"No clear exchange");return;}
                Vec3 old=p.position();if(!blink(p,target.position()))return;target.teleportTo(old.x,old.y,old.z);
            }
            case 27,44 -> {
                int length=code==27?reach:6;
                for(double d=1;d<=length;d+=.45){
                    end=a.add(dir.scale(d));var pos=BlockPos.containing(end);
                    if(!valid(p,pos,reach+2))break;
                    var state=w.getBlockState(pos);
                    if(state.isAir() || state.canBeReplaced())continue;
                    if(!Progress.record(p).breaks(k) || state.hasBlockEntity() || state.getDestroySpeed(w,pos)<0 || state.getDestroySpeed(w,pos)>(code==27?6:1.5)
                        || !guard.before(p,pos,state) || !w.destroyBlock(pos,false,p))break;
                }
                for(var e:w.getEntitiesOfClass(LivingEntity.class,new AABB(a,end).inflate(2),e->combatTarget(p,e)))
                    if(e.getBoundingBox().inflate(.9).clip(a,end).isPresent())affected.add(e);
            }
            case 22,25,28,38,41,48 -> {
                boolean area=code==38 || code==48;
                Vec3 center=area?end:a;
                double r=area?radius:reach;
                var list=w.getEntitiesOfClass(LivingEntity.class,new AABB(center,center).inflate(r),
                    e->combatTarget(p,e) && e.distanceToSqr(center)<=r*r && p.hasLineOfSight(e));
                list.sort(Comparator.comparingDouble(e->e.distanceToSqr(center)));
                for(var e:list){
                    if(!area && dir.dot(e.position().subtract(a).normalize()) < (code==28?-1:code==41?.82:.46)) continue;
                    if(code==38)e.push(center.subtract(e.position()).normalize().scale(1.4));
                    if(code==41)e.push(dir.scale(.7).add(0,.82,0));
                    affected.add(e);
                    if(affected.size()>=(code==22?3:code==25 && !Node.FRAME.has(bits)?5:code==28?radius:16))break;
                }
            }
            default -> {if(target!=null)affected.add(target);}
        }
        fx(p,kind,a,end,i);
        float force=Node.damage(bits,s.flux.cp,switch(code){case 36,46->28;case 27,48->52;case 40->13;default->6+3*k.tier;});
        if(id==3 && Node.SUSTAIN.has(bits))force*=1.2f;
        if(id==3 && Node.FRAME.has(bits) && !affected.isEmpty() && ++s.crit%3==0)force*=2;
        for(var e:affected) {
            float damage=force;
            if(id==2 && Node.SUSTAIN.has(bits)){
                if(irradiated.getOrDefault(e,-1)>e.tickCount)damage*=1.5f;
                irradiated.put(e,e.tickCount+80);
            }
            if(id==4 && Node.SUSTAIN.has(bits))s.flux.cp=Math.min(s.flux.max(),s.flux.cp+24);
            e.hurt(p.damageSources().playerAttack(p),damage);
            if(code==40 || code==44)e.push(dir.scale(code==44?2.6:1.4).add(0,.21,0));
            fx(p,kind,a,e.getBoundingBox().getCenter(),i);
        }
        sound(p,a,id==2?Audio.ARC:id==3?Audio.LIFT:Audio.WAVE,.65f,.82f+i*.033f);
        s.flux.spend(cost,k.tier*6+6);
        s.cooldowns[i]=CastRules.ticks(id,k,bits);
        Progress.train(p,k);
    }
}

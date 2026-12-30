package dev.canalpa.academy;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import static dev.canalpa.academy.Electromaster.*;
import static dev.canalpa.academy.Protocol.*;

/** Auxiliary casts. Client input carries neither a hit position nor a target id. */
final class Powers {
    static void use(ServerPlayer p,Session s,Skill k) {
        boolean drain=k==Skill.CURRENT && p.isShiftKeyDown();
        if(!ready(p,s.flux,drain?0:k.cost,s.cooldowns[k.ordinal()])) return;
        Vec3 eye=p.getEyePosition();
        switch(k) {
            case CURRENT -> {
                if(!(p.pick(6,1,false) instanceof BlockHitResult hit) || hit.getType()!=HitResult.Type.BLOCK ||
                        DeveloperBlock.energy(p,hit.getBlockPos())<0) {
                    hint(p,"Aim at an Ability Developer within 6 blocks"); return;
                }
                BlockPos pos=hit.getBlockPos();
                if(!DeveloperBlock.adjust(p,pos,drain?-1:1)) {
                    hint(p,drain?"Developer empty":"Developer full • Sneak and use Charging to draw power"); return;
                }
                fx(p,BOLT,eye,pos.getCenter(),0);
                sound(p,eye,SoundEvents.RESPAWN_ANCHOR_CHARGE,.4f,drain?.9f:1.65f);
                hint(p,"Developer   "+DeveloperBlock.energy(p,pos)+" / 15");
                if(drain) {
                    s.flux.cp=Math.min(Flux.MAX,s.flux.cp+40);
                    s.cooldowns[k.ordinal()]=k.cooldown;
                    return;
                }
            }
            case PULL -> {
                if(!(p.pick(18,1,false) instanceof BlockHitResult hit) || hit.getType()!=HitResult.Type.BLOCK ||
                        !allowed(p.level().getBlockState(hit.getBlockPos()),Flux.level(Progress.count(p)))) {
                    hint(p,"Aim at a metal anchor within 18 blocks"); return;
                }
                if(p.isPassenger() || p.isSleeping()) return;
                Vec3 d=hit.getLocation().subtract(eye);
                p.setDeltaMovement(d.normalize().scale(Math.min(1.55,d.length()*.2)).add(0,.25,0));
                p.hurtMarked=true;
                p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,65,0,false,false));
                fx(p,PULL,eye,hit.getLocation(),0);
                sound(p,eye,SoundEvents.TRIDENT_RIPTIDE_1.value(),.6f,1.65f);
            }
            case SCAN -> scan(p);
            case BODY -> {
                for(var effect:List.of(MobEffects.MOVEMENT_SPEED,MobEffects.JUMP,MobEffects.DAMAGE_RESISTANCE,
                        MobEffects.REGENERATION,MobEffects.DAMAGE_BOOST))
                    p.addEffect(new MobEffectInstance(effect,240,effect==MobEffects.MOVEMENT_SPEED?1:0,false,false));
                fx(p,SURGE,p.position(),eye,0);
                sound(p,eye,SoundEvents.BEACON_POWER_SELECT,.65f,1.15f);
            }
            case STRIKE,STORM -> {
                boolean storm=k==Skill.STORM;
                Vec3 end=p.pick(storm?38:24,1,false).getLocation();
                var hit=ProjectileUtil.getEntityHitResult(p.level(),p,eye,end,new AABB(eye,end).inflate(1),
                    e -> e instanceof LivingEntity l && combatTarget(p,l),.24f);
                if(hit!=null) end=hit.getEntity().getBoundingBox().getCenter();
                s.target=end;
                if(storm) {
                    s.storm=40;
                    fx(p,WARNING,end,eye,40);
                    sound(p,eye,SoundEvents.BEACON_ACTIVATE,.7f,.66f);
                    return;
                }
                strike(p,s,false);
                return;
            }
            default -> { return; }
        }
        spend(p,s,k,k==Skill.BODY?24:10);
    }
    private static void spend(ServerPlayer p,Session s,Skill k,int heat) {
        s.flux.spend(k.cost,heat);
        s.cooldowns[k.ordinal()]=k.cooldown;
        Progress.train(p,k);
    }
    static void strike(ServerPlayer p,Session s,boolean storm) {
        Skill k=storm?Skill.STORM:Skill.STRIKE;
        Vec3 end=s.target;
        if(!Progress.knows(p,k) || !s.flux.ready(k.cost) || !p.level().hasChunkAt(BlockPos.containing(end))) return;
        int radius=storm?7:3;
        Vec3 center=end.add(p.getEyePosition().subtract(end).normalize().scale(.08));
        for(var e:p.level().getEntitiesOfClass(LivingEntity.class,new AABB(center,center).inflate(radius),
                e -> combatTarget(p,e))) {
            Vec3 to=e.getBoundingBox().getCenter();
            double d=to.distanceTo(center);
            if(d>radius || (d>1.2 && !(e instanceof Monster))) continue;
            if(p.level().clip(new ClipContext(center,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p))
                    .getType()!=HitResult.Type.MISS) continue;
            e.hurt(p.damageSources().playerAttack(p),storm?(float)(44-4*d):d<1.2?22:9);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,storm?80:40,4));
            if(d>1) fx(p,BOLT,center,to,1);
        }
        fx(p,storm?TEMPEST:LIGHTNING,end.add(0,storm?34:15,0),end,radius);
        sound(p,end,SoundEvents.TRIDENT_THUNDER.value(),storm?1.1f:.7f,storm?.74f:1.35f);
        spend(p,s,k,storm?58:24);
        syncTree(p,s);
    }
    private static void scan(ServerPlayer p) {
        Vec3 origin=p.getEyePosition();
        List<Vec3> found=new ArrayList<>();
        BlockPos base=BlockPos.containing(origin);
        for(BlockPos pos:BlockPos.betweenClosed(base.offset(-10,-10,-10),base.offset(10,10,10))) {
            if(!pos.closerToCenterThan(origin,10) || !p.level().hasChunkAt(pos)) continue;
            if(p.level().getBlockState(pos).is(METAL)) found.add(pos.getCenter());
        }
        found.sort(Comparator.comparingDouble(origin::distanceToSqr));
        fx(p,RADAR,p.position(),origin,0);
        for(Vec3 point:found.subList(0,Math.min(24,found.size())))
            direct.accept(p,new Pulse(DETECT,p.getId(),point,origin,0));
        hint(p,found.isEmpty()?"No metal within 10 blocks":found.size()+" metal signals • tracking "+Math.min(24,found.size()));
        sound(p,origin,SoundEvents.AMETHYST_BLOCK_RESONATE,.8f,1.3f);
    }
}

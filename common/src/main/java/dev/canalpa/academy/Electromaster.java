package dev.canalpa.academy;

import java.util.*;
import java.util.function.BiConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import static dev.canalpa.academy.Protocol.*;

public final class Electromaster {
    public static final TagKey<Block> METAL=TagKey.create(Registries.BLOCK,id("conductors"));
    public static final TagKey<Block> SOIL=TagKey.create(Registries.BLOCK,id("iron_sand"));
    private static final Map<ServerPlayer,Session> sessions=new WeakHashMap<>();
    public static BiConsumer<ServerPlayer,Pulse> direct, nearby;
    public interface MoveGuard {
        boolean before(ServerPlayer p,BlockPos source,BlockState state);
        boolean place(ServerPlayer p,BlockPos dest,BlockState state,Direction face);
    }
    public static MoveGuard guard;

    static final class Session {
        final Flux flux=new Flux();
        BlockPos source;
        BlockState original;
        Object dimension;
        int life, charge=-1, inputTick=-1, inputCount, lastRank=-1;
    }
    private static void hint(ServerPlayer p,String message) {
        p.displayClientMessage(Component.literal(message).withStyle(ChatFormatting.AQUA),true);
    }
    private static void sound(ServerPlayer p,Vec3 at,SoundEvent s,float vol,float pitch) {
        p.serverLevel().playSound(null,at.x,at.y,at.z,s,SoundSource.PLAYERS,vol,pitch);
    }
    private static void fx(ServerPlayer p,int type,Vec3 a,Vec3 b,int data) {
        nearby.accept(p,new Pulse(type,p.getId(),a,b,data));
    }
    private static void sync(ServerPlayer p,Session s) {
        Flux f=s.flux;
        int moves=Progress.count(p);
        s.lastRank=moves;
        direct.accept(p,new Pulse(STATS,p.getId(),new Vec3(f.cp,f.heat,f.lockout),
            new Vec3(f.arcCD,f.moveCD,f.railCD),moves));
    }
    public static void leave(ServerPlayer p) { sessions.remove(p); }
    public static void tick(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator()) { leave(p); return; }
        Session s=sessions.computeIfAbsent(p,key -> new Session());
        if (s.dimension!=p.level().dimension()) {
            s.source=null; s.charge=-1; s.dimension=p.level().dimension(); s.lastRank=-1;
        }
        Flux f=s.flux;
        boolean busy=f.cp<Flux.MAX || f.heat>0 || f.arcCD+f.moveCD+f.railCD>0;
        f.tick();
        if (s.source!=null && (--s.life<=0 || !valid(p,s.source) ||
                p.level().getBlockState(s.source)!=s.original)) {
            clear(p,s);
            hint(p,"Magnetic lock lost. The block stayed in place.");
        }
        if (s.charge>=0 && ++s.charge>100) {
            stop(p,s);
            hint(p,"Railgun discharged safely.");
        }
        if (s.lastRank!=Progress.count(p) || (busy && (p.tickCount%3==0 ||
                (f.cp==Flux.MAX && f.heat==0 && f.arcCD+f.moveCD+f.railCD==0)))) sync(p,s);
    }
    public static void input(ServerPlayer p, Action request) {
        if (!p.isAlive() || p.isSpectator() || p.isRemoved()) return;
        Session s=sessions.computeIfAbsent(p,key -> new Session());
        if (s.dimension!=p.level().dimension()) tick(p);
        if (s.inputTick!=p.tickCount) { s.inputCount=0; s.inputTick=p.tickCount; }
        if (++s.inputCount>5) return;
        switch(request.action()) {
            case ARC -> { if (s.charge<0 && s.source==null) arc(p,s); }
            case MAGNET -> { if (s.charge<0) magnet(p,s); }
            case CANCEL -> { if(s.source!=null) clear(p,s); }
            case CHARGE -> { if(s.source==null && s.charge<0) charge(p,s); }
            case FIRE -> { if(s.charge>=0) fire(p,s); }
            case ABORT -> { if(s.charge>=0) stop(p,s); }
            default -> { return; }
        }
        sync(p,s);
    }
    private static boolean ready(ServerPlayer p,Flux f,int cost,int cd) {
        if(f.lockout>0) hint(p,"Overloaded • let your field stabilize");
        else if(cd>0) hint(p,"Recovering • "+((cd+19)/20)+"s");
        else if(f.cp<cost) hint(p,"Needs "+cost+" CP • rest to regenerate");
        else return true;
        return false;
    }
    private static boolean combatTarget(ServerPlayer p,LivingEntity e) {
        return e!=p && e.isAlive() && e.isPickable() && !e.isSpectator() &&
            !e.isAlliedTo(p) && !(e instanceof net.minecraft.world.entity.player.Player);
    }
    private static void arc(ServerPlayer p,Session s) {
        Flux f=s.flux;
        if (!ready(p,f,Flux.ARC_COST,f.arcCD)) return;
        Vec3 a=p.getEyePosition(), b=p.pick(15,1,false).getLocation();
        EntityHitResult hit=ProjectileUtil.getEntityHitResult(p.level(),p,a,b,new AABB(a,b).inflate(1),
            e -> e instanceof LivingEntity l && combatTarget(p,l),0.22f);
        if(hit!=null) b=hit.getLocation();
        f.spend(Flux.ARC_COST,17); f.arcCD=12;
        fx(p,BOLT,a,b,0);
        sound(p,a,SoundEvents.TRIDENT_THROW.value(),0.55f,1.8f);
        sound(p,b,SoundEvents.RESPAWN_ANCHOR_CHARGE,0.42f,1.7f);
        if(hit!=null) {
            LivingEntity target=(LivingEntity)hit.getEntity();
            target.hurt(p.damageSources().playerAttack(p),7);
            // One secondary arc to a visible hostile. Never jump through walls.
            Vec3 origin=target.getBoundingBox().getCenter();
            var choices=p.level().getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class,
                target.getBoundingBox().inflate(4.5),e -> e!=target && combatTarget(p,e));
            choices.sort(Comparator.comparingDouble(e -> e.distanceToSqr(origin)));
            for(var other:choices) {
                Vec3 to=other.getBoundingBox().getCenter();
                if(origin.distanceToSqr(to)>20.25 || p.level().clip(new ClipContext(origin,to,
                        ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()!=HitResult.Type.MISS) continue;
                fx(p,BOLT,origin,to,1);
                other.hurt(p.damageSources().playerAttack(p),4);
                break;
            }
        }
    }
    private static boolean ammo(ServerPlayer p) {
        return p.isCreative() || p.getMainHandItem().is(Items.IRON_INGOT) || p.getMainHandItem().is(Items.IRON_BLOCK);
    }
    private static void charge(ServerPlayer p,Session s) {
        if (!ready(p,s.flux,Flux.RAIL_COST,s.flux.railCD)) return;
        if (!ammo(p)) { hint(p,"Railgun • hold an iron ingot or iron block in your main hand"); return; }
        s.charge=0;
        fx(p,CHARGING,p.getEyePosition(),p.getLookAngle(),0);
        sound(p,p.position(),SoundEvents.BEACON_POWER_SELECT,0.55f,1.6f);
    }
    private static void stop(ServerPlayer p,Session s) {
        s.charge=-1;
        fx(p,STOP,Vec3.ZERO,Vec3.ZERO,0);
    }
    private static void fire(ServerPlayer p,Session s) {
        int elapsed=s.charge;
        stop(p,s);
        if(elapsed<Flux.CHARGE_TICKS) { hint(p,"Hold Railgun until the ring closes."); return; }
        if(!ammo(p) || !ready(p,s.flux,Flux.RAIL_COST,s.flux.railCD)) return;
        Vec3 from=p.getEyePosition(), end=p.pick(45,1,false).getLocation();
        if(!p.isCreative()) p.getMainHandItem().shrink(1);
        s.flux.spend(Flux.RAIL_COST,42); s.flux.railCD=90;
        var hits=p.level().getEntitiesOfClass(LivingEntity.class,new AABB(from,end).inflate(1.2),e -> combatTarget(p,e));
        for(var e:hits) {
            if(e.getBoundingBox().inflate(0.48).clip(from,end).isPresent()) {
                e.hurt(p.damageSources().playerAttack(p),38);
                e.push(p.getLookAngle().x*1.4,0.22,p.getLookAngle().z*1.4);
            }
        }
        fx(p,BEAM,from,end,0);
        sound(p,from,SoundEvents.TRIDENT_THUNDER.value(),0.55f,1.45f);
        sound(p,from,SoundEvents.GENERIC_EXPLODE.value(),0.47f,1.7f);
        sound(p,end,SoundEvents.AMETHYST_BLOCK_BREAK,0.88f,0.65f);
    }
    static boolean valid(ServerPlayer p,BlockPos at) {
        ServerLevel w=p.serverLevel();
        return p.getEyePosition().distanceToSqr(at.getCenter())<14*14 && w.isInWorldBounds(at)
            && w.getWorldBorder().isWithinBounds(at) && w.hasChunkAt(at) && p.mayInteract(w,at)
            && w.mayInteract(p,at) && p.getAbilities().mayBuild;
    }
    static boolean allowed(BlockState state,int level) {
        return !state.hasBlockEntity() && state.getFluidState().isEmpty() &&
            (state.is(METAL) || (level==5 && state.is(SOIL)));
    }
    private static void clear(ServerPlayer p,Session s) {
        s.source=null; s.original=null;
        fx(p,CLEAR,Vec3.ZERO,Vec3.ZERO,0);
    }
    private static void magnet(ServerPlayer p,Session s) {
        if (s.source!=null && p.isShiftKeyDown()) { clear(p,s); return; }
        if (!p.getAbilities().mayBuild) { hint(p,"Block movement requires building permission."); return; }
        if (!(p.pick(12,1,false) instanceof BlockHitResult hit) || hit.getType()!=HitResult.Type.BLOCK) {
            hint(p,s.source==null?"Aim at a metal block within 12 blocks.":"Aim at a solid face, then tap Magnet to place.");
            return;
        }
        int moves=Progress.count(p), rank=Flux.level(moves);
        ServerLevel w=p.serverLevel();
        if (s.source==null) {
            BlockPos at=hit.getBlockPos();
            if(!valid(p,at)) { hint(p,"Outside your build area."); return; }
            BlockState block=w.getBlockState(at);
            if(!allowed(block,rank)) {
                hint(p,block.is(SOIL) ? "Level 5 • tune into iron sand in soil and stone. Train on metal first."
                    : "No magnetic response • try iron, copper or gold.");
                return;
            }
            if(!ready(p,s.flux,block.is(SOIL)?Flux.ROCK_COST:Flux.MOVE_COST,s.flux.moveCD)) return;
            s.source=at; s.original=block; s.life=260;
            fx(p,LATCH,at.getCenter(),p.getEyePosition(),Block.getId(block));
            sound(p,at.getCenter(),SoundEvents.CONDUIT_ACTIVATE,0.55f,1.65f);
            return;
        }
        BlockPos pos=s.source, dest=hit.getBlockPos().relative(hit.getDirection());
        BlockState held=s.original;
        int cost=held.is(SOIL)?Flux.ROCK_COST:Flux.MOVE_COST;
        if(!ready(p,s.flux,cost,s.flux.moveCD)) return;
        if (!allowed(held,rank) || !valid(p,pos) || w.getBlockState(pos)!=held) { clear(p,s); return; }
        if (!move(p,pos,dest,held,hit.getDirection())) {
            hint(p,"Placement blocked • choose a clear surface or sneak + Magnet to cancel.");
            return;
        }
        clear(p,s);
        s.flux.spend(cost,19); s.flux.moveCD=12;
        Progress.earn(p);
        fx(p,MOVE,pos.getCenter(),dest.getCenter(),0);
        sound(p,dest.getCenter(),SoundEvents.IRON_GOLEM_REPAIR,0.62f,1.4f);
        int now=Flux.level(Progress.count(p));
        if(now>rank) {
            sound(p,p.position(),SoundEvents.PLAYER_LEVELUP,0.6f,1.2f);
            hint(p,now==5?"Level 5 • iron sand resonance unlocked! Try dirt or stone.":"Magnet Manipulation • Level "+now);
        } else if(rank<5) hint(p,(moves+1)+" / 8 successful moves • iron sand at Level 5");
    }
    // The source remains real while aiming. Recheck both positions on the server at commit.
    static boolean move(ServerPlayer p,BlockPos from,BlockPos to,BlockState state,Direction face) {
        ServerLevel w=p.serverLevel();
        if(!valid(p,from) || !valid(p,to) || !allowed(state,Flux.level(Progress.count(p)))
            || w.getBlockState(from)!=state || !w.getBlockState(to).isAir()
            || state.getDestroySpeed(w,from)<0 || !state.canSurvive(w,to)
            || !w.isUnobstructed(state,to,net.minecraft.world.phys.shapes.CollisionContext.empty())
            || !guard.before(p,from,state)) return false;
        if(w.getBlockState(from)!=state || !w.getBlockState(to).isAir() || !guard.place(p,to,state,face)) return false;
        if(w.getBlockState(to)!=state || w.getBlockState(from)!=state ||
           !w.setBlock(from,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE)) {
            if(w.getBlockState(to)==state) w.setBlock(to,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
            return false;
        }
        w.updateNeighborsAt(from,state.getBlock());
        w.updateNeighborsAt(to,state.getBlock());
        return true;
    }
}

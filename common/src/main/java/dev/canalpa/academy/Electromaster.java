package dev.canalpa.academy;

import java.util.*;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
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
    static BiConsumer<ServerPlayer,Notice> notice;
    static BiConsumer<ServerPlayer,Tree> tree;
    public interface MoveGuard {
        boolean before(ServerPlayer p,BlockPos source,BlockState state);
        boolean place(ServerPlayer p,BlockPos dest,BlockState state,Direction face);
    }
    public static MoveGuard guard;

    static final class Session {
        final Flux flux=new Flux();
        BlockPos source,station;
        Skill studying;
        int remaining,lastEnergy=-1,storm,flip=-1;
        Vec3 target;
        boolean creative;
        final int[] cooldowns=new int[Skill.ALL.length];
        BlockState original;
        Object dimension;
        int life, charge=-1, inputTick=-1, inputCount, lastRank=-1;
    }
    static void hint(ServerPlayer p,String message) {
        notice.accept(p,new Notice(message));
    }
    static void sound(ServerPlayer p,Vec3 at,SoundEvent s,float vol,float pitch) {
        p.serverLevel().playSound(null,at.x,at.y,at.z,s,SoundSource.PLAYERS,vol,pitch);
    }
    static void fx(ServerPlayer p,int type,Vec3 a,Vec3 b,int data) {
        nearby.accept(p,new Pulse(type,p.getId(),a,b,data));
    }
    private static void sync(ServerPlayer p,Session s) {
        Flux f=s.flux;
        int moves=Progress.count(p);
        s.lastRank=moves;
        direct.accept(p,new Pulse(STATS,p.getId(),new Vec3(f.cp,f.heat,f.lockout),
            new Vec3(f.arcCD,f.moveCD,f.railCD),moves));
    }
    static void syncTree(ServerPlayer p,Session s) {
        var r=Progress.record(p);
        int[] xp=r.xp.clone();
        s.creative=p.isCreative();
        if(s.creative) Arrays.fill(xp,100);
        s.lastEnergy=DeveloperBlock.energy(p,s.station);
        tree.accept(p,new Tree(xp,r.equipped.ordinal(),s.cooldowns[r.equipped.ordinal()],s.lastEnergy,
            s.studying==null?-1:s.studying.ordinal(),s.remaining,s.creative,r.output));
    }
    static void link(ServerPlayer p,BlockPos pos) {
        if(DeveloperBlock.energy(p,pos)<0 || !p.isAlive() || p.isSpectator()) return;
        Session s=sessions.computeIfAbsent(p,key -> new Session());
        if(s.dimension!=p.level().dimension()) tick(p);
        if(s.studying!=null && !pos.equals(s.station)) { hint(p,"Finish the current lesson first."); return; }
        s.station=pos.immutable();
        syncTree(p,s);
        direct.accept(p,new Pulse(LINK,p.getId(),pos.getCenter(),Vec3.ZERO,0));
        sound(p,pos.getCenter(),SoundEvents.BEACON_POWER_SELECT,.4f,1.65f);
    }
    static void study(ServerPlayer p,Session s,Skill k) {
        if(s.studying!=null || k==null) return;
        int energy=DeveloperBlock.energy(p,s.station);
        if(energy<0 || (!p.isCreative() && (energy<k.tier || !k.available(Progress.record(p).xp)))) return;
        s.studying=k;
        s.remaining=k.duration();
        fx(p,DEVELOP,s.station.getCenter(),p.getEyePosition(),s.remaining);
        sound(p,s.station.getCenter(),SoundEvents.BEACON_ACTIVATE,.45f,1.5f);
    }
    private static void stationTick(ServerPlayer p,Session s) {
        int energy=DeveloperBlock.energy(p,s.station);
        Skill k=s.studying;
        if(energy<0) {
            s.station=null;
            direct.accept(p,new Pulse(DISCONNECT,p.getId(),Vec3.ZERO,Vec3.ZERO,0));
        }
        if(k!=null) {
            if(energy<0 || s.creative!=p.isCreative() || (!p.isCreative() &&
                    (energy<k.tier || !k.available(Progress.record(p).xp)))) {
                hint(p,"Lesson interrupted • no charge spent");
                fx(p,FINISH,Vec3.ZERO,Vec3.ZERO,0);
            } else if(--s.remaining==0) {
                if(p.isCreative() || (DeveloperBlock.adjust(p,s.station,-k.tier) && Progress.learn(p,k))) {
                    sound(p,p.position(),SoundEvents.PLAYER_LEVELUP,.55f,1.4f);
                    hint(p,k.title+(p.isCreative()?" calibrated":" learned"));
                    fx(p,FINISH,s.station.getCenter(),p.getEyePosition(),1);
                }
            } else {
                if(s.remaining%4==0 || energy!=s.lastEnergy) syncTree(p,s);
                return;
            }
            s.studying=null; s.remaining=0;
        } else if(energy==s.lastEnergy) return;
        syncTree(p,s);
    }
    public static void leave(ServerPlayer p) { sessions.remove(p); }
    public static void tick(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator()) { leave(p); return; }
        Session s=sessions.computeIfAbsent(p,key -> new Session());
        if (s.dimension!=p.level().dimension()) {
            s.source=null; s.charge=-1; s.flip=-1; s.station=null; s.studying=null;
            s.remaining=0; s.storm=0; s.dimension=p.level().dimension(); s.lastRank=-1;
            syncTree(p,s);
        }
        Flux f=s.flux;
        boolean busy=f.cp<Flux.MAX || f.heat>0 || f.arcCD+f.moveCD+f.railCD>0;
        f.tick();
        if(s.station!=null) stationTick(p,s);
        if(s.creative!=p.isCreative()) {
            if(!Progress.knows(p,Skill.RAIL) && (s.charge>=0 || s.flip>=0)) stop(p,s);
            if(!Progress.knows(p,Skill.MOVE) && s.source!=null) clear(p,s);
            syncTree(p,s);
        }
        for(int i=0;i<s.cooldowns.length;i++) if(s.cooldowns[i]>0) s.cooldowns[i]--;
        if(s.storm>0 && --s.storm==0) Powers.strike(p,s,true);
        if(s.flip>=0 && (++s.flip>Flux.CATCH || !coin(p) || p.isShiftKeyDown())) {
            stop(p,s);
            hint(p,"Coin caught • no ammo spent");
        }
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
    static boolean unlocked(ServerPlayer p,Skill k) {
        if(Progress.knows(p,k)) return true;
        hint(p,"Learn "+k.title+" at an Ability Developer");
        return false;
    }
    public static void input(ServerPlayer p, Action request) {
        if (!p.isAlive() || p.isSpectator() || p.isRemoved()) return;
        Session s=sessions.computeIfAbsent(p,key -> new Session());
        if (s.dimension!=p.level().dimension()) tick(p);
        if (s.inputTick!=p.tickCount) { s.inputCount=0; s.inputTick=p.tickCount; }
        if (++s.inputCount>5) return;
        int action=request.action();
        boolean free=s.charge<0 && s.flip<0 && s.source==null && s.storm==0;
        if(action>=POWER && action<=POWER+100) Progress.output(p,action-POWER);
        else if(action>=EQUIP && action<EQUIP+Skill.ALL.length) {
            if(s.storm==0) Progress.equip(p,Skill.at(action-EQUIP));
        } else if(action>=LEARN && action<LEARN+Skill.ALL.length) study(p,s,Skill.at(action-LEARN));
        else switch(action) {
            case ARC -> { if(free) Discharge.cast(p,s); }
            case MAGNET -> { if((free || s.source!=null) && unlocked(p,Skill.MOVE)) magnet(p,s); }
            case CANCEL -> { if(s.source!=null) clear(p,s); }
            case TOSS,CHARGE -> {
                if(!unlocked(p,Skill.RAIL)) break;
                if(action==CHARGE && s.flip>=0) {
                    if(s.flip>=Flux.WINDOW) fire(p,s);
                    else hint(p,"Wait for the coin to fall");
                } else if(free && (action==CHARGE || coin(p))) charge(p,s);
            }
            case FIRE -> { if(s.charge>=0 && unlocked(p,Skill.RAIL)) fire(p,s); }
            case ABORT -> { if(s.charge>=0 || s.flip>=0) stop(p,s); }
            case AUX -> {
                Skill k=Progress.record(p).equipped;
                if(s.storm>0) { s.storm=0; fx(p,DISMISS,Vec3.ZERO,Vec3.ZERO,0); }
                else if(free && unlocked(p,k)) Powers.use(p,s,k);
            }
            case REFRESH -> { }
            default -> { return; }
        }
        sync(p,s);
        syncTree(p,s);
    }
    static boolean ready(ServerPlayer p,Flux f,int cost,int cd) {
        if(f.lockout>0) hint(p,"Overloaded • let your field stabilize");
        else if(cd>0) hint(p,"Recovering • "+((cd+19)/20)+"s");
        else if(f.cp<cost) hint(p,"Needs "+cost+" CP • rest to regenerate");
        else return true;
        return false;
    }
    static boolean combatTarget(ServerPlayer p,LivingEntity e) {
        return e!=p && e.isAlive() && e.isPickable() && !e.isSpectator() &&
            !e.isAlliedTo(p) && !(e instanceof net.minecraft.world.entity.player.Player);
    }
    static boolean coin(ServerPlayer p) { return p.getMainHandItem().is(DeveloperBlock.coin); }
    private static boolean ammo(ServerPlayer p) {
        return p.isCreative() || p.getMainHandItem().is(Items.IRON_INGOT) || p.getMainHandItem().is(Items.IRON_BLOCK);
    }
    private static void charge(ServerPlayer p,Session s) {
        if (!ready(p,s.flux,Flux.RAIL_COST,s.flux.railCD)) return;
        if(coin(p)) {
            s.flip=0;
            p.getCooldowns().addCooldown(DeveloperBlock.coin,Flux.CATCH+1);
            fx(p,FLIP,p.getEyePosition(),p.getLookAngle(),Flux.CATCH);
            sound(p,p.position(),SoundEvents.AMETHYST_BLOCK_CHIME,.85f,1.85f);
            return;
        }
        if (!ammo(p)) { hint(p,"Railgun • hold an iron ingot or iron block in your main hand"); return; }
        s.charge=0;
        fx(p,CHARGING,p.getEyePosition(),p.getLookAngle(),0);
        sound(p,p.position(),SoundEvents.BEACON_POWER_SELECT,0.55f,1.6f);
    }
    private static void stop(ServerPlayer p,Session s) {
        if(s.flip>=0) p.getCooldowns().removeCooldown(DeveloperBlock.coin);
        s.charge=-1; s.flip=-1;
        fx(p,STOP,Vec3.ZERO,Vec3.ZERO,0);
    }
    private static void fire(ServerPlayer p,Session s) {
        boolean trick=s.flip>=Flux.WINDOW && s.flip<=Flux.CATCH && coin(p);
        int elapsed=s.charge;
        stop(p,s);
        if(!trick && elapsed<Flux.CHARGE_TICKS) { hint(p,"Hold Railgun until the ring closes."); return; }
        if((!trick && !ammo(p)) || !ready(p,s.flux,Flux.RAIL_COST,s.flux.railCD)) return;
        Vec3 from=p.getEyePosition(), end=p.pick(trick?60:45,1,false).getLocation();
        if(!p.isCreative()) p.getMainHandItem().shrink(1);
        Progress.train(p,Skill.RAIL);
        s.flux.spend(Flux.RAIL_COST,42); s.flux.railCD=90;
        var hits=p.level().getEntitiesOfClass(LivingEntity.class,new AABB(from,end).inflate(1.2),e -> combatTarget(p,e));
        for(var e:hits) {
            if(e.getBoundingBox().inflate(0.48).clip(from,end).isPresent()) {
                e.hurt(p.damageSources().playerAttack(p),trick?50:38);
                e.push(p.getLookAngle().x*1.4,0.22,p.getLookAngle().z*1.4);
            }
        }
        fx(p,BEAM,from,end,trick?1:0);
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
        Progress.train(p,Skill.MOVE);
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

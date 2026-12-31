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
        BlockPos station;
        Node studying;
        int remaining,lastEnergy=-1,storm,flip=-1,charge=-1,inputTick=-1,inputCount;
        Vec3 target;
        boolean portable;
        int body,volleys,shield,wing,shieldType,crit;
        Vec3 mark;
        Object markWorld;
        Object dimension;
        final int[] cooldowns=new int[Skill.ALL.length];
        final List<Magnet.Projectile> flight=new ArrayList<>();
    }
    static Session session(ServerPlayer p) {
        var s=sessions.computeIfAbsent(p,key -> new Session());
        if(s.dimension!=p.level().dimension()) {
            if(s.dimension!=null) {stop(p,s);Magnet.recover(p,s);}
            s.dimension=p.level().dimension(); s.station=null; s.portable=false;s.studying=null;
            Enhancement.clear(p,s);s.volleys=s.shield=s.wing=0;s.remaining=s.storm=0;s.charge=s.flip=-1;
            if(!Progress.record(p).cargo.isEmpty()) Magnet.recover(p,s);
            s.flux.nodes=Progress.nodes(p);
            s.flux.fill();
            syncTree(p,s);sync(p,s);
        }
        return s;
    }
    static boolean boosted(ServerPlayer p) {var s=sessions.get(p);return s!=null && s.flux.infinite;}
    static void select(ServerPlayer p,int id) {
        var s=session(p); stop(p,s); Magnet.recover(p,s); Enhancement.clear(p,s);
        s.shield=s.wing=s.volleys=s.storm=s.remaining=0;s.studying=null;
        fx(p,DISMISS,Vec3.ZERO,Vec3.ZERO,0);
        Progress.record(p).select(id); Progress.dirty(p);
        s.flux.nodes=Progress.nodes(p); s.flux.fill();Arrays.fill(s.cooldowns,0);refresh(p);
    }
    static void infinite(ServerPlayer p,boolean on) {
        var s=session(p);s.flux.infinite=on;s.flux.nodes=Progress.nodes(p);
        s.studying=null;s.remaining=0;
        if(!on) {Enhancement.clear(p,s);s.shield=s.wing=s.volleys=s.storm=0;stop(p,s);Magnet.recover(p,s);}
        if(on) { s.flux.fill();Arrays.fill(s.cooldowns,0); }
        refresh(p);
    }
    static void refresh(ServerPlayer p) {
        Session s=session(p);syncTree(p,s);sync(p,s);
    }
    static void hint(ServerPlayer p,String message) {notice.accept(p,new Notice(message));}
    static void sound(ServerPlayer p,Vec3 at,SoundEvent s,float vol,float pitch) {
        p.serverLevel().playSound(null,at.x,at.y,at.z,s,SoundSource.PLAYERS,vol,pitch);
    }
    static void fx(ServerPlayer p,int type,Vec3 a,Vec3 b,int data) {
        nearby.accept(p,new Pulse(type,p.getId(),a,b,data));
    }
    static void sync(ServerPlayer p,Session s) {
        Flux f=s.flux;
        direct.accept(p,new Pulse(STATS,p.getId(),new Vec3(f.cp,f.heat,f.lockout),
            new Vec3(f.arcCD,f.moveCD,f.railCD),f.max()));
    }
    static void syncTree(ServerPlayer p,Session s) {
        var r=Progress.record(p);
        s.flux.nodes=Progress.nodes(p);
        s.flux.cp=Math.min(s.flux.max(),s.flux.cp);
        s.lastEnergy=energy(p,s);
        int[] cds=s.cooldowns.clone();
        if(r.discipline==1){cds[Skill.ARC.ordinal()]=s.flux.arcCD;
        cds[Skill.MOVE.ordinal()]=s.flux.moveCD;
        cds[Skill.RAIL.ordinal()]=s.flux.railCD;}
        tree.accept(p,new Tree(s.flux.nodes,s.flux.infinite?Node.MAX_XP:r.xp,cds,s.lastEnergy,
            s.studying==null?-1:s.studying.ordinal(),s.remaining,s.flux.infinite,r.output,
            Math.min(r.count,Node.capacity(s.flux.nodes)),r.nova && Node.NOVA.has(s.flux.nodes),s.flux.infinite,r.discipline,r.tuning.clone(),r.follow && Node.ROAM.has(s.flux.nodes)));
    }
    static void link(ServerPlayer p,BlockPos pos) {
        if(DeveloperBlock.energy(p,pos)<0 || !p.isAlive() || p.isSpectator()) return;
        Session s=session(p);
        if(s.studying!=null && !pos.equals(s.station)) {hint(p,"Finish the current lesson first.");return;}
        s.portable=false;s.station=pos.immutable();syncTree(p,s);
        direct.accept(p,new Pulse(LINK,p.getId(),pos.getCenter(),Vec3.ZERO,0));
        sound(p,pos.getCenter(),SoundEvents.BEACON_POWER_SELECT,.4f,1.65f);
    }
    static int energy(ServerPlayer p,Session s){
        if(!s.portable)return DeveloperBlock.energy(p,s.station);
        var stack=p.getMainHandItem();
        return stack.is(Grid.parts.get("developer_portable").get())?Grid.power(stack).getEnergyStored():-1;
    }
    static void portable(ServerPlayer p) {
        var s=session(p);if(s.studying!=null || p.isSpectator())return;
        s.station=null;s.portable=true;syncTree(p,s);
        direct.accept(p,new Pulse(LINK,p.getId(),p.position(),Vec3.ZERO,0));
    }
    static void study(ServerPlayer p,Session s,Node n) {
        if(s.studying!=null || s.flux.infinite || !Progress.record(p).available(n)) return;
        if(n.skill==null) {
            if(Progress.unlock(p,n)) sound(p,p.position(),SoundEvents.AMETHYST_BLOCK_CHIME,.6f,1.45f);
            return;
        }
        int energy=energy(p,s);
        if(energy<1000*n.skill.tier)return;
        s.studying=n;s.remaining=n.skill.duration();
        if(s.portable)return;
        if(((DeveloperBlock)p.level().getBlockState(s.station).getBlock()).advanced)s.remaining/=2;
        fx(p,DEVELOP,s.station.getCenter(),DeveloperBlock.axis(p,s.station),s.remaining);
        sound(p,s.station.getCenter(),SoundEvents.BEACON_ACTIVATE,.45f,1.5f);
    }
    private static void stationTick(ServerPlayer p,Session s) {
        int energy=energy(p,s);
        Node n=s.studying;
        if(energy<0) {
            s.station=null;s.portable=false;
            direct.accept(p,new Pulse(DISCONNECT,p.getId(),Vec3.ZERO,Vec3.ZERO,0));
        }
        if(n!=null) {
            if(energy<1000*n.skill.tier || !Progress.record(p).available(n)) {
                hint(p,"Lesson interrupted • no charge spent");fx(p,FINISH,Vec3.ZERO,Vec3.ZERO,0);
            } else if(--s.remaining==0) {
                int cost=n.skill.tier*1000;
                boolean paid=s.portable?Grid.power(p.getMainHandItem()).extractEnergy(cost,false)==cost:DeveloperBlock.adjust(p,s.station,-cost);
                if(paid && Progress.unlock(p,n)) {
                    sound(p,p.position(),SoundEvents.PLAYER_LEVELUP,.55f,1.4f);
                    hint(p,Discipline.title(Progress.record(p).discipline,n)+" learned");
                    fx(p,FINISH,s.portable?p.position():s.station.getCenter(),p.getEyePosition(),1);
                }
            } else {
                if(s.remaining%4==0 || energy!=s.lastEnergy) syncTree(p,s);
                return;
            }
            s.studying=null; s.remaining=0;
        } else if(energy==s.lastEnergy) return;
        syncTree(p,s);
    }
    public static void leave(ServerPlayer p) {
        Session s=sessions.remove(p);
        if(s!=null) {Enhancement.clear(p,s);Magnet.recover(p,s);}
    }
    public static void tick(ServerPlayer p) {
        if(!p.isAlive() || p.isSpectator()) {leave(p);return;}
        Session s=session(p);
        Flux f=s.flux;
        if(f.infinite && !p.hasPermissions(2)) infinite(p,false);
        boolean busy=f.cp<f.max() || f.heat>0 || f.arcCD+f.moveCD+f.railCD>0;
        f.tick();
        if(s.station!=null || s.portable) stationTick(p,s);
        for(int i=0;i<s.cooldowns.length;i++) if(s.cooldowns[i]>0) s.cooldowns[i]--;
        if(s.body>0) Enhancement.tick(p,s);
        if(s.shield>0 || s.wing>0) Legacy.tick(p,s);
        if(s.storm>0 && --s.storm==0) Powers.strike(p,s,true,s.volleys>0?p.position().add(0,.6,0):s.target);
        if(s.flip>=0 && (++s.flip>Flux.CATCH || !coin(p) || p.isShiftKeyDown())) {
            stop(p,s);hint(p,"Coin caught • no ammo spent");
        }
        if(s.charge>=0 && ++s.charge>100) stop(p,s);
        Magnet.tick(p,s);
        if(busy && (p.tickCount%3==0 || (f.cp==f.max() && f.heat==0 && f.arcCD+f.moveCD+f.railCD==0))) sync(p,s);
    }
    static boolean unlocked(ServerPlayer p,Skill k) {
        if(Progress.knows(p,k)) return true;
        hint(p,"Learn "+k.title+" at an Ability Developer");
        return false;
    }
    public static void input(ServerPlayer p,Action request) {
        if(!p.isAlive() || p.isSpectator() || p.isRemoved()) return;
        Session s=session(p);
        if(s.inputTick!=p.tickCount) {s.inputCount=0;s.inputTick=p.tickCount;}
        if(++s.inputCount>12) return;
        var r=Progress.record(p);
        int a=request.action();
        boolean free=s.charge<0 && s.flip<0;
        if(!s.flux.infinite && (a==ARC || a==MAGNET || a==CHARGE || a==TOSS || a>=CAST && a<CAST+9) && Grid.blocked(p)){hint(p,"Ability Interferer active");return;}
        if(r.discipline==0 && a!=REFRESH) { hint(p,"No class assigned"); return; }
        if(a>=TUNE && a<TUNE+Tuning.values().length*101 && r.discipline==1) {
            Tuning t=Tuning.values()[(a-TUNE)/101];
            if(t.gate.has(s.flux.nodes)){
                r.tuning[t.ordinal()]=Math.clamp((a-TUNE)%101,t.min(),t.limit(s.flux.nodes));
                if(s.body>0) Enhancement.apply(p,s);
                Progress.dirty(p);
            }
        }
        else if(r.discipline>1 && a>=CAST && a<CAST+Skill.ALL.length) {
            Skill k=Skill.ALL[a-CAST];
            if(Progress.knows(p,k)) Legacy.use(p,s,r.discipline,k);
            else hint(p,"Learn "+Discipline.title(r.discipline,k.node())+" first");
        }
        else if(r.discipline>1 && a<LEARN && a!=REFRESH) return;
        else if(a>=POWER && a<=POWER+100) {r.output=a-POWER;Progress.dirty(p);}
        else if(a>LIMIT && a<=LIMIT+Node.capacity(Progress.nodes(p))) {r.count=a-LIMIT;Progress.dirty(p);}
        else if(a>=LEARN && a<LEARN+Node.ALL.length) study(p,s,Node.ALL[a-LEARN]);
        else if(a>=CAST && a<CAST+Skill.ALL.length) {
            Skill k=Skill.ALL[a-CAST];
            if(k==Skill.STORM && s.storm>0) {s.storm=s.volleys=0;fx(p,DISMISS,Vec3.ZERO,Vec3.ZERO,0);}
            else if(unlocked(p,k)) Powers.use(p,s,k);
        } else switch(a) {
            case FOLLOW -> {if(Progress.has(p,Node.ROAM)) {r.follow=!r.follow;Progress.dirty(p);}}
            case INVERT -> {if(Progress.has(p,Node.NOVA)) {r.nova=!r.nova;Progress.dirty(p);}}
            case ARC -> {if(unlocked(p,Skill.ARC)) Discharge.cast(p,s);}
            case MAGNET -> {if(free && unlocked(p,Skill.MOVE) && s.flight.isEmpty()) Magnet.activate(p,s);}
            case CANCEL -> {if(s.flight.isEmpty()) {if(s.charge>=0) stop(p,s);Magnet.recover(p,s);}}
            case TOSS,CHARGE -> {
                if(!unlocked(p,Skill.RAIL)) break;
                if(s.flip>=0) {
                    if(a!=TOSS) { hint(p,"Right-click to fire"); break; }
                    if(s.flip>=Flux.WINDOW) fire(p,s); else hint(p,"Wait for the coin to fall");
                } else if(free && s.flight.isEmpty()) charge(p,s);
            }
            case FIRE -> {if(s.charge>=0) fire(p,s);}
            case ABORT -> {if(!free) stop(p,s);}
            case REFRESH -> { }
            default -> {return;}
        }
        if(s.flux.infinite) {s.flux.fill();Arrays.fill(s.cooldowns,0);}
        syncTree(p,s);sync(p,s);
    }
    static boolean ready(ServerPlayer p,Flux f,int cost,int cd) {
        if(f.infinite) return true;
        if(f.lockout>0) hint(p,"Overloaded • let your field stabilize");
        else if(cd>0) hint(p,"Recovering • "+((cd+19)/20)+"s");
        else if(!f.ready(cost)) hint(p,"Needs "+Node.cost(f.nodes,cost)+" CP • rest to regenerate");
        else return true;
        return false;
    }
    static boolean combatTarget(ServerPlayer p,LivingEntity e) {
        return e!=p && e.isAlive() && e.isPickable() && !e.isSpectator() &&
            !e.isAlliedTo(p) && !(e instanceof net.minecraft.world.entity.player.Player);
    }
    static boolean coin(ServerPlayer p) { return p.getMainHandItem().is(DeveloperBlock.coin); }
    private static void charge(ServerPlayer p,Session s) {
        boolean mass=!Progress.record(p).cargo.isEmpty();
        if(mass && !Magnet.ammo(p)) {
            hint(p,"Mass Driver needs its passive and solid metal only. Throw or return other blocks first.");return;
        }
        if(!mass && !coin(p)) {hint(p,"Railgun requires a Railgun Coin in your main hand.");return;}
        if(!ready(p,s.flux,mass?650:Flux.RAIL_COST,s.flux.railCD)) return;
        if(mass) {
            s.charge=0;
            fx(p,CHARGING,p.getEyePosition(),p.getLookAngle(),1);
            sound(p,p.position(),Audio.WINDUP,.75f,1f);
        } else {
            s.flip=0;
            fx(p,FLIP,p.getEyePosition(),p.getLookAngle(),Flux.CATCH);
            sound(p,p.position(),Audio.COIN,.78f,1f);
        }
    }
    static void stop(ServerPlayer p,Session s) {
        s.charge=-1;s.flip=-1;fx(p,STOP,Vec3.ZERO,Vec3.ZERO,0);
    }
    static void fire(ServerPlayer p,Session s) {
        boolean mass=s.charge>=0;
        boolean valid=mass?s.charge>=Flux.CHARGE_TICKS && Magnet.ammo(p):
            s.flip>=Flux.WINDOW && s.flip<=Flux.CATCH && coin(p);
        stop(p,s);
        if(!valid || !Progress.knows(p,Skill.RAIL)) {hint(p,"Charge interrupted");return;}
        int cost=mass?650:Flux.RAIL_COST;
        if(!ready(p,s.flux,cost,s.flux.railCD)) return;
        long nodes=Progress.nodes(p);
        int blocks=mass?Progress.record(p).cargo.size():0;
        int range=Node.range(nodes,60+(Node.BORE.has(nodes)?15:0));
        Vec3 from=p.getEyePosition(),end=mass?Magnet.tunnel(p,blocks):p.pick(range,1,false).getLocation();
        if(mass && s.flux.infinite) Magnet.recover(p,s);
        else if(mass) Magnet.consume(p);
        else if(!p.isCreative() && !s.flux.infinite) p.getMainHandItem().shrink(1);
        float damage=Node.damage(nodes,s.flux.cp,(mass?280+blocks*95:50)*(Node.BORE.has(nodes)?1.25f:1));
        double radius=mass?2.75+blocks*.67:.48;
        for(var e:p.level().getEntitiesOfClass(LivingEntity.class,new AABB(from,end).inflate(radius+1),e -> combatTarget(p,e))) {
            if(e.getBoundingBox().inflate(radius).clip(from,end).isPresent()) {
                e.hurt(p.damageSources().playerAttack(p),damage);
                e.push(p.getLookAngle().x*1.4,.22,p.getLookAngle().z*1.4);
            }
        }
        Progress.train(p,Skill.RAIL);
        s.flux.spend(cost,mass?80:42);s.flux.railCD=Node.cooldown(nodes,mass?170:90);
        fx(p,BEAM,from,end,blocks);
        sound(p,from,Audio.RAIL,mass?1.65f:1f,mass?.72f:1.03f);
    }
    static boolean valid(ServerPlayer p,BlockPos pos) {return valid(p,pos,16);}
    static boolean valid(ServerPlayer p,BlockPos pos,double range) {
        ServerLevel w=p.serverLevel();
        return p.getEyePosition().distanceToSqr(pos.getCenter())<range*range && w.isInWorldBounds(pos)
            && w.getWorldBorder().isWithinBounds(pos) && w.hasChunkAt(pos) && p.mayInteract(w,pos)
            && w.mayInteract(p,pos) && p.getAbilities().mayBuild;
    }
    static boolean allowed(BlockState state,boolean earth) {
        return !state.hasBlockEntity() && state.getFluidState().isEmpty() &&
            (state.is(METAL) || (earth && state.is(SOIL)));
    }
}

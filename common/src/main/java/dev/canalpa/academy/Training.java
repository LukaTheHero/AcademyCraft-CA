package dev.canalpa.academy;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import static dev.canalpa.academy.Electromaster.*;
import static dev.canalpa.academy.Protocol.*;

final class Training {
    static final String[] FACTORS={"","factor_electromaster","factor_meltdowner","factor_teleporter","factor_vecmanip"};
    static final int[] CAPACITY={0,10000,50000,200000}, TICKS={0,25,20,15}, RF={0,750,700,600};
    static int stim(int tier){return 3+tier*tier/2;}
    static int steps(int rank,boolean transform){return transform?10*rank:5*(rank+1);}
    // 30 shared XP per old practice bar, with the larger level-four threshold.
    static int threshold(int rank){return switch(rank){case 1->40;case 2->80;case 3->120;case 4->200;default->0;};}
    static int device(ServerPlayer p,Session s){
        if(energy(p,s)<0)return 0;
        if(s.portable)return 1;
        return ((DeveloperBlock)p.level().getBlockState(s.station).getBlock()).advanced?3:2;
    }
    static ItemStack find(ServerPlayer p,int factor){
        for(var stack:p.getInventory().items)
            if(stack.is(Grid.parts.get(FACTORS[factor]).get()))return stack;
        return ItemStack.EMPTY;
    }
    static int factor(ServerPlayer p,int current){
        for(var stack:p.getInventory().items)if(!stack.isEmpty())
            for(int i=1;i<FACTORS.length;i++)if(i!=current && stack.is(Grid.parts.get(FACTORS[i]).get()))return i;
        return 0;
    }
    static boolean transform(ServerPlayer p,int device,int rank,int factor){
        return device==3 && rank>=3 && factor>0 && p.getMainHandItem().is(Grid.parts.get("magnetic_coil").get());
    }
    record Job(int id,int rank,int device,int factor,boolean transform,int steps,Node node) {
        int cost(){return steps*RF[device];}
        int duration(){return steps*TICKS[device];}
    }
    static void begin(ServerPlayer p,Session s,Node node){
        int d=device(p,s);var r=Progress.record(p);
        if(d==0 || s.job!=null || s.flux.infinite && r.discipline!=0)return;
        if(node!=null){
            if(r.discipline==0 || !r.available(node))return;
            if(node.skill==null){
                if(Progress.unlock(p,node))sound(p,p.position(),net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,.45f,1.5f);
                return;
            }
            if(r.rank()<node.skill.tier)return;
        }
        int factor=factor(p,r.discipline);
        boolean reset=node==null && transform(p,d,r.rank(),factor);
        if(node==null && !reset && (r.rank()>=5 || r.xp<threshold(r.rank())))return;
        Job job=new Job(r.discipline,r.rank(),d,factor,reset,node==null?steps(r.rank(),reset):stim(node.skill.tier),node);
        if(energy(p,s)<job.cost()){hint(p,"Needs "+job.cost()+" RF");return;}
        s.job=job;s.remaining=job.duration();
        if(!s.portable)fx(p,DEVELOP,s.station.getCenter(),DeveloperBlock.axis(p,s.station),s.remaining);
        sound(p,p.position(),Audio.WINDUP,.42f,.85f);
    }
    static boolean validJob(ServerPlayer p,Session s,Job j){
        var r=Progress.record(p);
        return r.discipline==j.id && r.rank()==j.rank && device(p,s)==j.device && energy(p,s)>=j.cost() &&
            (j.node==null || r.available(j.node)) && (!j.transform || transform(p,j.device,j.rank,j.factor)) &&
            (!(j.transform || j.id==0) || j.factor==0 || !find(p,j.factor).isEmpty());
    }
    static void tick(ServerPlayer p,Session s){
        int rf=energy(p,s);Job j=s.job;
        if(rf<0){
            s.station=null;s.portable=false;
            direct.accept(p,new Pulse(DISCONNECT,p.getId(),Vec3.ZERO,Vec3.ZERO,0));
        }
        if(j==null){
            if(rf!=s.lastEnergy || p.tickCount%20==0)syncTree(p,s);
            return;
        }
        boolean valid=validJob(p,s,j);
        if(valid && --s.remaining>0){if(s.remaining%5==0 || rf!=s.lastEnergy)syncTree(p,s);return;}
        s.job=null;s.remaining=0;
        if(!valid || !(s.portable?Grid.power(p.getMainHandItem()).extractEnergy(j.cost(),false)==j.cost():DeveloperBlock.adjust(p,s.station,-j.cost()))){
            hint(p,"Training interrupted");fx(p,FINISH,Vec3.ZERO,Vec3.ZERO,0);syncTree(p,s);return;
        }
        var r=Progress.record(p);
        if(j.node!=null){Progress.unlock(p,j.node);AimCommands.award(p,"ac_learning_skill");}
        else if(j.transform || j.id==0){
            int id=j.factor!=0?j.factor:1+p.getRandom().nextInt(4);
            if(j.factor!=0)find(p,id).shrink(1);
            if(j.transform)p.getMainHandItem().shrink(1);
            select(p,id);AimCommands.award(p,j.transform?"convert_category":"dev_category");
            if(j.transform){
                r.ranks[id]=j.rank-1;
                r.nodes=Node.START;r.xp=0;
            }
        } else r.ranks[j.id]=j.rank+1;
        if(r.rank()>=3)AimCommands.award(p,"ac_level_3");
        if(r.rank()>=5)AimCommands.award(p,"ac_level_5");
        Progress.dirty(p);
        sound(p,p.position(),net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP,.55f,1.4f);
        hint(p,j.node!=null?Discipline.title(r.discipline,j.node)+" learned":Discipline.names[r.discipline]+"   /   Level "+r.rank());
        fx(p,FINISH,s.portable?p.position():s.station.getCenter(),p.getEyePosition(),1);refresh(p);
    }
}

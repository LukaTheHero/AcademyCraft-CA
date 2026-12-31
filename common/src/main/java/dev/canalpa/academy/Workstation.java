package dev.canalpa.academy;

import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.phys.*;
import static dev.canalpa.academy.Protocol.*;
import static dev.canalpa.academy.Electromaster.*;

final class Workstation {
    private static final Set<String> TOOLS=Set.of("mag_hook","frequency_transmitter","matter_unit","matter_phase",
        "terminal_installer","tutorial","app_skill_tree","app_freq_transmitter","app_media_player","media_item","silbarn");
    static boolean tool(String name){return TOOLS.contains(name);}
    static void open(ServerPlayer p){
        int apps=Progress.record(p).apps;
        if((apps&1)!=0)direct.accept(p,new Pulse(APPS,p.getId(),Vec3.ZERO,Vec3.ZERO,apps));
    }
    static boolean use(ServerPlayer p,ItemStack stack,String name){
        if(p.isSpectator())return false;
        if(name.equals("tutorial")){
            AimCommands.award(p,"open_misaka_cloud");
            direct.accept(p,new Pulse(APPS,p.getId(),Vec3.ZERO,Vec3.ZERO,0));return true;
        }
        if(name.equals("silbarn")){
            var shot=new Snowball(p.level(),p);shot.setItem(stack.copyWithCount(1));
            shot.shootFromRotation(p,p.getXRot(),p.getYRot(),0,1.15f,.6f);
            if(p.level().addFreshEntity(shot)){sound(p,p.position(),Audio.COIN,.46f,.88f);stack.consume(1,p);}
            return true;
        }
        int bit=switch(name){
            case "terminal_installer"->1;case "app_skill_tree"->2;
            case "app_freq_transmitter"->4;case "app_media_player","media_item"->8;default->0;
        };
        if(bit==0)return false;
        var data=Progress.record(p);
        if(bit!=1 && (data.apps&1)==0){hint(p,"Install the Terminal first");return true;}
        if((data.apps&bit)==0){
            data.apps|=bit;Progress.dirty(p);stack.consume(1,p);
            sound(p,p.position(),net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,.55f,1.7f);
            AimCommands.award(p,"terminal_installed");
        }
        open(p);return true;
    }
    static void target(ServerPlayer p){
        if((Progress.record(p).apps&5)!=5)return;
        var hit=p.pick(6,1,false);
        if(hit instanceof BlockHitResult block && hit.getType()==HitResult.Type.BLOCK)Industry.connect(p,block.getBlockPos());
        else hint(p,"Aim at a Matrix, node or receiver");
    }
    static void inspect(ServerPlayer p,Grid.Cell cell){
        if(!valid(p,cell.getBlockPos(),8))return;
        session(p).inspector=cell.getBlockPos();
        meters(p,cell,INSPECT);
    }
    static void interact(ServerPlayer p,Session s,int code){
        if(s.inspector==null || !valid(p,s.inspector,8))return;
        var cell=Grid.at(p.serverLevel(),s.inspector);
        if(cell==null || cell.name.equals("developer"))return;
        if(code==MODE && cell.name.equals("metal_former")){
            if(cell.ports.getStackInSlot(0).isEmpty()){cell.mode=(cell.mode+1)%4;cell.elapsed=0;cell.setChanged();}
        }
        if(code==TAKE && cell.ports.supported()){
            for(int i=0;i<2;i++){
                var stack=cell.ports.getStackInSlot(i);
                if(!stack.isEmpty()){
                    cell.ports.setStackInSlot(i,ItemStack.EMPTY);
                    if(!p.addItem(stack))p.drop(stack,false);
                }
            }
            cell.elapsed=0;cell.setChanged();
        }
        meters(p,cell,GAUGES);
    }
    static void meters(ServerPlayer p,Grid.Cell cell,int kind){
        var pos=cell.getBlockPos();
        var meters=new Vec3(cell.battery.getEnergyStored(),cell.battery.getMaxEnergyStored(),cell.fuel+cell.tank.getFluidAmount()*10000.0);
        int values=cell.links.size() | cell.mode<<4 | cell.elapsed<<6 |
            cell.ports.getStackInSlot(0).getCount()<<13 | cell.ports.getStackInSlot(1).getCount()<<20;
        direct.accept(p,new Pulse(kind,p.getId(),pos.getCenter(),meters,values));
    }
}

package dev.canalpa.academy;

import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.capabilities.Capabilities;
import static dev.canalpa.academy.Grid.*;

/** Machine inputs and outputs are accessible to hoppers and NeoForge item pipes. */
final class Industry {
    static boolean fuel(String name,ItemStack input){
        return name.equals("cat_engine") && (input.is(Items.COAL)||input.is(Items.CHARCOAL)) ||
            name.equals("phase_gen") && (input.is(parts.get("imag_phase").get()) || input.is(parts.get("matter_phase").get()));
    }
    record Recipe(Item item,int count,int input,int liquid){
        Recipe(String key,int n){this(parts.get(key).get(),n,1,0);}
        Recipe(String key,int n,int liquid){this(parts.get(key).get(),n,1,liquid);}
        int ticks(){return liquid==0?60:120;}
        int cost(){return liquid==0?798:1440;}
    }
    static boolean is(ItemStack s,String key){return s.is(parts.get(key).get());}
    static Recipe product(Cell cell,ItemStack s){
        if(cell.name.equals("metal_former")){
            switch(cell.mode){
                case 0->{
                    if(s.is(Items.IRON_INGOT))return new Recipe("reinforced_iron_plate",1);
                    if(s.is(Items.COPPER_INGOT))return new Recipe("magnetic_coil",1);
                    if(is(s,"constraint_ingot"))return new Recipe("constraint_plate",1);
                    if(is(s,"reinforced_iron_plate"))return new Recipe(DeveloperBlock.coin,3,2,0);
                }
                case 1->{
                    if(is(s,"reinforced_iron_plate"))return new Recipe("needle",6);
                    if(s.is(Items.RAIL))return new Recipe("needle",2);
                    if(is(s,"imag_silicon_ingot"))return new Recipe("wafer",2);
                    if(is(s,"wafer"))return new Recipe("imag_silicon_piece",4);
                }
                case 2->{
                    if(is(s,"wafer"))return new Recipe("silbarn",1);
                    if(is(s,"data_chip"))return new Recipe("calc_chip",1);
                }
                case 3->{
                    if(is(s,"imagsil_ore"))return new Recipe("imag_silicon_ingot",4);
                    if(is(s,"constraint_metal"))return new Recipe("constraint_ingot",2);
                    if(is(s,"reso_ore"))return new Recipe("reso_crystal",3);
                    if(is(s,"crystal_ore"))return new Recipe("crystal_low",4);
                }
            }
        }
        if(cell.name.equals("imag_fusor")){
            if(is(s,"imag_silicon_piece"))return new Recipe("imag_silicon_ingot",1);
            if(is(s,"crystal_low"))return new Recipe("crystal_normal",1,3000);
            if(is(s,"crystal_normal"))return new Recipe("crystal_pure",1,8000);
            if(s.is(Items.IRON_INGOT))return new Recipe("constraint_ingot",1);
        }
        return null;
    }
    static final class Ports extends ItemStackHandler {
        final Cell cell;
        Ports(Cell c){super(2);cell=c;}
        boolean supported(){return switch(cell.name){case "metal_former","imag_fusor","phase_gen","cat_engine"->true;default->false;};}
        @Override public boolean isItemValid(int slot,ItemStack s){
            return slot==0 && (product(cell,s)!=null || fuel(cell.name,s));
        }
        @Override public ItemStack extractItem(int slot,int amount,boolean simulate){
            return slot==0?ItemStack.EMPTY:super.extractItem(slot,amount,simulate);
        }
        @Override protected void onContentsChanged(int slot){cell.setChanged();}
        void tick(){
            var in=getStackInSlot(0);if(in.isEmpty())return;
            var out=getStackInSlot(1);
            if(fuel(cell.name,in)){
                if(cell.fuel>0)return;
                if(is(in,"matter_phase")){
                    if(!out.isEmpty() && (!is(out,"matter_unit") || out.getCount()==out.getMaxStackSize()))return;
                    setStackInSlot(1,new ItemStack(parts.get("matter_unit").get(),out.getCount()+1));
                }
                cell.fuel=100;super.extractItem(0,1,false);return;
            }
            Recipe recipe=product(cell,in);
            if(recipe==null || in.getCount()<recipe.input || cell.tank.getFluidAmount()<recipe.liquid)return;
            if(!out.isEmpty() && (!out.is(recipe.item) || out.getCount()+recipe.count>out.getMaxStackSize()))return;
            if(cell.battery.getEnergyStored()<recipe.cost())return;
            cell.elapsed+=4;cell.setChanged();
            if(cell.elapsed<recipe.ticks())return;
            cell.elapsed=0;
            cell.spend(recipe.cost());Phase.spend(cell,recipe.liquid);
            super.extractItem(0,recipe.input,false);
            setStackInSlot(1,new ItemStack(recipe.item,out.getCount()+recipe.count));
        }
    }
    static int range(Cell c){
        return switch(c.name){case "matrix"->48;case "node_basic"->12;case "node_standard"->24;case "node_advanced"->36;default->0;};
    }
    static void connect(ServerPlayer p,BlockPos click){
        var session=Electromaster.session(p);var w=p.serverLevel();
        var pos=DeveloperBlock.foot(w,click);var c=at(w,pos);
        if(!Electromaster.valid(p,click,7))return;
        if(p.isShiftKeyDown()){
            session.transmitter=null;
            if(c!=null && range(c)>0){c.links.clear();c.setChanged();}
            Electromaster.hint(p,"Connections cleared");return;
        }
        if(session.transmitter==null){
            if(c==null || range(c)==0){Electromaster.hint(p,"Select a Matrix or wireless node first");return;}
            session.transmitter=pos.immutable();
            Electromaster.hint(p,"Select a receiver within "+range(c)+" blocks");return;
        }
        BlockPos origin=session.transmitter;session.transmitter=null;
        Cell tx=w.hasChunkAt(origin)?at(w,origin):null;
        if(tx==null || range(tx)==0 || !Electromaster.valid(p,origin,56) || origin.equals(pos) || pos.distSqr(origin)>range(tx)*range(tx)){
            Electromaster.hint(p,"Link out of range");return;
        }
        if(tx.name.equals("matrix") && (c==null || !c.name.startsWith("node_"))){
            Electromaster.hint(p,"Link the Matrix to a wireless node");return;
        }
        if(w.getCapability(Capabilities.EnergyStorage.BLOCK,pos,null)==null && java.util.Arrays.stream(Direction.values())
            .noneMatch(d->w.getCapability(Capabilities.EnergyStorage.BLOCK,pos,d)!=null)){
            Electromaster.hint(p,"No RF receiver at this location");return;
        }
        if(tx.links.remove(pos))Electromaster.hint(p,"Receiver disconnected");
        else if(tx.links.size()>=8){Electromaster.hint(p,"Eight receivers already connected");return;}
        else{tx.links.add(pos.immutable());Electromaster.hint(p,"Receiver connected   /   "+tx.links.size()+" of 8");}
        tx.setChanged();
        Electromaster.fx(p,Protocol.PULL,origin.getCenter(),pos.getCenter(),0);
    }
    static boolean matter(ServerPlayer p,ItemStack stack,BlockPos pos,Direction face,boolean filled){
        var w=p.serverLevel();var target=filled?pos.relative(face):pos;
        if(!Electromaster.valid(p,target,7) || !p.mayUseItemAt(target,face,stack))return false;
        var phase=Phase.pool.get();
        if(filled){
            if(!w.getBlockState(target).isAir() || !Electromaster.guard.place(p,target,phase.defaultBlockState(),face))return false;
            w.updateNeighborsAt(target,phase);w.scheduleTick(target,Phase.source.get(),9);
        }else{
            var state=w.getBlockState(target);
            if(!(state.is(units.get("imag_phase").get()) || state.is(phase) && state.getFluidState().isSource()) || !Electromaster.guard.before(p,target,state) || !w.removeBlock(target,false))return false;
            AimCommands.award(p,"getting_phase");
        }
        exchange(p,stack,filled?"matter_unit":"matter_phase");
        return true;
    }
    static void exchange(ServerPlayer p,ItemStack in,String key){
        in.consume(1,p);
        ItemStack output=parts.get(key).get().getDefaultInstance();
        if(!p.addItem(output))p.drop(output,false);
    }
}

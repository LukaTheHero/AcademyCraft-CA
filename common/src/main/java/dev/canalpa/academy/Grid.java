package dev.canalpa.academy;

import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.energy.*;
import net.neoforged.neoforge.registries.DeferredRegister;

/** RF and FE are the same storage here. A pod's two faces resolve to its foot. */
final class Grid {
    static final String[] kinds={"solar_gen","windgen_base","windgen_pillar","windgen_main","phase_gen","cat_engine",
        "node_basic","node_standard","node_advanced","matrix","metal_former","imag_fusor","ability_interferer",
        "ac_rf_input","ac_rf_output","machine_frame","constraint_metal","crystal_ore","imagsil_ore","reso_ore","imag_phase"};
    static final String[] materials={"developer_portable","mag_hook","constraint_ingot","constraint_plate","imag_silicon_piece","imag_silicon_ingot","reso_crystal",
        "crystal_low","crystal_normal","crystal_pure","reinforced_iron_plate","magnetic_coil","energy_unit","matter_unit","wafer",
        "silbarn","brain_component","calc_chip","data_chip","energy_convert_component","info_component","resonance_component",
        "windgen_fan","mat_core_0","mat_core_1","mat_core_2"};
    static final Map<String,Supplier<? extends Item>> parts=new LinkedHashMap<>();
    static final Map<String,Supplier<? extends Block>> units=new LinkedHashMap<>();
    static Supplier<BlockEntityType<Cell>> type;
    static Supplier<net.minecraft.core.component.DataComponentType<Integer>> stored;
    static boolean rechargeable(String n){return n.equals("developer_portable") || n.equals("energy_unit");}
    static IEnergyStorage power(ItemStack stack){return stack.getCapability(Capabilities.EnergyStorage.ITEM);}
    static final class Gear extends Item {
        final String name;
        Gear(String n){super(new Properties().stacksTo(1));name=n;}
        @Override public boolean isBarVisible(ItemStack stack){return rechargeable(name);}
        @Override public int getBarColor(ItemStack stack){return 0x56dfff;}
        @Override public int getBarWidth(ItemStack stack){var cap=power(stack);return cap==null?0:Math.round(13f*cap.getEnergyStored()/cap.getMaxEnergyStored());}
        @Override public InteractionResultHolder<ItemStack> use(Level w,Player player,InteractionHand hand){
            var stack=player.getItemInHand(hand);
            if(hand!=InteractionHand.MAIN_HAND)return InteractionResultHolder.pass(stack);
            if(player instanceof ServerPlayer p){
                if(name.equals("developer_portable")) Electromaster.portable(p);
                else if(name.equals("mag_hook") && p.pick(22,1,false) instanceof BlockHitResult hit && hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK){
                    var delta=hit.getLocation().subtract(p.getEyePosition());
                    p.setDeltaMovement(delta.normalize().scale(Math.min(1.7,delta.length()*.18)).add(0,.25,0));
                    p.hurtMarked=true;p.getCooldowns().addCooldown(this,28);
                    Electromaster.fx(p,Protocol.PULL,p.getEyePosition(),hit.getLocation(),0);
                }else if(rechargeable(name))Electromaster.hint(p,power(stack).getEnergyStored()+" RF stored");
            }
            return InteractionResultHolder.sidedSuccess(stack,w.isClientSide);
        }
        @Override public InteractionResult useOn(net.minecraft.world.item.context.UseOnContext ctx){
            if(!(ctx.getPlayer() instanceof Player) || !rechargeable(name))return InteractionResult.PASS;
            var w=ctx.getLevel();var pos=ctx.getClickedPos();
            var block=w.getCapability(Capabilities.EnergyStorage.BLOCK,pos,ctx.getClickedFace());
            if(block==null)return InteractionResult.PASS;
            if(ctx.getPlayer() instanceof ServerPlayer p && Electromaster.valid(p,pos,8)){
                var self=power(ctx.getItemInHand());
                boolean toBlock=p.isShiftKeyDown();var from=toBlock?self:block;var to=toBlock?block:self;
                int n=to.receiveEnergy(from.extractEnergy(4000,true),true);
                if(n>0)to.receiveEnergy(from.extractEnergy(n,false),false);
                Electromaster.hint(p,self.getEnergyStored()+" RF stored   /   "+(toBlock?"Output":"Input")+" "+n+" RF");
            }
            return InteractionResult.sidedSuccess(w.isClientSide);
        }
    }
    static void register(IEventBus bus,DeferredRegister<Block> blocks,DeferredRegister<Item> items,Supplier<? extends Block> pod) {
        var components=DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE,Protocol.ID);
        stored=components.<Integer>registerComponentType("stored_rf",b->b.persistent(com.mojang.serialization.Codec.INT).networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));
        components.register(bus);
        var advanced=blocks.register("dev_advanced",()->new DeveloperBlock(true));
        parts.put("dev_advanced",items.register("dev_advanced",()->new BlockItem(advanced.get(),new Item.Properties())));
        var entities=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,Protocol.ID);
        for(String name:kinds){
            var block=blocks.register(name,()->new Machine(name));
            units.put(name,block);
            parts.put(name,items.register(name,()->new BlockItem(block.get(),new Item.Properties())));
        }
        for(String name:materials)parts.put(name,items.register(name,()->rechargeable(name)||name.equals("mag_hook")?new Gear(name):new Item(new Item.Properties())));
        type=entities.register("circuit",()->{
            List<Block> supported=new ArrayList<>();supported.add(pod.get());supported.add(advanced.get());
            units.values().forEach(b->{if(((Machine)b.get()).powered())supported.add(b.get());});
            return BlockEntityType.Builder.of(Cell::new,supported.toArray(Block[]::new)).build(null);
        });
        entities.register(bus);
        bus.addListener((RegisterCapabilitiesEvent event)->{
            for(String key:materials)if(rechargeable(key))event.registerItem(Capabilities.EnergyStorage.ITEM,(stack,ctx)->new ComponentEnergyStorage(stack,stored.get(),key.equals("energy_unit")?64000:20000),parts.get(key).get());
            event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK,type.get(),
            (cell,side)->{var target=cell.main();return target==null?null:target.battery;});
        });
    }
    static Cell at(Level level,BlockPos pos){return level.getBlockEntity(pos) instanceof Cell c?c:null;}
    static boolean blocked(ServerPlayer player) {
        var level=player.serverLevel();var center=player.blockPosition();
        // Query loaded chunks only.
        int radius=12;
        for(int x=(center.getX()-radius)>>4;x<=(center.getX()+radius)>>4;x++)
            for(int z=(center.getZ()-radius)>>4;z<=(center.getZ()+radius)>>4;z++){
                var chunk=level.getChunkSource().getChunkNow(x,z);if(chunk==null)continue;
                for(var be:chunk.getBlockEntities().values())
                    if(be instanceof Cell c && c.name.equals("ability_interferer") && c.getBlockPos().closerThan(center,radius)
                        && level.hasNeighborSignal(c.getBlockPos()) && c.spend(100))return true;
            }
        return false;
    }
    static class Cell extends BlockEntity {
        final String name;
        final EnergyStorage battery;
        int fuel;
        Cell(BlockPos pos,BlockState state) {
            super(type.get(),pos,state);name=state.getBlock() instanceof Machine m?m.name:"developer";
            int capacity=switch(name){case "developer"->((DeveloperBlock)state.getBlock()).advanced?60000:15000;case "node_basic"->32000;case "node_standard"->128000;
                case "node_advanced"->512000;case "matrix"->2000000;default->64000;};
            int initial=name.equals("developer")?state.getValue(DeveloperBlock.POWER)*1000:0;
            battery=new EnergyStorage(capacity,4000,4000,initial){
                @Override public int receiveEnergy(int n,boolean simulate){
                    int amount=super.receiveEnergy(Math.max(0,n),simulate);
                    if(!simulate && amount>0)setChanged();
                    return amount;
                }
                @Override public int extractEnergy(int n,boolean simulate){
                    int amount=super.extractEnergy(Math.max(0,n),simulate);
                    if(!simulate && amount>0)setChanged();
                    return amount;
                }
            };
        }
        Cell main(){return !name.equals("developer")?this:at(level,DeveloperBlock.foot(level,worldPosition));}
        @Override protected void saveAdditional(CompoundTag t,HolderLookup.Provider provider) {
            super.saveAdditional(t,provider);t.putInt("rf",battery.getEnergyStored());t.putInt("fuel",fuel);
        }
        @Override protected void loadAdditional(CompoundTag t,HolderLookup.Provider provider) {
            super.loadAdditional(t,provider);fuel=t.getInt("fuel");
            if(t.contains("rf"))battery.deserializeNBT(provider,net.minecraft.nbt.IntTag.valueOf(Math.clamp(t.getInt("rf"),0,battery.getMaxEnergyStored())));
        }
        boolean spend(int amount){
            if(battery.getEnergyStored()<amount)return false;
            while(amount>0)amount-=battery.extractEnergy(amount,false);
            return true;
        }
        void export(BlockPos pos,Direction side,int limit) {
            if(!level.hasChunkAt(pos))return;
            var target=level.getCapability(Capabilities.EnergyStorage.BLOCK,pos,side);
            if(target==null || target==battery || !target.canReceive())return;
            if(at(level,pos) instanceof Cell c && c.name.equals(name) && battery.getEnergyStored()<=c.battery.getEnergyStored())return;
            int available=battery.extractEnergy(limit,true);
            if(available>0)battery.extractEnergy(target.receiveEnergy(available,false),false);
        }
        static void tick(Level w,BlockPos pos,BlockState state,Cell c){
            if(w.isClientSide || w.getGameTime()%4!=0)return;
            boolean output=true;
            switch(c.name){
                case "solar_gen" -> {if(w.isDay() && w.canSeeSky(pos.above()))c.battery.receiveEnergy(w.isRaining()?24:128,false);}
                case "windgen_main" -> {
                    BlockPos below=pos.below();int posts=0;
                    while(posts<16 && w.getBlockState(below).is(units.get("windgen_pillar").get())){posts++;below=below.below();}
                    if(posts>0 && w.getBlockState(below).is(units.get("windgen_base").get()) && w.canSeeSky(pos.above())){
                        c.battery.receiveEnergy((80+posts*12)*(w.isRaining()?2:1),false);c.export(below,Direction.UP,1024);
                    }
                }
                case "cat_engine","phase_gen" -> {
                    if(c.fuel>0 && c.battery.getEnergyStored()+400<=c.battery.getMaxEnergyStored()){
                        c.battery.receiveEnergy(c.name.equals("phase_gen")?400:200,false);c.fuel--;c.setChanged();
                    }
                }
                case "matrix","node_basic","node_standard","node_advanced","windgen_base","ac_rf_output","ac_rf_input" -> {}
                default -> output=false;
            }
            if(!output || c.battery.getEnergyStored()==0)return;
            int transfer=c.name.equals("node_basic")?256:c.name.equals("node_standard")?1024:4000;
            for(Direction d:Direction.values())c.export(pos.relative(d),d.getOpposite(),transfer);
            if(c.name.equals("matrix") && w.getGameTime()%20==0)
                for(Direction dir:Direction.values())for(int n=2;n<=24;n++){
                    var other=pos.relative(dir,n);
                    if(!w.hasChunkAt(other))break;
                    if(at(w,other) instanceof Cell node && node.name.startsWith("node_")){
                        c.export(other,dir.getOpposite(),4000);break;
                    }
                }
        }
    }
    static class Machine extends Block implements EntityBlock {
        final String name;
        Machine(String key){super(Properties.of().strength(3,6).sound(SoundType.METAL).noOcclusion());name=key;}
        boolean powered(){return !name.endsWith("_ore") && !Set.of("machine_frame","constraint_metal","imag_phase","windgen_pillar").contains(name);}
        @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return powered()?new Cell(pos,state):null;}
        @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level w,BlockState s,BlockEntityType<T> t){
            return w.isClientSide || t!=type.get()?null:(level,pos,state,entity)->Cell.tick(level,pos,state,(Cell)entity);
        }
        @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit){
            if(!powered())return InteractionResult.PASS;
            if(player instanceof ServerPlayer p && at(level,pos) instanceof Cell cell){
                String note=switch(name){
                    case "cat_engine"->"   /   Feed coal or charcoal";
                    case "phase_gen"->"   /   Feed phase matter";
                    case "imag_fusor"->"   /   Insert silicon or crystals";
                    case "metal_former"->"   /   Insert iron, copper or constraint alloy";
                    case "matrix"->"   /   Align nodes within 24 blocks";
                    case "ability_interferer"->"   /   Apply redstone to suppress abilities";
                    default->"";
                };
                Electromaster.hint(p,cell.battery.getEnergyStored()+" / "+cell.battery.getMaxEnergyStored()+" RF"+note);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState state,Level w,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
            if(stack.getItem() instanceof Gear)return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
            if(!(at(w,pos) instanceof Cell c))return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            String output=null;
            boolean fuel=name.equals("cat_engine") && (stack.is(Items.COAL)||stack.is(Items.CHARCOAL)) ||
                name.equals("phase_gen") && stack.is(parts.get("imag_phase").get());
            if(name.equals("metal_former")){
                if(stack.is(Items.IRON_INGOT))output="reinforced_iron_plate";
                if(stack.is(Items.COPPER_INGOT))output="magnetic_coil";
                if(stack.is(parts.get("constraint_ingot").get()))output="constraint_plate";
            }
            if(name.equals("imag_fusor")){
                if(stack.is(parts.get("imag_silicon_piece").get()))output="imag_silicon_ingot";
                if(stack.is(parts.get("crystal_low").get()))output="crystal_normal";
                if(stack.is(parts.get("crystal_normal").get()))output="crystal_pure";
                if(stack.is(Items.IRON_INGOT))output="constraint_ingot";
            }
            if(!fuel && output==null)return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if(player instanceof ServerPlayer p){
                if(fuel && c.fuel<5000){c.fuel+=100;c.setChanged();stack.consume(1,p);}
                else if(output!=null && c.spend(2000)){
                    stack.consume(1,p);var product=new ItemStack(parts.get(output).get());
                    if(!p.addItem(product))p.drop(product,false);
                    Electromaster.sound(p,pos.getCenter(),Audio.LIFT,.48f,1.33f);
                }else Electromaster.hint(p,fuel?"Fuel buffer full":"Requires 2,000 RF");
            }
            return ItemInteractionResult.sidedSuccess(w.isClientSide);
        }
    }
}

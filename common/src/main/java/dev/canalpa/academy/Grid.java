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

/** RF and FE are the same storage here. All Developer sections resolve to its foot. */
final class Grid {
    static final String[] kinds={"solar_gen","windgen_base","windgen_pillar","windgen_main","phase_gen","cat_engine",
        "node_basic","node_standard","node_advanced","matrix","metal_former","imag_fusor","ability_interferer",
        "ac_rf_input","ac_rf_output","machine_frame","constraint_metal","crystal_ore","imagsil_ore","reso_ore","imag_phase"};
    static final String[] materials={"factor_electromaster","factor_meltdowner","factor_teleporter","factor_vecmanip","developer_portable","mag_hook","constraint_ingot","constraint_plate","imag_silicon_piece","imag_silicon_ingot","reso_crystal",
        "crystal_low","crystal_normal","crystal_pure","reinforced_iron_plate","magnetic_coil","energy_unit","matter_unit","wafer",
        "silbarn","brain_component","calc_chip","data_chip","energy_convert_component","info_component","resonance_component",
        "windgen_fan","mat_core_0","mat_core_1","mat_core_2","matter_phase","terminal_installer","tutorial","app_skill_tree","app_freq_transmitter","app_media_player","frequency_transmitter","needle","logo","media_item"};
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
            if(name.equals("matter_unit")){
                var hit=getPlayerPOVHitResult(w,player,net.minecraft.world.level.ClipContext.Fluid.SOURCE_ONLY);
                if(hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK && w.getBlockState(hit.getBlockPos()).is(Phase.pool.get())){
                    if(player instanceof ServerPlayer p)Industry.matter(p,stack,hit.getBlockPos(),hit.getDirection(),false);
                    return InteractionResultHolder.sidedSuccess(stack,w.isClientSide);
                }
            }
            if(player instanceof ServerPlayer p){
                if(Workstation.use(p,stack,name))return InteractionResultHolder.success(stack);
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
            if(ctx.getPlayer()==null)return InteractionResult.PASS;
            if(name.equals("frequency_transmitter") || name.startsWith("matter_")){
                if(ctx.getPlayer() instanceof ServerPlayer p){
                    if(name.equals("frequency_transmitter"))Industry.connect(p,ctx.getClickedPos());
                    else Industry.matter(p,ctx.getItemInHand(),ctx.getClickedPos(),ctx.getClickedFace(),name.equals("matter_phase"));
                }
                return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
            }
            if(!rechargeable(name))return InteractionResult.PASS;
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
            var block=blocks.register(name,()->nonPowered(name)
                ?new Block(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().strength(3,6).sound(SoundType.STONE).noOcclusion())
                :new Machine(name));
            units.put(name,block);
            parts.put(name,items.register(name,()->new BlockItem(block.get(),new Item.Properties())));
        }
        for(String name:materials)parts.put(name,items.register(name,()->(rechargeable(name)||Workstation.tool(name))?new Gear(name):new Item(new Item.Properties().stacksTo(name.startsWith("factor_")?1:64))));
        type=entities.register("circuit",()->{
            List<Block> supported=new ArrayList<>();supported.add(pod.get());supported.add(advanced.get());
            units.values().forEach(b->{if(b.get() instanceof Machine)supported.add(b.get());});
            return BlockEntityType.Builder.of(Cell::new,supported.toArray(Block[]::new)).build(null);
        });
        entities.register(bus);
        bus.addListener((RegisterCapabilitiesEvent event)->{
            for(String key:materials)if(rechargeable(key))event.registerItem(Capabilities.EnergyStorage.ITEM,(stack,ctx)->new ComponentEnergyStorage(stack,stored.get(),key.equals("energy_unit")?64000:10000),parts.get(key).get());
            event.registerBlockEntity(Capabilities.FluidHandler.BLOCK,type.get(),(cell,side)->
                cell.name.equals("imag_fusor") || cell.name.equals("phase_gen")?cell.tank:null);
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK,type.get(),(cell,side)->cell.ports.supported()?cell.ports:null);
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
        int fuel,mode,elapsed;
        final net.neoforged.neoforge.fluids.capability.templates.FluidTank tank=Phase.tank(this);
        final Industry.Ports ports=new Industry.Ports(this);
        final Set<BlockPos> links=new LinkedHashSet<>();
        Cell(BlockPos pos,BlockState state) {
            super(type.get(),pos,state);name=state.getBlock() instanceof Machine m?m.name:"developer";
            int capacity=switch(name){case "developer"->((DeveloperBlock)state.getBlock()).advanced?200000:50000;case "node_basic"->32000;case "node_standard"->128000;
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
            t.putInt("mode",mode);t.putInt("work",elapsed);
            if(!tank.isEmpty())t.put("tank",tank.writeToNBT(provider,new CompoundTag()));
            if(ports.supported())t.put("ports",ports.serializeNBT(provider));
            t.putLongArray("links",links.stream().mapToLong(BlockPos::asLong).toArray());
        }
        @Override protected void loadAdditional(CompoundTag t,HolderLookup.Provider provider) {
            super.loadAdditional(t,provider);fuel=t.getInt("fuel");
            mode=t.getInt("mode")&3;elapsed=Math.clamp(t.getInt("work"),0,119);
            if(t.contains("tank"))tank.readFromNBT(provider,t.getCompound("tank"));
            if(t.contains("ports"))ports.deserializeNBT(provider,t.getCompound("ports"));
            links.clear();for(long packed:t.getLongArray("links")){
                BlockPos other=BlockPos.of(packed);int range=Industry.range(this);
                if(links.size()<8 && range>0 && worldPosition.distSqr(other)<=range*range)links.add(other);
            }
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
            if(c.ports.supported())c.ports.tick();
            if(c.name.equals("phase_gen") && c.fuel==0 && Phase.spend(c,1000))c.fuel=100;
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
            for(var receiver:c.links){
                if(!w.hasChunkAt(receiver))continue;
                int before=c.battery.getEnergyStored();
                c.export(receiver,null,transfer);
                for(Direction face:Direction.values()){
                    if(before!=c.battery.getEnergyStored())break;
                    c.export(receiver,face,transfer);
                }
            }
            for(Direction d:Direction.values())c.export(pos.relative(d),d.getOpposite(),transfer);
            if(c.links.isEmpty() && c.name.equals("matrix") && w.getGameTime()%20==0)
                for(Direction dir:Direction.values())for(int n=2;n<=24;n++){
                    var other=pos.relative(dir,n);
                    if(!w.hasChunkAt(other))break;
                    if(at(w,other) instanceof Cell node && node.name.startsWith("node_")){
                        c.export(other,dir.getOpposite(),4000);break;
                    }
                }
        }
    }
    static boolean nonPowered(String name){
        return name.endsWith("_ore") || Set.of("machine_frame","constraint_metal","imag_phase","windgen_pillar").contains(name);
    }
    static class Machine extends Block implements EntityBlock {
        final String name;
        Machine(String key){super(Properties.of().strength(3,6).sound(SoundType.METAL).noOcclusion());name=key;}
        @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new Cell(pos,state);}
        @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level w,BlockState s,BlockEntityType<T> t){
            return w.isClientSide || t!=type.get()?null:(level,pos,state,entity)->Cell.tick(level,pos,state,(Cell)entity);
        }
        @Override protected void onRemove(BlockState state,Level w,BlockPos pos,BlockState next,boolean moving){
            if(!next.is(this) && !w.isClientSide && at(w,pos) instanceof Cell c && c.ports.supported())
                for(int i=0;i<2;i++)Block.popResource(w,pos,c.ports.getStackInSlot(i).copy());
            super.onRemove(state,w,pos,next,moving);
        }
        @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit){
            if(player instanceof ServerPlayer p && at(level,pos) instanceof Cell cell){
                if(p.isShiftKeyDown() && cell.ports.supported()){
                    var stack=cell.ports.extractItem(1,64,false);
                    if(!stack.isEmpty() && !p.addItem(stack))p.drop(stack,false);
                }else Workstation.inspect(p,cell);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState state,Level w,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
            if(!(at(w,pos) instanceof Cell c))return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            boolean liquid=name.equals("imag_fusor") || name.equals("phase_gen");
            if(liquid && (stack.is(Phase.bucket.get()) || Industry.is(stack,"matter_phase") || Industry.is(stack,"imag_phase"))){
                if(player instanceof ServerPlayer p && Electromaster.valid(p,pos,8)){
                    if(Phase.add(c)){
                        if(stack.is(Phase.bucket.get())){
                            if(!p.isCreative())p.setItemInHand(hand,Items.BUCKET.getDefaultInstance());
                        }else if(Industry.is(stack,"matter_phase"))Industry.exchange(p,stack,"matter_unit");
                        else stack.consume(1,p);
                        Electromaster.hint(p,c.tank.getFluidAmount()+" mB phase liquid");
                    }else Electromaster.hint(p,"Tank full");
                }
                return ItemInteractionResult.sidedSuccess(w.isClientSide);
            }
            if(stack.getItem() instanceof Gear)return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
            if(!c.ports.supported() || !c.ports.isItemValid(0,stack))return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if(player instanceof ServerPlayer p && Electromaster.valid(p,pos,8)){
                var recipe=Industry.product(c,stack);
                int count=Math.min(stack.getCount(),recipe==null?1:recipe.input());
                var left=c.ports.insertItem(0,stack.copyWithCount(count),false);
                int used=count-left.getCount();
                if(used>0){
                    stack.consume(used,p);
                    Electromaster.sound(p,pos.getCenter(),Audio.LIFT,.45f,1.33f);
                    Electromaster.hint(p,"Inserted "+used+"   /   Sneak and use empty hand for output");
                }else Electromaster.hint(p,"Input occupied");
            }
            return ItemInteractionResult.sidedSuccess(w.isClientSide);
        }
    }
}

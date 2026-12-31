package dev.canalpa.academy;

import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.registries.*;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.*;

/** The previous solid phase block remains a sealed source in older saves. */
final class Phase {
    static Supplier<FluidType> type;
    static Supplier<BaseFlowingFluid.Source> source;
    static Supplier<BaseFlowingFluid.Flowing> flowing;
    static Supplier<LiquidBlock> pool;
    static Supplier<Item> bucket;
    static BaseFlowingFluid.Properties properties(){
        return new BaseFlowingFluid.Properties(type,source,flowing).block(pool).bucket(bucket)
            .tickRate(9).levelDecreasePerBlock(3).slopeFindDistance(3);
    }
    static void register(IEventBus bus,DeferredRegister<Block> blocks,DeferredRegister<Item> items){
        var types=DeferredRegister.create(NeoForgeRegistries.FLUID_TYPES,Protocol.ID);
        var fluids=DeferredRegister.create(Registries.FLUID,Protocol.ID);
        type=types.register("phase_liquid",()->new FluidType(FluidType.Properties.create().lightLevel(6).density(1220).viscosity(1650).canConvertToSource(false)){});
        source=fluids.register("phase_liquid",()->new BaseFlowingFluid.Source(properties()));
        flowing=fluids.register("flowing_phase_liquid",()->new BaseFlowingFluid.Flowing(properties()));
        pool=blocks.register("phase_liquid",()->new LiquidBlock(source.get(),BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).lightLevel(s->6)));
        bucket=items.register("phase_bucket",()->new BucketItem(source.get(),new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
        Grid.parts.put("phase_bucket",bucket);types.register(bus);fluids.register(bus);
    }
    static FluidTank tank(Grid.Cell cell){
        return new FluidTank(16000,fluid->fluid.getFluid()==source.get()){
            @Override protected void onContentsChanged(){cell.setChanged();}
        };
    }
    static boolean add(Grid.Cell cell){
        if(cell.tank.getSpace()<1000)return false;
        return cell.tank.fill(new FluidStack(source.get(),1000),EXECUTE)==1000;
    }
    static boolean spend(Grid.Cell cell,int amount){
        if(amount<=0)return true;
        if(cell.tank.getFluidAmount()<amount)return false;
        return cell.tank.drain(amount,EXECUTE).getAmount()==amount;
    }
}

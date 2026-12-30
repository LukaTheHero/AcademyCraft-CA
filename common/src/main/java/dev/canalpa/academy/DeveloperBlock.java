package dev.canalpa.academy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

final class DeveloperBlock extends Block {
    static final IntegerProperty POWER=BlockStateProperties.POWER;
    static DeveloperBlock developer;
    static Item coin;
    private static final VoxelShape SHAPE=Shapes.or(box(0,0,0,16,4,16),box(1,4,1,15,16,15));

    DeveloperBlock() {
        super(Properties.of().strength(3.5f).sound(SoundType.COPPER).noOcclusion()
            .lightLevel(s -> s.getValue(POWER)==0?4:11));
        registerDefaultState(defaultBlockState().setValue(POWER,0));
        developer=this;
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(POWER); }
    @Override protected VoxelShape getShape(BlockState s,net.minecraft.world.level.BlockGetter w,BlockPos p,CollisionContext c) {
        return SHAPE;
    }
    static int energy(ServerPlayer p,BlockPos pos) {
        if(pos==null || p.getEyePosition().distanceToSqr(pos.getCenter())>36 || !Electromaster.valid(p,pos)) return -1;
        BlockState state=p.level().getBlockState(pos);
        return state.is(developer)?state.getValue(POWER):-1;
    }
    static boolean adjust(ServerPlayer p,BlockPos pos,int amount) {
        int n=energy(p,pos);
        if(n<0 || n+amount<0 || n+amount>15) return false;
        return p.level().setBlockAndUpdate(pos,developer.defaultBlockState().setValue(POWER,n+amount));
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level world,BlockPos pos,Player player,BlockHitResult hit) {
        if(player instanceof ServerPlayer p) Electromaster.link(p,pos);
        return InteractionResult.sidedSuccess(world.isClientSide);
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState state,Level world,BlockPos pos,
            Player player,InteractionHand hand,BlockHitResult hit) {
        if(!stack.is(Items.REDSTONE)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(player instanceof ServerPlayer p) {
            int add=Math.min(3,15-state.getValue(POWER));
            if(add>0 && adjust(p,pos,add)) {
                stack.consume(1,p);
                world.playSound(null,pos,SoundEvents.RESPAWN_ANCHOR_CHARGE,SoundSource.BLOCKS,.6f,1.6f);
                Electromaster.hint(p,"Developer  •  "+energy(p,pos)+" / 15   •   Open with an empty hand");
            } else Electromaster.hint(p,"Developer  •  Open with an empty hand");
        }
        return ItemInteractionResult.sidedSuccess(world.isClientSide);
    }
    @Override public void animateTick(BlockState state,Level level,BlockPos pos,RandomSource r) {
        if(state.getValue(POWER)>0) level.addParticle(ParticleTypes.ELECTRIC_SPARK,
            pos.getX()+.5,pos.getY()+1.04,pos.getZ()+.5,(r.nextDouble()-.5)*.16,.05,(r.nextDouble()-.5)*.16);
    }
    static final class Coin extends Item {
        Coin() { super(new Item.Properties()); coin=this; }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
            if(hand!=InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(player.getItemInHand(hand));
            if(player instanceof ServerPlayer p) Electromaster.input(p,new Protocol.Action(Protocol.TOSS));
            return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
        }
    }
}

package dev.canalpa.academy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.context.BlockPlaceContext;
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

final class DeveloperBlock extends Block implements EntityBlock {
    @Override public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new Grid.Cell(pos,state);}
    static final IntegerProperty POWER=BlockStateProperties.POWER;
    static DeveloperBlock developer;
    static Item coin;
    static final DirectionProperty FACING=BlockStateProperties.HORIZONTAL_FACING;
    // Keep the old "foot" and "head" save IDs so existing stations retain their charge.
    enum Section implements net.minecraft.util.StringRepresentable {
        FOOT(0,0),HEAD(1,0),BACK(2,0),CONSOLE(0,1),COUCH(1,1),COLUMN(2,1),LAMP(1,2),CROWN(2,2);
        final int length,height;
        Section(int l,int h){length=l;height=h;}
        public String getSerializedName(){return name().toLowerCase(java.util.Locale.ROOT);}
        BlockPos at(BlockPos base,Direction dir){return base.relative(dir,length).above(height);}
        BlockPos origin(BlockPos pos,Direction dir){return pos.relative(dir,-length).below(height);}
    }
    static final EnumProperty<Section> PART=EnumProperty.create("part",Section.class);
    final boolean advanced;
    DeveloperBlock() {this(false);}
    DeveloperBlock(boolean advanced) {
        super(Properties.of().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).strength(3.5f).sound(SoundType.COPPER).noOcclusion()
            .lightLevel(s -> s.getValue(POWER)==0?2:7));
        registerDefaultState(defaultBlockState().setValue(POWER,0).setValue(FACING,Direction.NORTH).setValue(PART,Section.FOOT));
        this.advanced=advanced;if(!advanced)developer=this;
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(POWER,FACING,PART); }
    @Override protected VoxelShape getShape(BlockState s,net.minecraft.world.level.BlockGetter w,BlockPos p,CollisionContext c) {
        return switch(s.getValue(PART)){
            case CONSOLE->box(0,0,0,16,6,16);
            case LAMP->box(0,8,0,16,15,16);
            case CROWN->box(0,0,0,16,15,16);
            case FOOT->box(0,0,0,16,15,16);
            default->Shapes.block();
        };
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction dir=ctx.getHorizontalDirection();
        Level w=ctx.getLevel();
        for(Section part:Section.values()){
            if(part==Section.FOOT)continue;
            var next=part.at(ctx.getClickedPos(),dir);
            if(!w.isInWorldBounds(next) || !w.getWorldBorder().isWithinBounds(next) || !w.hasChunkAt(next)
                || !w.getBlockState(next).isAir() || !w.isUnobstructed(null,Shapes.block().move(next.getX(),next.getY(),next.getZ())))return null;
            if(ctx.getPlayer()!=null && (!ctx.getPlayer().mayUseItemAt(next,Direction.UP,ctx.getItemInHand())
                || !w.mayInteract(ctx.getPlayer(),next)))return null;
        }
        return defaultBlockState().setValue(FACING,dir);
    }
    @Override public void setPlacedBy(Level w,BlockPos pos,BlockState state,net.minecraft.world.entity.LivingEntity owner,ItemStack item) {
        if(w.isClientSide)return;
        for(Section part:Section.values()){
            var next=part.at(pos,state.getValue(FACING));
            if(part!=Section.FOOT && w.getBlockState(next).isAir())w.setBlockAndUpdate(next,state.setValue(PART,part).setValue(POWER,0));
        }
    }
    @Override protected void onRemove(BlockState state,Level w,BlockPos pos,BlockState next,boolean moving) {
        if(!next.is(this) && !w.isClientSide){
            Direction dir=state.getValue(FACING);
            var root=state.getValue(PART).origin(pos,dir);
            // Only matching pieces of this station can be removed. No secondary drops.
            for(Section part:Section.values()){
                var at=part.at(root,dir);
                var piece=w.getBlockState(at);
                if(piece.is(this) && piece.getValue(FACING)==dir && piece.getValue(PART)==part && !pos.equals(at))
                    w.setBlock(at,Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);
            }
        }
        super.onRemove(state,w,pos,next,moving);
    }
    static BlockPos foot(Level w,BlockPos pos) {
        var state=w.getBlockState(pos);
        return state.getBlock() instanceof DeveloperBlock?state.getValue(PART).origin(pos,state.getValue(FACING)):pos;
    }
    static Vec3 axis(ServerPlayer p,BlockPos foot) {
        return Vec3.atLowerCornerOf(p.level().getBlockState(foot).getValue(FACING).getNormal());
    }
    @Override protected BlockState rotate(BlockState state,Rotation rotation) {
        return state.setValue(FACING,rotation.rotate(state.getValue(FACING)));
    }
    static int energy(ServerPlayer p,BlockPos pos) {
        if(pos==null || p.getEyePosition().distanceToSqr(pos.getCenter())>36 || !Electromaster.valid(p,pos)) return -1;
        BlockState state=p.level().getBlockState(pos);
        if(!(state.getBlock() instanceof DeveloperBlock)) return -1;
        BlockPos base=foot(p.level(),pos);
        var pod=p.level().getBlockState(base);
        var cell=Grid.at(p.level(),base);
        return (pod.getBlock() instanceof DeveloperBlock) && pod.getValue(PART)==Section.FOOT && Electromaster.valid(p,base) && cell!=null?cell.battery.getEnergyStored():-1;
    }
    static boolean adjust(ServerPlayer p,BlockPos pos,int amount) {
        int n=energy(p,pos);
        if(n<0 || n+amount<0)return false;
        var cell=Grid.at(p.level(),foot(p.level(),pos));
        return cell!=null && (amount<0?cell.spend(-amount):cell.battery.receiveEnergy(amount,true)==amount && cell.battery.receiveEnergy(amount,false)==amount);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level world,BlockPos pos,Player player,BlockHitResult hit) {
        if(player instanceof ServerPlayer p) Electromaster.link(p,foot(world,pos));
        return InteractionResult.sidedSuccess(world.isClientSide);
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState state,Level world,BlockPos pos,
            Player player,InteractionHand hand,BlockHitResult hit) {
        if(stack.getItem() instanceof Grid.Gear)return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if(!stack.is(Items.REDSTONE)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(player instanceof ServerPlayer p) {
            int add=Math.min(3000,(advanced?200000:50000)-energy(p,pos));
            if(add>0 && adjust(p,pos,add)) {
                if(!Electromaster.session(p).flux.infinite) stack.consume(1,p);
                world.playSound(null,pos,SoundEvents.RESPAWN_ANCHOR_CHARGE,SoundSource.BLOCKS,.6f,1.6f);
                Electromaster.hint(p,"Developer  •  "+energy(p,pos)+" RF   •   Open with an empty hand");
            } else Electromaster.hint(p,"Developer  •  Open with an empty hand");
        }
        return ItemInteractionResult.sidedSuccess(world.isClientSide);
    }
    @Override public void animateTick(BlockState state,Level level,BlockPos pos,RandomSource r) {
        if(state.getValue(PART)==Section.COUCH && r.nextInt(8)==0) level.addParticle(ParticleTypes.ELECTRIC_SPARK,
            pos.getX()+.5,pos.getY()+.72,pos.getZ()+.5,(r.nextDouble()-.5)*.16,.05,(r.nextDouble()-.5)*.16);
    }
    static final class Coin extends Item {
        Coin() { super(new Item.Properties()); coin=this; }
        @Override public int getUseDuration(ItemStack stack,net.minecraft.world.entity.LivingEntity entity){return 72000;}
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
            if(hand!=InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(player.getItemInHand(hand));
            player.startUsingItem(hand);
            if(player instanceof ServerPlayer p) Electromaster.input(p,new Protocol.Action(Protocol.TOSS));
            return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
        }
    }
}

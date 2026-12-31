package dev.canalpa.academy;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Block;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(Protocol.ID)
public final class Academy {
    private static java.util.function.Consumer<Protocol.Pulse> receive=p -> {};
    static java.util.function.Consumer<Protocol.Notice> notice=t -> {};
    static java.util.function.Consumer<Protocol.Tree> tree=t -> {};
    public Academy(IEventBus bus, Dist dist) {
        var blocks=DeferredRegister.create(Registries.BLOCK,Protocol.ID);
        var items=DeferredRegister.create(Registries.ITEM,Protocol.ID);
        var machine=blocks.register("ability_developer",DeveloperBlock::new);
        var kit=items.register("ability_developer",() -> new BlockItem(machine.get(),new Item.Properties()));
        var coin=items.register("railgun_coin",DeveloperBlock.Coin::new);
        var tabs=DeferredRegister.create(Registries.CREATIVE_MODE_TAB,Protocol.ID);
        tabs.register("academy",() -> CreativeModeTab.builder()
            .title(net.minecraft.network.chat.Component.translatable("itemGroup.academycraft_ca"))
            .icon(() -> coin.get().getDefaultInstance())
            .displayItems((params,out) -> {out.accept(kit.get());out.accept(coin.get());}).build());
        tabs.register(bus);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.RegisterCommandsEvent e) ->
            Admin.register(e.getDispatcher()));
        blocks.register(bus);
        items.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if(event.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES) {
                event.accept(kit.get());
                event.accept(coin.get());
            }
        });
        Electromaster.notice=PacketDistributor::sendToPlayer;
        Electromaster.tree=PacketDistributor::sendToPlayer;
        Electromaster.direct=PacketDistributor::sendToPlayer;
        Electromaster.nearby=PacketDistributor::sendToPlayersTrackingEntityAndSelf;
        Electromaster.guard=new Electromaster.MoveGuard() {
            public boolean before(ServerPlayer p,BlockPos pos,BlockState state) {
                return !NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(p.level(),pos,state,p)).isCanceled();
            }
            public boolean place(ServerPlayer p,BlockPos pos,BlockState state,Direction face) {
                var w=p.serverLevel();
                var old=BlockSnapshot.create(w.dimension(),w,pos);
                if (!w.setBlock(pos,state,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE)) return false;
                if(!EventHooks.onBlockPlace(p,old,face)) return true;
                old.restore();
                return false;
            }
        };
        bus.addListener((RegisterPayloadHandlersEvent event) -> {
            var r=event.registrar("3");
            r.playToClient(Protocol.Notice.TYPE,Protocol.Notice.CODEC,(data,ctx) -> notice.accept(data));
            r.playToClient(Protocol.Tree.TYPE,Protocol.Tree.CODEC,(data,ctx) -> tree.accept(data));
            r.playToServer(Protocol.Action.TYPE,Protocol.Action.CODEC,(data,ctx) ->
                Electromaster.input((ServerPlayer)ctx.player(),data));
            r.playToClient(Protocol.Pulse.TYPE,Protocol.Pulse.CODEC,(data,ctx) -> receive.accept(data));
        });
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if(e.getEntity() instanceof ServerPlayer p) Electromaster.tick(p);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if(e.getEntity() instanceof ServerPlayer p) Electromaster.leave(p);
        });
        if(dist==Dist.CLIENT) receive=NeoClient.init(bus);
    }
}

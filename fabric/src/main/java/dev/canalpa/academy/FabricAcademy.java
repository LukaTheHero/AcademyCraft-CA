package dev.canalpa.academy;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.*;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Block;

public final class FabricAcademy implements ModInitializer {
    public void onInitialize() {
        var id=Protocol.id("ability_developer");
        var machine=Registry.register(BuiltInRegistries.BLOCK,id,new DeveloperBlock());
        var kit=Registry.register(BuiltInRegistries.ITEM,id,new BlockItem(machine,new Item.Properties()));
        var coin=Registry.register(BuiltInRegistries.ITEM,Protocol.id("railgun_coin"),new DeveloperBlock.Coin());
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,Protocol.id("academy"),
            net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup.builder()
                .title(net.minecraft.network.chat.Component.translatable("itemGroup.academycraft_ca"))
                .icon(coin::getDefaultInstance)
                .displayItems((params,out) -> {out.accept(kit);out.accept(coin);}).build());
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register(
            (dispatcher,access,side) -> Admin.register(dispatcher));
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> {
            entries.accept(kit);
            entries.accept(coin);
        });
        PayloadTypeRegistry.playS2C().register(Protocol.Notice.TYPE,Protocol.Notice.CODEC);
        Electromaster.notice=(p,msg) -> {
            if(ServerPlayNetworking.canSend(p,Protocol.Notice.TYPE)) ServerPlayNetworking.send(p,msg);
        };
        PayloadTypeRegistry.playS2C().register(Protocol.Tree.TYPE,Protocol.Tree.CODEC);
        Electromaster.tree=(p,msg) -> {
            if(ServerPlayNetworking.canSend(p,Protocol.Tree.TYPE)) ServerPlayNetworking.send(p,msg);
        };
        PayloadTypeRegistry.playC2S().register(Protocol.Action.TYPE,Protocol.Action.CODEC);
        PayloadTypeRegistry.playS2C().register(Protocol.Pulse.TYPE,Protocol.Pulse.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Protocol.Action.TYPE,(packet,ctx) ->
            Electromaster.input(ctx.player(),packet));
        Electromaster.direct=(p,msg) -> {
            if(ServerPlayNetworking.canSend(p,Protocol.Pulse.TYPE)) ServerPlayNetworking.send(p,msg);
        };
        Electromaster.nearby=(p,msg) -> {
            Electromaster.direct.accept(p,msg);
            for(ServerPlayer other:PlayerLookup.tracking(p)) if(other!=p) Electromaster.direct.accept(other,msg);
        };
        Electromaster.guard=new Electromaster.MoveGuard() {
            public boolean before(ServerPlayer p,BlockPos pos,BlockState state) {
                // The test adapter has no universal Fabric claim hook for remote placement.
                return p.serverLevel().getServer().isSingleplayer() &&
                    PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(p.level(),p,pos,state,null);
            }
            public boolean place(ServerPlayer p,BlockPos pos,BlockState state,Direction face) {
                return p.level().setBlock(pos,state,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
            }
        };
        ServerTickEvents.END_SERVER_TICK.register(server ->
            server.getPlayerList().getPlayers().forEach(Electromaster::tick));
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server) -> Electromaster.leave(handler.player));
    }
}

package dev.canalpa.academy;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

final class NeoClient {
    static java.util.function.Consumer<Protocol.Pulse> init(IEventBus bus) {
        bus.addListener((net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent e)->
            e.registerFluidType(new net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions(){
                @Override public int getTintColor(){return 0xff56e7e3;}
                @Override public net.minecraft.resources.ResourceLocation getStillTexture(){return Protocol.id("block/phase_still");}
                @Override public net.minecraft.resources.ResourceLocation getFlowingTexture(){return Protocol.id("block/phase_flow");}
            },Phase.type.get()));
        Academy.notice=FieldClient::receive;
        Academy.tree=FieldClient::receive;
        FieldClient.send=PacketDistributor::sendToServer;
        bus.addListener((RegisterKeyMappingsEvent e) -> FieldClient.keys().forEach(e::register));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> FieldClient.tick());
        NeoForge.EVENT_BUS.addListener((RenderHandEvent e) -> {
            var v=FieldClient.charges.get(FieldClient.me());
            if(e.getItemStack().is(DeveloperBlock.coin) && ((v!=null && v.msg().kind()==Protocol.FLIP) ||
                FieldClient.pulses.stream().anyMatch(f->f.msg().kind()==Protocol.BEAM && f.msg().owner()==FieldClient.me() && f.age(0)<10)))e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((RenderGuiEvent.Pre e) -> EMVision.render());
        NeoForge.EVENT_BUS.addListener((RenderGuiEvent.Post e) -> FieldClient.hud(e.getGuiGraphics()));
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent e) -> {
            if(e.getStage()==RenderLevelStageEvent.Stage.AFTER_PARTICLES){
                EMVision.capture(e.getProjectionMatrix(),e.getModelViewMatrix(),e.getCamera().getPosition(),e.getPartialTick().getGameTimeDeltaPartialTick(false));
                FieldRenderer.draw(e.getPoseStack(),e.getCamera(),e.getPartialTick().getGameTimeDeltaPartialTick(false));
            }
        });
        return FieldClient::receive;
    }
}

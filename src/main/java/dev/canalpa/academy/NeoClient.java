package dev.canalpa.academy;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

final class NeoClient {
    static java.util.function.Consumer<Protocol.Pulse> init(IEventBus bus) {
        FieldClient.send=PacketDistributor::sendToServer;
        bus.addListener((RegisterKeyMappingsEvent e) -> FieldClient.keys().forEach(e::register));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> FieldClient.tick());
        NeoForge.EVENT_BUS.addListener((RenderGuiEvent.Post e) -> FieldClient.hud(e.getGuiGraphics()));
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent e) -> {
            if(e.getStage()==RenderLevelStageEvent.Stage.AFTER_PARTICLES)
                FieldRenderer.draw(e.getPoseStack(),e.getCamera(),e.getPartialTick().getGameTimeDeltaPartialTick(false));
        });
        return FieldClient::receive;
    }
}

package dev.canalpa.academy;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.*;

public final class FabricClient implements ClientModInitializer {
    public void onInitializeClient() {
        FieldClient.keys().forEach(KeyBindingHelper::registerKeyBinding);
        FieldClient.send=packet -> {
            if(ClientPlayNetworking.canSend(Protocol.Action.TYPE)) ClientPlayNetworking.send(packet);
        };
        ClientPlayNetworking.registerGlobalReceiver(Protocol.Notice.TYPE,(data,ctx) -> FieldClient.receive(data));
        ClientPlayNetworking.registerGlobalReceiver(Protocol.Tree.TYPE,(data,ctx) -> FieldClient.receive(data));
        ClientPlayNetworking.registerGlobalReceiver(Protocol.Pulse.TYPE,(data,ctx) -> FieldClient.receive(data));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> FieldClient.tick());
        HudRenderCallback.EVENT.register((g,t) -> FieldClient.hud(g));
        WorldRenderEvents.AFTER_ENTITIES.register(ctx -> {
            if(ctx.matrixStack()!=null)
                FieldRenderer.draw(ctx.matrixStack(),ctx.camera(),ctx.tickCounter().getGameTimeDeltaPartialTick(false));
        });
    }
}

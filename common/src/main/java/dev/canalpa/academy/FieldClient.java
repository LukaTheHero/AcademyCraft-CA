package dev.canalpa.academy;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import static dev.canalpa.academy.Protocol.*;

final class FieldClient {
    static final Minecraft mc=Minecraft.getInstance();
    static Consumer<Action> send;
    static final KeyMapping arc=key("arc",GLFW.GLFW_KEY_G),magnet=key("magnet",GLFW.GLFW_KEY_V),
        rail=key("rail",GLFW.GLFW_KEY_B),guide=key("guide",GLFW.GLFW_KEY_J);
    static int cp=1000,heat,moves,lock,arcCD,moveCD,railCD;
    static boolean compact,reduced,active;
    static long tick;
    static ClientLevel world;
    static final Map<Integer,Visual> fields=new HashMap<>(),charges=new HashMap<>();
    static final List<Visual> pulses=new ArrayList<>();
    record Visual(Pulse msg,long start,int duration) {
        float age(float partial) { return tick-start+partial; }
        boolean expired() { return tick-start>=duration; }
    }
    private static boolean held;
    private static int owner=-1;
    static KeyMapping key(String name,int key) {
        return new KeyMapping("key.academycraft_ca."+name,key,"key.categories.academycraft_ca");
    }
    static List<KeyMapping> keys() { return List.of(arc,magnet,rail,guide); }
    static String label(KeyMapping key) { return key.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT); }
    static int rank() { return Flux.level(moves); }
    static int me() { return mc.player==null?-1:mc.player.getId(); }
    private static void checkWorld() {
        if(world!=mc.level || owner!=me()) {
            world=mc.level;
            owner=me();
            held=false; active=false; tick=0;
            pulses.clear(); fields.clear(); charges.clear();
        }
    }
    static void receive(Pulse p) {
        checkWorld();
        if(mc.level==null) return;
        switch(p.kind()) {
            case STATS -> {
                cp=(int)p.from().x; heat=(int)p.from().y; lock=(int)p.from().z;
                arcCD=(int)p.to().x; moveCD=(int)p.to().y; railCD=(int)p.to().z;
                moves=p.data(); active=true;
            }
            case LATCH -> fields.put(p.owner(),new Visual(p,tick,265));
            case CLEAR -> fields.remove(p.owner());
            case CHARGING -> charges.put(p.owner(),new Visual(p,tick,104));
            case STOP -> charges.remove(p.owner());
            default -> {
                if(pulses.size()>=64) pulses.remove(0);
                pulses.add(new Visual(p,tick,p.kind()==BEAM?19:p.kind()==MOVE?12:8));
            }
        }
    }
    static void tick() {
        checkWorld();
        if(mc.level==null || mc.player==null) return;
        if(!mc.isPaused()) tick++;
        fields.values().removeIf(Visual::expired);
        charges.values().removeIf(Visual::expired);
        pulses.removeIf(Visual::expired);
        if(!mc.player.isAlive() || mc.player.isSpectator()) {
            charges.remove(me()); fields.remove(me()); active=false; held=false;
            return;
        }
        if(mc.screen!=null || !mc.isWindowActive()) {
            if(held) send.accept(new Action(ABORT));
            held=false;
            return;
        }
        if(guide.consumeClick()) { mc.setScreen(new Terminal()); return; }
        if(!active) return;
        if(arc.consumeClick()) send.accept(new Action(ARC));
        if(magnet.consumeClick()) send.accept(new Action(mc.player.isShiftKeyDown()?CANCEL:MAGNET));
        boolean down=rail.isDown();
        if(down!=held) send.accept(new Action(down?CHARGE:FIRE));
        held=down;
    }
    static void hud(GuiGraphics g) {
        if(!active || mc.player==null || !mc.player.isAlive() || mc.options.hideGui || mc.screen!=null ||
            mc.getDebugOverlay().showDebugScreen() || mc.player.isSpectator()) return;
        Terminal.overlay(g);
    }
}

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
        rail=key("rail",GLFW.GLFW_KEY_B),guide=key("guide",GLFW.GLFW_KEY_J),aux=key("aux",GLFW.GLFW_KEY_H);
    static int cp=1000,heat,moves,lock,arcCD,moveCD,railCD;
    static Tree tree=empty();
    static Tree empty() {return new Tree(new Progress.Record().xp,1,0,-1,-1,0,false,20);}
    static int auxCD;
    static Skill equipped() { return Skill.ALL[tree.equipped()]; }
    static boolean knows(Skill k) {return tree.proficiency()[k.ordinal()]>=0;}
    static boolean compact,reduced,active;
    static long tick;
    static ClientLevel world;
    static final Map<Integer,Visual> fields=new HashMap<>(),charges=new HashMap<>();
    static final Map<Integer,Visual> labs=new HashMap<>(),storms=new HashMap<>();
    static final List<Visual> pulses=new ArrayList<>(),signals=new ArrayList<>();
    record Visual(Pulse msg,long start,int duration) {
        float age(float partial) { return tick-start+partial; }
        boolean expired() { return tick-start>=duration; }
    }
    private static boolean held;
    private static int owner=-1;
    static KeyMapping key(String name,int key) {
        return new KeyMapping("key.academycraft_ca."+name,key,"key.categories.academycraft_ca");
    }
    static List<KeyMapping> keys() { return List.of(arc,magnet,rail,guide,aux); }
    static String label(KeyMapping key) { return key.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT); }
    static int rank() { return Flux.level(moves); }
    static int me() { return mc.player==null?-1:mc.player.getId(); }
    private static void checkWorld() {
        if(world!=mc.level || owner!=me()) {
            world=mc.level;
            owner=me();
            held=false; active=false; tick=0;
            tree=empty(); Sight.message=""; auxCD=0; labs.clear(); storms.clear(); signals.clear();
            pulses.clear(); fields.clear(); charges.clear();
        }
    }
    static void receive(Notice n) {
        Sight.message=n.message(); Sight.until=tick+54;
    }
    static void receive(Tree t) {
        checkWorld();
        tree=t; auxCD=t.cooldown();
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
            case LINK -> mc.setScreen(new Terminal());
            case DISCONNECT -> { if(mc.screen instanceof Terminal) mc.setScreen(null); }
            case DEVELOP -> labs.put(p.owner(),new Visual(p,tick,p.data()));
            case FINISH -> {
                labs.remove(p.owner());
                if(p.data()>0) pulses.add(new Visual(p,tick,15));
            }
            case FLIP -> charges.put(p.owner(),new Visual(p,tick,Flux.CATCH+1));
            case DETECT -> { if(signals.size()<24) signals.add(new Visual(p,tick,100)); }
            case WARNING -> storms.put(p.owner(),new Visual(p,tick,40));
            case DISMISS -> storms.remove(p.owner());
            case CHARGING -> charges.put(p.owner(),new Visual(p,tick,104));
            case STOP -> charges.remove(p.owner());
            default -> {
                if(pulses.size()>=64) pulses.remove(0);
                pulses.add(new Visual(p,tick,switch(p.kind()) {
                    case BEAM,LIGHTNING,RADAR -> 19;
                    case ARC_FLASH,FORK -> 14;
                    case CONDUCT -> 23;
                    case SURGE,TEMPEST -> 30;
                    case MOVE,PULL -> 12;
                    default -> 8;
                }));
            }
        }
    }
    static void tick() {
        checkWorld();
        if(mc.level==null || mc.player==null) return;
        if(!mc.isPaused()) {
            tick++;
            if(auxCD>0) auxCD--;
        }
        signals.removeIf(Visual::expired);
        labs.values().removeIf(Visual::expired);
        storms.values().removeIf(Visual::expired);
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
        if(guide.consumeClick()) { send.accept(new Action(REFRESH)); mc.setScreen(new Terminal()); return; }
        if(!active) return;
        if(arc.consumeClick()) send.accept(new Action(ARC));
        if(magnet.consumeClick()) send.accept(new Action(mc.player.isShiftKeyDown()?CANCEL:MAGNET));
        if(aux.consumeClick()) send.accept(new Action(AUX));
        boolean down=rail.isDown(), tapped=rail.consumeClick();
        if(!held && (down || tapped)) send.accept(new Action(CHARGE));
        if(!down && (held || tapped)) send.accept(new Action(FIRE));
        held=down;
    }
    static void hud(GuiGraphics g) {
        if(!active || mc.player==null || !mc.player.isAlive() || mc.options.hideGui || mc.screen!=null ||
            mc.getDebugOverlay().showDebugScreen() || mc.player.isSpectator()) return;
        Terminal.overlay(g);
    }
}

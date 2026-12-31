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
        rail=key("rail",GLFW.GLFW_KEY_B),tune=key("tune",GLFW.GLFW_KEY_R),guide=key("guide",GLFW.GLFW_KEY_J);
    static final List<KeyMapping> skills=List.of(arc,key("current",GLFW.GLFW_KEY_H),key("pull",GLFW.GLFW_KEY_Z),
        magnet,key("scan",GLFW.GLFW_KEY_N),key("body",GLFW.GLFW_KEY_I),
        key("strike",GLFW.GLFW_KEY_Y),rail,key("storm",GLFW.GLFW_KEY_U));
    static int cp=1000,maxCP=1000,heat,lock,arcCD,moveCD,railCD;
    static int[] cooldowns=new int[Skill.ALL.length];
    static Tree tree=empty();
    static Tree empty() {return new Tree(0,0,new int[9],-1,-1,0,false,20,1,false,false,0,Tuning.defaults(),false);}
    static boolean knows(Skill k) {return k.node().has(tree.nodes());}
    static Skill last=Skill.ARC;
    static long repeatArc,repeatCurrent;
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
    static List<KeyMapping> keys() { return java.util.stream.Stream.concat(skills.stream(),java.util.stream.Stream.of(guide,tune)).toList(); }
    static String label(KeyMapping key) { return key.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT); }
    static String bind(Skill k) { return label(skills.get(k.ordinal())); }
    static final Map<Integer,List<Visual>> clusters=new HashMap<>();
    static int me() { return mc.player==null?-1:mc.player.getId(); }
    private static void checkWorld() {
        if(world!=mc.level || owner!=me()) {
            world=mc.level;
            owner=me();
            held=false; active=false; tick=repeatArc=repeatCurrent=0;
            tree=empty(); Sight.message=""; clusters.clear(); Arrays.fill(cooldowns,0); labs.clear(); storms.clear(); signals.clear();
            pulses.clear(); fields.clear(); charges.clear();
        }
    }
    static void receive(Notice n) {
        Sight.message=n.message(); Sight.until=tick+54;
    }
    static void receive(Tree t) {
        checkWorld();
        tree=t; cooldowns=t.cooldowns().clone();
    }
    static void receive(Pulse p) {
        checkWorld();
        if(mc.level==null) return;
        switch(p.kind()) {
            case STATS -> {
                cp=(int)p.from().x; heat=(int)p.from().y; lock=(int)p.from().z;
                arcCD=(int)p.to().x; moveCD=(int)p.to().y; railCD=(int)p.to().z;
                maxCP=p.data(); active=true;
            }
            case LATCH -> {
                var list=clusters.computeIfAbsent(p.owner(),key -> new ArrayList<>());
                if(p.to().x==0) list.clear();
                Visual v=new Visual(p,tick,90);
                if(list.size()<4) list.add(v);
                fields.put(p.owner(),v);
            }
            case CLEAR -> { fields.remove(p.owner());clusters.remove(p.owner()); }
            case LINK -> mc.setScreen(new Terminal());
            case DISCONNECT -> { if(mc.screen instanceof Terminal) mc.setScreen(null); }
            case DEVELOP -> labs.put(p.owner(),new Visual(p,tick,p.data()));
            case FINISH -> {
                labs.remove(p.owner());
                if(p.data()>0) pulses.add(new Visual(p,tick,15));
            }
            case FLIP -> charges.put(p.owner(),new Visual(p,tick,Flux.CATCH+1));
            case DETECT -> { if(signals.size()<24) signals.add(new Visual(p,tick,p.data())); }
            case WARNING -> storms.put(p.owner(),new Visual(p,tick,p.data()));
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
                    case AURA -> 7;
                    case MOLTEN,RIFT,VECTORIAL,WAVE -> 16;
                    case MOVE,PULL,LAND -> 12;
                    case FLIGHT -> 2;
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
            for(int i=0;i<cooldowns.length;i++) if(cooldowns[i]>0) cooldowns[i]--;
        }
        signals.removeIf(Visual::expired);
        labs.values().removeIf(Visual::expired);
        storms.values().removeIf(Visual::expired);
        fields.values().removeIf(Visual::expired);
        clusters.keySet().retainAll(fields.keySet());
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
        if(tune.consumeClick()){mc.setScreen(new Terminal(true));return;}
        if(tree.discipline()!=1) {
            for(Skill k:Skill.ALL) if(skills.get(k.ordinal()).consumeClick() && tree.discipline()>0)
                send.accept(new Action(CAST+k.ordinal()));
            return;
        }
        if(arc.consumeClick() || arc.isDown() && Node.SUSTAIN.has(tree.nodes()) && tick>=repeatArc){
            repeatArc=tick+12;send.accept(new Action(ARC));
        }
        if(skills.get(1).consumeClick() || skills.get(1).isDown() && tick>=repeatCurrent && knows(Skill.CURRENT) && cooldowns[1]==0){
            repeatCurrent=tick+12;send.accept(new Action(CAST+1));
        }
        if(magnet.consumeClick()) send.accept(new Action(mc.player.isShiftKeyDown()?CANCEL:MAGNET));
        for(Skill k:Skill.ALL) if(k!=Skill.CURRENT && k!=Skill.ARC && k!=Skill.MOVE && k!=Skill.RAIL &&
                skills.get(k.ordinal()).consumeClick()) send.accept(new Action(CAST+k.ordinal()));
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

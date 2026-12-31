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
    static final KeyMapping terminal=key("terminal",GLFW.GLFW_KEY_F8),arc=key("arc",GLFW.GLFW_KEY_G),magnet=key("magnet",GLFW.GLFW_KEY_V),
        rail=key("rail",GLFW.GLFW_KEY_B),tune=key("tune",GLFW.GLFW_KEY_R),guide=key("guide",GLFW.GLFW_KEY_J);
    static final List<KeyMapping> skills=List.of(arc,key("current",GLFW.GLFW_KEY_H),key("pull",GLFW.GLFW_KEY_Z),
        magnet,key("scan",GLFW.GLFW_KEY_N),key("body",GLFW.GLFW_KEY_I),
        key("strike",GLFW.GLFW_KEY_Y),rail,key("storm",GLFW.GLFW_KEY_U));
    static int cp=1000,maxCP=1000,heat,lock,arcCD,moveCD,railCD;
    static int[] cooldowns=new int[Skill.ALL.length];
    static Tree tree=empty();
    static Tree empty() {return new Tree(0,0,new int[9],-1,-1,0,false,20,1,false,false,0,Tuning.defaults(),false,0,0,0,0,false);}
    static boolean knows(Skill k) {return k.node().has(tree.nodes());}
    static Skill last=Skill.ARC;
    static int vision;
    static final boolean[] pressed=new boolean[12];
    static final long[] repeatAt=new long[9];
    static boolean developerKey(){return tree.infinite() || mc.player!=null && mc.player.isCreative();}
    static boolean edge(KeyMapping key,int slot){
        boolean clicked=false;
        while(key.consumeClick())clicked=true;
        boolean down=key.isDown(),start=!pressed[slot] && (down || clicked);
        pressed[slot]=down;
        return start;
    }
    static boolean compact=true,reduced,active;
    static long tick;
    static ClientLevel world;
    static final Map<Integer,Visual> fields=new HashMap<>(),charges=new HashMap<>();
    static final Map<Integer,Visual> labs=new HashMap<>(),storms=new HashMap<>();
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
    static List<KeyMapping> keys() { return java.util.stream.Stream.concat(skills.stream(),java.util.stream.Stream.of(guide,tune,terminal)).toList(); }
    static String label(KeyMapping key) { return key.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT); }
    static String bind(Skill k) { return label(skills.get(k.ordinal())); }
    static final Map<Integer,List<Visual>> clusters=new HashMap<>();
    static int me() { return mc.player==null?-1:mc.player.getId(); }
    private static void checkWorld() {
        if(world!=mc.level || owner!=me()) {
            world=mc.level;
            owner=me();
            held=false; active=false; tick=vision=0;Arrays.fill(pressed,false);Arrays.fill(repeatAt,0);
            tree=empty(); Sight.message=""; clusters.clear(); Arrays.fill(cooldowns,0); labs.clear(); storms.clear(); EMVision.reset();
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
            case VISION -> {vision=p.data();EMVision.reset();}
            case GAUGES -> {if(mc.screen instanceof AppsScreen app)app.update(p);}
            case APPS,INSPECT -> mc.setScreen(new AppsScreen(p));
            case LINK -> mc.setScreen(new Terminal());
            case DISCONNECT -> { if(mc.screen instanceof Terminal) mc.setScreen(null); }
            case DEVELOP -> labs.put(p.owner(),new Visual(p,tick,p.data()));
            case FINISH -> {
                labs.remove(p.owner());
                if(p.data()>0) pulses.add(new Visual(p,tick,15));
            }
            case FLIP -> charges.put(p.owner(),new Visual(p,tick,Flux.CATCH+1));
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
            tick++;if(vision>0)--vision;
            for(int i=0;i<cooldowns.length;i++) if(cooldowns[i]>0) cooldowns[i]--;
        }
        labs.values().removeIf(Visual::expired);
        storms.values().removeIf(Visual::expired);
        fields.values().removeIf(Visual::expired);
        clusters.keySet().retainAll(fields.keySet());
        charges.values().removeIf(Visual::expired);
        pulses.removeIf(Visual::expired);
        if(!mc.player.isAlive() || mc.player.isSpectator()) {
            charges.remove(me()); fields.remove(me()); active=false;vision=0; held=false;
            return;
        }
        boolean open=edge(guide,9),quick=edge(tune,10),apps=edge(terminal,11);
        boolean[] start=new boolean[9];
        for(int i=0;i<9;i++)start[i]=edge(skills.get(i),i);
        if(mc.screen!=null || !mc.isWindowActive()) {
            if(held) send.accept(new Action(ABORT));
            held=false;return;
        }
        if(apps){send.accept(new Action(TERMINAL));return;}
        if(open && developerKey()){send.accept(new Action(REFRESH));mc.setScreen(new Terminal());return;}
        if(!active || tree.discipline()==0)return;
        if(quick){mc.setScreen(new Terminal(true));return;}
        int id=tree.discipline();
        for(Skill k:Skill.ALL){
            int i=k.ordinal();
            boolean repeat=CastRules.held(id,k,tree.nodes()) && knows(k) && pressed[i] && tick>=repeatAt[i] && cooldowns[i]==0;
            if(!start[i] && !repeat)continue;
            repeatAt[i]=tick+Math.max(5,CastRules.ticks(id,k,tree.nodes()));
            if(id!=1){send.accept(new Action(CAST+i));continue;}
            switch(k){
                case ARC->send.accept(new Action(ARC));
                case MOVE->send.accept(new Action(mc.player.isShiftKeyDown()?CANCEL:MAGNET));
                case RAIL->{send.accept(new Action(CHARGE));held=true;}
                default->send.accept(new Action(CAST+i));
            }
        }
        if(held && !rail.isDown()){send.accept(new Action(FIRE));held=false;}
    }
    static void hud(GuiGraphics g) {
        if(!active || mc.player==null || !mc.player.isAlive() || mc.options.hideGui || mc.screen!=null ||
            mc.getDebugOverlay().showDebugScreen() || mc.player.isSpectator()) return;
        Terminal.overlay(g);
    }
}

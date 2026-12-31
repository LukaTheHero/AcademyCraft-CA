package dev.canalpa.academy;

import java.util.Objects;
import net.minecraft.client.gui.GuiGraphics;
import static dev.canalpa.academy.Optics.*;
import static dev.canalpa.academy.FieldClient.*;

final class Sight {
    static final Layer status=new Layer("status",354,161),aim=new Layer("sight",410,156),
        signal=new Layer("signal",40,40),note=new Layer("notice",660,52);
    static String message="";
    static long until;
    static void render(GuiGraphics g) {
        int w=mc.getWindow().getWidth(),h=mc.getWindow().getHeight();
        double scale=Terminal.pixelScale();
        int id=tree.discipline();
        int key=Objects.hash(cp,maxCP,heat,lock,compact,java.util.Arrays.hashCode(cooldowns),tree.nodes(),tree.infinite(),
            id,tree.nova(),tree.follow(),skills.stream().map(FieldClient::label).toList(),label(guide),label(tune));
        if(id>0)status.show(g,20*scale,16*scale,scale,key,o -> {
            int c=lock>0?HOT:ICE;
            int h0=compact?62:153;
            o.round(0,0,344,h0,15,0xb05bb8eb);
            o.round(1,1,342,h0-2,14,0xfa051629);
            o.glow(70,3,105,0x403691c5);
            o.line(ICE,1.5,17,1,195,1,202,5,243,5,249,1,300,1);
            o.text(""+cp,13,37,TITLE,33,c);
            o.text("CP   /   "+maxCP,14,52,MEDIUM,10,MUTED);
            o.text(Discipline.names[id].toUpperCase(java.util.Locale.ROOT),86,22,TITLE,17,WHITE);
            o.right(tree.infinite()?"INF":"LV 0"+Node.level(tree.nodes()),328,21,MEDIUM,11,ICE);
            for(int i=0;i<26;i++){
                int x=91+i*7;
                o.fill(i<26d*cp/maxCP?BLUE:0x33489ddc,x,29,x+5,29,x+3,34,x-2,34);
                o.fill(i<26d*heat/100?HOT:0x33489ddc,x,44,x+5,44,x+3,48,x-2,48);
            }
            o.right(100*cp/maxCP+"%",328,36,MEDIUM,11,WHITE);
            o.right(heat+"%",328,51,MEDIUM,11,heat>70?HOT:MUTED);
            if(compact)return;
            for(Skill skill:Skill.ALL){
                int i=skill.ordinal(),x=10+(i%3)*109,y=60+(i/3)*29;
                boolean ready=knows(skill) && cooldowns[i]==0;
                int color=ready?WHITE:knows(skill)?ICE:0xff658096;
                o.round(x,y,104,25,6,ready?0xb8143a59:0x90102338);
                o.icon(x+13,y+13,skill,ready?ICE:color,.43);
                String name=id==1?(skill==Skill.STRIKE && tree.nova()?"Wave":skill==Skill.STORM && tree.follow()?"Front":skill.shortName):
                    Discipline.shortName(id,skill);
                String line=bind(skill)+"  "+(cooldowns[i]>0?((cooldowns[i]+19)/20)+"s":name);
                o.text(line,x+25,y+17,MEDIUM,Math.min(12,880f/o.width(line,MEDIUM,12)),color);
            }
        });
        for(Visual point:signals) {
            var camera=mc.gameRenderer.getMainCamera();
            var v=point.msg().from().subtract(camera.getPosition()).toVector3f();
            v.rotate(new org.joml.Quaternionf(camera.rotation()).conjugate());
            if(v.z>=-.04f) continue;
            double f=h*.5/Math.tan(Math.toRadians(mc.options.fov().get()*.5));
            double x=w*.5-v.x*f/v.z,y=h*.5+v.y*f/v.z;
            if(x<0 || x>w || y<0 || y>h) continue;
            signal.show(g,x-20*scale,y-20*scale,scale,1,o -> {
                o.glow(20,20,19,0x990484fa);
                o.arc(20,20,10,0,360,1.8,ICE);
                o.arc(20,20,2,0,360,2,WHITE);
            });
        }
        Visual charge=charges.get(me()),job=labs.get(me());
        boolean flip=charge!=null && charge.msg().kind()==Protocol.FLIP;
        boolean ready=charge!=null && charge.age(0)>=(flip?Flux.WINDOW:Flux.CHARGE_TICKS);
        String text=charge!=null?(flip?ready?label(mc.options.keyUse)+"     FIRE":"TOSS":ready?"RELEASE":"CHARGING"):
            fields.containsKey(me())?clusters.getOrDefault(me(),java.util.List.of()).size()+" held    "+label(magnet)+"   Throw     "+label(mc.options.keyShift)+" + "+label(magnet)+"   Return":
            storms.containsKey(me())?"Thunderfall      "+bind(Skill.STORM)+"   Cancel":
            job!=null?"Developing     "+(int)(100*job.age(0)/job.duration())+"%":"";
        if(!text.isEmpty()) {
            double amount=charge==null?0:Math.min(1,charge.age(0)/(flip?Flux.CATCH:Flux.CHARGE_TICKS));
            aim.show(g,w*.5-205*scale,h*.5-78*scale,scale,Objects.hash(text,amount),o -> {
                int c=ready?WHITE:ICE;
                if(charge!=null) {
                    o.arc(205,78,36,0,360,5,0x99072134);
                    o.arc(205,78,36,0,360,1.6,LINE);
                    if(flip) o.arc(205,78,36,-101,-169,3,0x9c78faff);
                    o.arc(205,78,36,90,-360*amount,7,0x4842bfff);
                    o.arc(205,78,36,90,-360*amount,2.5,c);
                    double t=amount*Math.PI*2;
                    o.glow(205+36*Math.sin(t),78-36*Math.cos(t),9,0xdab0efff);
                }
                float size=Math.min(15,5550f/o.width(text,MEDIUM,15));
                double length=o.width(text,MEDIUM,size)+34;
                o.rect(205-length/2,123,length,30,0xd6051b33);
                o.rect(205-length/2,123,length,1.5,c);
                o.mid(text,205,144,MEDIUM,size,c);
            });
        }
        if(!message.isEmpty() && tick<until) note.show(g,w*.5-330*scale,h*.063,scale,message,o -> {
            float size=Math.min(12,7440f/o.width(message,MEDIUM,12));
            o.mid(message,330,25,MEDIUM,size,0xb3050e1b);
            o.mid(message,330,24,MEDIUM,size,0xecf4fcff);
        });
    }
}

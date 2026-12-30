package dev.canalpa.academy;

import java.util.Objects;
import net.minecraft.client.gui.GuiGraphics;
import static dev.canalpa.academy.Optics.*;
import static dev.canalpa.academy.FieldClient.*;

final class Sight {
    static final Layer status=new Layer("status",295,100),aim=new Layer("sight",410,156),
        signal=new Layer("signal",40,40),note=new Layer("notice",660,52);
    static String message="";
    static long until;
    static void render(GuiGraphics g) {
        int w=mc.getWindow().getWidth(),h=mc.getWindow().getHeight();
        double scale=Terminal.pixelScale();
        var k=equipped();
        int key=Objects.hash(cp,heat,lock,compact,arcCD,moveCD,railCD,auxCD,tree.equipped(),
            java.util.Arrays.hashCode(tree.proficiency()),tree.output());
        status.show(g,19*scale,18*scale,scale,key,o -> {
            int width=compact?166:280;
            int c=lock>0?HOT:ICE;
            o.wash(0,0,width,compact?23:92,0xd2021225,0x92092440);
            o.rule(0,1,width);
            int y=compact?8:38;
            for(int i=0;i<5;i++) {
                int len=(width-30)/5,xx=10+i*(len+2);
                o.rect(xx,y,len,4,LINE);
                o.rect(xx,y,len*Math.clamp((cp-i*200)/200d,0,1),4,c);
            }
            o.rect(10,y+8,width-22,2,0x8844627e);
            o.rect(10,y+8,(width-22)*heat/100d,2,HOT);
            if(compact) return;
            o.icon(19,21,Skill.ARC,c,.57);
            o.text(lock>0?"OVERLOAD":"LV 0"+Skill.level(tree.proficiency())+"   /   ARC "+tree.output()+"%",34,26,MEDIUM,14,c);
            o.right(cp+" CP",268,27,TITLE,19,WHITE);
            int[] cd={arcCD,moveCD,railCD,auxCD};
            Skill[] slot={Skill.ARC,Skill.MOVE,Skill.RAIL,k};
            for(int i=0;i<4;i++) {
                int x=10+i*51;
                Skill skill=slot[i];
                if(!knows(skill) && i==3) {o.text(label(guide)+"   Skill tree",x,76,MEDIUM,14,ICE);break;}
                int color=knows(skill)?ICE:0x7099b1bf;
                o.text(Terminal.keyFor(skill),x,76,MEDIUM,14,color);
                if(cd[i]>0) o.text(((cd[i]+19)/20)+"s",x+18,76,BODY,14,MUTED);
                else o.icon(x+27,70,skill,color,.62);
                if(i==3) o.text(skill.shortName,x+43,76,MEDIUM,13,WHITE);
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
        String text=charge!=null?(flip?ready?label(rail)+"     FIRE":"TOSS":ready?"RELEASE":"CHARGING"):
            fields.containsKey(me())?label(magnet)+"   Place       Shift + "+label(magnet)+"   Cancel":
            storms.containsKey(me())?"Thunderfall      "+label(aux)+"   Cancel":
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
                double length=o.width(text,MEDIUM,15)+34;
                o.rect(205-length/2,123,length,30,0xd6051b33);
                o.rect(205-length/2,123,length,1.5,c);
                o.mid(text,205,144,MEDIUM,15,c);
            });
        }
        if(!message.isEmpty() && tick<until) note.show(g,w*.5-330*scale,h*.5+104*scale,scale,message,o -> {
            double length=o.width(message,MEDIUM,16)+36;
            o.rect(330-length/2,5,length,38,0xc7082038);
            o.mid(message,330,30,MEDIUM,16,WHITE);
        });
    }
}

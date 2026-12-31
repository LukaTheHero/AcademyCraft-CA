package dev.canalpa.academy;

import java.util.Objects;
import net.minecraft.client.gui.GuiGraphics;
import static dev.canalpa.academy.Optics.*;
import static dev.canalpa.academy.FieldClient.*;

final class Sight {
    static final Layer status=new Layer("status",321,148),aim=new Layer("sight",410,156),
        signal=new Layer("signal",40,40),note=new Layer("notice",660,52);
    static String message="";
    static long until;
    static void render(GuiGraphics g) {
        int w=mc.getWindow().getWidth(),h=mc.getWindow().getHeight();
        double scale=Terminal.pixelScale();
        int key=Objects.hash(cp,maxCP,heat,lock,compact,java.util.Arrays.hashCode(cooldowns),tree.nodes(),tree.infinite(),
            tree.output(),tree.nova(),skills.stream().map(FieldClient::label).toList(),label(guide));
        status.show(g,19*scale,18*scale,scale,key,o -> {
            int width=compact?166:311;
            int c=lock>0?HOT:ICE;
            o.wash(0,0,width,compact?23:137,0xd2021225,0x92092440);
            o.rule(0,1,width);
            int y=compact?8:38;
            for(int i=0;i<5;i++) {
                int len=(width-30)/5,xx=10+i*(len+2);
                o.rect(xx,y,len,4,LINE);
                o.rect(xx,y,len*Math.clamp(cp*5d/maxCP-i,0,1),4,c);
            }
            o.rect(10,y+8,width-22,2,0x8844627e);
            o.rect(10,y+8,(width-22)*heat/100d,2,HOT);
            if(compact) return;
            o.icon(19,21,Skill.ARC,c,.57);
            o.text(lock>0?"OVERLOAD":"LV 0"+Node.level(tree.nodes())+"   /   ARC "+tree.output()+"%",34,26,MEDIUM,14,c);
            o.right(tree.infinite()?"INFINITE":cp+" CP",298,27,TITLE,19,WHITE);
            for(Skill skill:Skill.ALL) {
                int i=skill.ordinal(),x=10+i%3*100,row=68+26*(i/3);
                String label=bind(skill);
                int color=knows(skill)?ICE:0x8099b1bf;
                if(label.length()<=3) o.text(label,x,row+4,MEDIUM,Math.min(14,353f/o.width(label,MEDIUM,14)),color);
                else {
                    String keyName=label.replace("LEFT ","L ").replace("RIGHT ","R ").replace("BUTTON ","").replace("MOUSE ","M").replace("NUMPAD ","N");
                    int split=keyName.indexOf(' ');
                    if(split>0) {
                        o.text(keyName.substring(0,split),x,row-1,MEDIUM,9,color);
                        o.text(keyName.substring(split+1),x,row+8,MEDIUM,Math.min(9,231f/o.width(keyName.substring(split+1),MEDIUM,9)),color);
                    } else o.text(keyName,x,row+4,MEDIUM,Math.min(11,297f/o.width(keyName,MEDIUM,11)),color);
                }
                if(cooldowns[i]>0) o.text(((cooldowns[i]+19)/20)+"s",x+28,row+4,BODY,12,MUTED);
                else o.icon(x+37,row,skill,color,.55);
                o.text(skill==Skill.STRIKE && tree.nova()?"Wave":skill.shortName,x+51,row+4,MEDIUM,12,knows(skill)?WHITE:color);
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
        if(!message.isEmpty() && tick<until) note.show(g,w*.5-330*scale,h*.5+104*scale,scale,message,o -> {
            float size=Math.min(16,9900f/o.width(message,MEDIUM,16));
            double length=o.width(message,MEDIUM,size)+36;
            o.rect(330-length/2,5,length,38,0xc7082038);
            o.mid(message,330,30,MEDIUM,size,WHITE);
        });
    }
}

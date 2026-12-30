package dev.canalpa.academy;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import java.util.Random;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.*;
import org.joml.Matrix4f;
import static dev.canalpa.academy.FieldClient.*;
import static dev.canalpa.academy.Protocol.*;

/** World-space ribbons and annuli. Rebuild only live discharges, on the render thread. */
final class FieldRenderer {
    static final int BLUE=0x218dff, CYAN=0x4deaff, WHITE=0xeaffff, GOLD=0xff842e, MINT=0x58ffd9;
    static final double TAU=Math.PI*2;
    static final Vec3 UP=new Vec3(0,1,0);
    final Vec3 eye;
    final PoseStack stack;
    final MultiBufferSource.BufferSource batch;
    final float dt;
    final double time;
    VertexConsumer verts;
    final Matrix4f mat;

    static void draw(PoseStack pose, Camera camera,float partial) {
        if(world==null || world!=mc.level || (fields.isEmpty() && charges.isEmpty() && pulses.isEmpty() && labs.isEmpty() && storms.isEmpty())) return;
        try (var buf=new ByteBufferBuilder(32768)) {
            var batch=MultiBufferSource.immediate(buf);
            var draw=new FieldRenderer(camera.getPosition(),pose,batch,partial);
            for(Visual v:fields.values()) draw.preview(v);
            for(Visual v:charges.values()) if(v.msg().kind()==FLIP) draw.coin(v);
            batch.endBatch();
            draw.verts=batch.getBuffer(RenderType.lightning());
            for(Visual v:fields.values()) draw.field(v);
            for(Visual v:charges.values()) draw.charge(v);
            for(Visual v:labs.values()) draw.lab(v);
            for(Visual v:storms.values()) draw.omen(v);
            for(Visual v:pulses) draw.pulse(v);
            batch.endBatch();
        }
    }
    FieldRenderer(Vec3 eye,PoseStack pose,MultiBufferSource.BufferSource batch,float partial) {
        this.eye=eye; this.stack=pose; this.dt=partial; this.batch=batch;
        mat=pose.last().pose();
        time=tick+partial;
    }
    static Vec3 side(Vec3 d) {
        return (Math.abs(d.y)>.95 ? new Vec3(1,0,0) : UP).cross(d).normalize();
    }
    void vertex(Vec3 p,int color,int opacity) {
        verts.addVertex(mat,(float)(p.x-eye.x),(float)(p.y-eye.y),(float)(p.z-eye.z))
            .setColor((opacity<<24)|color);
    }
    void feather(Vec3 a,Vec3 b,Vec3 l,Vec3 r,int c,int alpha) {
        vertex(a,c,alpha);vertex(l,c,0);vertex(r,c,0);vertex(b,c,alpha);
        vertex(b,c,alpha);vertex(r,c,0);vertex(l,c,0);vertex(a,c,alpha);
    }
    void ribbon(Vec3 a,Vec3 b,double width,int color,double opacity) {
        int alpha=(int)Math.min(255,opacity*255);
        if(alpha<2 || width<=0) return;
        Vec3 cross=b.subtract(a).cross(eye.subtract(a)).normalize();
        Vec3 first=cross.scale(width*Math.min(1,eye.distanceTo(a)*.48));
        Vec3 last=cross.scale(width*Math.min(1,eye.distanceTo(b)*.48));
        feather(a,b,a.subtract(first),b.subtract(last),color,alpha);
        feather(a,b,a.add(first),b.add(last),color,alpha);
    }
    void glow(Vec3 a,Vec3 b,double size,int tint,double alpha) {
        ribbon(a,b,size*1.5,tint,alpha);
        ribbon(a,b,size*.62,WHITE,alpha);
        if(!reduced) ribbon(a,b,size*4.1,tint,alpha*.26);
    }
    void flare(Vec3 center,double size,int tint,double alpha) {
        Vec3 n=center.subtract(eye).normalize(), u=side(n), v=n.cross(u);
        for(int i=0;i<3;i++) {
            Vec3 d=radial(u,v,i*Math.PI/3,size*(i==0?2.4:1));
            for(int sign:new int[]{1,-1}) {
                Vec3 end=center.add(d.scale(sign));
                Vec3 cross=n.cross(d).normalize().scale(size*.14);
                vertex(center,WHITE,(int)(alpha*255));vertex(end,tint,0);
                vertex(end,tint,0);vertex(center.add(cross),tint,0);
                vertex(center,WHITE,(int)(alpha*255));vertex(center.add(cross),tint,0);
                vertex(end,tint,0);vertex(end,tint,0);
                ribbon(center,end,.008,tint,.64*alpha);
            }
        }
    }
    static Vec3 radial(Vec3 u,Vec3 v,double a,double r) {
        return u.scale(Math.cos(a)*r).add(v.scale(Math.sin(a)*r));
    }
    void ring(Vec3 center,Vec3 normal,double radius,double phase,double arc,double width,int c,double strength) {
        Vec3 u=side(normal), v=normal.cross(u);
        int count=Math.max(8,(int)((reduced?28:96)*arc/TAU));
        Vec3 n=radial(u,v,phase,1),a=center.add(n.scale(radius));
        Vec3 offset=n.scale(width);
        int alpha=Math.clamp(Math.round(255*strength),0,255);
        boolean edgeOn=Math.abs(normal.dot(eye.subtract(center).normalize()))<.29;
        for(int i=1;i<=count;i++) {
            Vec3 next=radial(u,v,phase+i*arc/count,1);
            Vec3 b=center.add(next.scale(radius)),other=next.scale(width);
            feather(a,b,a.add(offset),b.add(other),c,alpha);
            feather(a,b,a.subtract(offset),b.subtract(other),c,alpha);
            if(edgeOn)
                feather(a,b,a.add(normal.scale(width)),b.add(normal.scale(width)),c,alpha);
            a=b;offset=other;
        }
    }
    void spark(Vec3 a,Vec3 b,int seed,double scale,int tint,double power) {
        Vec3 axis=b.subtract(a).normalize(), u=side(axis), v=u.cross(axis);
        int count=(int)Math.min(reduced?12:36,5+a.distanceTo(b)*2);
        Random rnd=new Random(seed);
        Vec3 prior=a;
        for(int j=1;j<=count;j++) {
            double t=j/(double)count;
            Vec3 next=a.lerp(b,t).add(radial(u,v,rnd.nextDouble()*TAU,Math.sin(Math.PI*t)*scale*rnd.nextDouble()));
            glow(prior,next,.026*power+.006,tint,power);
            if(!reduced && j%4==2) {
                Vec3 branch=next.add(radial(u,v,rnd.nextDouble()*TAU,scale*.9)).add(axis.scale(.18));
                ribbon(next,branch,.013,tint,.8*power);
                ribbon(branch,branch.add(axis.scale(.22)).add(u.scale(.08)),.007,WHITE,.66*power);
            }
            prior=next;
        }
    }
    Vec3 hand(int owner,Vec3 fallback) {
        var e=world.getEntity(owner);
        if(e==null) return fallback;
        Vec3 forward=e.getViewVector(dt);
        double dir=e instanceof net.minecraft.world.entity.LivingEntity le &&
            le.getMainArm()==net.minecraft.world.entity.HumanoidArm.LEFT?-1:1;
        Vec3 right=side(forward).scale(-dir);
        Vec3 up=forward.cross(side(forward));
        if(owner==me() && mc.options.getCameraType().isFirstPerson())
            return eye.add(forward.scale(.67)).add(right.scale(.417)).subtract(up.scale(.263));
        return e.getEyePosition(dt).add(forward.scale(.56)).add(right.scale(.31)).add(0,-.35,0);
    }
    Vec3 projection(Visual field) {
        var e=world.getEntity(field.msg().owner());
        if(e==null) return null;
        Vec3 look=e.getViewVector(dt);
        return e.getEyePosition(dt).add(look.scale(2.25)).add(side(look).scale(.75))
            .add(0,-.12+Math.sin(time*.16)*.07,0);
    }
    void preview(Visual field) {
        Vec3 at=projection(field);
        if(at==null || at.distanceToSqr(eye)>64*64) return;
        stack.pushPose();
        Vec3 local=at.subtract(eye);
        stack.translate(local.x,local.y,local.z);
        stack.mulPose(Axis.YP.rotation((float)(time*.035)));
        stack.mulPose(Axis.XP.rotation(.28f));
        float size=(float)Math.min(.38,field.age(dt)*.055);
        stack.scale(size,size,size); stack.translate(-.5,-.5,-.5);
        mc.getBlockRenderer().renderSingleBlock(Block.stateById(field.msg().data()),stack,batch,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
    void cage(Vec3 center,int c,double opacity) {
        Vec3[] axis={new Vec3(1,0,0),UP,new Vec3(0,0,1)};
        for(int bits=0;bits<8;bits++) {
            Vec3 corner=center;
            for(int k=0;k<3;k++) corner=corner.add(axis[k].scale((bits>>k&1)==0?-.512:.512));
            for(int k=0;k<3;k++) ribbon(corner,corner.add(axis[k].scale((bits>>k&1)==0?.24:-.24)),.012,c,opacity);
        }
    }
    void field(Visual field) {
        Vec3 at=projection(field);
        if(at==null || at.distanceToSqr(eye)>64*64) return;
        Pulse p=field.msg();
        cage(p.from(),MINT,.95);
        ring(at,UP,.43,time*.1,5.1,.016,MINT,.9);
        ring(at,new Vec3(.4,.3,.85).normalize(),.38,-time*.12,4.9,.009,CYAN,.8);
        spark(hand(p.owner(),at),at,(int)tick/3,.12,BLUE,.62);
        if(p.owner()==me() && mc.player.pick(12,dt,false) instanceof BlockHitResult hit && hit.getType()==HitResult.Type.BLOCK) {
            var pos=hit.getBlockPos().relative(hit.getDirection());
            Vec3 end=pos.getCenter();
            int tint=world.getBlockState(pos).isAir()?MINT:0xff5333;
            cage(end,tint,.85);
            Vec3 prev=at;
            for(int i=1;i<=24;i++) {
                double t=i/24.0;
                Vec3 next=at.lerp(end,t).add(0,Math.sin(t*Math.PI)*.65,0);
                if((i+24-(int)(time*.56)%3)%3!=0) ribbon(prev,next,.01,tint,.68);
                prev=next;
            }
        }
    }
    Vec3 toss(Visual v,double t) {
        var e=world.getEntity(v.msg().owner());
        if(e==null) return v.msg().from();
        Vec3 d=e.getViewVector(dt),left=side(d);
        double dir=e instanceof net.minecraft.world.entity.LivingEntity le &&
            le.getMainArm()==net.minecraft.world.entity.HumanoidArm.LEFT?-1:1;
        double h=4*t*(1-t);
        if(e==mc.player && mc.options.getCameraType().isFirstPerson())
            return eye.add(d.scale(.76)).add(left.scale(dir*(-.31+.18*h))).add(d.cross(left).scale(-.24+.46*h));
        return e.getEyePosition(dt).add(d.scale(.67)).add(left.scale(-dir*.29)).add(0,-.37+h*1.03,0);
    }
    void coin(Visual v) {
        double f=v.age(dt)/Flux.CATCH;
        Vec3 pos=toss(v,f).subtract(eye);
        if(pos.lengthSqr()>4096) return;
        stack.pushPose();
        stack.translate(pos.x,pos.y,pos.z);
        stack.mulPose(mc.gameRenderer.getMainCamera().rotation());
        stack.mulPose(Axis.ZP.rotation((float)(.32*Math.sin(f*TAU))));
        stack.mulPose(Axis.XP.rotation((float)(TAU*(4*f+.035))));
        float size=pos.lengthSqr()<1?.124f:.24f;
        stack.scale(size,size,size);
        mc.getItemRenderer().renderStatic(DeveloperBlock.coin.getDefaultInstance(),
            net.minecraft.world.item.ItemDisplayContext.FIXED,LightTexture.FULL_BRIGHT,
            OverlayTexture.NO_OVERLAY,stack,batch,world,0);
        stack.popPose();
    }
    void coinTrail(Visual v) {
        double f=v.age(dt)/Flux.CATCH;
        Vec3 a=toss(v,f),prev=a;
        for(int i=1;i<=12;i++) {
            Vec3 next=toss(v,Math.max(0,f-i*.009));
            ribbon(prev,next,.009,GOLD,.68-i*.05);
            prev=next;
        }
        Vec3 d=a.subtract(eye).normalize();
        ring(a,d,.078+.008*Math.sin(time*.4),time*.28,4.5,.0035,f>.51?CYAN:GOLD,.94);
        if(!reduced) {
            flare(a.add(side(d).scale(.043)),.025,GOLD,.93);
            if(f>.51) spark(hand(v.msg().owner(),a),a,(int)tick/2,.057,CYAN,.32);
        }
    }
    void lab(Visual v) {
        Vec3 a=v.msg().from().add(0,.55,0);
        double progress=v.age(dt)/v.duration();
        double scale=Math.max(.01,Math.min(1,Math.min(progress,1-progress)*10));
        Vec3 c=a.add(0,.74+.07*Math.sin(time*.18),0);
        for(int i=0;i<3;i++) {
            double t=time*.075+TAU*i/3;
            Vec3 n=new Vec3(Math.cos(t),.52,Math.sin(t)).normalize();
            ring(c,n,.4*scale,t,5.5,.018,i==0?GOLD:CYAN,.94);
            ring(a,UP,.49,t,1.57,.016,MINT,.85);
        }
        glow(a,c,.025*scale,BLUE,.95);
        flare(c,.155*scale,MINT,.95);
        ring(a.add(0,(time*.027%1)*1.32,0),UP,.33,0,TAU,.016,CYAN,.55*scale);
        if(!reduced) for(int i=0;i<17;i++) {
            double f=(time*.016+.17*i)%1;
            Vec3 p=a.add(Math.cos(i*31)*.46,f*1.46,Math.sin(i*31)*.46);
            ribbon(p,p.add(0,.07,0),.009,i%4==0?GOLD:CYAN,Math.sin(f*Math.PI));
        }
    }
    void omen(Visual v) {
        Vec3 a=v.msg().from();
        double f=v.age(dt)/v.duration();
        ring(a,UP,7,time*.14,TAU,.065,BLUE,.82);
        ring(a,UP,7*(1-f),-time*.06,TAU,.057,CYAN,.9);
        for(int i=0;i<6;i++) {
            double t=i*TAU/6+time*.05;
            Vec3 x=a.add(Math.cos(t)*5,0,Math.sin(t)*5);
            ribbon(x,x.add(0,1+f*5,0),.036,CYAN,.8);
            ring(a.add(0,2*f,0),UP,6,t,.65,.043,GOLD,.85);
        }
    }
    // Recursively displace a channel, keeping its large bends fixed across return strokes.
    void channel(Vec3 a,Vec3 b,int seed,int depth,double jitter,double size,double gain,
                 double advance,int branches,double phase) {
        Vec3 axis=b.subtract(a).normalize(),u=side(axis),v=axis.cross(u);
        int n=1<<depth;
        Vec3[] path=new Vec3[n+1];
        path[0]=a; path[n]=b;
        Random random=new Random(seed);
        for(int step=n;step>1;step>>=1) {
            for(int i=step/2;i<n;i+=step) {
                double angle=random.nextDouble()*TAU;
                double sway=step<=8?.54*Math.sin(phase+i*3.15):.055*Math.sin(phase+i);
                path[i]=path[i-step/2].lerp(path[i+step/2],.5)
                    .add(radial(u,v,angle+sway,jitter*(.36+.64*random.nextDouble())));
            }
            jitter*=.58;
        }
        int end=Math.min(n,(int)Math.ceil(n*advance));
        double len=a.distanceTo(b);
        for(int i=1;i<=end;i++) {
            double f=i/(double)n;
            Vec3 l=path[i-1],r=path[i];
            double w=size*(1-.55*f)*(.84+.32*random.nextDouble());
            if(!reduced) ribbon(l,r,w*6,0x4636ff,.13*gain);
            ribbon(l,r,w*3.6,BLUE,.65*gain);
            ribbon(l,r,w*1.6,0x81f5ff,gain);
            ribbon(l,r,w*.75,WHITE,gain);
            if(branches>0 && i<end-1 && i>1 && eye.distanceToSqr(r)>4 && random.nextDouble()<(branches==2?10d:3d)/n) {
                double reach=Math.min(branches==2?3.1:1.1,len*.35)*(.25+random.nextDouble());
                Vec3 tip=r.add(radial(u,v,random.nextDouble()*TAU,reach*.7)).add(axis.scale(reach*.73));
                channel(r,tip,random.nextInt(),branches==2?4:3,reach*.19,w*.6,gain*.76,
                    Math.min(1,(advance-f)*5),branches-1,phase);
            }
        }
    }
    void discharge(Visual pulse,Vec3 a,Vec3 b,int seed,double age,double life) {
        Pulse p=pulse.msg();
        double power=p.data()/100.0;
        boolean main=p.kind()==ARC_FLASH;
        double stroke=age<2?1:age<4?.45:age<6?1:age<8?.5:.83;
        double energy=Math.min(1,life*1.9)*stroke;
        double size=(.019+.031*power)*(main?1:.78);
        double reach=Math.min(1,(age+.5)/1.65);
        double bend=Math.min(.95,a.distanceTo(b)*.08)*(.44+power);
        channel(a,b,seed,reduced?5:7,bend,size,energy,reach,reduced?0:main?2:1,age*.58);
        if(!reduced && main && age>2 && age<10)
            channel(a,b,seed+37,6,bend*.74,size*.58,.65*life,1,1,age*.75);
        if(main) flare(a,.053+.04*power,CYAN,energy);
        if(reach>=1) {
            flare(b,.5+power*.8,CYAN,energy);
            if(!reduced) {
                Random rnd=new Random(seed);
                for(int i=0;i<12+power*30;i++) {
                    Vec3 d=new Vec3(rnd.nextDouble()-.5,rnd.nextDouble()-.22,rnd.nextDouble()-.5)
                        .scale((.12+power*.42)*rnd.nextDouble());
                    Vec3 pos=b.add(d.scale(age)).add(0,-age*age*.009,0);
                    ribbon(pos,pos.add(d.scale(1.5)),.017,i%5==0?GOLD:CYAN,life);
                }
            }
        }
    }
    void event(Pulse p,Vec3 a,Vec3 b,int seed,double age,double life) {
        switch(p.kind()) {
            case LIGHTNING,TEMPEST -> {
                boolean storm=p.kind()==TEMPEST;
                double r=p.data();
                for(int i=0;i<(reduced?1:storm?5:2);i++) {
                    double x=Math.cos(4*i)*r,z=Math.sin(4*i)*r;
                    Vec3 end=i==0?b:b.add(x*.65,0,z*.65);
                    Vec3 start=i==0?a:a.add(x,0,z);
                    channel(start,end,seed+i,6,2.1,i==0?.25:.097,life,1,reduced?0:1,age*.67);
                    flare(end,1.35,CYAN,life);
                }
                ring(b.add(0,.1,0),UP,r*(1-life),age*.1,TAU,.14,CYAN,life);
                ring(b.add(0,.18,0),UP,r*(1-life)*1.3,age*.1,TAU,.048,0xb782ff,life);
            }
            case CONDUCT,RADAR -> {
                boolean wet=p.kind()==CONDUCT;
                double radius=(wet?20:10)*(1-life*life);
                Vec3 o=a.add(0,.08,0);
                ring(o,UP,radius,0,TAU,.07,wet?BLUE:MINT,life);
                if(wet) for(int i=0;i<(reduced?3:10);i++) {
                    double t=i*2.4;
                    channel(o,o.add(Math.cos(t)*radius,0,Math.sin(t)*radius),seed+i,5,.52,.067,life,1,0,age*.4);
                }
            }
            case SURGE,FINISH -> {
                for(int i=0;i<4;i++)
                    ring(a.add(0,(1-life)*2+.14*i,0),UP,.75*life,age*.28+i,4.3,.032,i==0?GOLD:MINT,life);
                flare(a,.42,MINT,life);
            }
        }
    }
    void charge(Visual charge) {
        if(charge.msg().kind()==FLIP) { coinTrail(charge); return; }
        var p=charge.msg();
        var e=world.getEntity(p.owner());
        if(e==null) return;
        Vec3 d=e.getViewVector(dt), a=hand(p.owner(),p.from()), u=side(d);
        double f=Math.min(1,charge.age(dt)/Flux.CHARGE_TICKS);
        for(int i=0;i<(reduced?1:3);i++) {
            Vec3 b=a.add(d.scale(.12*i));
            ring(b,d,.09+.06*i+(.1*(1-f)),time*(i%2==0?.22:-.2),4.4,.005,i==0?CYAN:GOLD,.96);
            Vec3 tip=b.add(radial(u,d.cross(u),time*.48+2.1*i,.13+.12*f));
            spark(tip,b,(int)tick/2+i,.049,i==0?CYAN:GOLD,.52);
        }
    }
    void pulse(Visual pulse) {
        Pulse p=pulse.msg();
        double age=pulse.age(dt),life=1-age/pulse.duration();
        if(life<=0) return;
        Vec3 a=p.from(), b=p.to();
        boolean caster=p.kind()==ARC_FLASH || p.kind()==BEAM || p.kind()==PULL || (p.kind()==BOLT && p.data()==0);
        if(caster && p.owner()==me() && mc.options.getCameraType().isFirstPerson()) a=hand(p.owner(),a);
        Vec3 axis=b.subtract(a).normalize();
        if(axis.lengthSqr()<.5) return;
        int seed=p.owner()*31+(int)pulse.start()*15391+b.hashCode();
        if(p.kind()==ARC_FLASH || p.kind()==FORK) { discharge(pulse,a,b,seed,age,life); return; }
        if(p.kind()!=BEAM && p.kind()!=MOVE && p.kind()!=BOLT && p.kind()!=PULL) {
            event(p,a,b,seed,age,life); return;
        }
        boolean beam=p.kind()==BEAM;
        if(beam) {
            if(p.data()==1) {
                channel(a,b,seed,6,.34,.055,.78*life,1,1,age*.6);
                ring(a.lerp(b,.06),axis,.17+age*.1,-time*.16,TAU,.045,CYAN,life);
            }
            Vec3 neck=a.lerp(b,Math.min(.5,1.5/Math.max(1,a.distanceTo(b))));
            glow(a,neck,.083*life,GOLD,Math.min(1,life*2));
            glow(neck,b,.083*life,GOLD,Math.min(1,life*2));
            Vec3 u=side(axis),v=axis.cross(u),prev=a;
            int n=(int)Math.min(160,b.distanceTo(a)*7+12);
            for(int i=1;i<=n && !reduced;i++) {
                double t=i/(double)n;
                Vec3 next=a.lerp(b,t).add(radial(u,v,t*b.distanceTo(a)*2.6-age*.36,.22*Math.sin(t*Math.PI)*life));
                ribbon(prev,next,.018,GOLD,.9*life);
                prev=next;
            }
            if(life>.5) spark(a,b,seed+(int)age,.38,CYAN,(life-.5)*1.45);
            if(!reduced) for(int j=1;j<5;j++)
                ring(a.lerp(b,j*.18),axis,.17+age*.048,j+age*.1,5,.022,GOLD,life*life);
        } else if(p.kind()==BOLT || p.kind()==PULL) {
            spark(a,b,seed+(int)age/2,.52,BLUE,life);
            if(!reduced) spark(a,b,seed+79+(int)age,.34,CYAN,.62*life);
        } else {
            ring(a,UP,.7*life,age*.2,TAU,.025,MINT,life);
            spark(a,b,seed+(int)age/2,.28,MINT,life*.65);
        }
        int c=beam?GOLD:p.kind()==MOVE?MINT:CYAN;
        if(!reduced) {
            flare(b,beam?1.2:.6,c,life);
            if(p.data()==0) flare(a,beam?.102:.065,c,life);
        }
        ring(b,axis,.08+age*(beam?.12:.07),0,TAU,.018,c,life*life);
        Random rnd=new Random(seed);
        for(int i=0;i<(reduced?5:beam?42:18);i++) {
            Vec3 v=new Vec3(rnd.nextDouble()-.5,rnd.nextDouble()-.36,rnd.nextDouble()-.5)
                .normalize().scale((beam?.33:.19)*(.25+rnd.nextDouble()));
            Vec3 t=b.add(v.scale(age)).add(0,-age*age*.007,0);
            ribbon(t,t.add(v.scale(1.3)),.014*life,c,life);
        }
    }
}

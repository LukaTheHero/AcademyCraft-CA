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
        if(world==null || world!=mc.level || (fields.isEmpty() && charges.isEmpty() && pulses.isEmpty())) return;
        try (var buf=new ByteBufferBuilder(32768)) {
            var batch=MultiBufferSource.immediate(buf);
            var draw=new FieldRenderer(camera.getPosition(),pose,batch,partial);
            for(Visual v:fields.values()) draw.preview(v);
            batch.endBatch();
            draw.verts=batch.getBuffer(RenderType.lightning());
            for(Visual v:fields.values()) draw.field(v);
            for(Visual v:charges.values()) draw.charge(v);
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
        int count=Math.max(6,(int)((reduced?20:40)*arc/TAU));
        Vec3 a=center.add(radial(u,v,phase,radius));
        for(int i=1;i<=count;i++) {
            Vec3 b=center.add(radial(u,v,phase+i*arc/count,radius));
            ribbon(a,b,width,c,strength);
            a=b;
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
    void charge(Visual charge) {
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
        if(p.kind()!=MOVE && p.data()==0 && p.owner()==me() && mc.options.getCameraType().isFirstPerson())
            a=hand(p.owner(),a);
        Vec3 axis=b.subtract(a).normalize();
        if(axis.lengthSqr()<.5) return;
        int seed=p.owner()*31+(int)pulse.start();
        boolean beam=p.kind()==BEAM;
        if(beam) {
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
        } else if(p.kind()==BOLT) {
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

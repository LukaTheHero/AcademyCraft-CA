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
            for(var list:clusters.values()) for(var v:list) draw.block(v,false);
            for(Visual v:pulses) if(v.msg().kind()==FLIGHT && v.age(partial)<1) draw.block(v,true);
            for(Visual v:charges.values()) if(v.msg().kind()==FLIP) draw.coin(v);
            batch.endBatch();
            draw.verts=batch.getBuffer(RenderType.lightning());
            for(var list:clusters.values()) for(var v:list) draw.field(v);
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
    static Vec3 projection(Visual field,float partial) {
        var e=world.getEntity(field.msg().owner());
        if(e==null) return null;
        Vec3 look=e.getViewVector(partial),left=side(look),up=look.cross(left);
        int i=(int)field.msg().to().x,n=(int)field.msg().to().y;
        double t=tick+partial;
        double span=(n==1?.77:(i%2==0?1:-1)*(i>=2?1.28:.78));
        double lift=(i>=2?.43:-.28)+.06*Math.sin(t*.105+i*2.45);
        double depth=2.24+(i>=2?.42:0);
        if(charges.containsKey(e.getId())) {
            double f=Math.min(1,charges.get(e.getId()).age(partial)/Flux.CHARGE_TICKS);
            span*=1-.57*f;lift*=1-.4*f;depth+=f*(i*.72+.36);
        }
        return e.getEyePosition(partial).add(look.scale(depth)).add(left.scale(span)).add(up.scale(lift));
    }
    void block(Visual v,boolean flying) {
        Vec3 at=flying?v.msg().from().lerp(v.msg().to(),Math.min(1,v.age(dt))):projection(v,dt);
        if(at==null || at.distanceToSqr(eye)>100*100) return;
        stack.pushPose();
        Vec3 local=at.subtract(eye);
        stack.translate(local.x,local.y,local.z);
        double phase=v.msg().to().x*1.3;
        stack.mulPose(Axis.YP.rotation((float)(phase+time*(flying?.26:.019))));
        stack.mulPose(Axis.XP.rotation((float)(flying?time*.28:.12*Math.sin(time*.12+phase))));
        float scale=flying?.82f:v.msg().to().y==1?.64f:.5f;
        stack.scale(scale,scale,scale);stack.translate(-.5,-.5,-.5);
        mc.getBlockRenderer().renderSingleBlock(Block.stateById(v.msg().data()),stack,batch,
            LightTexture.pack(11,11),OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
    void field(Visual v) {
        Vec3 at=projection(v,dt);
        if(at==null || at.distanceToSqr(eye)>80*80) return;
        boolean powering=charges.containsKey(v.msg().owner());
        int seed=31*(int)(tick/2)+v.msg().owner()+(int)v.msg().to().x*813;
        Random rng=new Random(seed);
        double r=v.msg().to().y==1?.4:.32;
        for(int i=0;i<(reduced?2:powering?10:5);i++) {
            Vec3 outward=new Vec3(rng.nextGaussian(),rng.nextGaussian(),rng.nextGaussian()).normalize();
            Vec3 a=at.add(outward.scale(r));
            Vec3 b=at.add(outward.scale(r*(powering?2.2:1.38)))
                .add((rng.nextDouble()-.5)*.55,(rng.nextDouble()-.5)*.71,(rng.nextDouble()-.5)*.6);
            channel(a,b,seed+i,4,powering?.14:.085,powering?.025:.014,.86,1,0,time*.31);
        }
        if(!reduced && v.msg().to().x>=2) {
            var group=clusters.get(v.msg().owner());
            if(group!=null && group.size()>1) {
                Vec3 other=projection(group.get((int)v.msg().to().x-2),dt);
                if(other!=null) channel(at,other,seed+53,5,.18,.019,.75,1,1,time*.37);
            }
        }
        if(!reduced && (v.msg().to().x==0 || powering))
            channel(hand(v.msg().owner(),at),at,seed+9,5,.23,.022,powering?.95:.62,1,1,time*.26);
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
        float size=pos.lengthSqr()<1?.137f:.251f;
        stack.scale(size,size,size);
        mc.getItemRenderer().renderStatic(DeveloperBlock.coin.getDefaultInstance(),
            net.minecraft.world.item.ItemDisplayContext.FIXED,LightTexture.FULL_BRIGHT,
            OverlayTexture.NO_OVERLAY,stack,batch,world,0);
        stack.popPose();
    }
    void coinTrail(Visual v) {
        double f=Math.clamp(v.age(dt)/Flux.CATCH,0,1),intensity=Math.min(1,f*1.32);
        Vec3 center=toss(v,f),normal=center.subtract(eye).normalize(),u=side(normal),w=normal.cross(u);
        Vec3 hand=hand(v.msg().owner(),center);
        int seed=(int)(tick/2)*385+v.msg().owner();
        Random rng=new Random(seed);
        double scale=v.msg().owner()==me() && mc.options.getCameraType().isFirstPerson()?1:2;
        if(f>.09) channel(hand,center,seed,5,.058*scale,.009*scale,.22+.76*intensity,1,reduced?0:1,time*.39);
        for(int i=0;i<(reduced?2:2+intensity*10);i++) {
            double angle=TAU*rng.nextDouble();
            Vec3 a=center.add(radial(u,w,angle,.056*scale));
            Vec3 b=center.add(radial(u,w,angle+rng.nextDouble()-.5,(.09+intensity*rng.nextDouble()*.27)*scale));
            channel(a,b,seed+i+1,4,.016*scale*(1+intensity),(.004+.006*intensity)*scale,
                .48+.52*intensity,1,0,time*.6);
            if(i%3==0) flare(a,.014*scale,GOLD,.68);
        }
        if(f>.36 && !reduced) {
            Vec3 shoulder=hand.add(u.scale(.17)).add(w.scale(-.22));
            channel(shoulder,center,seed-53,6,.115*scale,.013*scale,intensity,1,1,time*.43);
        }
    }
    void lab(Visual v) {
        Vec3 axis=v.msg().to(),across=axis.cross(UP);
        Vec3 mid=v.msg().from().add(axis.scale(.98)).add(0,.44,0);
        double f=v.age(dt)/v.duration(),amplitude=Math.min(1,Math.min(f,1-f)*9);
        Vec3 cursor=mid.add(axis.scale(.85*Math.sin(f*TAU*2.0)));
        Vec3 prev=null;
        for(int i=0;i<=30;i++) {
            double angle=i*Math.PI/30;
            Vec3 current=cursor.add(radial(across,UP,angle,.71)).add(0,.1,0);
            if(i>0) {
                glow(prev,current,.018,CYAN,amplitude);
                if(!reduced) {
                    Vec3 tail=current.subtract(axis.scale(.19));
                    ribbon(current,tail,.019,BLUE,.48*amplitude);
                }
            }
            prev=current;
        }
        for(int dir:new int[]{-1,1}) {
            Vec3 a=mid.add(across.scale(dir*.54)).add(0,.03,0);
            glow(a.subtract(axis.scale(.92)),a.add(axis.scale(.92)),.013,CYAN,.77*amplitude);
            flare(cursor.add(across.scale(dir*.58)).add(0,.15,0),.095,MINT,amplitude);
        }
    }
    void omen(Visual v) {
        Vec3 a=v.msg().from();
        double f=v.age(dt)/v.duration();
        if(v.msg().to().y>0 && world.getEntity(v.msg().owner()) instanceof net.minecraft.world.entity.LivingEntity entity)
            a=entity.getPosition(dt).add(0,.6,0);
        double radius=Math.max(2,v.msg().to().x);
        ring(a,UP,radius,time*.14,TAU,.047,BLUE,.64);
        for(int i=0;i<9;i++){
            double t=i*TAU/9+time*.027;
            Vec3 tip=a.add(Math.cos(t)*radius,0,Math.sin(t)*radius);
            ring(a,UP,radius*(1-f*.85),t,.56,.04,CYAN,.87);
            channel(tip,tip.add(-Math.cos(t)*.65,.4+f*3,-Math.sin(t)*.65),i+31*(int)(time/3),4,.39,.033,.8,1,0,f);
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
            if(!reduced) ribbon(l,r,w*6,0x143ffa,.13*gain);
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
            case WAVE -> {
                double r=p.data()*(1-life*life),power=Math.min(1,life*2.1);
                Vec3 center=a.add(0,.76,0);
                ring(center,UP,r,0,TAU,.29,BLUE,.58*power);
                ring(center,UP,r,0,TAU,.096,WHITE,power);
                ring(center.add(0,-.32,0),UP,r*.83,0,TAU,.17,CYAN,.76*power);
                int count=reduced?10:28;
                for(int i=0;i<count;i++) {
                    double t=i*TAU/count,angle=(i+1)*TAU/count;
                    Vec3 from=center.add(Math.cos(t)*r,0,Math.sin(t)*r);
                    Vec3 next=center.add(Math.cos(angle)*r,0,Math.sin(angle)*r);
                    channel(from,next,seed+i,4,.25,.085,power,1,0,time*.38);
                    if(reduced || i%2==1) continue;
                    Vec3 to=from.add(Math.cos(t)*.7,(1.1+.72*Math.sin(i*4+time*.5))*life,Math.sin(t)*.7);
                    channel(from,to,seed-i,5,.26,.058,power,1,1,time*.43);
                }
            }
            case FLIGHT -> spark(a,b,seed,.13,CYAN,life*.74);
            case LAND -> {flare(a,.48,BLUE,life);spark(a,b,seed,.12,CYAN,life);}
            case LIGHTNING,TEMPEST -> {
                boolean storm=p.kind()==TEMPEST;
                double radius=p.data(),flash=Math.min(1,life*1.55)*(age<3 || age>5 && age<8?1:.64);
                if(storm && !reduced){
                    for(int j=0;j<12;j++){
                        double phi=j*TAU/12+seed*.003;
                        Vec3 offset=new Vec3(Math.cos(phi),0,Math.sin(phi));
                        Vec3 source=b.add(offset.scale(radius*.24)).add(0,.74,0);
                        Vec3 sink=b.add(offset.scale(radius*.68)).add(0,.3,0);
                        channel(source,sink,seed+301+j,5,radius*.063,.046,flash*.86,Math.min(1,age*.28),1,age);
                    }
                }
                var rng=new Random(seed);
                for(int i=0;i<(reduced?1:storm?7:3);i++){
                    double angle=i*2.399+rng.nextDouble()*.4;
                    double r=i==0?0:radius*(.4+.56*rng.nextDouble());
                    Vec3 end=b.add(Math.cos(angle)*r,0,Math.sin(angle)*r);
                    Vec3 top=a.add(Math.cos(angle+.72)*(r+2.3),0,Math.sin(angle+.72)*(r+2.3));
                    Vec3 fork=top.lerp(end,.63).add(Math.sin(angle)*1.4,0,-Math.cos(angle)*1.4);
                    double start=i==0?0:rng.nextDouble()*4;
                    double t=age-start;if(t<0)continue;
                    int salt=seed+i*347+(int)(t/5);
                    channel(top,fork,salt,6,2.65,i==0?.23:.107,flash,Math.min(1,t+.35),reduced?0:2,t*.41);
                    if(t>.4)channel(fork,end,salt+27,6,1.32,i==0?.19:.089,flash,Math.min(1,t-.4),reduced?0:1,t*.61);
                    if(t>1)flare(end,i==0?1.75:.75,CYAN,flash);
                }
            }
            case CONDUCT -> {
                int radius=Math.clamp(p.data(),1,20);
                var center=net.minecraft.core.BlockPos.containing(a);
                var cursor=new net.minecraft.core.BlockPos.MutableBlockPos();
                var fluid=net.minecraft.tags.FluidTags.WATER;
                int rays=reduced?12:34;
                for(int i=0;i<rays;i++){
                    double t=i*TAU/rays+seed*.001;
                    Vec3 prev=null;
                    for(double j=.1;j<=radius*Math.min(1,age*.19);j+=.36){
                        double bend=.17*Math.sin(j*4.2+i+Math.floor(age*.38));
                        double x=a.x+Math.cos(t)*j+Math.sin(t)*bend,z=a.z+Math.sin(t)*j-Math.cos(t)*bend;
                        cursor.set(x,center.getY(),z);
                        var water=world.getFluidState(cursor);
                        if(!water.is(fluid))break;
                        Vec3 tip=new Vec3(x,center.getY()+water.getHeight(world,cursor)-.018,z);
                        if(prev!=null){
                            var mid=prev.lerp(tip,.5);
                            if(!world.getFluidState(net.minecraft.core.BlockPos.containing(mid)).is(fluid))break;
                            ribbon(prev,tip,.11,BLUE,.35*life);ribbon(prev,tip,.025,WHITE,life);
                        }
                        prev=tip;
                    }
                }
            }
            case RADAR -> ring(a.add(0,.08,0),UP,10*(1-life*life),0,TAU,.07,MINT,life);
            case AURA -> {
                var entity=world.getEntity(p.owner());if(entity==null)return;
                Vec3 base=entity.getPosition(dt);
                boolean local=p.owner()==me() && mc.options.getCameraType().isFirstPerson();
                var rng=new Random(seed+(int)(age*.45));
                for(int i=0;i<(local?2:5);i++){
                    double angle=i*2.4+rng.nextDouble();
                    Vec3 start=base.add(.46*Math.cos(angle),rng.nextDouble()*1.35,.46*Math.sin(angle));
                    if(local)start=hand(p.owner(),a).add(.11*rng.nextDouble(),-.17,.06);
                    Vec3 end=start.add(-.23*Math.sin(angle),local?.14:.54,.24*Math.cos(angle));
                    channel(start,end,seed+i,5,local?.052:.17,local?.008:.021,life,1,1,age);
                }
            }
            case VECTORIAL,MOLTEN,RIFT -> {
                int color=p.kind()==MOLTEN?0x39ff9c:p.kind()==RIFT?0xb297ff:0x72deff;
                if(a.distanceToSqr(b)>.02){
                    Vec3 dir=b.subtract(a).normalize(),u=side(dir),v=dir.cross(u);
                    if(p.kind()==MOLTEN){
                        ribbon(a,b,.42*life,color,.36*life);ribbon(a,b,.095*life,WHITE,life);
                        for(int j=0;j<5;j++)ring(a.lerp(b,(j+1)/6d),dir,.25+age*.034,j,.76*TAU,.028,color,life);
                    } else if(p.kind()==RIFT) {
                        for(Vec3 point:new Vec3[]{a,b})for(int j=0;j<5;j++){
                            ring(point,dir,.5+.11*j,j+age*.14,4.7,.05,j==2?WHITE:color,life);
                        }
                    } else for(int j=0;j<11;j++){
                        Vec3 offset=radial(u,v,j*2.4,.6+.5*life);
                        ribbon(a.lerp(b,.45*age/16).add(offset),b.add(offset.scale(.2)),.034,color,life);
                    }
                }
                for(int j=0;j<3;j++) ring(b,UP,(1-life)*(.65+j*.4),j+age*.07,5.8,.064,color,life);
                flare(b,.95,color,life);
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
        Vec3 a=hand(p.owner(),p.from()),d=e.getViewVector(dt),u=side(d);
        double f=Math.min(1,charge.age(dt)/Flux.CHARGE_TICKS);
        for(int i=0;i<(reduced?2:6);i++) {
            Vec3 tip=a.add(radial(u,d.cross(u),i*2.4,.22+.2*f)).add(d.scale(.17));
            channel(a,tip,(int)tick/2+i*31,5,.079,.014,f,1,0,time*.36);
        }
        flare(a,.085*f,CYAN,f);
    }
    void pulse(Visual pulse) {
        Pulse p=pulse.msg();
        double age=pulse.age(dt),life=1-age/pulse.duration();
        if(life<=0) return;
        Vec3 a=p.from(), b=p.to();
        boolean caster=p.kind()==ARC_FLASH || p.kind()==BEAM || p.kind()==PULL || (p.kind()==BOLT && p.data()==0);
        if(caster && p.owner()==me() && mc.options.getCameraType().isFirstPerson()) a=hand(p.owner(),a);
        Vec3 axis=b.subtract(a).normalize();
        if(axis.lengthSqr()<.5 && p.kind()!=CONDUCT && p.kind()!=VECTORIAL && p.kind()!=RIFT && p.kind()!=MOLTEN) return;
        int seed=p.owner()*31+(int)pulse.start()*15391+b.hashCode();
        if(p.kind()==ARC_FLASH || p.kind()==FORK) { discharge(pulse,a,b,seed,age,life); return; }
        if(p.kind()!=BEAM && p.kind()!=MOVE && p.kind()!=BOLT && p.kind()!=PULL) {
            event(p,a,b,seed,age,life); return;
        }
        boolean beam=p.kind()==BEAM;
        if(beam) {
            double strength=Math.min(1,life*1.7),size=1.26+p.data()*.36;
            Vec3 neck=a.lerp(b,Math.min(.6,1.5/Math.max(.1,a.distanceTo(b))));
            for(Vec3[] section:new Vec3[][]{{a,neck},{neck,b}}) {
                ribbon(section[0],section[1],.32*size*life,0xff5524,.24*strength);
                ribbon(section[0],section[1],.121*size*life,0xffb035,strength);
                ribbon(section[0],section[1],.057*size*life,0xfff9dc,strength);
            }
            flare(a,.16*size,GOLD,strength);
            if(!reduced) {
                Random rnd=new Random(seed);
                Vec3 u=side(axis),v=axis.cross(u);
                for(int i=0;i<9;i++) {
                    Vec3 out=a.add(radial(u,v,rnd.nextDouble()*TAU,.16+rnd.nextDouble()*.64))
                        .add(axis.scale(.14+rnd.nextDouble()*.67));
                    channel(a,out,seed+i,5,.14,.014,strength,1,1,time*.55);
                    if(i%2==0) {
                        Vec3 fork=a.lerp(b,.04+rnd.nextDouble()*.14);
                        spark(out,fork,seed+i,.105,0x3994ff,.67*strength);
                    }
                }
                for(int i=0;i<25;i++) {
                    Vec3 shift=radial(u,v,rnd.nextDouble()*TAU,.17+rnd.nextDouble()*.55);
                    Vec3 start=a.lerp(b,rnd.nextDouble()*.65).add(shift.scale(life));
                    ribbon(start,start.add(axis.scale(.85+rnd.nextDouble())),.01*life,GOLD,.74*life);
                }
            }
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
        if(!beam) ring(b,axis,.08+age*.07,0,TAU,.018,c,life*life);
        Random rnd=new Random(seed);
        for(int i=0;i<(reduced?5:beam?42:18);i++) {
            Vec3 v=new Vec3(rnd.nextDouble()-.5,rnd.nextDouble()-.36,rnd.nextDouble()-.5)
                .normalize().scale((beam?.33:.19)*(.25+rnd.nextDouble()));
            Vec3 t=b.add(v.scale(age)).add(0,-age*age*.007,0);
            ribbon(t,t.add(v.scale(1.3)),.014*life,c,life);
        }
    }
}

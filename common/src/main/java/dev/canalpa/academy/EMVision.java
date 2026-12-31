package dev.canalpa.academy;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import java.nio.FloatBuffer;
import java.util.*;
import static org.lwjgl.opengl.GL33C.*;

/** Composite after Iris has resolved the world, before the vanilla HUD.
 * The spectral mask has private depth. The main depth attachment is never changed. */
final class EMVision {
    private static final Minecraft mc=Minecraft.getInstance();
    private static final Matrix4f view=new Matrix4f();
    private static Vec3 camera;
    private static float partial;
    private static final Map<BlockState,Integer> pigments=new IdentityHashMap<>();
    private static final List<Ore> deposits=new ArrayList<>();
    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> ORES=
        BlockTags.create(ResourceLocation.fromNamespaceAndPath("c","ores"));
    private record Ore(BlockPos pos,int color){}
    private static long refresh;
    private static int width,height,scene,mask,depth,frame,vao,vbo,mesh,composite;
    private static boolean broken;
    private static FloatBuffer vertices=BufferUtils.createFloatBuffer(7*6*16384);
    static void reset(){refresh=-1;deposits.clear();pigments.clear();camera=null;}
    static boolean active(){return FieldClient.vision>0 && !broken && mc.player!=null && mc.level!=null &&
        mc.player.isAlive() && !mc.player.isSpectator() && FieldClient.tree.discipline()==1;}
    static void capture(Matrix4f projection,Matrix4f model,Vec3 eye,float pt){
        if(!active())return;
        view.set(projection).mul(model);camera=eye;partial=pt;
    }
    private static int color(BlockState state){
        if(state.isAir())return 0;
        return pigments.computeIfAbsent(state,s->{
            String name=BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
            if(name.equals("ancient_debris"))return 0xff7969;
            if(!s.is(ORES) && !name.endsWith("_ore"))return 0;
            if(name.contains("diamond"))return 0x42ecff;
            if(name.contains("emerald"))return 0x39ff9d;
            if(name.contains("redstone"))return 0xff4465;
            if(name.contains("gold"))return 0xffd559;
            if(name.contains("copper"))return 0xfa935a;
            if(name.contains("lapis"))return 0x598aff;
            if(name.contains("coal"))return 0x8596b7;
            if(name.contains("iron"))return 0xffdbbf;
            return 0xbad3ff;
        });
    }
    private static void sample(int r){
        if(FieldClient.tick<refresh)return;
        refresh=FieldClient.tick+10;
        deposits.clear();
        BlockPos origin=mc.player.blockPosition();
        int x=origin.getX(),y=origin.getY(),z=origin.getZ();
        var level=mc.level;
        for(int cx=(x-r)>>4;cx<=(x+r)>>4;cx++)for(int cz=(z-r)>>4;cz<=(z+r)>>4;cz++){
            var chunk=level.getChunkSource().getChunkNow(cx,cz);
            if(chunk==null)continue;
            for(int cy=Math.max(level.getMinSection(),(y-r)>>4);cy<=Math.min(level.getMaxSection()-1,(y+r)>>4);cy++){
                var section=chunk.getSection(level.getSectionIndexFromSectionY(cy));
                if(section.hasOnlyAir() || !section.maybeHas(s->color(s)!=0))continue;
                for(int i=0;i<4096;i++){
                    int a=i&15,b=i>>8,c=(i>>4)&15;
                    int tint=color(section.getBlockState(a,b,c));
                    if(tint==0)continue;
                    BlockPos pos=new BlockPos(cx*16+a,cy*16+b,cz*16+c);
                    if(pos.distSqr(origin)<=r*r)deposits.add(new Ore(pos,tint));
                }
            }
        }
        deposits.sort(Comparator.comparingDouble(o->o.pos.distSqr(origin)));
    }
    private static void vertex(float x,float y,float z,int tint,float light,float kind){
        if(vertices.remaining()<7){
            FloatBuffer grown=BufferUtils.createFloatBuffer(vertices.capacity()*2);
            grown.put(vertices.flip());vertices=grown;
        }
        vertices.put(x).put(y).put(z).put((tint>>16)*light/255f).put(((tint>>8)&255)*light/255f)
            .put((tint&255)*light/255f).put(kind);
    }
    private static final int[] QUADS={0,1,2,0,2,3};
    private static final int[][] FACES={{2,3,7,6},{0,4,5,1},{1,5,7,3},{0,2,6,4},{4,6,7,5},{0,1,3,2}};
    private static final float[] LIGHT={1,.48f,.68f,.68f,.83f,.83f};
    private static void cube(Vec3 p,double radius,int tint,float kind){
        float x=(float)p.x,y=(float)p.y,z=(float)p.z,d=(float)radius;
        for(int f=0;f<6;f++)for(int idx:QUADS){
            int j=FACES[f][idx];
            vertex(x+((j&1)==0?-d:d),y+((j&2)==0?-d:d),z+((j&4)==0?-d:d),tint,LIGHT[f],kind);
        }
    }
    private static final class Silhouette implements VertexConsumer {
        int count;
        final float[] quad=new float[12];
        public VertexConsumer addVertex(float x,float y,float z){
            quad[count++]=x;quad[count++]=y;quad[count++]=z;
            if(count==12){
                for(int i:QUADS)vertex(quad[i*3],quad[i*3+1],quad[i*3+2],0xffffff,1,.65f);
                count=0;
            }
            return this;
        }
        public VertexConsumer setColor(int r,int g,int b,int a){return this;}
        public VertexConsumer setUv(float u,float v){return this;}
        public VertexConsumer setUv1(int x,int y){return this;}
        public VertexConsumer setUv2(int x,int y){return this;}
        public VertexConsumer setNormal(float x,float y,float z){return this;}
    }
    @SuppressWarnings({"rawtypes","unchecked"})
    private static void silhouette(LivingEntity mob,Vec3 p){
        int begin=vertices.position();
        try{
            if(mc.getEntityRenderDispatcher().getRenderer(mob) instanceof LivingEntityRenderer renderer){
                var model=renderer.getModel();
                PoseStack pose=new PoseStack();pose.translate(p.x,p.y,p.z);
                float body=Mth.rotLerp(partial,mob.yBodyRotO,mob.yBodyRot);
                pose.mulPose(Axis.YP.rotationDegrees(180-body));
                float s=mob.getScale();
                pose.scale(-s,-s,s);pose.translate(0,-1.501,0);
                float gait=mob.walkAnimation.position(partial),speed=mob.walkAnimation.speed(partial);
                model.young=mob.isBaby();model.riding=mob.isPassenger();model.attackTime=mob.getAttackAnim(partial);
                model.prepareMobModel(mob,gait,speed,partial);
                model.setupAnim(mob,gait,speed,mob.tickCount+partial,Mth.rotLerp(partial,mob.yHeadRotO,mob.yHeadRot)-body,mob.getViewXRot(partial));
                model.renderToBuffer(pose,new Silhouette(),15728880,0);
            }
        }catch(RuntimeException ignored){vertices.position(begin);} // Non-standard mod renderers use their bounds.
        if(vertices.position()==begin){
            float h=mob.getBbHeight(),r=Math.max(.06f,mob.getBbWidth()*.35f);
            for(float y=r;y<h+r*.5f;y+=r*1.5f)cube(p.add(0,y,0),r,0xffffff,.65f);
        }
    }
    private static void geometry(){
        long nodes=FieldClient.tree.nodes();
        int r=Node.range(nodes,Node.SONAR.has(nodes)?30:15);
        sample(r);
        vertices.clear();
        int count=0;
        for(var ore:deposits){
            if(++count>2048)break;
            cube(ore.pos.getCenter().subtract(camera),.495,ore.color,.25f);
        }
        flush();
        glClear(GL_DEPTH_BUFFER_BIT);
        count=0;
        for(var entity:mc.level.entitiesForRendering()){
            if(entity==mc.getCameraEntity() || entity.distanceToSqr(mc.player)>r*r || !entity.isAlive() || entity.isSpectator())continue;
            Vec3 p=entity.getPosition(partial).subtract(camera);
            if(entity instanceof LivingEntity mob)silhouette(mob,p);
            else if(entity instanceof Projectile shot){
                var tail=shot.getDeltaMovement().scale(-.065);
                for(int i=0;i<9;i++)cube(p.add(tail.scale(i)),.096-.009*i,0xffffff,1);
            }else continue;
            if(++count>=160 || vertices.position()>3000000)break;
        }
        flush();
    }
    private static void flush(){
        if(vertices.position()==0)return;
        vertices.flip();
        glBufferData(GL_ARRAY_BUFFER,vertices,GL_STREAM_DRAW);
        glDrawArrays(GL_TRIANGLES,0,vertices.remaining()/7);
        vertices.clear();
    }
    private static int shader(int type,String source){
        int shader=glCreateShader(type);
        glShaderSource(shader,source);glCompileShader(shader);
        if(glGetShaderi(shader,GL_COMPILE_STATUS)==0)throw new IllegalStateException(glGetShaderInfoLog(shader));
        return shader;
    }
    private static int program(String vs,String fs){
        int p=glCreateProgram(),v=shader(GL_VERTEX_SHADER,vs),f=shader(GL_FRAGMENT_SHADER,fs);
        glAttachShader(p,v);glAttachShader(p,f);glLinkProgram(p);glDeleteShader(v);glDeleteShader(f);
        if(glGetProgrami(p,GL_LINK_STATUS)==0)throw new IllegalStateException(glGetProgramInfoLog(p));
        return p;
    }
    private static void allocate(int w,int h){
        if(frame==0){
            mesh=program(MESH,WRITE);composite=program(SCREEN,RESOLVE);
            scene=glGenTextures();mask=glGenTextures();depth=glGenRenderbuffers();frame=glGenFramebuffers();
            vao=glGenVertexArrays();vbo=glGenBuffers();glBindVertexArray(vao);glBindBuffer(GL_ARRAY_BUFFER,vbo);
            glEnableVertexAttribArray(0);glEnableVertexAttribArray(1);
            glVertexAttribPointer(0,3,GL_FLOAT,false,28,0L);glVertexAttribPointer(1,4,GL_FLOAT,false,28,12L);
        }
        if(w==width && h==height)return;
        width=w;height=h;
        for(int id:new int[]{scene,mask}){
            glBindTexture(GL_TEXTURE_2D,id);
            glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,w,h,0,GL_RGBA,GL_UNSIGNED_BYTE,0L);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
        }
        glBindRenderbuffer(GL_RENDERBUFFER,depth);glRenderbufferStorage(GL_RENDERBUFFER,GL_DEPTH_COMPONENT24,w,h);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,frame);
        glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,mask,0);
        glFramebufferRenderbuffer(GL_DRAW_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_RENDERBUFFER,depth);
        if(glCheckFramebufferStatus(GL_DRAW_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE)throw new IllegalStateException("Incomplete spectral target");
    }
    static void render(){
        if(!active() || camera==null)return;
        int draw=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING),read=glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
        int program=glGetInteger(GL_CURRENT_PROGRAM),array=glGetInteger(GL_VERTEX_ARRAY_BINDING),
            buffer=glGetInteger(GL_ARRAY_BUFFER_BINDING),rb=glGetInteger(GL_RENDERBUFFER_BINDING);
        int function=glGetInteger(GL_DEPTH_FUNC),unit=glGetInteger(GL_ACTIVE_TEXTURE);
        boolean writes=glGetBoolean(GL_DEPTH_WRITEMASK);
        int[] flags={GL_BLEND,GL_CULL_FACE,GL_DEPTH_TEST,GL_SCISSOR_TEST};
        boolean[] on=new boolean[flags.length];
        int[] viewport=new int[4];glGetIntegerv(GL_VIEWPORT,viewport);
        for(int i=0;i<flags.length;i++){on[i]=glIsEnabled(flags[i]);glDisable(flags[i]);}
        glActiveTexture(GL_TEXTURE1);int one=glGetInteger(GL_TEXTURE_BINDING_2D);
        glActiveTexture(GL_TEXTURE0);int zero=glGetInteger(GL_TEXTURE_BINDING_2D);
        try{
            allocate(mc.getMainRenderTarget().width,mc.getMainRenderTarget().height);
            glViewport(0,0,width,height);
            glBindFramebuffer(GL_READ_FRAMEBUFFER,draw);glBindTexture(GL_TEXTURE_2D,scene);
            glCopyTexSubImage2D(GL_TEXTURE_2D,0,0,0,0,0,width,height);
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,frame);glBindVertexArray(vao);glBindBuffer(GL_ARRAY_BUFFER,vbo);
            glEnable(GL_DEPTH_TEST);glDepthFunc(GL_LESS);glDepthMask(true);
            glClearBufferfv(GL_COLOR,0,new float[4]);glClear(GL_DEPTH_BUFFER_BIT);
            glUseProgram(mesh);glUniformMatrix4fv(glGetUniformLocation(mesh,"view"),false,view.get(new float[16]));
            geometry();
            glDisable(GL_DEPTH_TEST);glDepthMask(false);glBindFramebuffer(GL_DRAW_FRAMEBUFFER,draw);
            glActiveTexture(GL_TEXTURE1);glBindTexture(GL_TEXTURE_2D,mask);
            glUseProgram(composite);
            glUniform1i(glGetUniformLocation(composite,"scene"),0);glUniform1i(glGetUniformLocation(composite,"mask"),1);
            glUniform1f(glGetUniformLocation(composite,"time"),(FieldClient.tick%10000+partial)/20f);
            glDrawArrays(GL_TRIANGLES,0,3);
        }catch(RuntimeException ex){
            broken=true;LogUtils.getLogger().error("Could not composite EM-Vision",ex);
        }finally{
            glBindFramebuffer(GL_READ_FRAMEBUFFER,read);glBindFramebuffer(GL_DRAW_FRAMEBUFFER,draw);
            glUseProgram(program);glBindVertexArray(array);glBindBuffer(GL_ARRAY_BUFFER,buffer);glBindRenderbuffer(GL_RENDERBUFFER,rb);
            glActiveTexture(GL_TEXTURE1);glBindTexture(GL_TEXTURE_2D,one);
            glActiveTexture(GL_TEXTURE0);glBindTexture(GL_TEXTURE_2D,zero);glActiveTexture(unit);
            glViewport(viewport[0],viewport[1],viewport[2],viewport[3]);
            glDepthMask(writes);glDepthFunc(function);
            for(int i=0;i<flags.length;i++)if(on[i])glEnable(flags[i]);else glDisable(flags[i]);
        }
    }
    private static final String MESH="""
        #version 330 core
        layout(location=0) in vec3 point;
        layout(location=1) in vec4 tint;
        uniform mat4 view;
        out vec4 color;
        void main(){color=tint;gl_Position=view*vec4(point,1.);}
        """,WRITE="""
        #version 330 core
        in vec4 color;
        out vec4 frag;
        void main(){frag=color;}
        """,SCREEN="""
        #version 330 core
        out vec2 uv;
        void main(){
            uv=vec2((gl_VertexID<<1)&2, gl_VertexID&2);
            gl_Position=vec4(uv*2.-1.,0.,1.);
        }
        """,RESOLVE="""
        #version 330 core
        in vec2 uv;
        out vec4 frag;
        uniform sampler2D scene,mask;
        uniform float time;
        float hash(vec2 p){return fract(sin(dot(p,vec2(41.3,289.1)))*43758.54);}
        float noise(vec2 p){
            vec2 i=floor(p),t=fract(p);t=t*t*(3.-2.*t);
            return mix(mix(hash(i),hash(i+vec2(1,0)),t.x),mix(hash(i+vec2(0,1)),hash(i+1.),t.x),t.y);
        }
        float filament(vec2 p){
            p.y+=time*2.;
            float v=noise(p)+.46*noise(p*2.6-time)+.2*noise(p*7.+time)+.08*noise(p*17.);
            return pow(max(0.,1.-abs(v-.86)*5.),3.);
        }
        void main(){
            vec2 size=vec2(textureSize(scene,0)),px=1./size;
            vec4 m=texture(mask,uv);
            float l=dot(texture(scene,uv).rgb,vec3(.24,.68,.08));
            float v=length(uv-.5);
            vec3 result=vec3((.065+.7*smoothstep(.02,.97,l))*(1.-.90*v*v));
            vec2 d=px*max(1.,size.y/900.);
            float near=0.,glow=0.,lo=1.;
            for(int i=0;i<8;i++){
                vec2 dir=vec2(cos(.785398*float(i)),sin(.785398*float(i)))*d;
                float a=texture(mask,uv+dir*1.4).a;
                near=max(near,a);lo=min(lo,a);
                glow+=texture(mask,uv+dir*4.).a+.5*texture(mask,uv+dir*9.).a;
            }
            vec3 blue=vec3(.06,.6,1.);
            if(m.a>.1 && m.a<.44)result=m.rgb*(lo<.06?1.3:1.);
            else if(m.a>=.44){
                vec2 p=uv*size/size.y;
                float charge=filament(p*vec2(34.,19.))+.67*filament(p*vec2(70.,48.)+3.3);
                result=m.a>.85?vec3(1.,.94,.55):vec3(.01,.14,.33)+blue*(charge*2.7+.25)+vec3(charge*charge);
                if(lo<.42)result+=vec3(.72,.95,1.);
            }else if(near>.45 || glow>.01){
                result+=blue*(.105*glow+.8*smoothstep(.4,.7,near));
            }
            frag=vec4(result,1.);
        }
        """;
}

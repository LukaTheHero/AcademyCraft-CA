package dev.canalpa.academy;

import java.nio.file.Path;
import java.util.function.Supplier;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector4f;
import static dev.canalpa.academy.FieldClient.*;
import static dev.canalpa.academy.Protocol.*;

/** Optional Iris 1.8 integration. All additions live in memory for the selected pack only. */
public final class ShaderLink {
    private static final String PACK="ComplementaryReimagined_r5.5.1 + EuphoriaPatches_1.6.5";
    private static final String HAZE="""
        uniform vec4 caSource0, caEnd0, caSource1, caEnd1, caSource2, caEnd2, caMotion;
        vec3 caAir(vec3 ray, float depth, vec4 a, vec4 b, float kind) {
            if (a.w <= 0.001 || depth < 0.25) return vec3(0.0);
            vec3 ab = b.xyz - a.xyz;
            float axial = dot(ray, ab);
            float projection = dot(ray, a.xyz);
            float along = clamp((projection * axial - dot(a.xyz, ab)) /
                max(0.00001, dot(ab, ab) - axial * axial), 0.0, 1.0);
            vec3 nearest = a.xyz + along * ab;
            float t = dot(nearest, ray);
            if (t < 0.08 || t > depth + 1.1) return vec3(0.0);
            vec3 separation = ray * min(depth, t) - nearest;
            float distance2 = dot(separation, separation);
            if (distance2 > 18.0) return vec3(0.0);
            bool beam = kind == 4.0;
            bool storm = kind == 15.0 || kind == 16.0;
            bool warm = b.w < 0.0;
            float radius = (storm ? 1.36 : beam ? 0.60 : 0.42) * min(1.0, t * 0.32);
            float radial = distance2 / max(0.0001, radius * radius);
            float time = caMotion.w;
            float phase = length(ab) * along * 2.9 - time * 6.0;
            float vapour = sin(phase + dot(separation, vec3(4.2, -3.5, 5.1))) *
                           sin(phase * 0.57 + time * 2.25 + dot(separation, vec3(-2.2, 8.3, 1.7)));
            float cloud = exp2(-radial * (1.25 + 0.64 * vapour)) * (0.83 + 0.4 * vapour);
            float scatter = exp2(-radial * 0.19);
            float core = exp2(-radial * (beam ? 56.0 : 20.0));
            vec3 edge = warm ? vec3(1.0, 0.15, 0.037) : storm ? vec3(0.01, 0.32, 1.0) : vec3(0.016, 0.43, 1.0);
            vec3 hot = warm ? vec3(1.0, 0.74, 0.30) : storm ? vec3(0.63, 0.94, 1.0) : vec3(0.32, 0.97, 1.0);
            float intensity = min(abs(b.w) * 0.16, 1.25) * smoothstep(0.08, 0.58, t) *
                (1.0 - smoothstep(depth, depth + 1.0, t));
            if (kind == 27.0) { edge = vec3(.05, 1., .42); hot = vec3(.66, 1., .86); }
            if (kind == 28.0) { edge = vec3(.48, .18, 1.); hot = vec3(.86, .77, 1.); }
            if (kind == 30.0 || kind == 22.0 || storm || kind == 21.0 || kind == 23.0 || kind == 12.0 || kind == 13.0) {
                core = 0.0;
                cloud *= 0.38;
            }
            return intensity * (edge * (0.065 * scatter + 0.56 * cloud) + hot * core * 1.48);
        }
        """;
    private static final String COMPOSITE="""
        if (caSource0.w + caSource1.w + caSource2.w > 0.0) {
            vec3 caRay = normalize(mat3(gbufferModelViewInverse) * viewPos.xyz);
            float caDepth = length(viewPos.xyz);
            color += caAir(caRay, caDepth, caSource0, caEnd0, caMotion.x)
                   + caAir(caRay, caDepth, caSource1, caEnd1, caMotion.y)
                   + caAir(caRay, caDepth, caSource2, caEnd2, caMotion.z);
        }
        """;
    private static final String DECLARATIONS="""
        uniform vec4 caSource0, caEnd0, caSource1, caEnd1, caSource2, caEnd2, caMotion;
        vec3 caRadiance(vec3 p, vec3 normal, vec4 startPoint, vec4 endPoint, float kind) {
            if (startPoint.w <= 0.001) return vec3(0.0);
            vec3 pathVector = endPoint.xyz - startPoint.xyz;
            float alongPath = clamp(dot(p - startPoint.xyz, pathVector) /
                max(dot(pathVector, pathVector), 0.0001), 0.0, 1.0);
            vec3 delta = startPoint.xyz + pathVector * alongPath - p;
            if (kind == 26.0) {
                // The luminous front travels with the expanding shockwave.
                vec2 outward = p.xz - startPoint.xz;
                delta.xz += outward * (startPoint.w / max(length(outward), 0.001));
            }
            float d2 = max(dot(delta, delta), 0.001);
            float radius = kind == 26.0 ? 2.8 : startPoint.w;
            float attenuation = max(0.0, 1.0 - d2 / (radius * radius));
            float facing = max(0.0, dot(normal, delta * inversesqrt(d2)));
            vec3 spectrum = endPoint.w < 0.0 ? vec3(1.0, 0.42, 0.09) : vec3(0.09, 0.53, 1.0);
            if (kind == 15.0 || kind == 16.0) spectrum = vec3(0.055, 0.52, 1.0);
            if (kind == 27.0) spectrum = vec3(.05,1.,.45);
            if (kind == 28.0) spectrum = vec3(.56,.28,1.);
            if (kind == 9.0 || kind == 12.0 || kind == 13.0 || kind == 14.0) spectrum = vec3(0.06, 1.0, 0.85);
            return spectrum * abs(endPoint.w) * attenuation * attenuation *
                (0.18 + 0.82 * facing) / (1.0 + 0.24 * d2);
        }
        """;
    private static final String APPLY="""
        vec3 caNormal = normalize(mat3(gbufferModelViewInverse) * normalM);
        vec3 caAddition = caRadiance(playerPos, caNormal, caSource0, caEnd0, caMotion.x)
                        + caRadiance(playerPos, caNormal, caSource1, caEnd1, caMotion.y)
                        + caRadiance(playerPos, caNormal, caSource2, caEnd2, caMotion.z);
        finalDiffuse = sqrt(finalDiffuse * finalDiffuse + caAddition * caAddition);
        """;
    public static String lighting(Path file,String source) {
        if(!file.toString().contains(PACK)) return source;
        // Iris can compile the dormant DH programs while LOD rendering is off.
        // In that case the pack omits the DH matrix uniforms but still aliases them.
        if(file.endsWith("lib/uniforms.glsl") && source.contains("gbufferProjection = dhProjection;")){
            String guard="#if !defined DH_TERRAIN && !defined DH_WATER";
            return source.replace(guard,"#if !defined DISTANT_HORIZONS || (!defined DH_TERRAIN && !defined DH_WATER)");
        }
        if(file.endsWith("program/composite.glsl")) {
            String header="void main() {",target="gl_FragData[0] = vec4(color, 1.0);";
            if(!source.contains(header) || !source.contains(target) || !source.contains("vec4 viewPos =") ||
                    source.contains("caAir(")) return source;
            System.getLogger("AcademyCraft-CA").log(System.Logger.Level.INFO,"Electromaster atmospheric pass linked");
            return source.replaceFirst("void main\\(\\) \\{",HAZE+header).replace(target,COMPOSITE+target);
        }
        if(!file.endsWith("lib/lighting/mainLighting.glsl")) return source;
        String signature="void DoLighting(",apply="color.rgb *= finalDiffuse;";
        if(!source.contains(signature) || !source.contains(apply) || !source.contains("vec3 finalDiffuse") ||
           !source.contains("vec3 normalM") || source.contains("caRadiance")) return source;
        System.getLogger("AcademyCraft-CA").log(System.Logger.Level.INFO,"Electromaster lighting linked to Euphoria 1.6.5");
        return source.replace(signature,DECLARATIONS+signature).replace(apply,APPLY+apply);
    }
    public static void register(Object holder) {
        try {
            Class<?> frequency=Class.forName("net.irisshaders.iris.gl.uniform.UniformUpdateFrequency");
            Object frame=frequency.getField("PER_FRAME").get(null);
            var add=Class.forName("net.irisshaders.iris.gl.uniform.UniformHolder")
                .getMethod("uniform4f",frequency,String.class,Supplier.class);
            add.invoke(holder,frame,"caMotion",(Supplier<Vector4f>)ShaderLink::motion);
            for(int i=0;i<3;i++) {
                int slot=i;
                add.invoke(holder,frame,"caSource"+i,(Supplier<Vector4f>)() -> uniform(slot,false));
                add.invoke(holder,frame,"caEnd"+i,(Supplier<Vector4f>)() -> uniform(slot,true));
            }
        } catch(ReflectiveOperationException ignored) {
            // Unsupported Iris. Standard geometry still renders independently of these lights.
        }
    }
    private record Light(Vec3 start,Vec3 end,float radius,float brightness,int kind) {}
    private static Light light(int slot) {
        if(world==null || mc.level!=world || reduced) return null;
        for(int i=pulses.size()-1;i>=0 && slot<2;i--) {
            Visual visual=pulses.get(i);
            Pulse p=visual.msg();
            if((p.kind()==FORK)!=(slot==1)) continue;
            float life=Math.max(0,1-visual.age(0)/visual.duration());
            Vec3 a=p.from(),b=p.to();
            float f=switch(p.kind()) {
                case ARC_FLASH,FORK -> 2.3f+.052f*p.data();
                case BEAM -> -6.6f-p.data()*1.5f;
                case WAVE -> 6.8f;
                case FLIGHT,LAND -> 2.6f;
                case MOLTEN -> 5;
                case RIFT -> 3;
                case VECTORIAL -> 3.4f;
                case AURA -> .68f;
                case TEMPEST -> 7;
                case LIGHTNING -> 6;
                case CONDUCT -> 1.9f;
                case RADAR -> 1.7f;
                case BOLT,PULL,MOVE,SURGE,FINISH -> 2.5f;
                default -> 0;
            };
            if(f==0) continue;
            if(p.kind()==WAVE) return new Light(a.add(0,.76,0),b,Math.max(.01f,p.data()*(1-life*life)),f*life,WAVE);
            if(p.kind()==CONDUCT) b=a;
            if(p.kind()==RADAR || p.kind()==SURGE) {
                a=a.add(0,.28,0); b=a;
            }
            if(p.kind()==ARC_FLASH || p.kind()==BEAM) {
                if(p.owner()==me() && mc.options.getCameraType().isFirstPerson()) {
                    var cam=mc.gameRenderer.getMainCamera();
                    double side=mc.player.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT?-.417:.417;
                    a=cam.getPosition().add(new Vec3(cam.getLookVector()).scale(.67))
                        .add(new Vec3(cam.getLeftVector()).scale(side)).add(new Vec3(cam.getUpVector()).scale(-.263));
                }
            }
            if(p.kind()==LIGHTNING || p.kind()==TEMPEST) {
                Vec3 toward=p.to().subtract(mc.gameRenderer.getMainCamera().getPosition()).normalize().scale(-.63);
                b=b.add(toward); a=b.add(0,.38,0);
            }
            if(p.kind()==ARC_FLASH && (visual.age(0)==3 || visual.age(0)==7)) f*=.58f;
            return new Light(a,b,Math.min(13,4+Math.abs(f)*.65f),f*life,p.kind());
        }
        if(slot==2) {
            for(var v:charges.values()) {
                var entity=world.getEntity(v.msg().owner());
                if(entity==null) continue;
                Vec3 p=entity.getEyePosition().add(entity.getLookAngle().scale(.9));
                return new Light(p,p,4,Math.min(2.6f,v.age(0)*.085f),CHARGING);
            }
            for(var v:labs.values()) {
                Vec3 p=v.msg().from().add(0,.24,0);
                return new Light(p,p.add(v.msg().to()),4,1.8f,DEVELOP);
            }
            for(var v:storms.values()) {
                Vec3 p=v.msg().from().add(0,.5,0);
                return new Light(p,p.add(0,.28,0),7,v.age(0)*.085f,WARNING);
            }
        }
        if(slot!=0) {
            for(var group:clusters.values()) {
                if(group.isEmpty() || slot==1 && group.size()==1) continue;
                int i=slot==2?0:1;
                Vec3 p=FieldRenderer.projection(group.get(i),0);
                Vec3 q=i+2<group.size()?FieldRenderer.projection(group.get(i+2),0):p;
                if(p!=null && q!=null) return new Light(p,q,3,1.44f,LATCH);
            }
        }
        return null;
    }
    private static Vector4f motion() {
        Light a=light(0),b=light(1),c=light(2);
        return new Vector4f(a==null?0:a.kind,b==null?0:b.kind,c==null?0:c.kind,(tick%100000)*.05f);
    }
    private static Vector4f uniform(int slot,boolean end) {
        Light light=light(slot);
        if(light==null) return new Vector4f();
        Vec3 d=(end?light.end:light.start).subtract(mc.gameRenderer.getMainCamera().getPosition());
        return new Vector4f((float)d.x,(float)d.y,(float)d.z,end?light.brightness:light.radius);
    }
}

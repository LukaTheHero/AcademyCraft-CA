package dev.canalpa.academy;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.*;
import static dev.canalpa.academy.Electromaster.*;
import static dev.canalpa.academy.Protocol.*;

/** Transient, namespaced modifiers leave equipment and other mods' bonuses intact. */
final class Enhancement {
    static void change(ServerPlayer p, Holder<Attribute> key,Tuning option,double value,Session s) {
        var attr=p.getAttribute(key);
        if(attr==null)return;
        var id=id("bioelectricity");
        attr.removeModifier(id);
        if(s.body<=0)return;
        int setting=option.get(Progress.record(p).tuning,s.flux.nodes);
        if(setting>0)attr.addTransientModifier(new AttributeModifier(id,value*setting/100.0,AttributeModifier.Operation.ADD_VALUE));
    }
    static void apply(ServerPlayer p,Session s) {
        change(p,Attributes.MOVEMENT_SPEED,Tuning.RUN,.16,s);
        change(p,Attributes.JUMP_STRENGTH,Tuning.JUMP,.61,s);
        change(p,Attributes.ATTACK_DAMAGE,Tuning.FORCE,13,s);
        change(p,Attributes.ARMOR,Tuning.ARMOR,16,s);
        change(p,Attributes.ARMOR_TOUGHNESS,Tuning.TOUGH,10,s);
        change(p,Attributes.SAFE_FALL_DISTANCE,Tuning.JUMP,8,s);
    }
    static void clear(ServerPlayer p,Session s) {s.body=0;apply(p,s);}
    static void tick(ServerPlayer p,Session s) {
        if(--s.body==0) clear(p,s);
        else {
            if(s.body%40==0) p.heal(1);
            if(s.body%6==0) fx(p,AURA,p.position(),p.getEyePosition(),0);
        }
    }
}

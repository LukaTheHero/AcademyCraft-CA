package dev.canalpa.academy;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.*;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;
import static net.minecraft.commands.Commands.*;

/** Brigadier equivalents of the two original AIM command entry points. */
final class AimCommands {
    static final String[] NAMES={"noclass","electromaster","meltdowner","teleporter","vecmanip"};
    static final String HELP="cat, catlist, skills, learned, learn, unlearn, learn_all, reset, level, exp, fullcp, cd_clear, maxout, cheats_on, cheats_off";
    static final String[] BADGES={"root","getting_factor","getting_phase","ac_developer","dev_category","ac_learning_skill",
        "ac_level_3","ac_level_5","ac_exp_full","ac_overload","convert_category","ac_node","ac_matrix",
        "phase_generator","terminal_installed","open_misaka_cloud"};
    static void register(CommandDispatcher<CommandSourceStack> d){
        var solo=literal("aim").requires(src->src.hasPermission(2));
        var player=argument("player",EntityArgument.player());
        branch(solo,false);branch(player,true);
        d.register(solo);
        d.register(literal("aimp").requires(src->src.hasPermission(2)).then(player)
            .then(literal("catlist").executes(c->reply(c,String.join(", ",NAMES))))
            .then(literal("help").executes(c->reply(c,HELP))).then(literal("?").executes(c->reply(c,HELP))));
        var ac=literal("acach").requires(src->src.hasPermission(2));
        for(String key:BADGES)ac.then(literal(key)
            .executes(c->award(c.getSource().getPlayerOrException(),key)?1:0)
            .then(argument("player",EntityArgument.player()).executes(c->award(EntityArgument.getPlayer(c,"player"),key)?1:0)));
        d.register(ac);
    }
    static boolean award(ServerPlayer p,String badge){
        var holder=p.getServer().getAdvancements().get(Protocol.id(badge));
        if(holder==null)return false;
        var awards=p.getAdvancements();
        for(var criterion:holder.value().criteria().keySet())awards.award(holder,criterion);
        return true;
    }
    static ServerPlayer target(CommandContext<CommandSourceStack> c,boolean named)throws CommandSyntaxException{
        return named?EntityArgument.getPlayer(c,"player"):c.getSource().getPlayerOrException();
    }
    static String key(int id,Skill k){
        return Discipline.title(id,k.node()).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+","_");
    }
    static int reply(CommandContext<CommandSourceStack> c,String msg){
        c.getSource().sendSuccess(()->Component.literal(msg),false);return 1;
    }
    static void branch(ArgumentBuilder<CommandSourceStack,?> b,boolean named){
        b.executes(c->reply(c,HELP));
        for(String op:HELP.split(", ")){
            var entry=literal(op);
            if(op.equals("cat"))for(int i=0;i<NAMES.length;i++){
                int id=i;
                entry.then(literal(NAMES[i]).executes(c->{
                    Electromaster.select(target(c,named),id);return reply(c,Discipline.names[id]);
                }));
            }
            if(op.equals("learn") || op.equals("unlearn")){
                entry.then(argument("skill",StringArgumentType.word()).suggests((c,s)->{
                    int id=Progress.record(target(c,named)).discipline;
                    if(id>0)for(Skill k:Skill.ALL)s.suggest(key(id,k));
                    return s.buildFuture();
                }).executes(c->execute(c,target(c,named),op,StringArgumentType.getString(c,"skill"),-1)));
            }else{
                entry.executes(c->execute(c,target(c,named),op,"",-1));
                if(op.equals("level") || op.equals("exp"))
                    entry.then(argument("value",op.equals("level")?IntegerArgumentType.integer(1,5):IntegerArgumentType.integer(0,Node.MAX_XP))
                        .executes(c->execute(c,target(c,named),op,"",IntegerArgumentType.getInteger(c,"value"))));
            }
            b.then(entry);
        }
        for(String alias:List.of("help","?"))b.then(literal(alias).executes(c->reply(c,HELP)));
    }
    static int execute(CommandContext<CommandSourceStack> c,ServerPlayer p,String op,String arg,int number){
        var data=Progress.record(p);var session=Electromaster.session(p);
        int id=data.discipline;
        switch(op){
            case "catlist":return reply(c,String.join(", ",NAMES));
            case "cat":return reply(c,Discipline.names[id]);
            case "reset":Electromaster.select(p,0);return reply(c,"Class cleared");
            case "cheats_on":case "cheats_off":
                if(!p.hasPermissions(2) && op.equals("cheats_on"))return reply(c,"Infinite mode requires operator permissions.");
                Electromaster.infinite(p,op.equals("cheats_on"));return reply(c,op);
        }
        if(id==0)return reply(c,"Choose a class first.");
        switch(op){
            case "skills","learned"->{
                List<String> list=new ArrayList<>();
                for(Skill k:Skill.ALL)if(op.equals("skills") || Progress.knows(p,k))list.add(k.ordinal()+" "+key(id,k));
                return reply(c,String.join(", ",list));
            }
            case "learn","unlearn"->{
                Skill match=null;
                for(Skill k:Skill.ALL)if(key(id,k).equalsIgnoreCase(arg) || k.key().equalsIgnoreCase(arg) || arg.equals(""+k.ordinal()))match=k;
                if(match==null)return reply(c,"Unknown skill. Use skills to list names.");
                if(op.equals("learn"))data.nodes|=match.node().bit();
                else{
                    if(match==Skill.ARC)return reply(c,"The starter skill is permanent.");
                    for(Node n:Node.ALL)if(n==match.node() || Discipline.root(n)==match.node())data.nodes&=~n.bit();
                }
            }
            case "level"->{if(number<0)return reply(c,"Level "+data.rank());data.ranks[id]=number;}
            case "exp"->{if(number<0)return reply(c,"Class XP "+data.xp);data.xp=number;}
            case "fullcp"->session.flux.refill();
            case "cd_clear"->{session.flux.arcCD=session.flux.moveCD=session.flux.railCD=0;Arrays.fill(session.cooldowns,0);}
            case "learn_all"->{for(Skill k:Skill.ALL)data.nodes|=k.node().bit();}
            case "maxout"->{data.ranks[id]=5;data.xp=Node.MAX_XP;data.nodes=Node.FULL;}
        }
        Progress.dirty(p);Electromaster.refresh(p);
        return reply(c,p.getScoreboardName()+" / "+op+" / "+Discipline.names[id]+" LV "+data.rank()+" / "+data.xp+" XP");
    }
}

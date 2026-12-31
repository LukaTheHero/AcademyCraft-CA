package dev.canalpa.academy;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import static net.minecraft.commands.Commands.*;

public final class Admin {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        AimCommands.register(dispatcher);
        var select=literal("class");
        String[] paths={"noclass","electromancer","meltdowner","teleporter","vectormanipulator"};
        for(int i=0;i<paths.length;i++){
            int id=i;
            select.then(literal(paths[i]).executes(c->{
                var p=c.getSource().getPlayerOrException();
                Electromaster.select(p,id);
                c.getSource().sendSuccess(()->Component.literal("AcademyCraft  /  "+Discipline.names[id]),false);
                return 1;
            }));
        }
        dispatcher.register(literal("academycraft").requires(src -> src.hasPermission(2))
            .then(select).then(literal("infmode")
                .then(literal("on").executes(c -> set(c.getSource(),true)))
                .then(literal("off").executes(c -> set(c.getSource(),false))))
            .then(literal("xp").then(argument("amount",IntegerArgumentType.integer(1,Node.MAX_XP))
                .executes(c -> {
                    ServerPlayer p=c.getSource().getPlayerOrException();
                    Progress.grant(p,IntegerArgumentType.getInteger(c,"amount"));
                    Electromaster.refresh(p);
                    c.getSource().sendSuccess(() -> Component.literal("Class XP   "+Progress.record(p).xp),false);
                    return 1;
                }))));
    }
    static int set(CommandSourceStack src,boolean on) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player=src.getPlayerOrException();
        Electromaster.infinite(player,on);
        src.sendSuccess(() -> Component.literal("AcademyCraft infinite mode "+(on?"ON":"OFF")),false);
        return 1;
    }
}

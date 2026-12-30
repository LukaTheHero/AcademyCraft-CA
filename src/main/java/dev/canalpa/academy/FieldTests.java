package dev.canalpa.academy;

import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(Protocol.ID)
@PrefixGameTestTemplate(false)
public final class FieldTests {
    @GameTest(template="field_room") public static void mastery(GameTestHelper h) {
        for(int i=0;i<=8;i++) {
            int lv=Flux.level(i);
            h.assertTrue(Electromaster.allowed(Blocks.IRON_BLOCK.defaultBlockState(),lv),"Iron must move");
            h.assertTrue(Electromaster.allowed(Blocks.DIRT.defaultBlockState(),lv)==(i==8),"Soil must require mastery");
            h.assertTrue(Electromaster.allowed(Blocks.STONE.defaultBlockState(),lv)==(i==8),"Stone must require mastery");
            h.assertTrue(!Electromaster.allowed(Blocks.CHEST.defaultBlockState(),lv),"Never move containers");
            h.assertTrue(!Electromaster.allowed(Blocks.BEDROCK.defaultBlockState(),lv),"Bedrock");
        }
        h.succeed();
    }
    @GameTest(template="field_room") public static void overload(GameTestHelper h) {
        Flux f=new Flux();
        f.spend(500,100);
        h.assertTrue(!f.ready(100),"Overload did not lock");
        for(int i=0;i<69;i++) f.tick();
        h.assertTrue(!f.ready(100),"Released early");
        f.tick();
        h.assertTrue(f.ready(100) && f.heat==0,"Failed to recover");
        for(int i=0;i<200;i++) f.tick();
        h.assertTrue(f.cp==Flux.MAX,"CP cap");
        h.succeed();
    }
    @GameTest(template="field_room") public static void relocation(GameTestHelper h) {
        var p=h.makeMockServerPlayerInLevel();
        var w=h.getLevel();
        var from=h.absolutePos(new BlockPos(2,2,2));
        var to=from.east(3);
        p.moveTo(from.getX(),from.getY(),from.getZ()+4,0,0);
        p.getAbilities().mayBuild=true;
        BlockState block=Blocks.GRANITE.defaultBlockState();
        w.setBlockAndUpdate(from,block);
        w.setBlockAndUpdate(to,Blocks.CHEST.defaultBlockState());
        h.assertTrue(!Electromaster.move(p,from,to,block,Direction.UP),"Overwrote chest");
        h.assertTrue(w.getBlockState(from)==block && w.getBlockState(to).is(Blocks.CHEST),"Lost source or chest");
        w.setBlockAndUpdate(to,Blocks.AIR.defaultBlockState());
        h.assertTrue(Electromaster.move(p,from,to,block,Direction.UP),"Placement failed");
        h.assertTrue(w.getBlockState(from).isAir() && w.getBlockState(to)==block,"State mismatch");
        h.assertTrue(!Electromaster.move(p,from,to.east(),block,Direction.UP),"Duplicate move");
        h.succeed();
    }
}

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

    @GameTest(template="pool") public static void waterConduction(GameTestHelper h) {
        var p=h.makeMockServerPlayerInLevel();
        var w=h.getLevel();
        BlockPos start=h.absolutePos(new BlockPos(1,2,2));
        for(int x=0;x<=25;x++) w.setBlockAndUpdate(start.east(x),Blocks.WATER.defaultBlockState());
        w.setBlockAndUpdate(start.south(3),Blocks.WATER.defaultBlockState());
        var near=h.spawn(net.minecraft.world.entity.EntityType.COW,4,2,2);
        var far=h.spawn(net.minecraft.world.entity.EntityType.COW,20,2,2);
        var beyond=h.spawn(net.minecraft.world.entity.EntityType.COW,24,2,2);
        var other=h.spawn(net.minecraft.world.entity.EntityType.COW,1,2,5);
        var dry=h.spawn(net.minecraft.world.entity.EntityType.COW,3,2,4);
        var power=new Discharge.Setting(20);
        Discharge.flood(p,start,start.getCenter(),power,point -> {});
        h.assertTrue(near.getHealth()==near.getMaxHealth()-power.damage(),"Reduced damage near impact");
        h.assertTrue(far.getHealth()==far.getMaxHealth()-power.damage(),"Reduced damage 19 blocks away");
        h.assertTrue(beyond.getHealth()==beyond.getMaxHealth(),"Water damage crossed 20 blocks");
        h.assertTrue(other.getHealth()==other.getMaxHealth(),"Water jumped pools");
        h.assertTrue(dry.getHealth()==dry.getMaxHealth(),"Dry entity damaged");
        h.succeed();
    }
    @GameTest(template="field_room") public static void training(GameTestHelper h) {
        var xp=new Progress.Record().xp;
        h.assertTrue(!Skill.CURRENT.available(xp),"Skipped arc practice");
        xp[0]=30;
        h.assertTrue(Skill.CURRENT.available(xp),"Blocked current");
        xp[1]=70;
        h.assertTrue(Skill.PULL.available(xp) && !Skill.STRIKE.available(xp),"Skipped tiers");
        xp[2]=50;
        h.assertTrue(Skill.MOVE.available(xp),"Blocked manipulation");
        xp[3]=100;
        h.assertTrue(Skill.SCAN.available(xp),"Blocked scan");
        xp[4]=0;
        h.assertTrue(Skill.STRIKE.available(xp),"Blocked bolt");
        xp[6]=30;
        h.assertTrue(Skill.RAIL.available(xp) && !Skill.STORM.available(xp),"Incorrect Bolt thresholds");
        xp[6]=100;
        h.assertTrue(Skill.STORM.available(xp),"Blocked storm");
        h.succeed();
    }
    @GameTest(template="field_room") public static void outputCurve(GameTestHelper h) {
        var min=new Discharge.Setting(-1);
        var normal=new Discharge.Setting(20);
        var max=new Discharge.Setting(255);
        h.assertTrue(min.cost()==40 && normal.cost()==90 && max.cost()==290,"CP curve");
        h.assertTrue(normal.range()==15 && normal.damage()==7 && normal.spread()==10,"Default balance");
        h.assertTrue(max.damage()==19 && max.spread()==20 && max.chance()==95 && max.range()==35,"Max output");
        h.succeed();
    }

    @GameTest(template="pool") public static void chainRadius(GameTestHelper h) {
        var p=h.makeMockServerPlayerInLevel();
        var w=h.getLevel();
        var cow=net.minecraft.world.entity.EntityType.COW;
        var first=h.spawn(cow,2,2,4);
        var candidate=h.spawn(cow,12,2,4);
        var beyond=h.spawn(cow,13,2,4);
        var sheltered=h.spawn(cow,2,2,7);
        w.setBlockAndUpdate(h.absolutePos(new BlockPos(2,2,6)),Blocks.STONE.defaultBlockState());
        w.setBlockAndUpdate(h.absolutePos(new BlockPos(2,3,6)),Blocks.STONE.defaultBlockState());
        Discharge.chain(p,first,new Discharge.Setting(20),() -> 34,(from,to) -> {});
        h.assertTrue(first.getHealth()==3,"Direct damage");
        h.assertTrue(candidate.getHealth()<candidate.getMaxHealth(),"Chain failed at 10 blocks");
        h.assertTrue(beyond.getHealth()==beyond.getMaxHealth(),"Extra chain");
        h.assertTrue(sheltered.getHealth()==sheltered.getMaxHealth(),"Arc passed through stone");
        Discharge.chain(p,beyond,new Discharge.Setting(20),() -> 35,
            (from,to) -> h.assertTrue(false,"Failed probability roll still chained"));
        h.succeed();
    }
    @GameTest(template="field_room") public static void persistence(GameTestHelper h) {
        var p=h.makeMockServerPlayerInLevel();
        var id=p.getUUID().toString();
        var legacy=new net.minecraft.nbt.CompoundTag();
        var positions=new net.minecraft.nbt.CompoundTag();
        positions.putInt(id,8);
        legacy.putInt("version",1);
        legacy.put("magnet",positions);
        var lookup=h.getLevel().registryAccess();
        var first=Progress.load(legacy,lookup);
        var saved=first.save(new net.minecraft.nbt.CompoundTag(),lookup);
        var stats=saved.getCompound("players").getCompound(id);
        h.assertTrue(stats.getInt("move")==100,"Legacy magnetic mastery lost");
        stats.putInt("output",88);stats.putString("equipped","scan");stats.putInt("scan",50);
        var reload=Progress.load(saved,lookup).save(new net.minecraft.nbt.CompoundTag(),lookup);
        var result=reload.getCompound("players").getCompound(id);
        h.assertTrue(result.getInt("output")==88 && result.getInt("scan")==50 &&
            result.getString("equipped").equals("scan"),"Lost output, progress or loadout");
        h.succeed();
    }
}

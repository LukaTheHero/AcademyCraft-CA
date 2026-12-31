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
        for(boolean earth:new boolean[]{false,true}) {
            h.assertTrue(Electromaster.allowed(Blocks.IRON_BLOCK.defaultBlockState(),earth),"Iron must lift");
            h.assertTrue(Electromaster.allowed(Blocks.DIRT.defaultBlockState(),earth)==earth,"Soil gate");
            h.assertTrue(Electromaster.allowed(Blocks.STONE.defaultBlockState(),earth)==earth,"Stone gate");
            h.assertTrue(!Electromaster.allowed(Blocks.CHEST.defaultBlockState(),earth),"Containers");
            h.assertTrue(!Electromaster.allowed(Blocks.BEDROCK.defaultBlockState(),earth),"Bedrock");
        }
        h.assertTrue(!Blocks.STONE.defaultBlockState().is(Magnet.SLUG) &&
            !Blocks.IRON_ORE.defaultBlockState().is(Magnet.SLUG) && Blocks.COPPER_BLOCK.defaultBlockState().is(Magnet.SLUG),"Ammo filter");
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
        var held=new Progress.Cargo(from,block,w.dimension().location().toString());
        w.setBlockAndUpdate(to,Blocks.CHEST.defaultBlockState());
        h.assertTrue(!Magnet.place(p,held,to,Direction.UP),"Overwrote chest");
        h.assertTrue(w.getBlockState(to).is(Blocks.CHEST),"Lost chest");
        w.setBlockAndUpdate(to,Blocks.AIR.defaultBlockState());
        h.assertTrue(Magnet.place(p,held,to,Direction.UP),"Placement failed");
        h.assertTrue(w.getBlockState(to)==block,"State mismatch");
        h.assertTrue(!Magnet.place(p,held,to,Direction.UP),"Overwrote prior landing");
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
        Discharge.flood(p,start,start.getCenter(),20,power.damage(),new Lightning(p));
        h.assertTrue(near.getHealth()==near.getMaxHealth()-power.damage(),"Reduced damage near impact");
        h.assertTrue(far.getHealth()==far.getMaxHealth()-power.damage(),"Reduced damage 19 blocks away");
        h.assertTrue(beyond.getHealth()==beyond.getMaxHealth(),"Water damage crossed 20 blocks");
        h.assertTrue(other.getHealth()==other.getMaxHealth(),"Water jumped pools");
        h.assertTrue(dry.getHealth()==dry.getMaxHealth(),"Dry entity damaged");
        h.succeed();
    }
    @GameTest(template="field_room") public static void training(GameTestHelper h) {
        var r=new Progress.Record();
        h.assertTrue(!r.available(Node.CAPACITY) && Node.ARC.has(r.nodes),"Starter");
        r.xp=Node.MAX_XP;
        for(Node n:new Node[]{Node.OUTPUT,Node.RETURN,Node.TEMPO,Node.RESERVE,Node.EARTH,Node.CORE,Node.RAIL}) {
            h.assertTrue(r.available(n),"Broken path to "+n);r.nodes|=n.bit();
        }
        h.assertTrue(!Node.MOVE.has(r.nodes) && !Node.STRIKE.has(r.nodes),"Forced another skill");
        h.assertTrue(!r.available(Node.SIEGE) && !r.available(Node.NOVA),"Skipped modifier");
        h.assertTrue(Node.capacity(r.nodes)==1 && Node.capacity(Node.FULL)==4,"Capacity");
        for(Node n:Node.ALL) if(r.available(n)) r.nodes|=n.bit();
        h.assertTrue(r.nodes==Node.FULL && Node.points(r.nodes,r.xp)==0,"Max tree");
        h.succeed();
    }
    @GameTest(template="field_room") public static void outputCurve(GameTestHelper h) {
        var min=new Discharge.Setting(-1);
        var normal=new Discharge.Setting(20);
        var max=new Discharge.Setting(255);
        h.assertTrue(min.cost()==40 && normal.cost()==90 && max.cost()==290,"CP curve");
        h.assertTrue(normal.range()==15 && normal.damage()==7 && normal.spread()==10,"Default balance");
        h.assertTrue(max.damage()==19 && max.spread()==20 && max.range()==35,"Max output");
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
        Discharge.chain(p,first,new Discharge.Setting(20),new Lightning(p),(from,to) -> {});
        h.assertTrue(first.getHealth()==3,"Direct damage");
        h.assertTrue(candidate.getHealth()<candidate.getMaxHealth(),"Chain failed at 10 blocks");
        h.assertTrue(beyond.getHealth()==beyond.getMaxHealth(),"Extra chain");
        h.assertTrue(sheltered.getHealth()==sheltered.getMaxHealth(),"Arc passed through stone");
        Discharge.chain(p,beyond,new Discharge.Setting(20,Node.START,1000,0),new Lightning(p),
            (from,to) -> h.assertTrue(false,"Zero chain distance still chained"));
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
        h.assertTrue(stats.getCompound("nodes").getBoolean("SAND"),"Legacy Iron Sand lost");
        stats.putInt("output",88);stats.putInt("count",3);stats.putBoolean("nova",true);
        var reload=Progress.load(saved,lookup).save(new net.minecraft.nbt.CompoundTag(),lookup);
        var result=reload.getCompound("players").getCompound(id);
        h.assertTrue(result.getInt("output")==88 && result.getInt("count")==3 && result.getBoolean("nova"),"Lost settings");
        h.succeed();
    }

    @GameTest(template="field_room") public static void developer(GameTestHelper h) {
        var w=h.getLevel();var pos=h.absolutePos(new BlockPos(3,2,3));
        var pod=DeveloperBlock.developer.defaultBlockState();
        w.setBlockAndUpdate(pos,pod);
        DeveloperBlock.developer.setPlacedBy(w,pos,pod,null,net.minecraft.world.item.ItemStack.EMPTY);
        h.assertTrue(DeveloperBlock.foot(w,pos.north()).equals(pos),"Unlinked head");
        w.setBlockAndUpdate(pos.north(),Blocks.AIR.defaultBlockState());
        h.assertTrue(w.getBlockState(pos).isAir(),"Orphan pod");
        h.succeed();
    }
    @GameTest(template="field_room") public static void infinity(GameTestHelper h) {
        Flux f=new Flux();f.infinite=true;f.nodes=Node.FULL;
        for(int i=0;i<40;i++) f.spend(650,80);
        h.assertTrue(f.cp==1500 && f.heat==0 && f.lockout==0,"Infinite mode");
        f.infinite=false;f.spend(100,50);
        h.assertTrue(f.cp==1415 && f.heat==40,"Cost modifiers");
        h.succeed();
    }
    @GameTest(template="pool") public static void excavation(GameTestHelper h) {
        var w=h.getLevel();var p=h.makeMockServerPlayerInLevel();
        BlockPos src=h.absolutePos(new BlockPos(2,2,4));
        p.moveTo(src.getX()+.5,src.getY(),src.getZ()+.5,-90,0);
        p.getAbilities().mayBuild=true;
        var hit=src.above();
        for(int i=4;i<=14;i++) w.setBlockAndUpdate(hit.east(i),Blocks.STONE.defaultBlockState());
        w.setBlockAndUpdate(hit.east(9),Blocks.CHEST.defaultBlockState());
        w.setBlockAndUpdate(hit.east(2),Blocks.SHORT_GRASS.defaultBlockState());
        Magnet.tunnel(p,1);
        h.assertTrue(w.getBlockState(hit.east(5)).isAir(),"No tunnel");
        h.assertTrue(w.getBlockState(hit.east(9)).is(Blocks.CHEST) && w.getBlockState(hit.east(13)).is(Blocks.STONE),"Crossed protected core");
        h.succeed();
    }

    @GameTest(template="field_room") public static void alphaTwoImport(GameTestHelper h) {
        var lookup=h.getLevel().registryAccess();
        String id=java.util.UUID.randomUUID().toString();
        var saved=new net.minecraft.nbt.CompoundTag();
        var players=new net.minecraft.nbt.CompoundTag();
        var old=new net.minecraft.nbt.CompoundTag();
        old.putInt("arc",80);old.putInt("rail",0);old.putInt("output",72);
        players.put(id,old);saved.put("players",players);saved.putInt("version",2);
        var upgraded=Progress.load(saved,lookup).save(new net.minecraft.nbt.CompoundTag(),lookup);
        var record=upgraded.getCompound("players").getCompound(id);
        var nodes=record.getCompound("nodes");
        h.assertTrue(nodes.getBoolean("RAIL") && nodes.getBoolean("CORE") && !nodes.getBoolean("SIEGE"),"Wrong imported branch");
        h.assertTrue(record.getInt("output")==72 && record.getInt("xp")>=7*Node.PER_POINT,"Legacy points or slider lost");
        h.succeed();
    }

    @GameTest(template="field_room") public static void sharedXp(GameTestHelper h) {
        var p=new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(),
            new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"SurvivalTester"));
        var r=Progress.record(p);r.discipline=1;
        p.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        h.assertTrue(!p.isCreative(),"Test player must earn Survival XP");
        r.nodes=Node.START;r.xp=0;
        Progress.train(p,Skill.ARC);Progress.train(p,Skill.ARC);Progress.train(p,Skill.ARC);
        h.assertTrue(r.xp==30 && r.available(Node.CURRENT) && r.available(Node.OUTPUT),"Arc did not fund other branches");
        h.assertTrue(!Progress.unlock(p,Node.RAIL),"Skipped global requirements");
        h.assertTrue(Progress.unlock(p,Node.OUTPUT) && !Progress.unlock(p,Node.CURRENT),"Spent the same point twice");
        Progress.grant(p,Integer.MAX_VALUE);
        h.assertTrue(r.xp==Node.MAX_XP,"XP cap");
        h.succeed();
    }

    @GameTest(template="field_room") public static void cargoRecovery(GameTestHelper h) {
        var w=h.getLevel();var lookup=w.registryAccess();
        var p=h.makeMockServerPlayerInLevel();
        var r=Progress.record(p);r.discipline=1;
        r.nodes=Node.FULL;
        var pos=h.absolutePos(new BlockPos(3,2,3));
        var copper=new Progress.Cargo(pos,Blocks.COPPER_BLOCK.defaultBlockState(),w.dimension().location().toString());
        r.cargo.add(copper);
        h.assertTrue(Magnet.ammo(p),"Rejected pure metal");
        r.cargo.add(new Progress.Cargo(pos.east(),Blocks.DIRT.defaultBlockState(),copper.dimension()));
        h.assertTrue(!Magnet.ammo(p),"Treated mixed earth and metal as ammo");
        r.cargo.removeLast();
        var tag=new net.minecraft.nbt.CompoundTag();
        var store=w.getServer().overworld().getDataStorage().get(new net.minecraft.world.level.saveddata.SavedData.Factory<>(
            Progress::new,Progress::load,null),Protocol.ID+"_training");
        var data=Progress.load(store.save(tag,lookup),lookup).save(new net.minecraft.nbt.CompoundTag(),lookup);
        var item=data.getCompound("players").getCompound(p.getUUID().toString()).getList("cargo",10).getCompound(0);
        h.assertTrue(item.getLong("pos")==pos.asLong() && item.getCompound("state").getString("Name").equals("minecraft:copper_block"),"Lost cargo");
        r.cargo.clear();
        h.succeed();
    }

    @GameTest(template="field_room") public static void classTree(GameTestHelper h){
        var r=new Progress.Record();
        h.assertTrue(r.discipline==0,"Assigned a class on first join");
        r.select(1);r.nodes|=Node.OUTPUT.bit();r.xp=30;
        r.select(3);h.assertTrue(r.nodes==Node.START && r.xp==0,"XP leaked to another class");
        r.xp=90;r.select(0);r.select(1);
        h.assertTrue(r.xp==30 && Node.OUTPUT.has(r.nodes),"Forgot Electromancer progress");
        r.select(3);h.assertTrue(r.xp==90,"Forgot Teleporter progress");
        h.succeed();
    }
    @GameTest(template="field_room") public static void powerGrid(GameTestHelper h) {
        var w=h.getLevel();var pos=h.absolutePos(new BlockPos(4,3,4));
        var state=DeveloperBlock.developer.defaultBlockState();
        w.setBlockAndUpdate(pos,state);DeveloperBlock.developer.setPlacedBy(w,pos,state,null,net.minecraft.world.item.ItemStack.EMPTY);
        var cap=net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK;
        var a=w.getCapability(cap,pos,net.minecraft.core.Direction.WEST);
        var b=w.getCapability(cap,pos.north(),net.minecraft.core.Direction.EAST);
        h.assertTrue(a!=null && b!=null,"No RF port");
        h.assertTrue(a.receiveEnergy(3500,true)==3500 && b.getEnergyStored()==0,"Simulation mutated pod");
        a.receiveEnergy(3500,false);h.assertTrue(b.getEnergyStored()==3500,"Separate power pools");
        h.assertTrue(b.extractEnergy(500,false)==500 && a.getEnergyStored()==3000,"Bad extraction");
        h.assertTrue(Grid.at(w,pos).spend(3000) && !Grid.at(w,pos).spend(1),"RF overdraft");
        w.setBlockAndUpdate(pos.west(),Grid.units.get("node_basic").get().defaultBlockState());
        var node=Grid.at(w,pos.west());node.battery.receiveEnergy(500,false);
        node.export(pos,net.minecraft.core.Direction.WEST,250);
        h.assertTrue(a.getEnergyStored()==250 && node.battery.getEnergyStored()==250,"Transfer lost RF");
        h.succeed();
    }
    @GameTest(template="field_room") public static void bioelectricity(GameTestHelper h){
        var p=h.makeMockServerPlayerInLevel();var s=new Electromaster.Session();
        var damage=net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE;
        double base=p.getAttributeValue(damage);s.body=100;s.flux.nodes=Node.FULL;
        Progress.record(p).tuning[Tuning.FORCE.ordinal()]=100;
        Enhancement.apply(p,s);Enhancement.apply(p,s);
        h.assertTrue(p.getAttributeValue(damage)==base+13 && p.getActiveEffects().isEmpty(),"Repeated or potion bonus");
        Enhancement.clear(p,s);h.assertTrue(p.getAttributeValue(damage)==base,"Damage stuck");
        h.succeed();
    }
    @GameTest(template="field_room") public static void charged(GameTestHelper h){
        var p=h.makeMockServerPlayerInLevel();
        var mob=h.spawn(net.minecraft.world.entity.EntityType.CREEPER,4,2,4);
        var rod=mob.blockPosition().east();
        h.getLevel().setBlockAndUpdate(rod,Blocks.LIGHTNING_ROD.defaultBlockState());
        new Lightning(p).impact(mob.position());
        h.assertTrue(mob.isPowered(),"Lightning did not charge creeper");
        h.assertTrue(h.getLevel().getBlockState(rod).getValue(net.minecraft.world.level.block.LightningRodBlock.POWERED),"Lightning rod failed");
        h.succeed();
    }
    @GameTest(template="field_room") public static void adjustableWater(GameTestHelper h){
        var w=h.getLevel();var start=h.absolutePos(new BlockPos(3,3,3));
        for(int i=0;i<9;i++)w.setBlockAndUpdate(start.east(i),Blocks.WATER.defaultBlockState());
        var shortWave=new Discharge.Water(w,start,start.getCenter(),3);
        var longWave=new Discharge.Water(w,start,start.getCenter(),9);
        var box=new net.minecraft.world.phys.AABB(start.east(6));
        h.assertTrue(!shortWave.touches(w,box) && longWave.touches(w,box),"Water radius ignored");
        w.setBlockAndUpdate(start.east(4),Blocks.STONE.defaultBlockState());
        h.assertTrue(!new Discharge.Water(w,start,start.getCenter(),9).touches(w,box),"Current crossed dry land");
        h.succeed();
    }

    @GameTest(template="field_room") public static void allBranches(GameTestHelper h) {
        for(int id=1;id<=4;id++){
            var r=new Progress.Record();r.select(id);r.xp=Node.MAX_XP;
            for(int i=0;i<9;i++)for(var n:Node.ALL)
                if(r.available(n) && n.skill==null && Discipline.root(n)==null)r.nodes|=n.bit();
            for(var k:Skill.ALL)h.assertTrue(k==Skill.ARC || r.available(k.node()),"Active depends on another active");
            for(int i=0;i<9;i++)for(var n:Node.ALL)if(r.available(n))r.nodes|=n.bit();
            h.assertTrue(r.nodes==Node.FULL && Node.points(r.nodes,r.xp)==0,"Dead end in "+Discipline.names[id]);
        }
        h.succeed();
    }
    @GameTest(template="field_room") public static void portable(GameTestHelper h) {
        var portable=Grid.parts.get("developer_portable").get().getDefaultInstance();
        var battery=Grid.power(portable);
        h.assertTrue(battery!=null && battery.receiveEnergy(9000,false)==9000,"Portable charge failed");
        var copy=portable.copy();
        h.assertTrue(Grid.power(copy).getEnergyStored()==9000 && Grid.power(copy).extractEnergy(5000,false)==5000,
            "Portable charge not retained or failed lesson");
        h.assertTrue(battery.getEnergyStored()==9000,"Shared device state");
        h.succeed();
    }
    @GameTest(template="field_room") public static void sliderGates(GameTestHelper h) {
        var settings=Tuning.defaults();java.util.Arrays.fill(settings,100);
        h.assertTrue(Tuning.JUMP.get(settings,Node.START)==35 && Tuning.JUMP.get(settings,Node.FULL)==100,"Motor gate");
        h.assertTrue(Tuning.STORM.get(settings,Node.FULL)==16 && Tuning.SPREAD.get(settings,Node.FULL)==24,"Slider maximum");
        h.assertTrue(Tuning.STORM.get(settings,Node.STORM.bit())==10,"Eye bypassed");
        h.succeed();
    }
    @GameTest(template="field_room") public static void sessionOverride(GameTestHelper h) {
        var player=new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(),
            new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"TreeTester"));
        var r=Progress.record(player);
        h.assertTrue(Progress.nodes(player)==0,"Class selected at spawn");
        r.select(1);r.xp=30;
        h.assertTrue(Progress.nodes(player)==Node.START,"Creative automatically learned powers");
        Progress.unlock(player,Node.OUTPUT);
        long original=r.nodes;
        Electromaster.infinite(player,true);
        h.assertTrue(Progress.nodes(player)==Node.FULL,"Override incomplete");
        Progress.train(player,Skill.RAIL);
        Electromaster.infinite(player,false);
        h.assertTrue(Progress.nodes(player)==original && r.xp==30,"Override corrupted progression");
        Electromaster.leave(player);h.succeed();
    }
}

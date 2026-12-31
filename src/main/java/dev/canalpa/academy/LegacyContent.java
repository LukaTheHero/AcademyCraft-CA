package dev.canalpa.academy;

import java.util.Set;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.*;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.neoforged.neoforge.event.LootTableLoadEvent;

final class LegacyContent {
    static final Set<String> CHESTS=Set.of("chests/abandoned_mineshaft","chests/desert_pyramid",
        "chests/jungle_temple","chests/simple_dungeon","chests/stronghold_library");
    static void loot(LootTableLoadEvent e){
        var key=e.getName();
        if(!key.getNamespace().equals("minecraft") || !CHESTS.contains(key.getPath()))return;
        // Four rolls. Each has a 10% chance of a uniformly selected Induction Factor.
        var pool=LootPool.lootPool().name("academycraft_ca:factors").setRolls(ConstantValue.exactly(4))
            .add(EmptyLootItem.emptyItem().setWeight(36));
        for(int i=1;i<Training.FACTORS.length;i++)pool.add(LootItem.lootTableItem(Grid.parts.get(Training.FACTORS[i]).get()));
        e.getTable().addPool(pool.build());
    }
}

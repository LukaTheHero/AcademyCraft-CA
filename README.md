# AcademyCraft-CA

**Canalpa Edition** is an independent, unofficial reimagining of [AcademyCraft](https://github.com/LambdaInnovation/AcademyCraft) for **Minecraft 1.21.1** on **NeoForge**.

AcademyCraft was my favorite Minecraft mod of all time. I started Canalpa Edition to bring its superpowers to modern Minecraft, rethink how players learn and use them, and add new abilities of my own.

**The mod and all its content will always be free.** I will never sell downloads, items, or abilities.

## Electromaster · 0.2.0-alpha.2

Start in a fresh Minecraft 1.21.1 single-player world. Creative unlocks all nine skills for testing. Survival starts with Arc Generation. Use **J** to open the skill tree. Select a node for its requirements, or switch to Loadout and equip an auxiliary power on **H**. Rebind the keys in Minecraft's Controls menu.

| Control | Skill | Action |
| --- | --- | --- |
| **G** | Arc Generation | Tap to cast. Drag the power slider in J or use the left and right arrows while Arc is selected. |
| **V** | Magnet Manipulation | Tap on metal within 12 blocks, then on another surface. Sneak + V releases the lock. |
| **B** | Railgun | Hold for one second with an iron ingot or block in your main hand, then release. Creative allows empty-handed shots. |
| **Right-click**, then **B** | Railgun Coin | Toss a coin from your main hand and tap B as it falls. Watch for FIRE. A successful shot deals 50 damage over up to 60 blocks. Missing or sneaking returns the coin. |
| **H** | Current Charging | Aim at a Developer within six blocks to convert 60 CP to one charge. Sneak to recover 40 CP per charge. |
| **H** | Magnet Movement | Pull toward a metal anchor within 18 blocks and gain brief slow falling. |
| **H** | Metal Detection | Highlight up to 24 nearby metal blocks for five seconds, even through rock. |
| **H** | Bioelectricity Enhancement | Boost speed, jumping, strength, resistance and healing for 12 seconds. |
| **H** | Thunder Bolt | Strike a target within 24 blocks and slow nearby hostiles. |
| **H** | Thunderfall | Mark a point up to 38 blocks away. Two seconds later a storm strikes a seven-block radius. Press H again to cancel. |

### Arc Generation

The server checks the output setting, CP, line of sight and hits. The maximum number of jumps is a cap. Each jump gets a separate roll, deals 75% damage and can only hit a new target. Full strain temporarily disables powers. Rest to cool down and regenerate CP.

| Output | CP | Damage | Reach | Chance per jump | Jump radius | Max jumps |
| --- | --- | --- | --- | --- | --- | --- |
| 0% | 40 | 4 | 10 | 20% | 10 | 1 |
| 20% default | 90 | 7 | 15 | 35% | 10 | 1 |
| 100% | 290 | 19 | 35 | 95% | 20 | 5 |

**Watch your footing.** Strike the water itself to deal full direct-hit damage to living entities touching the connected water within 20 blocks, including yourself. Armor, invulnerability and server PvP rules still apply. The search follows adjoining water cells within the impact area and skips unloaded chunks. A separate pool stays safe.

### Ability Developer

Craft the machine in a crafting table using this pattern. The coin recipe is shapeless and gives eight coins for one copper ingot and one gold nugget.

| | | |
| --- | --- | --- |
| Iron ingot | Nether quartz | Iron ingot |
| Copper ingot | Amethyst shard | Copper ingot |
| Iron ingot | Redstone dust | Iron ingot |

1. Place the Developer. Use redstone dust on it to add up to three charge, with a maximum of 15. Open it with an empty hand.
2. Cast Arc three times to reach 30% proficiency. Select Current Charging and click Learn. Stay within six blocks until the lesson completes. You can close the menu to watch the machine.
3. Deposit charge with H seven times to reach 70% proficiency. Learn Magnet Movement and practice five pulls to qualify for Magnet Manipulation.
4. Follow the prerequisites in the tree. Learn a skill in the preceding tier before advancing. A lesson costs one charge per tier. Creative calibration previews the animation free of charge.

Practice normally adds 10 percentage points. Magnet Manipulation uses successful placements instead. Every two moves raise magnetic mastery by one level. After eight, traces of iron sand in earth and rock let you lift dirt, grass blocks, granite, deepslate or cobblestone. Moving metal costs 140 CP. Earth and rock take 190 CP. Containers and fluids are excluded. See the [metal](common/src/main/resources/data/academycraft_ca/tags/block/conductors.json) and [earth](common/src/main/resources/data/academycraft_ca/tags/block/iron_sand.json) tags.

### Optional shader lighting

The tested Fabric setup uses Iris 1.8.8, [Complementary Reimagined r5.5.1](https://modrinth.com/shader/complementary-reimagined/version/sAAjYvFB) and [Euphoria Patches 1.6.5](https://modrinth.com/mod/euphoria-patches/version/iNh08beL). Install the shader zip and the matching patcher for your loader. Select **ComplementaryReimagined_r5.5.1 + EuphoriaPatches_1.6.5** in Iris. Keep FX on Full.

The mod adds colored light and a depth-aware halo to this specific pack in memory. No shader files are bundled or overwritten. Other setups retain the standard geometry and particles. FX Low disables the additional lighting and reduces detail. The shader approximates up to three simultaneous light sources. Surfaces can receive some light through thin walls. The effects never place light blocks or change mob spawning.

### Scope

This alpha covers the Electromaster category and a single Developer. Use a disposable world. Previous alpha magnetic placement progress is preserved. There is no 1.12.2 save migration. Training, loadout and power output are stored per player in the world. HUD and FX choices last for the current client session.

### Building from source

Use JDK 21 and the included Gradle wrapper. The main target is NeoForge 21.1.268 for Minecraft 1.21.1.

```sh
./gradlew build
./gradlew runGameTestServer
```

The NeoForge jar appears in `build/libs`. The optional Fabric single-player test build uses Fabric Loader 0.18.3 and Fabric API 0.116.7 for 1.21.1. Build it with `./gradlew -p fabric build` and find the remapped jar in `fabric/build/libs`. Install only the jar for your loader. Use `gradlew.bat` on Windows.

Both targets compile the same code from `common`. The Fabric adapter restricts block relocation to an integrated single-player server. Dedicated multiplayer, NeoForge with active shaders, and third-party claim integrations still need testing.

## In memory of WeAthFoLD

Thank you to [WeAthFoLD](https://github.com/WeAthFoLD), Lambda Innovation, and everyone who helped create the original [AcademyCraft](https://github.com/LambdaInnovation/AcademyCraft). Thank you also to [yor42 and the AcademyCraft-UES contributors](https://github.com/yor42/AcademyCraft-UES) for keeping the mod running.

## License

Original work in AcademyCraft-CA is licensed under the [GNU General Public License v3.0](LICENSE).

[Inter and Inter Display](https://github.com/rsms/inter/releases/tag/v4.1) are distributed under the [SIL Open Font License 1.1](common/src/main/resources/assets/academycraft_ca/type/license.txt).

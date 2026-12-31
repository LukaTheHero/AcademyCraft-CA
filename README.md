# AcademyCraft-CA

**Canalpa Edition** is an independent, unofficial reimagining of [AcademyCraft](https://github.com/LambdaInnovation/AcademyCraft) for **Minecraft 1.21.1** on **NeoForge**.

AcademyCraft was my favorite Minecraft mod of all time. I started Canalpa Edition to bring its superpowers to modern Minecraft, rethink how players learn and use them, and add new abilities of my own.

**The mod and all its content will always be free.** I will never sell downloads, items, or abilities.

## Electromaster · 0.3.0-alpha.3

Test in a disposable Minecraft 1.21.1 world. **Mass Driver permanently removes terrain, even with infinite mode on.** In Creative, find the Ability Developer and Railgun Coin under the AcademyCraft tab with the gold coin icon. All nine powers and their passives are active in Creative. Survival starts with Arc Generation alone.

### Controls

Press **J** to open the passive tree. Drag to pan, scroll to zoom and right-click to reset the view. The Arsenal lists all nine controls. Rebind them under Minecraft Controls → AcademyCraft. Your HUD and menus follow the new bindings.

| Default | Skill | Action |
| --- | --- | --- |
| G | Arc Generation | Tap to fire. Select Arc in J to adjust the power slider. |
| H | Current Charging | Aim at a Developer within six blocks to deposit charge. Sneak to draw CP back. |
| Z | Magnet Movement | Pull toward a metal anchor. Slow falling cushions your landing. |
| V | Magnet Manipulation | Lift blocks immediately. Aim and tap again to throw. Sneak + V returns them. |
| N | Metal Detection | Highlight up to 24 conductors through walls. |
| I | Bioelectricity Enhancement | Gain speed, jump height, strength, resistance and regeneration. |
| Y | Thunder Bolt | Strike a target and slow nearby enemies. Pulse Inversion replaces the bolt with a shockwave. |
| B | Railgun | Hold a Railgun Coin in your main hand. Right-click or tap B to toss, then tap B at **FIRE**. |
| U | Thunderfall | Mark a point for a delayed storm. Tap again to cancel. |

### The 42-node circuit

All powers earn shared Electromaster XP in Survival. Every 30 XP grants a point. At 1,200 XP you can buy every remaining node. Awakening and Arc Generation are free. There are no loadout slots or per-skill proficiency bars.

Follow the central circuit to reach higher tiers. Pick either route through each diamond. Each active power connects directly to a global node, so you can learn Railgun without learning Thunder Bolt. Each power opens its own modifiers. Buy passives directly in J. To learn an active skill you also need a connected Developer and one charge per skill tier.

For example, cast Arc three times, then spend your first point on Capacitor or Amplifier. Spend the next on Induction. With your third point, you can learn Magnet Manipulation at a Developer with two charge. You can skip Current Charging and Magnet Movement entirely.

**Pulse Inversion** is the one switchable alternate. Unlock Thunder Bolt → Paralysis → Pulse Inversion, then select the last node to toggle a 360° electric wave with knockback. All other modifiers apply automatically when their conditions are met.

### Magnetic projectiles

Select Lift in the tree or Magnet Manipulation in the Arsenal. Twin Poles raises the block limit to two, and Salvo raises it to four. Adjust the slider or use the arrow keys to choose how many adjacent blocks to lift. A volley takes compatible blocks from the same group. Each extra block adds 45 CP to the base cost. A held group has no time limit.

Throws damage mobs along the flight path. Blocks settle behind a hit target or against the first solid surface. If placement fails, they return to their origin or drop as items. Cancel, disconnect or change dimensions to return held cargo. Containers and fluids cannot be lifted.

Iron Sand lets you manipulate [soil and stone](common/src/main/resources/data/academycraft_ca/tags/block/iron_sand.json) using trace iron particles. These materials work as projectiles and movement anchors. They can never power Railgun.

### Railgun and Mass Driver

A copper ingot and a gold nugget make eight coins in a shapeless recipe. The firing window is 0.9 to 1.7 seconds after tossing. Missing the window or sneaking returns the coin. A normal Survival shot consumes one coin. Even Creative and infinite mode require a coin for a normal shot.

Mass Driver is a conditional combo. Learn Railgun → Linear Motor → Mass Driver, and learn Magnet Manipulation on its own branch. Lift [solid metal blocks](common/src/main/resources/data/academycraft_ca/tags/block/mass_driver.json) with V, hold B for at least one second and release within five seconds. The shot consumes the metal and bores a tunnel. The more blocks you load, the wider and longer it cuts. Iron, copper and gold work, as do blocks in supported modded storage tags such as aluminum. Ore, dirt and stone do not qualify.

The [terrain tag](common/src/main/resources/data/academycraft_ca/tags/block/excavatable.json) includes stone and cobblestone. **This can damage buildings.** The shot stops at non-excavatable blocks on its centerline. It does not distinguish natural terrain from player-placed blocks.

### Operator testing

- `/academycraft infmode on` gives the executing player unlimited CP, no strain or skill cooldowns, free Developer lessons and reusable ammunition. Mass Driver returns the metal, but the tunnel remains. Unlock requirements, timing windows and physical ammunition checks still apply.
- `/academycraft infmode off` restores normal costs. The setting is temporary and clears on disconnect.
- `/academycraft xp 1200` grants up to the full class XP cap. Use any whole number from 1 to 1200. XP persists and you still choose the nodes.

These commands require permission level 2 or higher. Enable cheats in a single-player test world.

### Arc Generation

The table shows base values before passives. The server checks the output setting, CP, line of sight and hits. The maximum number of jumps is a cap. Each jump gets a separate roll, deals 75% damage and can only hit a new target. Full strain temporarily disables powers. Rest to cool down and regenerate CP.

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

Place the sleeping pod with space for two blocks in the direction you face. Right-click either half with redstone dust to add up to three charge, capped at 15. Open with an empty hand, select the desired skill and choose Learn. Stay within six blocks while it scans. Closing the menu lets you watch the animation. Creative calibration replays the scan for free.

### Optional shader lighting

The tested Fabric setup uses Iris 1.8.8, [Complementary Reimagined r5.5.1](https://modrinth.com/shader/complementary-reimagined/version/sAAjYvFB) and [Euphoria Patches 1.6.5](https://modrinth.com/mod/euphoria-patches/version/iNh08beL). Install the shader zip and the matching patcher for your loader. Select **ComplementaryReimagined_r5.5.1 + EuphoriaPatches_1.6.5** in Iris. Keep FX on Full.

The mod adds colored light and a depth-aware halo to this specific pack in memory. No shader files are bundled or overwritten. Other setups retain the standard geometry and particles. FX Low disables the additional lighting and reduces detail. The shader approximates up to three simultaneous light sources. Surfaces can receive some light through thin walls. The effects never place light blocks or change mob spawning.

### Scope

Electromaster is the only playable class in this alpha. Earlier Canalpa Edition progress imports known skills, prior practice and Iron Sand where earned. Break and place old one-block Developers again to obtain the full pod. There is no 1.12.2 save migration. Nodes, class XP, sliders and Pulse Inversion are stored per player in the world. HUD and FX choices last for the current client session.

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

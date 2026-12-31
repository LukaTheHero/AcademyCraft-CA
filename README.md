# AcademyCraft-CA

**Canalpa Edition** is an independent, unofficial reimagining of [AcademyCraft](https://github.com/LambdaInnovation/AcademyCraft) for **Minecraft 1.21.1** on **NeoForge**.

AcademyCraft was my favorite Minecraft mod of all time. I started Canalpa Edition to bring its superpowers to modern Minecraft, rethink how players learn and use them, and add new abilities of my own.

**The mod and all its content will always be free.** I will never sell downloads, items, or abilities.

## Field test · 0.5.0-alpha.5

**Minecraft 1.21.1 • NeoForge 21.1.268 • Java 21**

You can play in Survival without commands. Use a disposable world when testing destructive skills. **Mass Driver, Meltdowner and other terrain skills can permanently remove blocks, even in infinite mode.** Back up older worlds before upgrading. There is no 1.12 save migration.

New players begin without a class, including in Creative. Place an Ability Developer with three blocks of length and three blocks of clearance. Replace old two-part stations to see the full model. Existing stations retain their energy until broken.

Supply 3,500 RF to a normal Developer. Open it with an empty hand and choose **Awaken**. Keep the menu open until training finishes. A random class is assigned unless you carry an Induction Factor. The first eligible factor in your inventory is consumed on completion. Look for factors in mineshafts, dungeons, jungle and desert temples and stronghold libraries. Each chest rolls four independent 10% chances.

For a full Electromancer test, run

```mcfunction
/academycraft class electromancer
/academycraft infmode on
```

The other class arguments are `meltdowner`, `teleporter`, `vectormanipulator` and `noclass`. Use Tab for completion. Operator permission level 2 is required. Infinite mode temporarily enables the whole tree and removes CP and strain limits. Cooldowns still apply. It still requires ammunition. Use `/academycraft infmode off` to return to earned progress. The override ends with the player session.

### Operator commands

Use `/aim help` or `/aimp <player> help`. The commands include `cat`, `catlist`, `skills`, `learned`, `learn`, `unlearn`, `learn_all`, `reset`, `level`, `fullcp`, `exp`, `cd_clear`, `maxout`, `cheats_on` and `cheats_off`. Tab completes skill IDs. `exp` reads or sets shared class XP. `reset` clears the selected class and retains saved class progress. `maxout` changes saved progression permanently. Use `/acach <id> [player]` to award one of the 16 milestones.

## Unlocking abilities

* **J** opens the Developer screen only in Creative or infinite mode. In Survival, use the station or a charged portable Developer. Drag to pan, scroll to zoom, right-click to reset. **C** toggles the compact HUD and **F** toggles simpler effects while the screen is open.
* Each class has a starter power and earns its own XP. Every 30 XP gives one point. For testing, operators can use `/academycraft xp 90`. Switching classes retains earned progress.
* Spend points at a Developer. Class levels 2 to 5 require 40, 80, 120 and 200 cumulative XP. Select the level button to begin. A new class or level costs five stimulation cycles per target level. Learning a power costs one point and 3, 5, 7, 11 or 15 cycles according to tier. The portable, normal and advanced devices use 750, 700 and 600 RF per cycle respectively. Each cycle lasts 25, 20 or 15 ticks. A portable device holds 10,000 RF.
* To change class from level 3 or higher, hold a Magnetic Coil, carry a factor for another class and use an Advanced Developer. The change consumes both items, takes ten cycles per current level and starts the target class one level lower with a fresh tree. **This replaces previous progress in the target class.**
* Every learned skill is active on its own key. Change bindings in Controls under AcademyCraft. The ability list and HUD display your bindings. **R** opens QuickTune. Toggle terrain destruction per learned destructive skill and class. Select a tab and drag or scroll. Pulse Inversion and Stormfront can be toggled after purchase.

* Ordinary skills fire once per press. Hold Current Charging or Arc with Live Current to repeat. Charging a Mass Driver still requires holding and releasing the key. Cooldowns use original AcademyCraft values where comparable. The original mastery curves now follow modifier purchases. Skills with different timing or no matching cooldown use provisional values.

## Default controls

| Key | Electromancer | Meltdowner | Teleporter | Vector Manipulator |
| --- | --- | --- | --- | --- |
| G | Arc Generation | Electron Bomb | Threatening Teleport | Directed Shock |
| H | Current Charging | Mining Ray | Penetrate Teleport | Ground Shock |
| Z | Magnet Movement | Scatter Bomb | Mark Teleport | Vector Acceleration |
| V | Magnet Manipulation | Light Shield | Shift Teleport | Vector Deviation |
| N | EM-Vision | Jet Engine | Location Teleport | Directed Blastwave |
| I | Bioelectricity Enhancement | Ray Barrage | Flashing | Storm Wing |
| Y | Thunder Bolt | Expert Mining Ray | Flesh Ripping | Blood Retrograde |
| B | Railgun | Meltdowner | Spatial Exchange | Vector Reflection |
| U | Thunderfall | Electron Missile | Event Horizon | Plasma Cannon |

### Electromancer

- Press **N** for EM-Vision. It desaturates the scene, highlights ore deposits and shows electric silhouettes of living targets and projectiles through walls. Press again to cancel. Range starts at 15 blocks and duration at 10 seconds. This can show only information sent by the server.

- Arc seeks a target close to the impact point. Chain reach is deterministic. Set it to zero to stop jumps. Live Current enables sustained fire. Water conducts Arc, Thunder Bolt and Thunderfall through connected wet blocks in all directions. The caster can be hit. Output and radius affect the size of the water discharge.
- Hold H to send RF into an accepting machine face within six blocks. Sneak to draw RF back into CP. Tune running, jump, melee, armor and toughness with Motor Cortex and Muscle Lattice.
- Press V to lift a block, press again to throw, or sneak and press V to restore. Twin Poles and Salvo raise the limit. Iron Sand enables dirt and stone. These materials cannot fuel Railgun.
- Hold a Railgun Coin in your main hand. Use B or right-click to toss. Right-click again during FIRE. Sneaking catches it. With Mass Driver, lift up to four eligible metal blocks instead, hold B for one second and release.
- Stormfront moves with the caster for five volleys. U cancels the storm. Pulse Inversion replaces Thunder Bolt with a radial shockwave.

### Machines

All power ports use the standard NeoForge energy capability. One RF is one FE. Use JEI for crafting recipes. Redstone can also prime a pod. Right-click an energy block with a battery or a portable Developer to charge it. Sneak to transfer RF out.

- Solar generators need daylight. Put the wind generator above 1–16 pillars on its base with clear sky. The combustion engine accepts coal or charcoal. Feed phase matter to a phase generator.
- Nodes distribute RF to adjacent consumers. Link a Matrix to nodes with the Frequency Transmitter. Select the source, then the receiver. Repeat to unlink, or sneak to clear connections. A Matrix reaches 48 blocks. Basic, standard and advanced nodes reach 12, 24 and 36 blocks. Each source accepts eight links. An unconfigured Matrix also checks the six axes within 24 blocks. A redstone-powered Interferer draws 100 RF per blocked cast within 12 blocks.
- Right-click with an empty hand to inspect a machine. Feed items by hand or through NeoForge item pipes. Collect the output in the panel, with a pipe or by sneaking and using an empty hand. Change the Metal Former mode by clicking its mode row with an empty input. Plate, Incise, Etch and Refine cost 798 RF per operation over 60 ticks.
- The Imaginary Fusor refines silicon, upgrades crystals and converts iron. Low to normal requires 3,000 mB of phase liquid. Normal to pure requires 8,000 mB. Each crystal upgrade takes 120 ticks and 1,440 RF. A bucket, a filled Matter Unit or a sealed phase block supplies 1,000 mB. The Fusor and Phase Generator accept fluid pipes and store 16,000 mB. New overworld chunks can contain three ore types.

### Terminal

Use a Terminal Installer, then open the Terminal with **F8**. Craft the skill tree, frequency transmitter and media apps separately. The tutorial item opens the guide without a Terminal. The media app previews the mod's sound effects.

## Rendering and scope

The shader lighting integration lives in the mod and runs in memory. The tested combination is Iris 1.8.8, Complementary Reimagined r5.5.1 and Euphoria Patches 1.6.5. World geometry works without the shader. Shader packs are separate downloads.

This is a partial legacy port. The Developer, machines, icons and UI use newly authored art. The original music library, donation and online services, detailed wireless permissions, legacy multiblock turbine and Matrix assemblies, and some recipe, world generation and machine behavior are still absent or simplified. There is no bundled legacy soundtrack. Other classes have first-pass effects and use separate progression on a shared tree structure. Multiplayer, third-party claims and large modpacks still need testing.

## Building

Use the included Gradle wrapper with Java 21. On Windows run `gradlew.bat build runGameTestServer`. On other systems run `./gradlew build runGameTestServer`. The jar is in `build/libs`. Generated assets are checked in. To regenerate the procedural meshes, materials and recipes, run `python tools/build_models.py` with NumPy, Pillow and SciPy installed.

## In memory of WeAthFoLD

Thank you to [WeAthFoLD](https://github.com/WeAthFoLD), Lambda Innovation, and everyone who helped create the original [AcademyCraft](https://github.com/LambdaInnovation/AcademyCraft). Thank you also to [yor42 and the AcademyCraft-UES contributors](https://github.com/yor42/AcademyCraft-UES) for keeping the mod running.

## License

Original work in AcademyCraft-CA is licensed under the [GNU General Public License v3.0](LICENSE).

[Inter and Inter Display](https://github.com/rsms/inter/releases/tag/v4.1) are distributed under the [SIL Open Font License 1.1](common/src/main/resources/assets/academycraft_ca/type/license.txt).

Barlow Condensed, Space Grotesk and Chakra Petch are bundled with their respective SIL Open Font License files in [type](common/src/main/resources/assets/academycraft_ca/type). Original sound effects were generated with Higgsfield and mixed for positional playback.

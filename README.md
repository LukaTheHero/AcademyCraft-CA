# AcademyCraft-CA

**Canalpa Edition** is an independent, unofficial reimagining of [AcademyCraft](https://github.com/LambdaInnovation/AcademyCraft) for **Minecraft 1.21.1** on **NeoForge**.

AcademyCraft was my favorite Minecraft mod of all time. I started Canalpa Edition to bring its superpowers to modern Minecraft, rethink how players learn and use them, and add new abilities of my own.

**The mod and all its content will always be free.** I will never sell downloads, items, or abilities.

## Field test · 0.4.0-alpha.4

**Minecraft 1.21.1 • NeoForge 21.1.268 • Java 21**

Use a disposable world with commands enabled. **Mass Driver, Meltdowner and other terrain skills can permanently remove blocks, even in infinite mode.** Back up older worlds before upgrading. There is no 1.12 save migration.

New players begin without a class, including in Creative. For a full Electromancer test, run

```mcfunction
/academycraft class electromancer
/academycraft infmode on
```

The other class arguments are `meltdowner`, `teleporter`, `vectormanipulator` and `noclass`. Use Tab for completion. Operator permission level 2 is required. Infinite mode temporarily enables the whole tree and removes CP, strain and cooldown limits. It still requires ammunition. Use `/academycraft infmode off` to return to earned progress. The override ends with the player session.

## Unlocking abilities

* **J** opens the tree. Drag to pan, scroll to zoom, right-click to reset. **C** toggles the compact HUD and **F** toggles simpler effects while the screen is open.
* Each class has a starter power and earns its own XP. Every 30 XP gives one point. For testing, operators can use `/academycraft xp 90`. Switching classes retains earned progress.
* Select a connected modifier to buy it. Learn active powers by opening a powered Developer and selecting the skill in the tree. Stay nearby while training. A completed lesson costs one point and 1,000 RF per tier. The advanced pod halves the training time. Charge a portable unit and keep it in your main hand during training.
* Every learned skill is active on its own key. Change bindings in Controls under AcademyCraft. The ability list and HUD display your bindings. On Electromancer, **R** opens Quick Tune. Select a tab and drag or scroll. Pulse Inversion and Stormfront can be toggled after purchase.

## Default controls

| Key | Electromancer | Meltdowner | Teleporter | Vector Manipulator |
| --- | --- | --- | --- | --- |
| G | Arc Generation | Electron Bomb | Threatening Teleport | Directed Shock |
| H | Current Charging | Mining Ray | Penetrate Teleport | Ground Shock |
| Z | Magnet Movement | Scatter Bomb | Mark Teleport | Vector Acceleration |
| V | Magnet Manipulation | Light Shield | Shift Teleport | Vector Deviation |
| N | Metal Detection | Jet Engine | Location Teleport | Directed Blastwave |
| I | Bioelectricity Enhancement | Ray Barrage | Flashing | Storm Wing |
| Y | Thunder Bolt | Expert Mining Ray | Flesh Ripping | Blood Retrograde |
| B | Railgun | Meltdowner | Spatial Exchange | Vector Reflection |
| U | Thunderfall | Electron Missile | Event Horizon | Plasma Cannon |

### Electromancer

- Arc seeks a target close to the impact point. Chain reach is deterministic. Set it to zero to stop jumps. Live Current enables sustained fire. Water conducts Arc, Thunder Bolt and Thunderfall through connected wet blocks in all directions. The caster can be hit. Output and radius affect the size of the water discharge.
- Hold H to send RF into an accepting machine face within six blocks. Sneak to draw RF back into CP. Tune running, jump, melee, armor and toughness with Motor Cortex and Muscle Lattice.
- Press V to lift a block, press again to throw, or sneak and press V to restore. Twin Poles and Salvo raise the limit. Iron Sand enables dirt and stone. These materials cannot fuel Railgun.
- Hold a Railgun Coin in your main hand. Use B or right-click to toss. Right-click again during FIRE. Sneaking catches it. With Mass Driver, lift up to four eligible metal blocks instead, hold B for one second and release.
- Stormfront moves with the caster for five volleys. U cancels the storm. Pulse Inversion replaces Thunder Bolt with a radial shockwave.

### Machines

All power ports use the standard NeoForge energy capability. One RF is one FE. Use JEI for crafting recipes. Redstone can also prime a pod. Right-click an energy block with a battery or a portable Developer to charge it. Sneak to transfer RF out.

- Solar generators need daylight. Put the wind generator above 1–16 pillars on its base with clear sky. The combustion engine accepts coal or charcoal. Feed phase matter to a phase generator.
- Nodes distribute RF to adjacent consumers. Align a matrix and nodes on one axis within 24 blocks for wireless transfer. A redstone-powered Interferer draws 100 RF per blocked cast within 12 blocks.
- Feed iron or copper to the Metal Former for reinforced plates or coils. The Imaginary Fusor refines silicon, upgrades crystals, and converts iron to constraint ingots. Each operation costs 2,000 RF. New overworld chunks can contain three ore types.

## Rendering and scope

The shader lighting integration lives in the mod and runs in memory. The tested combination is Iris 1.8.8, Complementary Reimagined r5.5.1 and Euphoria Patches 1.6.5. World geometry works without the shader. Shader packs are separate downloads.

This is an early reimplementation. Other classes have first-pass effects, skills and separate progression. Their branch layouts share a common structure. The industrial blocks use simplified processing and distribution. The original data terminal apps, media system, full wireless configuration, phase fluid simulation and automatic class acquisition are outside this build. Multiplayer, third-party claims and large modpacks still need testing.

## Building

Use the included Gradle wrapper with Java 21. On Windows run `gradlew.bat build runGameTestServer`. On other systems run `./gradlew build runGameTestServer`. The jar is in `build/libs`. Generated assets are checked in. To regenerate the procedural meshes, materials and recipes, run `python tools/build_models.py` with NumPy, Pillow and SciPy installed.

## In memory of WeAthFoLD

Thank you to [WeAthFoLD](https://github.com/WeAthFoLD), Lambda Innovation, and everyone who helped create the original [AcademyCraft](https://github.com/LambdaInnovation/AcademyCraft). Thank you also to [yor42 and the AcademyCraft-UES contributors](https://github.com/yor42/AcademyCraft-UES) for keeping the mod running.

## License

Original work in AcademyCraft-CA is licensed under the [GNU General Public License v3.0](LICENSE).

[Inter and Inter Display](https://github.com/rsms/inter/releases/tag/v4.1) are distributed under the [SIL Open Font License 1.1](common/src/main/resources/assets/academycraft_ca/type/license.txt).

Barlow Condensed, Space Grotesk and Chakra Petch are bundled with their respective SIL Open Font License files in [type](common/src/main/resources/assets/academycraft_ca/type). Original sound effects were generated with Higgsfield and mixed for positional playback.

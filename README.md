# AcademyCraft-CA

**Canalpa Edition** is an independent, unofficial reimagining of [AcademyCraft](https://github.com/LambdaInnovation/AcademyCraft) for **Minecraft 1.21.1** on **NeoForge**.

AcademyCraft was my favorite Minecraft mod of all time. I started Canalpa Edition to bring its superpowers to modern Minecraft, rethink how players learn and use them, and add new abilities of my own.

**The mod and all its content will always be free.** I will never sell downloads, items, or abilities.

## Electromaster field test · 0.1.0-alpha.1

Start a fresh single-player world in Minecraft 1.21.1. You start as an Electromaster with three powers. Creative mode gives you immediate access to Level 5 Magnet Manipulation and ammo-free Railgun shots.

| Default key | Power | How to use it |
| --- | --- | --- |
| **J** | Ability Terminal | Select a skill to read its guide. Click the footer to change HUD size or effect detail for this session. |
| **G** | Arc Generation | Aim within 15 blocks and tap to discharge. A direct hit can chain to one nearby hostile. |
| **V** | Magnet Manipulation | Lock onto a metal block within 12 blocks. Aim at another surface and tap V again to place it. Sneak + V cancels. |
| **B** | Railgun | Hold for a second and release when the ring fills. A Survival shot uses one iron ingot or iron block from your main hand. The beam stops at a solid surface. |

You can rebind all four keys in Minecraft's Controls menu. The blue meter shows CP, the energy you spend on powers. The lower meter shows strain. A full strain meter temporarily shuts down your abilities.

### Iron sand resonance

In Survival, start with an iron, copper or gold block. Every two successful moves raise your magnetic mastery by one level. After eight moves, you can sense traces of iron sand within earth and rock. Try lifting dirt, grass blocks, granite, deepslate or cobblestone. Moving a metal block costs 140 CP. Earth and rock take 190 CP.

The spinning block is a projection. The real block stays where it is until the server accepts a clear destination. Containers and fluids are excluded. The [metal](common/src/main/resources/data/academycraft_ca/tags/block/conductors.json) and [earth](common/src/main/resources/data/academycraft_ca/tags/block/iron_sand.json) tags list the starting materials.

### Scope

This early test covers combat, magnetic movement and the ability HUD. Development machines, the full skill trees, coin-toss Railgun and the other categories are still in development. Use a disposable world. No 1.12.2 save migration is included.

### Building from source

Use JDK 21 and the included Gradle wrapper. The main target is NeoForge 21.1.268 for Minecraft 1.21.1.

```sh
./gradlew build
./gradlew runGameTestServer
```

The NeoForge jar appears in `build/libs`. The optional Fabric single-player test build uses Fabric Loader 0.18.3 and Fabric API 0.116.7 for 1.21.1. Build it with `./gradlew -p fabric build` and find the remapped jar in `fabric/build/libs`. Install only the jar for your loader. Use `gradlew.bat` on Windows.

Both targets compile the same code from `common`. The Fabric adapter restricts block relocation to an integrated single-player server. Dedicated multiplayer, active shader packs and third-party claim integrations still need testing.

## In memory of WeAthFoLD

Thank you to [WeAthFoLD](https://github.com/WeAthFoLD), Lambda Innovation, and everyone who helped create the original [AcademyCraft](https://github.com/LambdaInnovation/AcademyCraft). Thank you also to [yor42 and the AcademyCraft-UES contributors](https://github.com/yor42/AcademyCraft-UES) for keeping the mod running.

## License

Original work in AcademyCraft-CA is licensed under the [GNU General Public License v3.0](LICENSE).

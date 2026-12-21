<p align="center"><img src="docs/logo.png" width="160" alt=""></p>

# Atmospherics Shader Compat

**Create: Atmospherics' weather events, made to look right under Iris shader packs.**

Create: Atmospherics draws its rare weather events (tornadoes, supercells, comets, auroras, sea events and many more) with its own shaders. Shader packs such as Complementary, BSL or MakeUp cannot run those shaders, so with a pack on many events turn into flat black or white shapes, lose their pixel look, or never show at all. This mod rebuilds them so they look close to how they look without shaders.

Works with Create: Atmospherics 2.0 and 2.1.

**Download:** get the jar from the [Releases](https://github.com/DilutedReality/Atmospherics-Shaders-Compat/releases) page.

## With a shader pack on
- **No more black shapes at night.** Tornadoes, supercells, maelstroms, walls and rings keep their colour at dusk and night instead of turning into flat black silhouettes.
- **Even lighting.** The shader pack lights storm surfaces with its own daylight, dusk or moonlight, so they keep Atmospherics' own shading instead of turning near-black or into one flat fog-coloured sheet. The cube tornado is lit face by face, like a block. Supercell rain no longer shows as long grey stripes across the sky (SuperDuperVanilla, Sildur's).
- **The real cube tornado.** Tornadoes and waterspouts are drawn as Atmospherics' rotating textured-cube tornado instead of plain white cubes, a white blob or a smooth funnel. Funnels are storm grey and turn dusty near the ground instead of flat lavender.
- **The pixel look.** The shaders-off pixel style (world-aligned pixels, dithered see-through edges, posterised colour) is rebuilt with textures a shader pack can draw.
- **Sky events show up.** The Great Comet, meteor showers, rainbows, halos, red sprites and noctilucent clouds also appear with packs that draw their own sky (MakeUp), and the comet, meteors, rainbows and aurora also appear in Photon. The comet keeps its head and tail and hides only behind the clouds you can actually see, and the aurora no longer flickers.
- **Spectacles keep their shape.** Comet tails, light pillars, crepuscular rays, nacreous clouds and the eclipse corona no longer come out empty; jet stream cirrus shows its streaks instead of dark blotches; fire rainbows appear even when the pack tilts the sun's path.
- **Sea events ride the waves.** The maelstrom, painted sea, Sargasso weed and Milky Sea no longer sink under the pack's waves.
- **Beach surf (Atmospherics 2.0).** Surf and tsunami floods use the pack's own water and no longer flicker against the ground. The thin dark wet-sand and silt strips along the surf are left out, because packs turned them into black patches. Atmospherics 2.1 does this itself.

## With and without shaders
- A tornado's colour follows its Fujita grade: F1 light grey to F5 dark grey; waterspouts go from bright spray to heavy blue-grey.
- Supercell rain shafts sit under their cloud instead of poking out of its side (on Atmospherics 2.1 only at the default cloud height).
- The maelstrom is drawn without its driftwood boxes.

Everything else only happens while a shader pack is on.

## Known limits
- **Far storms.** A shader pack fogs out everything beyond your render distance, so a storm further away than that does not show with a pack on. Without shaders, Atmospherics draws far storms through its own fog. Packs with thick fog (Nostalgia) hide storms sooner.
- **SuperDuperVanilla:** the supercell's rain shaft comes out pale blue.
- **Photon** keeps its own clouds. Atmospherics' clouds come out as black blocks in Photon, so they are left out there: storms show Photon's overcast instead of Atmospherics' storm clouds, and sky events show in front of Photon's clouds instead of behind them. Effects are drawn solid, without see-through edges (the aurora's red glow comes out as orange blocks). Sky events are drawn at 80 % of your render distance, so they can show in front of far hills in the outer part of your view. On Atmospherics 2.0 the beach surf keeps Atmospherics' own water instead of Photon's.
- **MakeUp** draws self-lit things without their colour, so far glows such as the comet's head stay white there. Under MakeUp the aurora is left to Atmospherics, which keeps its colours in that pack.
- **Sildur's Vibrant** lights funnels very brightly, and a storm in front of the sun turns orange-brown.
- **Spray ring:** with a pack on, the spray ring at the foot of tornadoes and waterspouts is left out, because packs drew it as dark lines.

## Requirements
- Minecraft 1.21.1 with NeoForge 21.1.228 or newer (Sable needs it)
- [Create: Atmospherics](https://www.curseforge.com/minecraft/mc-mods/aeronautics-wind-and-weather) 2.0 or 2.1 (with what it needs itself: Create and Sable)
- For shader packs: Iris with Sodium. With Sable 2.0.6, only Sodium 0.8.12 or 0.8.13 works: Sable refuses older Sodium, and Sodium 0.8.14 and newer refuse the Veil library inside Sable 2.0.6. Shader mods that run on Embeddium (Monocle, NeOculus, NeoPoculus) cannot run with Create: Atmospherics, because Sable (through Veil) refuses Embeddium.
- Client only: it is not needed on the server, and works on any server that runs Create: Atmospherics.

## Tested with
Create: Atmospherics 2.0.0 and 2.1.0, Create 6.0.10, Sable 2.0.6, Iris 1.8.14 Beta 1 and Sodium 0.8.13 on NeoForge 21.1.265, with the 15 most downloaded shader packs for 1.21.1: Complementary Reimagined and Unbound, BSL, MakeUp Ultra Fast, Bliss, Solas, Photon, Insanity, Sildur's Vibrant, Mellow, Hysteria, Spooklementary, AstraLex, SuperDuperVanilla and Nostalgia. Also with the Create add-ons Colorwheel and Iris & Oculus Flywheel Compat (Atmospherics 2.1, with Complementary Unbound, BSL and MakeUp).

## Credits
Create: Atmospherics is made by Enzonic Studios. This is an unofficial add-on and is not affiliated with them. Made for the Gears & Grimoires modpack and shared so everyone can use it. MIT licence.

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.

## Pictures
Each row: without this mod on the left, with it on the right (Complementary Unbound, Create: Atmospherics 2.0).

![](docs/before-after-1.jpg)

![](docs/before-after-2.jpg)

![](docs/before-after-3.jpg)

## Bug reports
Please report problems in the [issues](https://github.com/DilutedReality/Atmospherics-Shaders-Compat/issues): say which shader pack, which Create: Atmospherics version and which event, and add a screenshot and your `latest.log` if you can.

## The source
- `src/main/java/gg/atmosshaders`: the mod. The patches to Create: Atmospherics are Mixins in `gg.atmosshaders.mixin`, listed in `src/main/resources/atmospherics_shader_fixes.mixins.json`.
- `MixinPlugin` leaves out the patches that are for one Create: Atmospherics version only.
- `tools/test-programs`: the small programs that made `pixel_00.png` to `pixel_31.png` and `jet_cirrus.png` in `src/main/resources/assets/atmospherics_shader_fixes/textures/fx` (`white.png` is a plain white 4x4). They contain code translated from Create: Atmospherics' shaders (MIT, Copyright (c) 2026 enzonic); the notice is at the top of each file.

## Building
The repository uses NeoForge's ModDevGradle (based on the official 1.21.1 MDK). You need Java 21.

1. Copy the Create: Atmospherics 2.0.0 jar into `libs/` (it is only used to compile against and is not packed into the mod).
2. Run `gradlew build` (`./gradlew build` on Linux or macOS). The first build downloads Gradle, NeoForge and Minecraft.
3. The jar is written to `build/libs/atmospherics_shader_fixes-<version>.jar`.

If the compiler asks for Create or Sable classes, copy those jars into `libs/` as well. When you change the version, change it in both `gradle.properties` (`mod_version`) and `neoforge.mods.toml`.

To find which patch causes a problem, start the game with `-Datmospherics_shader_fixes.skip=PatchName1,PatchName2` (the class names in the mixins file); the log then lists the patches left out.
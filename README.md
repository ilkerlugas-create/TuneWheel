# TuneWheel

<img src="resources/logo.png" width="128" alt="TuneWheel icon">

Source code of **TuneWheel**, a Minecraft mod (Forge 1.20.1): a music player inspired by the classic iPod. Listen to
Spotify and Apple Music with your own account (Windows), or to your own songs, and watch your videos and photos on a
click-wheel screen.

**Download:** [TuneWheel on CurseForge](https://www.curseforge.com/minecraft/mc-mods/tunewheel)

## What is in here

| Folder | Content |
| --- | --- |
| `src` | The mod's Java code |
| `resources` | Languages, shaders, recipe, item models and mod information |
| `stubs` | Three small annotations that are needed only to compile |

Pictures, music, videos, sounds, the 3D model and the MP3 decoder are not in this repository. They are in the released
file.

The code uses Forge's SRG names (`m_12345_`, `f_12345_`) for Minecraft's own methods and fields. It can be compiled
directly against an installed game, without a mod development kit.

## Building

You need Windows, JDK 17, Minecraft 1.20.1 with Forge 47 in the launcher, and the released file from CurseForge:

```powershell
powershell -ExecutionPolicy Bypass -File build.ps1 -Mod path\to\tunewheel-1.20.1-0.1.0.jar
```

The result is `build\tunewheel-1.20.1-0.1.0.jar`.

## License

All Rights Reserved. The code is public so that you can read it and check what the mod does. See [LICENSE](LICENSE).

TuneWheel is not affiliated with or endorsed by Mojang, Microsoft, Apple or Spotify. iPod and Apple Music are trademarks
of Apple Inc., Spotify is a trademark of Spotify AB.

# Ghast Glide

<img src="https://cdn.modrinth.com/data/cached_images/41a9831b8bbd7e048a1623ded10d9efce4a14b96.png" alt="Vanilla Friendly: no new blocks or items, made to feel like vanilla, quality of life first" width="720">

<img src="https://raw.githubusercontent.com/JahelCuadrado/ghast-glide/main/docs/media/call.webp" alt="Press G and your ghast flies back to you" width="100%">

**Press G and your ghast flies back to you**

<br>

<img src="https://raw.githubusercontent.com/JahelCuadrado/ghast-glide/main/docs/media/build.webp" alt="Build in mid-air: it moves where you look, like creative flight" width="100%">

**Build in mid-air: it moves where you look, like creative flight**

<br>

<img src="https://raw.githubusercontent.com/JahelCuadrado/ghast-glide/main/docs/media/through-blocks.webp" alt="Glide through blocks and stay close to your build, even inside it" width="100%">

**Glide through blocks and stay close to your build, even inside it**

<br>

<img src="https://raw.githubusercontent.com/JahelCuadrado/ghast-glide/main/docs/media/clear-view.webp" alt="Hide your ghast in first person for a clear view while you build" width="100%">

**Hide your ghast in first person for a clear view while you build**

<br>

<img src="https://raw.githubusercontent.com/JahelCuadrado/ghast-glide/main/docs/media/fly.webp" alt="Faster than a vanilla Happy Ghast, slower than elytra" width="100%">

**Faster than a vanilla Happy Ghast, slower than elytra**

<br>

<img src="https://raw.githubusercontent.com/JahelCuadrado/ghast-glide/main/docs/media/choose-your-speed.webp" alt="Make it yours: choose how fast it flies, from vanilla to creative speed" width="100%">

**Make it yours: choose how fast it flies, from vanilla to creative speed**

<br>

<img src="https://raw.githubusercontent.com/JahelCuadrado/ghast-glide/main/docs/media/goat-horn.webp" alt="Optional, off by default: call it with a goat horn instead of a key" width="100%">

**Optional, off by default: call it with a goat horn instead of a key**

<br>

<img src="https://raw.githubusercontent.com/JahelCuadrado/ghast-glide/main/docs/media/speed-from-potions.webp" alt="Optional, off by default: fly faster by splashing your ghast with Speed potions" width="100%">

**Optional, off by default: fly faster by splashing your ghast with Speed potions**

<br>

This mod is designed to make the Happy Ghast the tool it always should have been: it goes from
barely useful to an essential building tool.

A little bit of creative inside survival, to build comfortably anywhere.

## Features
- **Fly like in creative:** WASD moves where you look, Space goes up, Sneak goes down, Sprint for
  extra speed. Smooth, natural acceleration, and the camera stays steady while you descend.
- **Pass through blocks:** your ghast glides through terrain, so you can stay with it comfortably
  while building in the air, inside mountains or in tight spaces. Turn it off whenever you want.
- **Glide through mobs and boats:** your ghast passes through boats, mobs and other ghasts
  without bumping into them or pushing them away (can be turned off).
- **Remove tank controls** (optional): your ghast faces where you look at once, and speeds up and
  stops like creative flight.
- **Unaffected by the elements** (optional): while you fly it, currents, bubble columns,
  explosions, wind charges, cobwebs, powder snow and berry bushes no longer push or slow your ghast.
- **Pass through blocks when called** (optional): your ghast flies through blocks and water right to
  you and stops at a free spot nearby.
- **Mine at normal speed:** break blocks while riding as fast as standing on the ground, instead
  of 5 times slower (can be turned off).
- **Build through your ghast** (optional): place blocks where its body is while you ride, so it
  never gets in the way when you build looking down.
- **Balanced speed:** faster than a vanilla Happy Ghast, but much slower than elytra, so it is a
  building tool, not a replacement. Pick a preset (Vanilla, Calm, Recommended, Fast, Creative) or
  tune your own.
- **Vanilla controls if you prefer:** fly the base-game way (look up or down to climb, Sneak gets
  you off) and keep every other feature.
- **Call your ghast:** press a key (`G` by default) and it flies back high above the ground, then
  glides down a few blocks from you. Choose how far away it still hears you (100 blocks by default,
  up to 512), or call it with any goat horn instead (optional).
- **Hang boats from it:** while riding, right-click your ghast with a boat and a lead in your
  inventory, and a boat hangs below it to carry friends or mobs.
- **Speed from potions** (optional): instead of a preset, your ghast flies at vanilla speed until
  you splash it with a Speed potion, and beacons can count too.
- **Beacon Speed counts too** (optional): a beacon's Speed on you makes your ghast fly at least
  like the Fast (Speed I) or Creative (Speed II) preset, never slower than your own speeds.
- **Leave it how you like:** when you get off, it floats around naturally, roams up to 30 blocks
  while staying within reach, stays completely still or wanders like vanilla. Your choice.
- **Easy dismount:** `Left Alt` gets you off, since Sneak is used to descend. Every key can be
  changed.
- **Clear view while you build:** choose how your ghast and its cargo (hanging boats, whoever sits
  in them, mobs on its leads) look in first person: Normal, Hidden or Semi-transparent.
- **Simple settings screen** with no extra libraries (Mod Menu supported).
- **Lightweight:** no noticeable impact on performance.
- **Languages:** English, Español (España), Español (México), Português (Brasil), Português (Portugal),
  Français, Deutsch, Italiano, Nederlands, Polski, Türkçe, Русский, Українська, 简体中文, 繁體中文,
  日本語 and 한국어.

## Servers

Install it on both client and server for the full experience (singleplayer works out of the box).
On servers without the mod you still get the creative-style flight controls, without passing
through blocks. Server owners can limit speed, block pass-through and call distance for other players in
`config/ghastglide-server.json` (the singleplayer/LAN host is never limited):

```json
{ "schemaVersion": 1, "allowNoclip": true, "maxSpeedMultiplier": 15.0, "maxCallDistance": 100.0 }
```

## Requirements
Minecraft 26.3 or 26.4 · Fabric Loader 0.19.5+ (0.20.1+ on 26.4) · Fabric API · Java 25. Mod Menu optional.

## Development

Requires JDK 25. `./gradlew runClient` · `./gradlew build` (compile, format check, JUnit, GameTests)
· `./gradlew spotlessApply`.

## License

MIT.

---

<a href="https://ko-fi.com/jahelcuadrado"><img src="https://raw.githubusercontent.com/JahelCuadrado/ghast-glide/main/docs/media/link-ko-fi.png" alt="Support me on Ko-fi" width="172"></a>
<a href="https://github.com/JahelCuadrado"><img src="https://raw.githubusercontent.com/JahelCuadrado/ghast-glide/main/docs/media/link-github.png" alt="GitHub" width="172"></a>
<a href="https://github.com/JahelCuadrado/ghast-glide/issues"><img src="https://raw.githubusercontent.com/JahelCuadrado/ghast-glide/main/docs/media/link-report-bug.png" alt="Report a bug" width="172"></a>
<a href="https://modrinth.com/user/Einstein"><img src="https://raw.githubusercontent.com/JahelCuadrado/ghast-glide/main/docs/media/link-more-mods.png" alt="More mods" width="172"></a>

## More mods by JahelCuadrado

| | |
|:-:|:--|
| <a href="https://modrinth.com/mod/shulker-toolkit"><img src="https://cdn.modrinth.com/data/Ee5CCEtH/b5e8c628a39484c37c658477d9d620ee83be5187.png" alt="Shulker Toolkit" width="64"></a> | **[Shulker Toolkit](https://modrinth.com/mod/shulker-toolkit)**<br>Live out of shulker boxes: see inside them, move items in and out, craft and refill without placing them. |
| <a href="https://modrinth.com/mod/handy-tables"><img src="https://cdn.modrinth.com/data/LMvcJYaa/b3a928a44dac22e5bc84b559b0ae18cf77edb860.png" alt="Handy Tables" width="64"></a> | **[Handy Tables](https://modrinth.com/mod/handy-tables)**<br>Open your crafting table, stonecutter, loom, anvil and more straight from your inventory. |
| <a href="https://modrinth.com/mod/cheat-sheet"><img src="https://cdn.modrinth.com/data/PQAuFazs/38b709b9cd07c624a1eb2429aea4ed47a413cad3.png" alt="Cheat Sheet" width="64"></a> | **[Cheat Sheet](https://modrinth.com/mod/cheat-sheet)**<br>Everything you look up on the wiki, one click away in the pause menu: ores, enchantments, potions, trims, trades and more. |

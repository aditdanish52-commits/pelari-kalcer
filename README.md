# Pelari Kalcer

A small NeoForge 1.21.1 mod that adds one mob, the **Pelari Kalcer**: a runner in a blue cap who jogs around
your world with a towel round his neck, holding both ends. Talk to him and he challenges you to a race. The loser's
butt gets bigger (and bouncier). The winner gets the Kalcer Medal. His theme song plays wherever he goes.

Needs only NeoForge 21.1 or later for Minecraft 1.21.1. No other mods.

![Jogging](docs/screenshots/1-jogging.png)

![Stride](docs/screenshots/0-stride.png)
*Top: racing stride. Bottom: jogging.*

## The runner

- He shows up on his own in the **daytime**, in the Overworld, now and then (about every 5 minutes of daylight),
  30 to 50 blocks from a player, on open ground. Only one at a time near you. When night falls he jogs off home
  (he disappears when nobody is close).
- He jogs from spot to spot, towel held in both hands. Since 1.1.0 his arms and legs have **elbows and knees**:
  each knee folds up as the leg swings through and straightens to land, and his bent arms pump from the shoulder.
  When he races, the stride gets longer and the knees kick higher. Sometimes he stops to stretch, letting the
  towel hang.
- If you come close he waves and calls out to you in a speech bubble. Hit him and he complains and runs off.
- Spawn egg: *Pelari Kalcer Spawn Egg* (creative tab *Spawn Eggs*), or `/pelarikalcer summon`.

## His song

While he is around you hear **"Panggil Aku Pelari Kalcer" by Mister Kardus**. It comes from him, so it gets
louder as he jogs closer and fades away by about 30 blocks. Vanilla music pauses while it plays. It uses the
*Jukebox/Note Blocks* volume slider.

> **The song is not in this repository.** It belongs to Mister Kardus and is not ours to redistribute, so the
> mod here ships without it: everything else works, he just jogs in silence. To hear it in your own game,
> get the song yourself, convert it to Ogg Vorbis (for example `ffmpeg -i song.mp3 -vn -ac 1 -c:a libvorbis
> theme.ogg`) and put it at `src/main/resources/assets/pelarikalcer/sounds/theme.ogg` before you build.
> Keep `-vn`: it drops the mp3's cover image, which Minecraft cannot decode (the song would stay silent).
> That file is listed in `.gitignore`, so it will not be committed by accident.

The joints show in everything he does: a crouched sprint start, wiping his forehead with the towel, a
double-biceps flex, a palms-up shrug, a wave from the elbow, landing his victory hops on bent knees, and
bending over with his hands on his knees after he loses.

## Talking and the race

![Dialogue](docs/screenshots/2-dialogue.png)

Right-click him to open the dialogue: his portrait (acting out each line), typewriter text and a bit of Jaksel
small talk. Click or press Space to go on. On the last line choose **Gas!** to race or **Skip dulu bang** to pass
(Enter also accepts).

1. A **finish line** is picked 90 to 130 blocks away on open ground, roughly where you are looking. A gold beam
   marks it, visible from far away.
2. Stand in the start ring. He lines up next to you; **3, 2, 1, GAS!**
3. Run. The bar at the top shows you and him, the time and the metres left; an arrow points at the finish.
   He runs about as fast as a sprinting player and talks trash when one of you takes the lead.
4. First to reach the finish ring wins.

![Countdown](docs/screenshots/3-countdown.png) ![Race HUD](docs/screenshots/4-race-hud.png)

**No cheating.** Starting before GAS is a false start (three and you're out). You are disqualified for flying
with elytra, riding anything, creative flight, Speed potions, Riptide, or teleporting/ender pearls. A
disqualification counts as a loss. If nobody finishes in 2 minutes, you lose too.

After the race he talks to you again (gloating, sulking or scolding) and offers a **Rematch!**

![Win](docs/screenshots/5-win-medal.png) ![Disqualified](docs/screenshots/6-disqualified.png)

## The butt gag

Whoever loses gets a bigger butt: one size per loss, up to size 5. The bigger it is, the more it wobbles and jiggles
when you walk, turn, jump and land (with a *boing*). It is purely cosmetic and everyone on a server sees it,
on players and on the runner (yes, he grows too when he loses).

It shrinks back one size for every race you win, and on its own after a Minecraft day.

![Butt gag](docs/screenshots/7-butt-gag.png) ![Jiggle](docs/screenshots/9-jiggle.png)

## The Kalcer Medal

Win a race and you get a **Kalcer Medal**. Keep winning and it upgrades:

| Wins | Tier |
|---|---|
| 1 | Bronze |
| 3 | Silver |
| 6 | Gold |
| 10 | Kalcer Sejati (shiny) |

The tooltip shows your wins, best time and the next tier. **Right-click** it to wear it on your chest (and again
to take it off); it swings as you move and sits over chest armour.

![Medal worn](docs/screenshots/8-medal-worn.png)

## Commands

- `/pelarikalcer stats`: your wins, losses, best time and butt size.
- `/pelarikalcer summon` (op): a runner 5 blocks in front of you.
- `/pelarikalcer bokong <players> <0-8>` (op): set a butt size.

## Config

`serverconfig/pelarikalcer-server.toml` (in each world's folder):

- `spawning.enabled`, `spawning.averageMinutes` (default 5)
- `race.minDistance`, `race.maxDistance` (default 90 and 130 blocks)
- `gag.maxSize` (default 5), `gag.shrinkMinutes` (default 20, one Minecraft day)

## Languages

English and Bahasa Indonesia. The runner always speaks his own Jaksel mix.

## Credits

- **Song:** "Panggil Aku Pelari Kalcer" by **Mister Kardus** (YouTube). Used with credit, for private,
  non-commercial play only. All rights to the song belong to its creator. The song is credited in game in the
  dialogue screen, the sound subtitle and the mod list. The audio file itself is not included here (see
  *His song*).
- Runner skin: from the skin the mod's owner supplied.
- Everything else (model, towel, medal, animations, textures, sound effects) is made in code in this
  repository (`tools/`).

## Building

```bash
./gradlew build
```

The jar is in `build/libs/`. The asset generators in `tools/` need Python 3 with Pillow and NumPy.

## License

Code: MIT (see `LICENSE`). The song is **not** covered by that license.

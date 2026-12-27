# Pelari Kalcer: working notes

## Layout
- `PelariKalcer` registers everything; `Config` is a server config.
- `entity/Runner`: states JOG, IDLE, TALK, COUNTDOWN, RACE, WIN, LOSE (synced). Butt size, bubble and state are
  synced entity data. `entity/Race` runs one race per player (plan, countdown, running, fouls, finish).
- `data/Gag`: player attachment (butt size, wins, losses, best time, medal worn). Synced to the player and trackers.
- `data/Lines`: every bubble and dialogue line key, with a gesture per line.
- `network/PkNet`: Talk (opens the dialogue), Choice (accept/decline), Race (HUD state).
- Client: `RunnerModel` (PlayerModel with jointed limbs: 6-high upper halves on the usual limb UVs, 7-high
  lower halves hinged at elbow/knee whose texture `gen_skin.py` lays into the unused sleeve/trouser overlay areas;
  1 px overlap and a -0.02 shrink keep the joint closed without flicker. Plus a separate towel layer whose ends are aimed at the hands), `RunnerPose`
  (all poses, blended by `RunnerAnim`), `BokongLayer` + `Jiggle` (on every humanoid), `MedalLayer`,
  `RunnerSong`, `DialogueScreen`, `RaceClient` (HUD and the finish beam).

## Things worth knowing
- Mob ground speed goes with the square of the speed modifier. Attribute 0.3; jog 0.94, race 1.18 with rubber
  band 1.10 to 1.27 (a player sprints at about 5.6 m/s).
- The finish beam is drawn with fog switched off and both windings, or it vanishes past render distance.
- Speech bubble background sits at negative z, text at 0.
- After a rematch he can be at the old finish line: the countdown waits ("Stand in the ring...") until both are
  at the start, and teleports him there after 15 s if he can't path.
- Dialogue and after-race talk work up to 160 blocks (he may be far away when a race ends).
- The song is `sounds/theme.ogg`, a mono stream with attenuation 32. Source: `reference/`.

## Assets
`tools/gen_skin.py` (skin from the reference screenshot), `gen_assets.py` (towel, medal, item sprites and models),
`gen_sounds.py` (effects and sounds.json), `gen_lang.py` (en_us and id_id).

## Testing
Superflat test world with simulation distance 10. Tested in game: spawning by day, leaving at night, jog/idle/
greet, dialogue, race win and loss, speed-potion foul, rematch with the waiting start, medal award and wearing,
butt sizes 1 to 5 with jiggle, song with music suppressed.

## Versions
- 1.0.0: first release.
- 1.1.0: elbows and knees; every pose redone with them (run cycle with knee fold, crouched start, new gestures).
  After a race he stays put for 3.5 s (hands on knees, or celebrating) before walking over.

## Showcase video (dist/pelari-kalcer-showcase.mp4)
60 s, 1280x720, 30 fps, Indonesian captions, no voiceover, styled as a mock sports broadcast ("KSN").
- `tools/video/mix.py` builds the soundtrack: the song (credited on screen) only in the opening (1.2–12.7 s)
  and the closing (51.8–60 s); the middle is synthesized music (lofi groove, 172 bpm race track, oom-pah gag
  tune) plus the mod's own sound effects placed on the action.
- `tools/video/render.py` cuts the recorded clips (x11grab of the dev client, kept out of git), adds zooms,
  lower thirds, titles and the towel-stripe wipes, and encodes with ffmpeg. Both read from one clip folder (`V`).
- `tools/video/render_reels.py` makes the vertical 9:16 (1080x1920) Reels/Shorts cut with the same timing and
  soundtrack (`dist/pelari-kalcer-showcase-reels.mp4`): crop shots follow the subject, dialogue and HUD shots
  show a 4:3 window over a blurred background, and text keeps clear of the Reels UI zones.

## 1.1.1
- Mod list logo (`pelarikalcer_logo.png`, from an in-game portrait), homepage and issue tracker links in
  `neoforge.mods.toml`. No gameplay changes. Upload kit for Modrinth/CurseForge built in `dist/upload-kit/`.

## 1.1.2
- Fixed the theme song never playing: `theme.ogg` had been converted with the mp3's cover art as a Theora video
  stream ahead of the audio, and Minecraft's Ogg decoder plays nothing from such a file. Re-encoded audio only
  (`ffmpeg -i song.mp3 -map 0:a:0 -vn -ac 1 -c:a libvorbis -q:a 5 theme.ogg`). Checked through the dev client's
  OpenAL wave-file output: silent with the old file, the song (spectrum match 1.00) with the new one.

# Letter Town for PICO

Letter Town Chapter One is a cozy word-garden game: flowers grow letters, letters make words, and words become wonderful things. This repository is its port from a WebXR game on Meta Quest 3 to a native PICO app, built with the PICO Spatial SDK (Android, Kotlin).

## What you play

- **The story board:** a PICO window with the whole game. Hudson welcomes you and you choose a name for your town book.
- **Your garden:** eight plots. Plant seeds, water them so they grow twice as fast, add Super Grow for double letters, and pick blooms for letter tiles and cut flowers.
- **Spelling:** spell words from your letter tiles from a 36,060-word town dictionary, then sell them, stock them on the Word Cart, or give them to neighbors who asked for them.
- **Kit's seed shop:** mixed and named flower seed packets, and Super Grow.
- **The carts:** bouquets on the Flower Cart sell over time, and Word Cart sales go into the cashbox.
- **The town:** neighbors' word requests, and a twelve-plot community garden that other neighbors plant in too.
- **The Welcome Sign:** fill the chapter's story with words you know to restore the town's sign. Cat Girl then writes about you in her journal.
- **Home:** choose a cottage and a housewarming gift, then place item words you craft (LAMP, CHAIR, BED and more).
- **The 3D garden table:** a PICO Stage. Your eight plots stand in front of you as her 3D models (seed, sprout, bud, then the flower in its own color), with Hudson and the Word Cart beside the table.

The voice lines are the recorded cast (Hudson, Snowy, Merry, Kit, Phineas, Mayor Ren).

## Input

Every button on the board works with **hand tracking** (look or point, then pinch; or poke with a finger) and with **controllers** (aim the ray and pull the trigger). The PICO window system turns all of these into the same press. Each button also has a stable name (for example `tab_garden`, `water_0`, `word_craft`), so `pico-cli` can press it during automated tests.

## Testing on the PICO emulator

1. Install the PICO emulator and the PICO CLI (Node 20 or newer): `npm install -g @picoxr/pico-cli`, then `pico-cli setup`.
2. Start the emulator: `pico-cli emulator start`.
3. Get the APK: open the **Actions** tab, then the newest **Build PICO APK** run, and download **letter-town-pico-apk**. It holds `LetterTown-PICO.apk`.
4. Install and open it: `pico-cli app install LetterTown-PICO.apk`, then open **Letter Town** from the app library.
5. Try this path:
   1. Press **Next** twice. Spell a name with the letter keys, then press **Start my town**.
   2. On **Garden**, water a growing plant. When a plot says it is in bloom, press **Pick** for letters and a cut flower.
   3. On **Spell**, tap F L O W E R, then press **Craft**. Then **Sell now** or **Word Cart**.
   4. On **Kit's Shop**, buy a 5-pack, then plant a seed in an empty plot.
   5. Press **Open the 3D garden** to see the garden table in front of you.
   6. On **Welcome Sign**, press **Surprise me**, then **Read it aloud and restore**.

A watered seed blooms in 2 minutes and an unwatered one in 4. Progress is saved on the device and keeps growing while the app is closed.

## Building

- **On GitHub:** every push runs `.github/workflows/build-apk.yml`. It tests the game rules and builds the APK.
- **On a computer:** you need Android Studio or the Android SDK (API 35) and JDK 17. Run `./gradlew -p core test` for the rules tests and `./gradlew :app:assembleRelease` for the APK.

## Layout

| Folder | What it holds |
| --- | --- |
| `core/` | The game rules in plain Kotlin (ported from `source-webxr/rules/game.js`), the dictionary, the story and the dialogue, with tests |
| `app/` | The PICO app: the story board window, the 3D garden Stage, saving and voices |
| `source-webxr/` | The original Quest 3 WebXR build (Round 8, R8-24, Nov 18 2026), with all of its art, 3D models, voices and video. The app packs its `assets/` folder directly. |
| `tools/glb_bounds.py` | Measures each 3D model so the app can size it the way the web build did |

## Built with

PICO Spatial SDK 6.3.4, Kotlin 2.1.20 and Jetpack Compose. Ported with help from Claude (Anthropic).

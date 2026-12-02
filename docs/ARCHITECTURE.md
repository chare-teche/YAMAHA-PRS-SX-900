# Architecture and Phase 0 findings

## Stack and entry points

- Android application built with Kotlin, Jetpack Compose, Android Gradle Plugin, and Gradle; compile/target SDK 34 and Java/Kotlin 17.
- `app/src/main/java/com/example/MainActivity.kt` configures the immersive landscape activity, document pickers, theme, and `ImageConsoleApp`.
- `app/src/main/java/com/example/ui/ImageConsole.kt` renders the panel artwork, LCD overlay, touchscreen hit areas, and playable keyboard. `Console.kt`, `Components.kt`, and `Screens.kt` contain the earlier/composable UI pieces and reusable controls.
- `app/src/main/java/com/example/viewmodel/ArrangerViewModel.kt` owns the shared `UiState`, maps UI actions to engine commands, loads preferences, and coordinates document-provider imports.
- `app/src/main/java/com/example/audio/` contains the real-time engine, voices, styles, drum map/kits/samples, and tone processing.
- `app/src/main/java/com/example/formats/` contains Yamaha/Music Studio readers, style conversion, library access, and inspection of formats that are not playable.
- `app/src/test/java/` and `app/src/test/resources/` hold JVM tests and real `.STY`, `.Style`, and drum-kit fixtures. `.github/workflows/build.yml` runs unit tests and builds the debug APK.

The existing Android source/resource layout already separates UI, state, audio, and format I/O. It is retained rather than moving packages or Android resources into a web-style `src/`/`assets/` layout; doing so would create broad package/build churn without improving the requested panel work. `viewmodel` is the state boundary and `formats` is the I/O/data boundary.

## Audio path

Compose input calls `ArrangerViewModel`; the view model sends small `Cmd` messages through `SynthEngine`'s concurrent queue. A dedicated audio thread consumes commands, runs the accompaniment sequencer at audio-block timing, renders fixed voice pools, mixes and limits the result, and writes stereo PCM to a streaming low-latency `AudioTrack` at 44.1 kHz. Melodic voices are synthesized from wavetable timbres; drum samples come from `ethio_drums.bin` and optional imported drum-kit samples. The screen does not mutate audio buffers directly. `renderOffline` supports JVM render tests.

## State and persistence

`UiState` in `ArrangerViewModel.kt` is the observable screen/engine state (current screen, styles, transport, mix, parts, panel indicators, keyboard, imports, and diagnostics). `StateFlow` publishes updates to Compose. Settings and registrations use `SharedPreferences`; imported styles and drum kits are copied under the app's private `files/library` directory. Added folder trees use Android's Storage Access Framework persisted URI permissions. Unsupported files inspected by the app are copied unchanged to the private inbox.

## File loading and format support

- Yamaha SFF1/SFF2 `.STY` is parsed by `StyParser` (MIDI events, sections, CASM, and OTS) and converted by `StyleConverter`. The tests use the real `.STY` files in `app/src/test/resources/sty/`.
- Music Studio Rhythm `.Style` is parsed by `MusicStudioStyle`; `tegri_notes_only.Style` is a real test fixture. It imports style notes/sections, but embedded audio is not used by playback.
- Music Studio drum `.Instrument` kits are parsed by `MusicStudioKit`; two real drum-kit fixtures are under `app/src/test/resources/kits/`. Pitched `.Instrument` voices are not supported.
- `FileInspector` streams an inventory/preview for unknown binaries, ZIP packages, and MIDI-like files; it does not claim unsupported content is playable. `.SET`, `.RGT`, `.PAD`, and general MIDI playback are not implemented.
- `Library` streams file reads and skips oversized MIDI chunks, but files that must be materialized as byte arrays are capped at 30% of the app heap (and below the JVM array limit); Music Studio rhythm slimming also has a memory ceiling. This is a known mismatch with the requested unlimited-import/streaming-storage goal, not an unlimited importer.

`FormatLoader<T>` defines `canLoad`/`parse`/`preview`, and `StyleLoaderRegistry` routes recognized style imports to wrappers around the tested readers. Unknown files continue through `FileInspector` as streamed, non-playable inspection reports; they are not guessed or presented as playable.

## Panel and references

`app/src/main/res/drawable-nodpi/panel_ui.png` is the original 1780 x 421 panel artwork and remains byte-identical. Mixer/Slider mode uses the separately supplied `panel_slider_mode.jpg` as its alternate panel background; the source image is kept unchanged and top-cropped at display time to exclude the blank area below the panel. Both images are SHA-256 protected in CI. `app/src/main/assets/ui/panel-map.json` describes 78 unique control areas across the 55 numbered reference groups, with center/size percentages and action names; `ImageConsole.kt` loads those bounds and retains the existing action handlers through stable legacy anchors. Long-pressing the Yamaha logo opens calibration mode; drag a box to move it, drag its lower-right handle to resize, and tap the toolbar to copy the JSON. Lit buttons pulse, the mixer fader caps glide to their values and the active level LEDs pulse, and button presses use an 8 ms haptic tick when supported.

References A (LCD pages), B (numbered 55-button map/control strip/keyboard), and the LED lighting preview are copied unchanged under `docs/reference/`; D (the old-app screenshot) was not supplied. Existing hit areas are in `ImageConsole.kt`; Phase 1 moves their geometry into a map derived from B and fitted to the existing C artwork dimensions. B includes the replacement keyboard layout, so D is not needed to infer it. The exact panel SHA-256 is pinned by `tools/verify_panel_hash.py` and checked by CI.

## Known gaps and exact inputs needed

1. Two or three representative ORG Music Studio rhythm `*.style` files, including files with embedded samples if that playback is expected.
2. One representative ORG `*.set` file to inspect its real structure before implementing a set parser.
3. If pitched sampled voices are requested, one or two pitched-voice Music Studio `*.Instrument` files; the supplied `.Instrument` files are being checked against the existing drum-kit reader and must not be assumed to be pitched voices.

Existing `.STY`, `.Style`, and drum-kit fixtures are already in the repository. The supplied `2X LIVE DRUMS.Instrument`, `2XX AS4.Instrument`, `2XX Techno.Instrument`, `2XX STANDARD.Instrument`, and `2XX AS2.Instrument` remain sample inputs only and are not bundled in the app.

## Repository checks

- Run unit tests with `gradle testDebugUnitTest --no-daemon`.
- Build the debug APK with `gradle assembleDebug --no-daemon`.
- CI runs `python3 tools/verify_panel_hash.py` before the unit tests so any byte-level change to the protected artwork fails the build.

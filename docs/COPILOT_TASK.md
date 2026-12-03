# Task book for GitHub Copilot — ETHIO YAMAHA "ORG Studio edition"

Read `AGENTS.md` and look at every picture in `docs/design/` first. Do the steps IN ORDER, one pull request per step. After each step: build green, unit tests green, then stop and report. Do not start the next step in the same pull request.

---------------------------------------------------------------------
## STEP 1 — Panel from `panel_ui.png` with LIVE animated lights
---------------------------------------------------------------------
STATUS: a first full version of this step is ALREADY in the repo (files `ui/ImageConsole.kt`, `ui/Led.kt`, `ui/PanelActions.kt`, `ui/PanelSpec.kt`, `assets/panel_hotspots.json`, `ArrangerViewModel.toggleSplitLearn`). It was written without a compiler. Your job for this step: (a) make the build green and fix any compile error, (b) check every item below against the code and fix gaps, (c) add the Settings switch for "Hotspot debug" and "Haptics" (today: long-press STKS = debug, haptics always on), (d) add unit tests for `panelLook` (sections, registration, start) , (e) do NOT rewrite the design, improve it.
Goal: the top of the screen is `panel_ui.png` (1780x421, aspect 1780/421), the real playable keyboard is below it. Every button of the picture is a touch area that works, and every light is a live animated LED driven by app state.

1. Replace `ui/ImageConsole.kt` (an older version with hard-coded coordinates for a different picture may exist: delete its numbers). `MainActivity` shows `ImageConsoleApp`.
2. Load `assets/panel_hotspots.json` once at start (kotlinx or org.json, no new heavy library). Build all touch areas from it, using fractions: left = cx - w/2 divided by 1780, and so on, inside a `BoxWithConstraints` with `aspectRatio(1780f/421f)`. Never use dp for positions.
3. Add a "Hotspot debug" switch in Settings (page 5 of the LCD). When on, draw the cyan boxes and magenta LED slots with their ids, like `docs/design/04_hotspot_map.png`, so the owner can fix a wrong position by editing only the JSON.
4. `kind` in the JSON: button, roundbutton, knob (drag up/down 0..1), dial (drag, one step per `stepPx` pixels, tempo), lcd (see step 2). `action` is a name; map each name to the matching `ArrangerViewModel` function in ONE `when` block (`PanelActions.kt`). Meaning of the numbers is in `docs/design/02_full_interface_numbered.png` ("WHAT EACH BUTTON DOES"). Where a function does not exist yet, add it to the ViewModel.
5. LED engine (`ui/Led.kt`):
   - `LedState` per button id: OFF, ON, BLINK(period), PULSE (breathing), FLASH (one 120 ms flash). An `Animatable<Float>` brightness per LED: attack 40 ms, release 220 ms (a real LED fades, it does not snap).
   - Draw each LED in a `Canvas` over the picture, at the JSON `led` rectangle: first a soft glow (radial gradient, radius about 3x the LED height, `BlendMode.Plus`, alpha = brightness*0.6), then the pill (color `color`), then a bright core (`core`) of 60% width. This must look like the lit LEDs of the picture.
   - COVER the lights painted into the picture: for every hotspot with `bakedLitInPicture = true`, draw the unlit patch described in `coverFrom` BEFORE any live LED, ALWAYS (also when the LED is on, the live LED is drawn on top of the patch). Use `drawImage(image, srcOffset, srcSize, dstOffset, dstSize, filterQuality = None)` copying the patch from the same picture: panel buttons copy 36x27 px from CH-SU (cx-18, cy-17); the bottom strip copies 36x26 px from Registration 5 (cx-18, 326); keyboard set 1 copies only the upper 15 rows (so the digit "1" stays). START has no unlit sample: cover it with a rounded rect of its face grey and an unlit notch.
   - Nothing is lit at app start except what the state says (for example Variation A and Registration 1 when selected).
6. LED rules (state -> light). All lights are driven from `UiState`, never from the touch itself, except the 120 ms press FLASH:
   - INTRO / VARIATION / FILL / ENDING / BREAK: blue ON = selected or armed target; ORANGE solid = this section is playing now; the armed next-section BLINKS at the tempo (period = one beat). Fill/Break/Ending flash orange while playing and return to the main section LED when finished.
   - START: green ON while the style runs, and a short bright pulse on beat 1 of every bar. OFF when stopped. If Sync Start is armed: green BLINK (slow).
   - REGISTRATION 1–8: orange ON = the recalled memory; blue ON = a stored memory (not active); OFF = empty. While RECORD is armed (26): all slots PULSE gold-orange until one is tapped, then FLASH x3.
   - PADS 1–4: FLASH for the real length of the pad sound.
   - CH-ME/CH-MU/DR-MU/CH-SL (chord/bass/drum/pad tracks): orange ON = track audible, OFF = muted. TEMPO (11): FLASH on each tap. AUTO FILL (16): ON when enabled. FADE (21): PULSE while fading. SYN START/STOP: ON when enabled. MODE (30): ON when master tone is not Flat. FX/SET (29): ON when reverb is not off. PEDAL (34): ON while sustain is held. SPLIT (35): BLINK while waiting for the split key. UPPER/MIX1/MIX2/SPLIT VOICE (36–39): ON when that part is enabled. Q.T. (43): ON when accompaniment is on. KEYBOARD SET 1–4: ON for the active One Touch Setting; 5: ON while the Voice browser is open. RECORD (26): PULSE when armed, also while a recording runs.
   - Style tempo beat: nothing else blinks. No random animation.
7. Multi-touch: several buttons and several keys can be held at the same time. Use `pointerInput` with `awaitPointerEventScope` per hotspot, never one global gesture that steals touches.
8. Haptics: 10 ms light vibration on press (switch in Settings).
Acceptance: screenshot at 2400x1080 and 1920x1080 landscape shows the panel picture complete, no light on at start, pressing Start turns the green LED on, pressing Variation B turns B blue and the playing variation orange; debug switch shows boxes exactly on the buttons.

---------------------------------------------------------------------
## STEP 2 — LCD pages inside the picture's LCD
---------------------------------------------------------------------
The LCD is hotspot 55 (`rect` = x 738, y 60, 316 x 178 px of the picture). Build ONE composable `LcdHost` that renders a fixed virtual screen of 800 x 450 units and scales it to the LCD rectangle (`graphicsLayer` scale or `Canvas` scale) so fonts and sizes never overflow on any phone. Pages exactly as in `docs/design/01_lcd_pages.png` (orange title bar, navy cells, same texts):
1 Main page (Upper, Mix1, Mix2, Split cells; left info cells; right column SPLIT/KEYS/OCT/TRANS/REVERB values) · 2 Style browser (category column, 2x4 style cells, P1..Pn page tabs, arrows) · 3 Voice browser (target tabs Upper/Mix1/Mix2/Split, category column, voice cells, page tabs, split point + part on/off) · 4 Slider (8 style tracks + Upper/Mix1/Mix2/Split + Master, vertical faders 0-127, M = mute) · 5 Settings menu (9 tiles) · 6 Keyboard (7–32 keys, start octave, labels, fixed velocity, height / black width / black height sliders) · 7 User chord (Auto / 1 / 2 / 3 keys) · 8 Registration (8 slots, RECORD hint) · 9 Multi pad (4 pads + kit name).
Every tap target inside the LCD is at least 24 virtual units high. Page switching uses the existing `Screen` enum plus any new ones you need. Pages P1..Pn are computed from the list size (no fixed 5).

---------------------------------------------------------------------
## STEP 3 — Keyboard bar and keyboard (from `02_...` bottom and `03_keyboard_reference.png`)
---------------------------------------------------------------------
Between the panel and the keys draw the control bar of image 02: PITCH (bend), KEYS (< 15 >, 7..32), OCTAVE (< C3 >), SPLIT (B3, tap then touch a key), USER CHORD (AUTO / 1 KEY / 2 KEYS / 3 KEYS, the active one lit red-orange), SUSTAIN ON/OFF, LOCK ON/OFF. Left of the keys: PITCH and MOD vertical faders (pitch springs back to centre).
Keys: white keys long, glossy white with a light-grey gradient and rounded bottom corners; black keys glossy black with a highlight stripe (see reference); a thin red line on top; pressed keys get an orange/blue glow. Note names on C keys only (switch in settings). A yellow vertical line marks the split point and the labels "SPLIT voice + USER CHORD zone" / "UPPER + MIX voices" show under it. Keep existing settings: key count, start octave, black key width/height, key height, fixed velocity. Velocity from touch height as now.

---------------------------------------------------------------------
## STEP 4 — Folder import: unlimited, previews everything
---------------------------------------------------------------------
1. User picks a folder (`OpenDocumentTree`, persistable permission, several roots allowed) or many files. Scan RECURSIVELY on a background coroutine with a progress line in the LCD ("Scanning... 1240 files"). No file count limit, no size limit, never load a whole file list into one object: stream into the Room index (uri, display name, size, modified time, kind, parent folder, hash of the first 64 KB) and show the first page at once while scanning continues.
2. Detect the kind by extension AND by content sniffing (existing `FileInspector`): Yamaha `.sty` / `.prs` / `.bcs` styles, Music Studio `.Style` rhythms, `.Instrument` voices and drum kits, `.mid`, `.sf2`, `.wav`. Unknown files are listed as "other" and never crash the scan. One broken file must not stop the others (try/catch per file, count errors, show "3 skipped").
3. Show everything: Style browser lists ALL rhythms of the folder, 8 per page, tabs P1, P2, P3, P4 ... Pn generated from the count (scroll the tab row horizontally). Voice browser the same for voices. Folder name is a category in the left column (plus the existing categories), and a search field filters by name.
4. "Send to a place": long-press a rhythm -> choose "Built-in slot" (replaces the style the user selects in the Style browser, remembered in Room) or "Part P1..P4" (user pages of voices/styles, + button imports to the next free slot). A "Send whole folder to P1..Pn" action fills pages in order.
5. Preview: tap once = select, tap the speaker icon or long-press = audition (2 bars of the rhythm with a fixed chord C, or 3 seconds of a voice with a C major chord) without changing the current style. Stop the audition when another one starts or the page closes.
6. Samples and styles are loaded lazily and cached (LRU by memory); parsing happens off the main thread.
Acceptance: a folder with 500 mixed files imports, scrolls smoothly, the 7 broken ones are counted, preview works on any rhythm.

---------------------------------------------------------------------
## STEP 5 — ORG Music Studio voice and drum assignment logic
---------------------------------------------------------------------
Use the existing parsers (`formats/MusicStudioStyle.kt`, `audio/MusicStudioKit.kt`, `audio/DrumMap.kt`, `formats/StyParser.kt`, `formats/StyleConverter.kt`) and the sample files under `app/src/test/resources` to learn the real formats. Do not invent file layouts: read the files.
1. A rhythm (.Style or .STY) is played with the voices and drum kit IT asks for. For each track/channel: use its program/bank/instrument reference -> find that voice among the imported `.Instrument` files (match by exact instrument name first, then by GM program number and category), else the built-in voice for that GM program. Remember the match in Room (`style_voice_map`) so it is instant next time and can be corrected by the user in the Slider page (tap a track name -> pick another voice).
2. Drum tracks: take the drum kit referenced by the style, else the kit the user picked as "Default kit"; map every drum note to a sample with the ORG note map (the kit's own note->sample table, the same logic as the original ORG assignment screen). Missing notes fall back to the nearest General MIDI drum sound (kick, snare, hats, toms, percussion). Crash is never played.
3. A screen "Assign" in Settings lists for the current style each track -> voice/kit with a play button and an "auto assign again" button.
4. Importing a rhythm and its voices/kits from the same folder together must work: voices found in the same folder are preferred over the rest.
5. Unit tests: one per rule (match by name, by program, drum note fallback, missing instrument).

---------------------------------------------------------------------
## STEP 6 — Sound and drum quality, stability
---------------------------------------------------------------------
1. Drums: velocity layers when the kit has them, round-robin for repeated hits, no clicks (2 ms fade at sample start/end), per-drum pan and level from the kit, resampling with cubic (Hermite) interpolation instead of linear, normalize loudness per kit (target about -14 LUFS equivalent peak-safe), soft limiter on the master bus.
2. Voices: SF2/Instrument loops with crossfade, release tails, key-switch off; polyphony pool of at least 64 voices with oldest-quiet-voice stealing (never the newest note), per-part volume and pan, reverb send.
3. Engine: AudioTrack `PERFORMANCE_MODE_LOW_LATENCY`, 48 kHz float if supported, buffer size selectable in Settings > Audio, no allocation or lock in the render loop, underrun counter visible in the LCD status line.
4. Stress test (unit/instrumented): 32 simultaneous voices + style with 8 tracks for 5 minutes without an underrun or crash.
Report measured latency and underruns in the pull request.

---------------------------------------------------------------------
Every step: update `README.md` (what changed, how to test), add tests, keep the GitHub Actions build green.

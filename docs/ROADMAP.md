# Roadmap

Each milestone ends with an app you can install and use.

## ✅ Milestone 1: Interactive canvas editor

- Multi-module skeleton: `core/model`, `core/render`, `feature/editor`, `app`.
- Full v1 JSON schema (layers, shapes, typography, chips, rules, tap actions) with unit tests.
- Shared `WidgetRenderer` (android.graphics):
  - parametric shapes and per-corner radii,
  - boolean cut-outs,
  - solid, linear, radial, sweep and mesh fills,
  - stacked shadows with spread,
  - inside, center and outside strokes,
  - opacity and blend layers,
  - auto-fit, curved, gradient, outlined and shadowed text,
  - group masks and Auto-Row / Auto-Column layout.
- Compose editor:
  - live wallpaper background (clear, dim or blur, a picked photo, or a wallpaper-colors fallback),
  - tap to select, drag, corner resize, rotate handle, two-finger pinch and twist,
  - magnetic snap guides (edges, centers, equal spacing) with a haptic tick, live readouts,
  - contextual bottom panel that slides away while dragging, with 5 essential tabs per layer
    type, "More options" drawers and `?` micro-explainers,
  - thumbnail pickers for shape, surface style, font, blend mode, shadow, layout and mask,
  - chip text field with an Insert Data bar,
  - layer drawer with live thumbnails, drag-to-reorder, and hide and lock toggles,
  - undo/redo with slider coalescing, debounced autosave.
- A home-screen widget drawn from the same renderer, refreshed on save and on resize.

## ✅ Milestone 2: Shapes and type, complete

- **Boolean ops on the canvas:** each cut-out has a diamond handle you can drag. "Combine with
  another shape" (Shape → More options) merges a sibling shape into the selected one as a
  Merge, Cut out, Overlap or Exclude op, keeping its position and rotation. This replaced the
  multi-select originally planned here; multi-select moves to Milestone 6.
- **"Fit Inside Shape" for every layer type:** images and groups get a mask directly. Shapes,
  text and progress layers are wrapped in a masked group with one tap (Size tab).
- **Image layers:** added from the photo picker (no permission needed), downscaled to 2048 px
  and copied into app storage. Fill, Fit or Stretch, with rounded corners or any mask shape.
- **Imported fonts:** `.ttf`/`.otf` files are checked with `Typeface.Builder` before they are
  accepted, and appear first in the live font browser.
- **Color:**
  - a multi-stop gradient editor (linear, radial and sweep; tap to add a stop, drag to move it),
  - an HSV picker with opacity and hex input,
  - an eyedropper that samples what is on screen (wallpaper or widget),
  - saved swatches stored in the project (long-press to remove).
- **Progress layers (`Layer.Progress`):** a bar that fills any shape in four directions, or a
  ring or gauge arc. It is driven by battery % or weather, with its own empty and full values,
  and rules can recolor it.
- `FileRenderAssets` gives the editor and the widget the same imported fonts and images.
- Panel tabs now survive the panel hiding during drags.

**Still open:** asset clean-up when a layer is deleted (Milestone 5, with the zip bundles),
and combining shapes that sit in different groups.

## ✅ Milestone 3: Data providers and the visual rule builder

- **One data hub (`app/providers/DeviceData`)**, shared by the editor stream and the widget
  snapshot. Everything stays on the device.
  - **Time and date:** ticks every second. For rules, time is the hour as a decimal (18.5 = 6:30 PM).
  - **Battery:** percent and charging.
  - **Media:** song, artist, album and playing state from the active media session. Needs
    notification access through `StudioNotificationListener`, which never reads notifications.
  - **Weather:** no network. It comes from on-device weather apps that broadcast the open
    Gadgetbridge format (`WeatherBroadcastReceiver`; untested against a real app), or from
    values typed into the chip sheet. °C or °F per chip.
  - **Calendar:** next event in the coming week (title, time, "in 25 min", minutes until),
    with `READ_CALENDAR` asked for only from the calendar chip sheet.
- **12-hour clock with AM/PM:** a "Clock 12h" tile, a "Time 12h" chip, and a clock style
  picker: 24-hour, 12-hour + AM/PM, 12-hour, AM/PM alone, with seconds, hour, minutes.
- **Chip format sheet:** tap a chip under "In this text". It has style tiles rendered with
  live values (time and date styles), field and unit choices, and a status card for each
  source with "Allow access", "Allow calendar" or a weather entry form.
- **Visual rule builder** (⚡ in the layer panel, with a count badge):
  - `If [data] [comparison] [value]` pills, "all match" or "any match" grouping, and the
    changes: color, outline, fade, show/hide, rotate and move.
  - Each rule shows "Active now" or "Not active" live.
  - **Try it out** gives sliders and switches for exactly the values the rules read. The
    canvas previews them while the sheet stays half open, and they are cleared when the
    sheet closes.
- Sources are re-checked when the app resumes, so permissions granted in Settings take
  effect right away.

**Not verified on a device yet:** reading live media sessions, real calendar events and
weather broadcasts (the emulator run covered the 12-hour clock, chip formats and rule
preview). **Moved:** step counting goes to Milestone 6. Daily steps need the activity
recognition permission and a midnight baseline.

## ✅ Milestone 4: Home-screen integration

- **Tap actions for each layer** (the ☝ button in the layer panel): open an app (searchable
  list with icons), play/pause, next or previous song (media keys, no permission needed),
  switch on/off, or open Widget Studio. The model collects tap areas (`TapTargets`): rotated
  and grouped layers become their bounding box, and layers hidden by a rule can't be tapped.
  On the widget, 12 invisible slots positioned with `setViewPadding` sit over the bitmap.
  That works on every Android version. Tapping empty space opens the editor.
- **On/off switches:** a toggle tap flips a value saved in the project. Its "Toggle: name"
  chip appears under Insert Data, and rules can test it. The editor picks up the new state
  when it resumes.
- **Responsive sizes:** on Android 12+ one bitmap is drawn per exact launcher size
  (`RemoteViews(Map<SizeF, …>)`); earlier versions get portrait and landscape variants. The
  bitmap memory budget is split across the variants.
- **Fit or Fill for each widget:** a configure screen with live previews, which is optional
  on Android 12+ and can be reopened from the launcher's widget settings.
- **Battery-smart redraws (`RefreshScheduler`):**
  - one non-waking RTC alarm for the next minute, hour or midnight, chosen from what the
    design shows (`DataUsage.need`). It never wakes a sleeping phone. It's exact when
    "Alarms & reminders" is allowed, otherwise Android may delay it slightly;
  - push redraws from the media listener (song or play state), weather broadcasts, edits
    and toggles;
  - a 15-minute WorkManager job as the safety net (battery %), which survives reboots;
  - reboot, clock and time-zone changes, and app updates reschedule everything;
  - every redraw is skipped when nothing visible changed (`DataUsage.signature`).
- **Home screen sheet** (background menu → Home screen…): how many copies are placed, the
  redraw cadence in plain words, "Add to home screen" (pin request), and "Allow exact clock".
- The widget picker shows a preview image.

**Verified on the emulator (API 37, Pixel launcher):** adding the widget from the app, the
widget matching the editor, tap → app launch, tap on empty space → editor, toggle tap →
state saved, and the minute tick updating the clock. **Not verified:** the Android 8–11
portrait and landscape variants, and media-key taps with a real player.

## ✅ Milestone 5: Projects, persistence and sharing

- **Many designs.** Each design is `projects/<id>/project.json`, indexed in Room (`projects`
  table). The JSON keeps the schema free to change without database migrations. Imported fonts
  and images share one pool (`projects/assets/<assetId>.<ext>`). Files no design uses are
  deleted on start, once they are over an hour old.
- **Upgrade from Milestones 1–4:** the old single `current.json` moves into the library on
  first start and becomes the default design, so widgets already placed keep showing it.
- **Gallery** (the app's new home screen):
  - live thumbnails drawn by the shared renderer, with live data and each design's saved switches,
  - an "On home screen" badge,
  - Rename, Duplicate, Export as .zip, and Delete (with confirmation).
  The editor has a back arrow, and you tap its title to rename.
- **New widget → 8 starter templates** with live previews: Clock & battery, Minimal 12-hour,
  Now playing (with media tap buttons), Weather, Up next (calendar), Battery bar, Day ring
  (fills through the day), and Blank. Name clashes get a number ("My first widget 2").
- **`.zip` bundles** (`project.json` + `fonts/` + `images/`):
  - Export keeps only the assets the design uses.
  - Import validates every entry (allow-list, no path tricks), caps sizes against zip bombs,
    gives assets fresh ids so they can't overwrite existing files, checks fonts and images
    before keeping them, migrates old schema versions, and shows plain-English errors.
- **A different design for each widget:** the configure screen picks the design (with
  previews) as well as Fit or Fill. "Add to home screen" in the editor binds the new widget to
  that design, through a callback from the launcher. Unbound widgets show the default design.
  Toggle taps and "open editor" taps go to the right design, and refresh planning uses the
  fastest need among all placed designs.

**Verified on the emulator:** migration, gallery, templates, export to Downloads, import back
(photo included), and two widgets showing different designs.

## ✅ Milestone 6: Polish

- **Multi-select:**
  - Long-press a layer (or a row in the layer drawer) to add it or remove it.
  - Drag on empty canvas to marquee-select top-level layers.
  - Only siblings can be selected together.
  - Dragging any selected layer moves them all, snapping as one box.
  - The multi-layer panel has:
    - align left, center, right, top, middle or bottom (`Arrange.align`; a single layer
      aligns to its group or the widget),
    - space evenly across or down (`Arrange.distribute`, needs 3 or more),
    - Make Freeform Group, which keeps stacking order and positions,
    - Combine shapes (merge, cut out, overlap or exclude into the bottom-most shape),
    - Duplicate and Delete.
- **Canvas zoom and pan:** two fingers on empty space (or on an unselected area) zoom
  (50–800%) around the pinch point and pan. Two fingers on the selected layer still scale and
  rotate it. Double-tap empty space or tap the "150% · Reset" chip to reset.
- **Rulers** along the top and left, in design units. The tick spacing adapts to the zoom,
  the widget's extent is shaded, and the selection's extent is highlighted. Toggle them from
  the background menu.
- **Keyboard:** arrows nudge 1 unit (Shift: 10). Delete removes, Esc deselects,
  Ctrl+Z / Ctrl+Y undo and redo, Ctrl+D duplicates, Ctrl+A selects all, Ctrl+G groups,
  and Ctrl + / − / 0 zoom. Nudges merge into one undo step.
- **Steps today** chip (`DataRef.Steps`) from the hardware step counter. Its baseline
  survives midnight (counted from the last reading before it) and reboots (carried over). It
  asks for the activity-recognition permission from the chip sheet, and works in rules and
  progress bars (0–10,000 by default). Widgets that show steps take a fresh reading on each
  redraw.
- **Accessibility:**
  - The canvas has a TalkBack description ("Widget canvas, 5 layers. Selected: Clock.") and
    actions: select next or previous layer, move left/right/up/down, delete, deselect, reset zoom.
  - Picker tiles announce their name and selected state.
  - Layer drawer rows offer "Add to selection" as a long-press action and report their state.
  - Visibility and lock toggles have 48dp touch targets.
- **Performance:** each renderer caches shape outlines (boolean ops included), gradient
  shaders and auto-fit font sizes, keyed by the immutable model values (`RenderCache`). An edit
  produces a new key, so nothing goes stale. The editor and the widget each own their
  renderer, so cached Paths and Shaders never cross threads.

**Verified on the emulator:** marquee selection, long-press to remove from the selection,
align to the top, arrow-key nudging, undo, and rulers. **Not verified:** two-finger canvas
zoom (the emulator's `input` tool can't do multi-touch), the step counter (no hardware
sensor), and a TalkBack session.

## ✅ Element library (after Milestone 6)

Designs like stacked, tower and hybrid clocks, music players, calendars, bento quick
settings and analog faces are now built from small independent elements (`Elements`,
8 categories, over 70 elements, each previewed live in the Add panel):

- **Time parts:** hour, minutes, seconds, AM/PM, colon, plus combined clocks. **Date parts:**
  weekday, day, month, year, full date. Each part's chip sheet lists only that part's
  formats (`ClockParts`):
  - Hour: 12/24-hour, padded, or a single digit (12h or 24h).
  - Minutes and seconds: padded, unpadded, or a single digit.
  - AM/PM: AM, am, A, a.
  - Weekday: full, short, two letters, first letter, capitals, or a number.
  - Day: number, 2 digits, 26th, a single digit, day of the year, or week of the year.
  - Month: full, short, first letter, capitals, number, or 2 digits.
  - Year: 2026 or 26.
  These use pattern prefixes in `DataFormat` (`ord:`, `initial:`, `two:`, `upper:`, `lower:`,
  `digit:`), so they work in any text.
- **Music:**
  - Play, pause, play/pause (swaps its icon while playing), back, next, volume up and down,
    and mute buttons.
  - Song, artist, album, song time, song length, and a song progress bar (new `MediaField`s).
- **Quick settings tiles** for Wi-Fi, Bluetooth, mobile data, flashlight, Do Not Disturb,
  sound, airplane mode, auto-rotate, location, alarm, battery saver and dark theme. They
  turn red while the setting is on (new `DataRef.Device`, read without runtime
  permissions). A tap opens the system panel or settings screen (`TapAction.OpenSystem`),
  and the flashlight toggles directly (`TapAction.Flashlight`).
- **Clock face:** hour, minute and second hands are groups that turn with the time
  (`Layer.Group.spin`). Add hour dots, minute dots, 12·3·6·9 and a round face. They're all
  140×140, so they line up when dropped.
- **Icons:** 25 vector icons (`Layer.Icon`, `IconSet`) that take any fill or gradient.
- **Four new templates built from elements:** Hex analog, Bento quick settings, Stacked
  clock, and Music bar.

**Weather and calendar cards** (added next):

- **Weather:** a weather icon that switches between sun, sun behind a cloud, cloud, rain,
  storm, snow and fog to match the sky. It's one group, with each picture shown by a rule.
  Also a sun, temperature, conditions, city and high/low. New weather fields: `Sky` (one of
  7 kinds, read from the conditions text by `Sky.from`) and `City` (typed in, or the
  `location` a weather app sends).
- **Calendar:**
  - A month calendar (`Layer.MonthGrid`) with today circled; weeks start on Sunday or Monday.
  - A year title, a "21 Thu May" date stack, event title, event time (12h, or the new 24h
    `StartTime24`) and "in 20 min".
  - An event pill. Tapping it opens the calendar app (`SystemTarget.CalendarApp`).
- **Cookie shape:** a scalloped circle (`ShapeSpec.Cookie`), used for the sun and also
  available as a mask.
- 5 new icons: cloud, drop, bolt, snow and moon (30 in all).
- **Two new templates:**
  - Weather card: the hills turn grey when it rains.
  - Your day: the date, weather, next event and this month at a glance.

**Album art and Bluetooth** (added next):

- **Album art:** an image layer can show the cover of the song that's playing
  (`Layer.Image.live = AlbumArt`). The cover comes from the media session, the same place the
  song title comes from, and is shrunk to 512 px. While nothing plays, it shows your photo or
  a music note. It's in Add → Music, and the Music bar template now uses it.
- **Bluetooth:** the Bluetooth tile turns red while Bluetooth is on (`DeviceField.BluetoothOn`).
  No runtime permission is needed on Android 12+, just the install-time `BLUETOOTH` on older
  versions. A new **Bluetooth device** chip shows the connected headphones or speaker, read
  from the audio outputs, so it needs no permission either.
- While music access is on, home-screen widgets also redraw right away when Bluetooth, Wi-Fi,
  airplane mode, Do Not Disturb, ringer, location or battery saver changes.

**Flip clock** (added next):

- Any group can be a **flip card** (`Layer.Group.flip`). When the data it shows changes, the
  old top half folds down onto the hinge at the group's middle, then the new bottom half
  unfolds, with shading. Only cards whose text actually changes flip, so the hours stay put
  while the minutes turn.
- **Editor:** the renderer draws any moment of the fold (`FlipFrame`), and the canvas animates
  it over 600 ms. A group's panel has **Flips when it changes** and a **Preview flip** button.
- **Home screen:** widgets can't run drawing code, so the widget shows the halfway image (new
  top, old bottom). Two `ViewFlipper`s per card play view animations over it: the old top half
  falls, then the new bottom half rises. Up to 6 cards per widget can flip at once. What each
  card last showed is saved (`FlipMemory`), so a flip still works when the minute tick starts
  a fresh process. Turned (rotated) cards just change without folding.
- New elements: **Flip hours**, **Flip minutes** and **Flip day** (Add → Clock face), plus a
  **Flip clock** template (olive slab, two cards).

**Neon glass** (added next):

- **Corner gradients:** the Color panel has a **Corners** option. Pick a color for each corner,
  plus how see-through it is, and they blend smoothly across the shape (a 2×2 mesh fill).
- **Softness** (`Layer.Shape.blur`): blurs a shape's edges. A soft colored circle becomes a
  glow you can place anywhere, and several glows blend into a gradient.
- **Inner glow** (`Shadow.inside`): shadows can sit inside the outline. In a light color they
  give a lit glass rim. New presets: Inner glow, Neon rim and Inset.
- **Adjust colors** (`ColorAdjust`): brightness, contrast and saturation for shapes, photos and
  whole groups, applied with a color matrix.
- **Glass** elements (Add → Glass): Glass card, Wide glass card, Glass circle, and pink and
  blue glows. A glass card is ordinary layers: a corner-gradient tint and two soft glows in a
  group set to Fit Inside Shape, under a gradient rim with an inner glow, so every part can be
  edited.
- Four templates: **Glass clock**, **Glass battery** (charge ring, bolt while charging),
  **Glass weather** and **Glass big clock** (19 templates in all).

**Liquid glass and blur** (added next):

- Every layer has **blur** and **frost** (`Layer.blur`, `Layer.frost`), next to opacity, in a
  new **Glass** tab on every element:
  - **Blur** softens the whole element. Shapes use a mask filter; everything else is drawn into a
    small picture, blurred (`BoxBlur`, three box passes) and scaled back up.
  - **Frost** is frosted glass. Inside the element's outline, it draws what is behind it, blurred:
    the wallpaper first, then the widget's own layers underneath. A see-through fill on top tints it.
- **The wallpaper** comes from `WallpaperSource`: a photo you picked, or the real wallpaper. Reading
  the real wallpaper needs READ_EXTERNAL_STORAGE on Android 8.1–12L, and "All files access" on
  Android 13+. The Glass tab and the editor's wallpaper button ask for it ("Use my wallpaper").
- **Where the widget sits:** Android doesn't tell widgets their position. Tapping the widget
  passes its on-screen bounds to the app (`Intent.sourceBounds`), which saves them
  (`GlassBackdrop`). The widget then draws the matching piece of the wallpaper, assuming the
  wallpaper fills the screen, centered. Until the widget is tapped once, frost blurs only the
  widget's own layers.
- In the editor, frosted layers blur the wallpaper preview behind the canvas.
- New Glass elements: Frosted card, Frosted pill and Red tinted glass. New templates: Frosted
  clock, Frosted weather, Frosted date and Tinted battery (ten bars that light up with the charge,
  plus a "Charging needed" nudge). 23 templates in all.
- **Wide wallpapers:** launchers that slide the wallpaper between pages show only part of it
  (Pixel-style launchers show the left edge on the first page). Apps can't read which part, so
  the Glass tab asks: Left side, Middle or Right side (`WallpaperSource.alignX`, Left by default).
  The editor preview uses the same setting.
- **Limits:** moving the widget puts the glass out of line until it is tapped again; widgets on
  other pages of a sliding wallpaper see a different part of it; live wallpapers can't be read.

**Style packs, fonts and text looks** (added next):

- **66 bundled font families** (`BundledFonts`, about 16 MB in `assets/fonts`), all open-licensed
  (SIL OFL or Apache) from Google Fonts. Groups: Sans (Inter, Poppins, Montserrat, DM Sans…),
  Condensed (Bebas Neue, Anton, Oswald…), Rounded (Fredoka, Nunito, Quicksand…), Serif (Playfair
  Display, Lora, Fraunces…), Display (Archivo Black, Bungee, Unbounded…), Neon (Tilt Neon,
  Monoton, Orbitron…), Script (Pacifico, Lobster, Caveat…) and Digital (Doto, VT323, Press Start
  2P…). Variable fonts take any weight. The font browser groups them and previews each one on
  your own text. Fonts are `FontRef.BuiltIn(key)`, so designs stay small and portable.
- **Text looks** (`TextLooks`), one tap on the Effects tab: Plain, Soft shadow, Neon (glowing
  tube), Glow, Outline, Pop (hard shadow), Long shadow, Clay and Emboss. Each sets ordinary
  outline and shadow values, which stay editable; opacity is on the Glass tab.
- **New data:** world time (any time or date chip can show another city's time; clock hands
  have `spinZone`), the next alarm (`DataRef.Alarm`, no permission), sunrise and sunset worked
  out on the device (`DataRef.Sun`, `SunCalc`, place from your time zone or a city you pick, so
  no location permission), and screen time today (`DataRef.ScreenTime`, needs Usage access).
- **Word clock** layer (`Layer.WordClock`): an 11 × 10 letter grid that lights "IT IS TEN TO FOUR",
  with an optional glow.
- **Daylight arc:** progress rings can carry a knob at their end (`ProgressStyle.Ring.knob`).
- Four new surface styles: Clay, Neon, Bold Pop and Dot Matrix.
- **Four style packs** of templates (`StylePacks`), and the gallery has pack filters:
  - Clay: Time, Hero, Daylight, Word Clock.
  - Neon: Tube, Dial, Word Clock, World.
  - Bold Pop: Time, Stack, Daylight, Hero.
  - Dot Matrix: LED Board, Stack, Alarm, Day Ring.
  39 templates in all.

**Not available:** a second hand that ticks on the home screen (widgets redraw once a minute).

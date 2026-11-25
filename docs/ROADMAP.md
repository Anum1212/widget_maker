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

## Milestone 6: Polish

- Multi-select and marquee selection, align and distribute.
- Step counting (daily steps chip; needs activity recognition and a midnight baseline).
- Keyboard nudging, zoom and pan of the canvas, rulers.
- Accessibility pass (TalkBack labels for layers, minimum touch targets), and a performance
  pass with path and shader caching per layer revision.

# Roadmap

Each milestone ends with an app you can install and use.

## ✅ Milestone 1: Interactive canvas editor *(this commit)*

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

## Milestone 3: Data providers and the visual rule builder

- A `DataProvider` interface per source (time, battery, media session through
  NotificationListener, local weather through a user-chosen on-device source, calendar, steps),
  all on-device.
- Chip formatting sheet (12/24h, date styles, units).
- Visual rule builder: `If [chip] [op] [value] → [effect]` with pickers, AND/OR grouping and
  live preview toggles that simulate values ("Preview battery at 15%").

## Milestone 4: Home-screen integration

- Per-layer tap targets. The renderer emits hit rects, and `RemoteViews` overlays them with
  transparent click areas (launch app, toggle state, media controls, open editor).
- Battery-smart refresh:
  - `ACTION_TIME_TICK` only while the screen is on, through a dynamic receiver in a
    lightweight service, or exact minute alarms on 33+,
  - battery and media receivers,
  - `WorkManager` for slow sources,
  - redraws skipped when the resolved snapshot hasn't changed.
- Responsive scaling (fill, fit, or per-size variants) for 1×1 through 4×4+, and
  `SizeF`-mapped RemoteViews on 31+.
- A per-widget-instance project picker (configure activity).

## Milestone 5: Projects, persistence and sharing

- Room index of many projects, with the JSON body in DataStore or files. Duplicate, rename
  and delete.
- `.zip` export and import (`project.json` plus `fonts/` and `images/`), with schema migration.
- A gallery of starter templates.

## Milestone 6: Polish

- Multi-select and marquee selection, align and distribute.
- Keyboard nudging, zoom and pan of the canvas, rulers.
- Accessibility pass (TalkBack labels for layers, minimum touch targets), and a performance
  pass with path and shader caching per layer revision.

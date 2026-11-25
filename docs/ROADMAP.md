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

## Milestone 2: Shapes and type, complete

- Direct handles for boolean ops: drag the cut-out on the canvas, plus Merge and Intersect
  between two selected layers (multi-select).
- "Fit Inside Shape" on any single layer: auto-wrap the layer in a masked group.
- Image layers (photo picker, copied into the project bundle) with cover and contain.
- Imported `.ttf`/`.otf` fonts (`FontRef.Asset`), and an import button in the font browser.
- Multi-stop gradient editor, color wheel with eyedropper from the wallpaper, saved swatches.
- Rule-free progress layers (battery bar or ring) clipped to any shape.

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

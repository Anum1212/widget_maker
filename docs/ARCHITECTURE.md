# Architecture

Everything runs on the device. There are no network calls and no AI at runtime.

## Module layout

```
widget_maker/
├── core/model        Pure Kotlin (JVM). No Android imports.
│   └── dev.widgetmaker.model
│       ├── WidgetProject.kt     root document + schema version
│       ├── Layer.kt             sealed Layer tree (Shape / Text / Image / Group)
│       ├── Shape.kt             parametric ShapeSpec, CornerRadii, BooleanOp
│       ├── Paint.kt             Fill (solid / gradients), Stroke, Shadow, SurfacePreset
│       ├── Typography.kt        TextStyleSpec, FontRef, RichText + segments
│       ├── Data.kt              DataRef (data chips) + DataSnapshot contract
│       ├── Rules.kt             Condition / Effect visual rules + RuleEngine
│       ├── Actions.kt           TapAction
│       ├── geometry/            Frame, Affine, hit-testing, SnapEngine
│       ├── tree/                immutable tree ops (find / update / insert / move)
│       └── serialization/       Json config, ArgbColor serializer
│
├── core/render       Android library. android.graphics only, NO Compose.
│   └── dev.widgetmaker.render
│       ├── WidgetRenderer.kt    draw(project, canvas, scale, data)  ← the single entry point
│       ├── ShapePaths.kt        ShapeSpec → android.graphics.Path (+ Path.Op booleans)
│       ├── FillShaders.kt       Fill → Shader
│       ├── TextRenderer.kt      auto-fit, curved text, gradient fill, multi-shadow, stroke
│       ├── FontResolver.kt      built-in + imported font lookup
│       └── BitmapRenderer.kt    project → high-DPI Bitmap (used by the widget host)
│
├── feature/editor    Android library. Jetpack Compose (Material 3).
│   └── dev.widgetmaker.editor
│       ├── EditorViewModel.kt   state, undo/redo, gestures → model mutations
│       ├── EditorState.kt       immutable UI state
│       ├── canvas/              EditorCanvas (renderer host + gestures + overlay)
│       ├── panels/              contextual bottom sheets, More Options drawer
│       ├── layers/              slide-over layer drawer with live thumbnails
│       ├── text/                chip-aware text field + Insert Data bar
│       ├── wallpaper/           wallpaper background with dim/blur
│       └── theme/               studio Material 3 theme (dynamic color)
│
└── app               Application shell: MainActivity, persistence, AppWidgetProvider
    └── dev.widgetmaker.app
        ├── MainActivity.kt
        ├── data/                ProjectRepository (JSON on disk; Room/DataStore in M5)
        ├── providers/           LiveDataSnapshot (time, battery; media/weather later)
        └── widget/              StudioWidgetProvider (RemoteViews + Bitmap)
```

Dependencies only point one way:

```
app ──► feature/editor ──► core/render ──► core/model
  └──────────────────────────► core/render
```

`core/model` is plain JVM Kotlin, so the geometry, snapping, rule engine and JSON
round-trip all run as fast unit tests with no emulator.

## One renderer, two surfaces

The renderer is written against `android.graphics.Canvas`. Compose and the
widget host each give it a `Canvas`, so there is no second implementation that
could drift from the first:

```
                    ┌──────────────────────────────┐
                    │ WidgetRenderer.draw(          │
                    │   project, canvas, scale,     │
                    │   data: DataSnapshot)         │
                    └──────────────┬───────────────┘
              ┌────────────────────┴─────────────────────┐
              ▼                                          ▼
  Editor (Compose)                              Home screen (AppWidget)
  Canvas(Modifier) {                            val bmp = Bitmap.createBitmap(w, h)
    drawIntoCanvas {                            WidgetRenderer.draw(project,
      renderer.draw(project,                       android.graphics.Canvas(bmp),
        it.nativeCanvas, scale, data)              scale = densityPx, data)
    }                                           remoteViews.setImageViewBitmap(…)
    drawSelectionOverlay()   ← editor only
  }
```

- **Design units.** Every frame is stored in design units (dp-like). The
  renderer multiplies by `scale`. The editor passes "on-screen px per design
  unit", and the widget host passes the launcher cell size in px divided by the
  design size. Because only the scale changes, the two outputs match exactly.
- **The data snapshot is the only input that varies.** `DataSnapshot` resolves
  chips such as time and battery. The editor and the widget both read
  `LiveDataSnapshot`, so a rule like "battery < 20 → red" looks the same in both.
- **Overlays never enter the renderer.** Selection boxes, handles and snap
  guides are drawn by Compose on top of the rendered output, so the widget
  output can never pick up editor chrome.
- **Shared paths.** `ShapePaths` turns a `ShapeSpec` into a `Path`. The
  renderer uses it for drawing and clipping ("Fit Inside Shape"), and the layer
  drawer uses it for its thumbnails.
- **Hardware vs software.** Compose draws on a hardware-accelerated canvas and
  the widget draws on a software bitmap. `minSdk = 28` is chosen because that is
  where `setShadowLayer` and `BlurMaskFilter` behave the same on both.

## State and data flow (editor)

```
gesture ─► EditorViewModel.onDrag/onResize/... ─► transient project (StateFlow)
                                                │
gesture end ─► commit() ─► undo stack push ─────┤
                                                ▼
                                   ProjectRepository.save (debounced)
                                                ▼
                                   StudioWidgetProvider.refresh()
```

The project is an immutable data tree. Undo/redo is a stack of earlier
`WidgetProject` values, and edits use structural sharing through `tree/` helpers.

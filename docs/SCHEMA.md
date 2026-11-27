# Widget project schema (v1)

Source of truth: `core/model/src/main/kotlin/dev/widgetmaker/model/`. Every type is a
`@Serializable` Kotlin class. Sealed hierarchies are serialized with a `"type"` discriminator.

**JSON rules** (`WidgetJson`)

- `classDiscriminator = "type"`
- `encodeDefaults = false`, so files stay compact and default values are part of the schema.
- `ignoreUnknownKeys = true`, so a file written by a newer app version still opens in an older one.
- Colors are written as `"#AARRGGBB"`. Reading also accepts `"#RRGGBB"`.
- Every coordinate is in **design units**, with each frame relative to its parent.
- `schemaVersion` is checked in `WidgetJson.migrate()`, which is the single place to upgrade old files.

## Type tree

```kotlin
WidgetProject(schemaVersion, id, name, width, height, gridColumns, gridRows,
              layers: List<Layer>, assets: List<Asset>, state: Map<String, Boolean>,
              swatches: List<Argb>)                       // swatches: saved colors (Milestone 2)

sealed Layer                                  // common: id, name, frame, visible, locked, opacity, blur, frost,
 ├─ "shape"  Layer.Shape(shape, fill?, stroke?, shadows[], booleanOps[], blur, adjust?, surface?)  //  blendMode,
 ├─ "text"   Layer.Text(content: List<TextSegment>, style: TextStyleSpec)            //  rules[],
 ├─ "image"  Layer.Image(assetId, fit, mask?: ShapeSpec, cornerRadii, live?: AlbumArt, adjust?)  //  tapAction?
 ├─ "progress" Layer.Progress(source: DataRef, min, max, style: ProgressStyle, shape, track?, fill)
 ├─ "icon"   Layer.Icon(icon: IconSet key, fill)                                  // element library
 ├─ "wordclock" Layer.WordClock(font, weight, litFill, dimFill, glow, textScale)   // "IT IS TEN TO FOUR"
 ├─ "monthgrid" Layer.MonthGrid(font, weight, textFill, headerFill, todayFill, todayTextFill,
 │              weekStart: Sunday|Monday, showHeader, textScale)                   // this month, today circled
 └─ "group"  Layer.Group(children[], layout: GroupLayout, mask?: ShapeSpec, spin?: Hour|Minute|Second, spinZone?, flip: Boolean, adjust?)

sealed ProgressStyle
 ├─ "bar"(direction: LeftToRight|RightToLeft|BottomToTop|TopToBottom)   // fills the inside of `shape`
 └─ "ring"(thickness, startAngle, sweep, roundCaps, knob, knobFill?)   // knob: a dot riding the arc end

Frame(x, y, width, height, rotation)          // rotation: clockwise degrees around the center

sealed ShapeSpec
 ├─ "rect"(corners: CornerRadii)  ├─ "ellipse"   ├─ "squircle"(exponent)  ├─ "pill"
 ├─ "polygon"(sides, cornerRadius) ├─ "star"(points, innerRatio, cornerRadius)
 ├─ "arch"(bottomRadius)          ├─ "blob"(seed, lobes, wobble)  └─ "cookie"(bumps, depth)
CornerRadii(topStart, topEnd, bottomEnd, bottomStart)
BooleanOp(op: Merge|Cutout|Intersect|Exclude, shape, frame)    // → android.graphics.Path.Op

sealed Fill
 ├─ "solid"(color)  ├─ "linear"(stops, angle)  ├─ "radial"(stops, centerX, centerY, radius)
 ├─ "sweep"(stops, centerX, centerY, startAngle)  └─ "mesh"(columns, rows, colors)   // 2×2 = the Corners gradient
Stroke(width, fill, align: Inside|Center|Outside, dash[])
Shadow(color, dx, dy, blur, spread, inside)                    // stack several; inside = inner shadow or glow
ColorAdjust(brightness -1..1, contrast 0..2, saturation 0..2) // applied as a color matrix
SurfacePreset: FrostedGlass|SoftShadowCard|Neumorphic|CrispOutline|LinearGradient|MeshGradient|Clay|NeonTube|Pop|DotMatrix

sealed GroupLayout
 ├─ "freeform"  ├─ "row"(spacing, padding, align)  └─ "column"(spacing, padding, align)

TextStyleSpec(font: FontRef, size, weight, italic, fill: Fill, stroke?, shadows[],
              letterSpacing, lineHeight, align: Alignment9, case, curve, autoFit,
              minSize, maxLines, skewX)
sealed FontRef  ├─ "builtin"(family: sans|serif|mono… or a bundled font key: inter, fredoka, doto…)  └─ "asset"(assetId)
sealed TextSegment  ├─ "text"(text)  └─ "chip"(data: DataRef)

sealed DataRef                                                 // the "data chips"
 ├─ "time"(pattern: "HH:mm" 24h · "h:mm a" 12h with AM/PM · "a" AM/PM alone, zone?: "Asia/Tokyo" for world clocks)
 ├─ "date"(pattern)  ├─ "battery"(field: Percent|Charging)
 ├─ "weather"(field: Temperature|Condition|High|Low|Sky|City, unit: Celsius|Fahrenheit)   // Sky: Clear|PartlyCloudy|Cloudy|Rain|Thunder|Snow|Fog
 ├─ "media"(field: Title|Artist|Album|IsPlaying|Position|Duration|Progress)
 ├─ "calendar"(field: Title|StartTime|StartTime24|When|MinutesUntil)                 // Milestone 3
 ├─ "steps"  ├─ "device"(field: WifiOn|AirplaneOn|DoNotDisturb|RingerMode|DarkMode|AutoRotate|LocationOn|BatterySaver|BluetoothOn|BluetoothAudio)
 ├─ "alarm"(field: Time|Time24|Day|When|IsSet)   ├─ "sun"(field: Sunrise|Sunset|Sunrise24|Sunset24|DaylightLeft|DayProgress|IsDay)
 ├─ "screentime"
 └─ "state"(key)

VisualRule(id, condition: Condition, effects: List<Effect>, enabled)
sealed Condition
 ├─ "compare"(data: DataRef, op: < ≤ > ≥ = ≠ contains, value: Operand)
 ├─ "all"(conditions)  ├─ "any"(conditions)  └─ "not"(condition)
sealed Operand  ├─ "number"  ├─ "text"  └─ "bool"
sealed Effect
 ├─ "fill"(fill)  ├─ "strokeColor"(color)  ├─ "opacity"  ├─ "visible"  ├─ "rotation"  └─ "offset"(dx, dy)

sealed TapAction
 ├─ "launchApp"(packageName)  ├─ "toggle"(key)  ├─ "media"(PlayPause|Next|Previous|VolumeUp|VolumeDown|Mute)
 ├─ "system"(target: Wifi|Bluetooth|MobileData|Volume|DoNotDisturb|Airplane|Location|Display|BatterySaver|Alarms|CalendarApp)
 ├─ "flashlight"  └─ "openEditor"
```

## How the parts fit together

- **Data chips** are values, not formulas. The text editor stores each chip as a
  `TextSegment.Chip`. At render time a `DataSnapshot` resolves it. The editor and the
  widget host share the same `DataSnapshot` implementation (`app/providers/DeviceData`).
- **Rules** are evaluated by `RuleEngine.apply(layer, data)` just before each layer is drawn.
  The stored layer never changes, so the editor still shows and edits the base style.
- **"Fit Inside Shape"** is `Layer.Group.mask` (clips all children) or `Layer.Image.mask`.
  The editor wraps any other layer in a masked group.
- **Assets** (`Asset`, `FontRef.Asset`, `Layer.Image.assetId`) point at files stored as
  `<assetId>.<ext>` in app storage. `FileRenderAssets` loads them for both the editor and the widget.
- **Combining shapes** turns the other shape into a `BooleanOp` whose frame is in the
  target's local space (`ShapeOps.combine`).
- Fields added in Milestone 2 are optional, so Milestone 1 files load unchanged; the schema
  version stays 1.
- **Surface presets** write ordinary fill, stroke and shadow values (`SurfacePresets.apply`),
  so the renderer needs no special cases. `surface` is kept only so the picker can show
  which preset is selected.

## Example: the starter widget (abridged)

The full file comes from `./gradlew :core:model:test` (`core/model/build/sample-project.json`).

```json
{
  "id": "ff4371a6",
  "name": "My first widget",
  "layers": [
    {
      "type": "shape", "id": "b7c22743", "name": "Card",
      "frame": { "x": 8.0, "y": 8.0, "width": 304.0, "height": 144.0 },
      "shape": { "type": "rect", "corners": { "topStart": 28.0, "topEnd": 28.0, "bottomEnd": 28.0, "bottomStart": 28.0 } },
      "fill": { "type": "linear", "angle": 135.0,
                "stops": [ { "position": 0.0, "color": "#59FFFFFF" }, { "position": 1.0, "color": "#1FFFFFFF" } ] },
      "stroke": { "width": 1.0, "fill": { "type": "solid", "color": "#99FFFFFF" } },
      "shadows": [ { "color": "#26000000", "dy": 8.0, "blur": 24.0 } ],
      "surface": "FrostedGlass"
    },
    {
      "type": "text", "id": "3553be1f", "name": "Clock",
      "frame": { "x": 28.0, "y": 26.0, "width": 180.0, "height": 64.0 },
      "content": [ { "type": "chip", "data": { "type": "time" } } ],
      "style": { "size": 56.0, "weight": 700, "letterSpacing": -0.02, "align": "CenterStart", "autoFit": true }
    },
    {
      "type": "shape", "id": "996f600e", "name": "Battery ring",
      "frame": { "x": 218.0, "y": 36.0, "width": 80.0, "height": 80.0 },
      "shape": { "type": "ellipse" },
      "fill": { "type": "sweep", "stops": [ { "position": 0.0, "color": "#FF55EFC4" }, { "position": 1.0, "color": "#FF00B894" } ] },
      "booleanOps": [ { "op": "Cutout", "shape": { "type": "ellipse" },
                        "frame": { "x": 10.0, "y": 10.0, "width": 60.0, "height": 60.0 } } ],
      "rules": [ {
        "id": "1f0c2e9a",
        "condition": { "type": "compare", "data": { "type": "battery" }, "op": "Less",
                       "value": { "type": "number", "value": 20.0 } },
        "effects": [ { "type": "fill", "fill": { "type": "solid", "color": "#FFFF5252" } } ]
      } ]
    },
    {
      "type": "text", "id": "a81d5b30", "name": "Battery",
      "frame": { "x": 218.0, "y": 60.0, "width": 80.0, "height": 32.0 },
      "content": [ { "type": "chip", "data": { "type": "battery" } } ],
      "style": { "size": 18.0, "weight": 700 }
    }
  ]
}
```

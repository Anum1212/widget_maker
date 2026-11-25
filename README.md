# Widget Studio

A canvas-first Android widget maker. It works like KWGT but feels like Figma or Canva.
Everything runs on the device.

- [Architecture](docs/ARCHITECTURE.md): module layout, and how one renderer serves both the editor and the widget
- [Schema](docs/SCHEMA.md): the `kotlinx.serialization` JSON format for widget projects
- [Roadmap](docs/ROADMAP.md): milestones (Milestones 1–5 are done)

## Build

Requires JDK 17+ and the Android SDK (compileSdk 35).

```
./gradlew :core:model:test     # schema, geometry, snapping, rules, tree ops
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
```

## Using the editor (Milestone 1)

- **Tap** a layer to select it. **Drag** to move it; magnetic guides appear for edges,
  centers and equal spacing.
- **Corner handles** resize (opposite corner fixed, also works when rotated). The **top
  handle** rotates, snapping to 45°.
- **Two fingers** pinch to scale and twist to rotate the selected layer.
- **Double-tap** text to edit it, and use **Insert Data** to add live chips such as Time or Battery %.
- The **Layers** button opens the drawer: reorder with the handle, hide or lock layers.
- The **background** button dims or blurs the wallpaper, or previews on a photo you pick.

Added in Milestone 2:

- **Add → Photo, Battery bar, Battery ring** add image and progress layers.
- **Drag the diamond** on a ring or notch to move its cut-out. Use **Shape → More options →
  Combine** to merge, cut out, overlap or exclude another shape.
- **Fit Inside Shape** trims any layer to a shape: the Size tab for shapes, text and progress
  layers, and the Shape tab for photos.
- In any color row, **pick with the eyedropper** or tap **+** for the full picker, where you
  can save swatches. Gradients support many stops: tap the bar to add one, drag to move it.
- **Font → Import** adds a `.ttf`/`.otf` font.

Added in Milestone 3:

- **Add → Clock 12h** gives a 12-hour clock with AM/PM. Tap any chip under "In this text"
  to switch between 24-hour, 12-hour, AM/PM only, seconds, date styles or °C/°F.
- New chips: **Next Event** and **Starts In** (calendar). **Current Song** and **Weather**
  now show real data once connected from the chip sheet.
- **⚡ Rules** on any layer, for example "If Battery % < 20 → Change color to red".
  Use **Try it out** to see a rule fire on the canvas without waiting for it.

Added in Milestone 4:

- **Background menu → Home screen… → Add to home screen** places the widget, which looks
  exactly like the editor. Resize it freely; long-press → widget settings to choose Fit or Fill.
- **☝ on any layer** sets what a tap does on the home screen: open an app, play/pause, next or
  previous song, switch on/off, or open Widget Studio.
- Clocks tick every minute while the screen is on and never wake the phone. Allow "Alarms &
  reminders" from the Home screen sheet to make them exact.

Added in Milestone 5:

- The app opens on **your widgets**. Tap **New widget** to start from one of 8 templates, or
  use **⋮** on a card to rename, duplicate, export as `.zip` or delete.
- The **import** button (top right) opens a `.zip` bundle as a new design, with its fonts and images.
- Each home-screen widget can show a **different design**: pick it when placing the widget, or
  use **Home screen… → Add to home screen** from the design itself.

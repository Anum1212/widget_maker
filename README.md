# Widget Studio

A canvas-first Android widget maker. It works like KWGT but feels like Figma or Canva.
Everything runs on the device.

- [Architecture](docs/ARCHITECTURE.md): module layout, and how one renderer serves both the editor and the widget
- [Schema](docs/SCHEMA.md): the `kotlinx.serialization` JSON format for widget projects
- [Roadmap](docs/ROADMAP.md): milestones (Milestone 1 is done)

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

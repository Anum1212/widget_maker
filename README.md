# Widget Studio

A canvas-first Android widget maker. It works like KWGT but feels like Figma or Canva.
Everything runs on the device.

- [Architecture](docs/ARCHITECTURE.md): module layout, and how one renderer serves both the editor and the widget
- [Schema](docs/SCHEMA.md): the `kotlinx.serialization` JSON format for widget projects
- [Roadmap](docs/ROADMAP.md): milestones (all 6 milestones are done)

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

- The app opens on **your widgets**. Tap **New widget** to start from one of 39 templates, or
  use **⋮** on a card to rename, duplicate, export as `.zip` or delete.
- The **import** button (top right) opens a `.zip` bundle as a new design, with its fonts and images.
- Each home-screen widget can show a **different design**: pick it when placing the widget, or
  use **Home screen… → Add to home screen** from the design itself.

Added in Milestone 6:

- **Long-press** layers (or drag a box on empty space) to select several, then align, space
  evenly, group or combine them from the panel.
- **Two fingers on empty space** zoom and pan the canvas. Double-tap empty space to reset.
  Rulers show positions in design units.
- A hardware keyboard works: arrows nudge, Ctrl+Z/Y, Ctrl+D, Ctrl+A, Ctrl+G, Delete, Esc.
- New **Steps today** chip. TalkBack can select, move and delete layers through canvas actions.

Element library:

- **Add → Time / Date / Weather / Calendar / Music / Quick settings / Clock face / Icons** drops independent
  elements: hour, minutes, seconds, AM/PM, weekday, day, month, year, play, pause, back, next,
  volume buttons, album art, quick-settings tiles, clock hands and dials, and icons. Tap a time or date
  element's chip to pick its format: full name, short name, first letter, 2 digits, a single digit,
  "26th" and more.
- **Weather** elements: an icon that changes with the sky (sun, cloud, rain, storm, snow or
  fog), plus temperature, conditions, city and high/low. **Calendar** elements: a month
  calendar with today circled, the year, a "21 Thu May" date stack, and an event pill that
  opens your calendar.
- **Fonts and text looks:** 66 popular fonts are built in (Inter, Poppins, Bebas Neue, Playfair,
  Fredoka, Tilt Neon, Pacifico, Doto and more), grouped by style in the Font tab. On the Effects
  tab, one tap gives text a Neon, Glow, Outline, Pop, Long shadow, Clay or Emboss look.
- **Style packs:** Clay, Neon, Bold Pop and Dot Matrix templates, plus a word clock, world
  clocks, sunrise/sunset with a daylight arc, your next alarm and screen time as elements.
- **Liquid glass:** every element has a **Glass** tab with Opacity, Blur and Frost. Frost blurs
  your wallpaper and the layers behind the element, like frosted glass. Allow "Use my
  wallpaper" (or pick a photo of it), then tap the widget once on your home screen so the glass
  lines up. Try the Frosted clock, weather, date and Tinted battery templates.
- **Neon glass:** Add → Glass drops a tinted see-through card with glowing corners and a lit
  rim. Every piece is editable. Use the **Corners** color option for four-corner gradients,
  **Effects → Softness** to turn shapes into glows, **Shadow → Inside** for inner glows, and
  Brightness, Contrast and Saturation on shapes, photos and groups. Start from the Glass clock,
  battery, weather or big clock templates.
- **Flip clock:** turn any group into a flip card (group panel → Flips when it changes). When
  its time or data changes, the top half folds down like a real flip clock, both in the editor
  and on the home screen. Start from the **Flip clock** template, or add Flip hours/minutes.
- New templates: **Weather card** and **Your day**. If no weather app is connected, type the
  weather (including the city) into any weather chip's sheet.

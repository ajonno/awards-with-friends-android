# Nominee poster grid screenshots

The category sheet's content (`CategorySheetContent`) at 411 × 891 dp, xxhdpi, in light and dark theme:

- `voting-submitted-pick-*`: voting open, "Paper Harbour" is the submitted pick (green border and tick).
- `winner-announced-*`: "Glass Orchard" won; the user's pick ("Paper Harbour") is no longer shown.

These are rendered by Robolectric's native graphics in `NomineePosterGridTest`, not taken on an
emulator or device. The posters are generated gradients standing in for the real images, and the
nominee names are invented. To regenerate:

```bash
NOMINEE_GRID_SCREENSHOT_DIR=$PWD/docs/screenshots/nominee-poster-grid \
  ./gradlew testDevDebugUnitTest --tests '*NomineePosterGridTest.screenshots' --rerun
```

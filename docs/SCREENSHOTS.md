# Taking store screenshots

Screenshots need a populated app. Debug builds include a `DemoSeed` (in `app/src/debug`, so it is not
in release builds) that fills in a fixed state:

- tutorial levels, Easy 1 to 8 and Medium 1 to 3 marked as cleared,
- a 5-day Daily streak ending today,
- a half-played board on Easy 9 (autosave, so Continue opens it),
- the first-run tutorial skipped.

## Seed and launch

Install the debug build, then:

```
adb shell am force-stop com.postpole.zonepip
adb shell am start -n com.postpole.zonepip/.debug.DemoSeedActivity --es zonepip_demo screenshots
```

`DemoSeedActivity` is a debug-only launcher: it applies the seed and then opens the normal app.
Without the `zonepip_demo=screenshots` extra it just opens the app. The seed only adds progress;
to start clean, clear the app's storage first (`adb shell pm clear com.postpole.zonepip`).

Capture with `adb exec-out screencap -p > name.png`.

## Regenerating the committed store assets (no emulator needed)

The images in `docs/store/` (icon, feature graphic and phone screenshots) are rendered on the JVM by
`app/src/testDebug/.../store/StoreAssetsTest.kt` with Robolectric native graphics. It draws the real
launcher icon and the real composables, seeded with the same demo state as `DemoSeed` (plus play
details so Stats has numbers). It writes nothing unless the property is passed:

```
./gradlew testDebugUnitTest --tests '*StoreAssetsTest' -PstoreAssetsDir=docs/store
```

Output: `icon-512.png` (512x512), `feature-graphic-1024x500.png` (1024x500) and `screenshots/*.png`
(1080x1920, the app's own light theme without dynamic colour). The Game timer shows a few seconds
because it runs for real, so a re-render can differ by a digit.

## Screens to capture

See the "Graphics checklist" in `store-listing.md` for the list and order.

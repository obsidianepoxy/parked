# parked

Remember where you left the car. One button, an arrow, a distance — and nothing leaves the phone.

## What it does

- tap **I parked here** and the spot is saved (latitude, longitude, time)
- the arrow points at the car, the number is the distance — walking back to it is that simple
- **parked somewhere else** replaces the spot; **I'm driving away** clears it
- works with no network: GPS + the compass sensor, `SharedPreferences` for storage

## How it is put together

```
app/src/main/java/dev/obsidianepoxy/parked/
  MainActivity.kt    the activity + the whole Compose screen
  Geo.kt             haversine distance and bearing
  ParkedStore.kt     one spot, saved in SharedPreferences
```

- **Jetpack Compose**, Material 3, one screen, no navigation graph — there is only one place to be.
- **Location** comes from `LocationManager` (GPS, with the network provider as a fallback), listened
  to for as long as the screen is composed and released in `onDispose`.
- **Heading** comes from `Sensor.TYPE_ROTATION_VECTOR`; the arrow is `rotate(bearing - heading)`.
- **Permissions** are asked once with `rememberLauncherForActivityResult`; the screen explains
  itself when they are refused instead of showing a dead button.
- **State** is three `mutableStateOf` values in the composable — a ViewModel would be ceremony for
  one screen, so there isn't one.

## Build

```
gradle assembleDebug
```

Needs JDK 17 and the Android SDK (compileSdk 34). The APK lands in `app/build/outputs/apk/debug/`.

## What's next

- a widget with the arrow, so you do not have to open the app
- a map thumbnail of the spot (no key needed: draw a tile-less pin)
- "walking back" progress with a buzzer when you are within 10 m

## License

MIT

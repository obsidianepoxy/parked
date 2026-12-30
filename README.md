# parked

Remember where you left the car. One button, an arrow, a distance — and nothing leaves the phone.

> ## ⚠️ A casual experiment, not a tool to depend on
>
> **Do not expect accuracy.** A phone's GPS is good to a few metres on a good day and much worse
> indoors, between buildings or under trees; the compass drifts near metal and cars. The number and
> the arrow are a rough hint, nothing more.
>
> **It will not be maintained much.** This was built for fun and will get the odd fix at best —
> no roadmap, no support, no promises.
>
> **Don't rely on it.** If losing the car matters, note the street, take a photo, or use a maps app.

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

## Download

**v1.1** — https://github.com/obsidianepoxy/parked/releases/latest

`parked-1.1.apk` is a signed release build (5.9 MB). Allow "install from this source" when the
phone asks. The keystore is `keystore/parked.jks` in this repo (password `parked2026`, alias
`parked`) — that is what makes the next build install over this one.

## Build

```
gradle assembleRelease      # signed with keystore/parked.jks
gradle assembleDebug
```

Needs JDK 17 and the Android SDK (compileSdk 34). CI builds the release, runs
`apksigner verify --print-certs`, and publishes the APK on every push to `main`.

## The icon

`res/drawable/ic_launcher_foreground.xml` is the same cyan arrow the app draws, on
`#0E1116`, as an adaptive icon.

## What's next

- a widget with the arrow, so you do not have to open the app
- a map thumbnail of the spot (no key needed: draw a tile-less pin)
- "walking back" progress with a buzzer when you are within 10 m

## License

MIT

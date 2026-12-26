# Widgets

One Android app with home screen widgets in four styles. Android 8.0 or newer.

| Minimal | Material You | iOS style | Glass |
|---|---|---|---|
| ![](docs/minimal.png) | ![](docs/material.png) | ![](docs/ios.png) | ![](docs/glass.png) |

Each style has weather, digital clock, analog clock, steps, battery, calendar and countdown. Minimal also
has a slim row with Google, clock and weather, and its widgets can be transparent or dark.

- **Sizes:** pick 2×2, 3×3, 4×1, 4×2, 4×3, 5×1, 5×2 or 5×3 in the app and see how it fits before adding it.
- **Setup:** city, steps, units and clock format are set once for all widgets.
- **Taps** open your weather, clock, calendar, steps or battery app. Choose others in the setup.
- **Edit** a placed widget in the app under "On home".

## Install and update

Download [Widgets.apk](https://github.com/Abhi-DBZ/Widgets/releases/latest/download/Widgets.apk) and open it.
A newer one installs over it and keeps your widgets. The setup can check for updates.

Versions up to build 7 were signed with other keys: uninstall those once.

## How it works

- Every push to `main` is tested, built and released.
- `Slot` lists the grid sizes; each has its own provider class, because Android fixes a widget's starting size
  per provider. `Kind` and `Style` list the designs, and `Painter` draws them.
- Weather comes from [Open-Meteo](https://open-meteo.com), without an API key, about every 30 minutes. Steps,
  battery and date refresh about every 15 minutes, and clocks run by themselves.
- `app/update-key.p12` signs the APKs. It is public on purpose, so that every build can update the last one.
  Use a private key for anything you publish in a store.

The fonts are Montserrat, Manrope, Outfit and Inter, under the SIL Open Font License (`licenses/`).

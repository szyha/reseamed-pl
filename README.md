[![Add to Reseam](.github/assets/add-to-reseam.svg)](https://reseam.app/add/?url=https%3A%2F%2Fgithub.com%2Fszyha%2Freseamed-pl)

# reseamed-pl

Experimental Reseam patch bundle for Polish Android apps, currently Yanosik.

The Yanosik patches are inspired by the patches in the [Morphe project (`morphed-pl`)](https://github.com/RikoDEV/morphed-pl).

## Patches

<!-- patches:start -->

### `pl.neptis.yanosik.mobi.android`

| Patch | What it does |
|---|---|
| Block Yanosik telemetry | Blocks analytics, crash reporting, usage statistics, the notiOne SDK and Wi-Fi/cell tower data collection. Location reporting for POI alerts and traffic keeps working. |
| Bypass Android Auto certificate checks | Bypasses the Car App Library host certificate validation so Yanosik works on Android Auto. |
| Home screen dark mode | Makes the home screen, user profile settings and achievements follow the system light or dark theme. |
| Remove map settings button | Removes the settings cog button from the map. |
| Remove Yanosik ads | Removes banner ads, splash/start adverts, voice adverts, sponsored map and route POIs and "Enable PRO" upsells, and selects the ad-free map style. |
| Remove Yanosik radio | Removes the built-in Radio Yanosik from the main screen and the map button, and stops its player so the app no longer takes over the media controls. |
| Tiny map shelf | Leaves only a floating search box at the bottom of the map. |
| Unlock Yanosik PRO | Reports an active premium entitlement and unlocks the PRO-only settings (view after launch, floating icon). |

<!-- patches:end -->

### Supported app

**Yanosik** (`pl.neptis.yanosik.mobi.android`) 26.11.1 and newer, tested on **26.11.1** (version code `6012232`).

The patches target the package without a version pin, so later versions are attempted too. When a new app version changes the targeted code, patching fails with a fingerprint error until the bundle is updated.

### Install notes

- Patched builds are signed with your Reseam patching key, not the Google Play key. Uninstall the Play Store version before installing a patched build, and back up app data first if needed.
- Play Store updates will not install over a patched build. Download the new splits and patch them again.
- New app versions can require updated fingerprints before the patches apply.

## Signing key

Trust this public key for the `reseamed-pl` bundle:

```text
2b158e225d53b38694fbc1202b04ae65ba8e2ff71459b3239dbf4f89c98c92ad
```

## Attribution and license

Inspired by the patches in the [Morphe project (`morphed-pl`)](https://github.com/RikoDEV/morphed-pl) (GPL-3.0).

Original patches and extension source under `apps/` are licensed under
GPL-3.0-only. See [LICENSE](LICENSE) and [NOTICE](NOTICE) for third-party notices.
Build and release files derived from the Reseam patches template remain
AGPL-3.0-or-later; see `LICENSES/AGPL-3.0-or-later.txt`.

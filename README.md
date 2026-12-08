# Destroyer OS

Independent Android 10 infotainment project for BYD Destroyer 05 (2025).

## Current milestone

**Destroyer Inspector 2.0**: read-only device diagnostics. It does **not** unlock or control vehicle functions, install system packages, request root, bypass BYD permissions, or modify CAN/ECU/BMS.

## Build

GitHub Actions → **Build Inspector APK** → Run workflow (or push to main). Download `Destroyer-Inspector-debug` from the workflow run's artifacts. The APK is a debug test build; its signature is not an automotive trust authorization.

## Privacy

The app produces a ZIP report on-device. It does not upload it. Review the report before sharing: installed app names, build fingerprints and other device identifiers may be present.

## Roadmap

1. Confirm hardware / Android / package visibility and permissions.
2. Identify permitted BYD interfaces without invoking unknown vehicle APIs.
3. Build an independent customizable launcher and offline voice module.
4. Add vehicle data and comfort controls only through safely validated, authorized interfaces.

No Binti code or license workarounds are included.

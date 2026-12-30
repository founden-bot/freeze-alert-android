# Freeze Alert for Android

[Get Freeze Alert for Pipes on Google Play](https://play.google.com/store/apps/details?id=now.waterdamagerepair.freeze) free in the US. Also available for [iPhone](https://apps.apple.com/us/app/freeze-alert-frozen-pipe-help/id6850825428).

Free overnight forecasts for up to three US ZIP codes, with a choice of 20°F or 32°F reminders for each home. The shutoff note, checklist and burst pipe instructions work offline, in English and Spanish. There are no accounts, ads or tracking SDKs.

Use JDK 21, Gradle 9.9.4 and Android SDK 37.2. Run `gradle testDebugUnitTest assembleDebug`. Install the debug APK on Android 8 or later. A standalone checkout includes the ZIP data in the app assets.

The phone asks https://api.weather.gov for a point forecast. Enabling reminders allows background checks. The reminder uses the forecast area's time zone, skips old forecasts and can be delayed by Android. These are personal reminders. Always check official warnings. This app is independent of the US government.

The ZIP file uses US Census Bureau ZIP Code Tabulation Areas with the Department of Housing and Urban Development's September 2026 residential address centers where they pass ZIP and county boundary checks. Otherwise the Census internal point is used. Home conditions can differ from forecasts. Source details are at https://catalog.data.gov/dataset/zip-code-population-weighted-centroids.

Repair help opens the publisher's website in a browser with the selected ZIP, if any. Notes and checklists are stored only on the device. Privacy policy at https://waterdamagerepair.now/legal/privacy.

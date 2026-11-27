# LogDrop setup

The LogDrop app ID is never committed. Two gitignored files hold it locally:

- `app/src/main/assets/logdrop-services.json`: read by the app at runtime (`LogDropAndroidDemoApp`).
- `app/logdrop-services.json`: read by the LogDrop Gradle plugin for mapping-file uploads.

Copy `docs/logdrop-services.example.json` to both paths and replace `YOUR_APP_ID` with your project App ID. If `app/logdrop-services.json` is missing, the build prints a warning and skips the mapping upload (release builds are not minified today, so no mapping is uploaded anyway). Firebase push needs your own `app/google-services.json` (also gitignored).

## SDK version

`io.logdrop:sdk` is pinned to **2.1.16** in `gradle/libs.versions.toml` (repository `https://artifactory.logdrop.io/repository/android-logdrop-sdk/`), and the LogDrop Gradle plugin (`io.logdrop.gradle:plugin`) to **1.1.3** in the root `build.gradle.kts`. The plugin instruments `HttpURLConnection` and WebView traffic, so the requests from `APIClient` show up as HTTP traces. The SDK ships its own consumer ProGuard rules; `app/proguard-rules.pro` only keeps the bill page's `@JavascriptInterface` bridge.

## Screen tracking

All screens are Jetpack Compose screens inside `LoginActivity` and `HomeActivity`, which the SDK's automatic Activity/Fragment tracking cannot see. Automatic tracking is therefore turned off (`LogDropConfig.Builder().automaticScreenTracking(false)`), otherwise the Activity class names (`LoginActivity`, `HomeActivity`) would show up as extra screens that do not exist on iOS. Each screen calls `TrackScreen("<Name>")` (`utils/ScreenTracking.kt`), which calls `LogDrop.trackScreen(name)` when the screen appears and tracks the screen below again when a sheet or overlay closes. Names are the same as on iOS and never contain user data:

| Screen | Name |
| --- | --- |
| Sign in | `Login` |
| Home tab | `Home` |
| Payments tab | `Payments` |
| Send funds sheet | `SendFunds` |
| Pay a bill (web page) | `BillPayment` |
| Offers tab | `Offers` |
| Offer details | `OfferDetail` |
| Profile | `Profile` |
| Add money | `AddMoney` |
| 12-month statement | `Statement` |
| Spending insights | `Insights` |
| Live exchange rates | `Exchange` |
| Demo Controls | `DemoControls` |

Statement, Insights and Exchange open from the rows on Home ("See All" also opens Statement). They call `GET /insights/statement`, `GET /insights/summary` and `GET /rates/live` on the demo backend through `APIClient`. Profile opens from the person icon on Home and holds the demo tools (upload logs, reset offer applications, trigger the profile crash).

`cashapp://offers/<id>`, `cashapp://payments`, `cashapp://bills` and `cashapp://home` links (push actions through the SDK's deeplink handler, or VIEW intents) open the matching tab or screen, like on iOS.

## Demo Controls and Problems mode

Tap the gear on Home to open **Demo Controls**. **Problems mode** is the master switch; each problem also has its own switch that, once changed, overrides the master switch ("Follow Problems mode for all" removes the overrides). Settings are stored in `SharedPreferences` (`demo_controls`).

| Problem | Effect | Shows in LogDrop as |
| --- | --- | --- |
| Statement on main thread | Parses and formats the 12-month statement on the main thread (org.json, a date and currency formatter per row, string building), tuned to a ~1.1–1.4 s freeze | Hangs and frozen frames on `Statement` |
| Inefficient insights chart | Recomputes the chart with an O(n²) loop on the main thread on every open and period change, tuned to ~0.5–0.8 s | CPU and slow/frozen frames on `Insights` |
| Poll rates every second | Exchange polls `/rates/live` every 1 s instead of 15 s | Requests per session, data, battery |
| Large image cache | Home keeps 11 generated 2048×2048 bitmaps (~176 MB) in memory | Memory use |
| Slow backend | Sends `mode=slow` to the new endpoints | Backend time in HTTP traces |

The freeze lengths are bounded by elapsed time, so they stay in range on a mid-range phone and far below the 5 s ANR limit.

The default of the master switch comes from the BuildConfig field `LD_DEMO_PROBLEMS_DEFAULT`, set by the Gradle property `demoProblemsDefault` (default `false`). The app applies it on first launch, and again whenever an installed build ships a different default (per-problem overrides are reset then), so updating from the good build to the bad one turns Problems mode on without touching the device. After that, the switch in Demo Controls wins until the next build with a different default.

## Good and bad releases for the anomaly demo

App Health compares app versions, so build two releases from the same code:

1. **Good release (baseline):** `versionName 2.1.0`, `versionCode 4`, Problems mode off by default (the committed settings).
   ```sh
   ./gradlew :app:assembleRelease
   ```
2. **Bad release (regression):** same code, version 2.2.0 with Problems mode on by default. Raise the version code too.
   ```sh
   ./gradlew :app:assembleRelease -PdemoVersionName=2.2.0 -PdemoVersionCode=5 -PdemoProblemsDefault=true
   ```
   The same properties work for `assembleDebug`, `bundleRelease` or `installDebug`. In Android Studio, add them under *Settings > Build, Execution, Deployment > Compiler > Command-line Options*.

The release build type has no signing config in the repository; sign the APK/AAB with your own keystore (never commit it). Use the good release for a while to build a baseline, then install the bad release on the same devices (it must be signed with the same key to update in place) and use Statement, Insights, Exchange and Home as usual. Problems mode can also be flipped by hand in Demo Controls for a quick before/after.

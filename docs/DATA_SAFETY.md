# Zonepip: Data safety worksheet

A worksheet a maintainer can copy into Play Console (App content > Data safety). Review it against
the build you are releasing before you submit.

**How this was derived:** every line below comes from `app/src/main/AndroidManifest.xml` (permissions)
or from the events in `app/src/main/kotlin/com/postpole/zonepip/analytics/Analytics.kt`
(`AnalyticsEvents` and `AnalyticsParams`). If either changes, update this file.

Your data is stored on your device.

## Manifest permissions

| Permission | Why it is declared | Data safety effect |
| --- | --- | --- |
| `android.permission.INTERNET` | Needed by the Firebase, ads, billing and update libraries | No data type of its own; see the sections below |
| `com.google.android.gms.permission.AD_ID` | Ad ID collection stays ON for Google Ads | "Device or other IDs" is collected |

No other permissions are declared: no location, contacts, storage, camera, microphone or accounts.

## Data collected

| Data type (Play Console) | Collected | Source | Optional | Purposes |
| --- | --- | --- | --- | --- |
| App activity > App interactions | Yes | Firebase Analytics events (below) | No | Analytics, App functionality |
| App info and performance > Crash logs | Yes | Firebase Crashlytics (crashes and handled non-fatal errors) | No | Analytics |
| App info and performance > Diagnostics | Yes | Firebase Crashlytics (device and OS details attached to crash reports) | No | Analytics |
| Device or other IDs | Yes | Advertising ID (`AD_ID`) and the Firebase app instance ID | No | Analytics, Advertising or marketing |

### Analytics events (from `AnalyticsEvents`)
`app_open`, `first_launch`, `screen_view`, `pro_screen_view`, `purchase_started`, `purchase`,
`purchase_restored`, `backup_exported`, `backup_imported`, `level_start`, `level_complete`,
`level_abandon`, `level_restart`, `hint_used`, `tutorial_start`, `tutorial_step`,
`tutorial_complete`, `tutorial_skip`, `daily_start`, `daily_complete`, `stats_view`,
`achievement_unlocked`, `pro_feature_tap`.

### Event parameters (from `AnalyticsParams`)
`screen_name`, `value`, `currency`, `item_id`, `item_count`, `format`, `level_id`, `size`, `band`,
`seconds`, `hints_used`, `undo_count`, `index`, `streak`, `feature_id`. None of these carry personal
details: they describe screens, levels and counts.

## Purposes

- **Analytics:** app interactions and crash logs, to see which screens and levels are used and to fix crashes.
- **App functionality:** app interactions (for example level and Daily progress events) that keep the game working as designed.
- **Advertising or marketing:** the Advertising ID, because Ad ID collection stays on for Google Ads.

## Not collected

- No accounts or sign-in.
- No location.
- No contacts.
- No files are read, except the backup file the person picks themselves when restoring progress.
- No names, email addresses, phone numbers or payment details are collected by the app. Purchases
  are handled by Google Play.

## Sharing statement

Analytics, crash and advertising identifier data is processed by Google (Firebase Analytics,
Firebase Crashlytics, Google Ads) acting as a service provider for the app. Nothing is sold. Set the
"shared" answers in Play Console to match how Google documents these services for your account.

## Deletion statement

The game progress, settings and backups are on the device and are removed when the app is uninstalled
or its storage is cleared. The app has no accounts, so there is nothing to delete by request. For the
analytics and crash data, point to the Privacy policy URL (set in `res/values/app_config.xml`).

## Security practices

- Your data is stored on your device.
- Data in transit is handled by the Google libraries listed above. Confirm the "encrypted in transit"
  answer against Google's current Firebase documentation before you submit.

## Before you publish

1. Replace the template `privacy_policy_url` and `support_email` in `res/values/app_config.xml`.
2. Enable the ignored test in `AppConfigTest` (remove `@Ignore`).
3. Re-check this sheet against the manifest and `Analytics.kt`.

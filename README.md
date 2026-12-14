<p align="center">
  <img src="branding/quadrinheiro-logo.svg" width="128" alt="" />
</p>

<h1 align="center">Quadrinheiro</h1>

<p align="center">
  <strong>A comic book tracker for Android.</strong><br />
  Organize the editions you own, save your place in each book, and plan your next read.
</p>

<p align="center">
  <a href="https://github.com/felipemloiola/Quadrinheiro/releases/latest"><strong>Download APK</strong></a> ·
  <a href="#installation">Installation</a> ·
  <a href="#development">Development</a> ·
  <a href="https://github.com/felipemloiola/Quadrinheiro/issues">Report an issue</a>
</p>

## A 36-second tour

https://github.com/user-attachments/assets/bde4f302-aa1e-4031-8f3c-914a26ec3b6c

See how to find *Watchmen* in the catalog, organize your shelf, and pick up on **page 210 of 416**. The demo uses English labels. The Android app is in Portuguese.

## Installation

Quadrinheiro requires **Android 7.0 (API 24) or later** and an **internet connection**.

1. Open the [latest release](https://github.com/felipemloiola/Quadrinheiro/releases/latest) on your Android device.
2. Under **Assets**, download **`quadrinheiro.apk`** and open it.
3. If Android asks, allow installation from the browser or file manager you used to open the APK. Confirm the installation.

For subsequent updates, Quadrinheiro downloads the APK and checks its package name, version, size, SHA-256 checksum, and signing certificate. Android asks you to confirm before installing it.

## Reading and collecting

### Build your library

Find a comic by title and use its cover, publisher, creators, and page count to identify your edition. If the catalog is missing an edition, you can add it manually.

- **Shelf** lets you switch between grid, list, and sequence views. Filter by reading status or genre, or search your collection.
- **Lists** let you put a series in reading order, rank your favorites, or plan a reading project. Add notes to individual entries and choose a cover. Removing a list leaves the comics in your library.
- **Journal** shows your reading history in chronological order.

### Keep your place

Mark a comic as **Want to Read**, **Reading**, or **Read**. Update your page from Home and check your annual goal, completed titles, and reading statistics. When the catalog provides a page count, progress reflects the edition you selected.

Home screen widgets show current reads, recent additions, and goals. Progress notifications, Live Updates, and Samsung Now Bar support depend on your device, Android version, and notification settings.

### Find your next read

Explore uses your library, ratings, and favorite publisher to suggest comics. Open **Why this comic?** to see what informed a recommendation, ask for similar titles, or hide a suggestion. You can undo this feedback.

Customize your profile with a banner, avatar, biography, favorite comics, and favorite characters. Sign in to share ratings, write reviews, and join discussions in Community.

### Adjust the interface

Choose a light or dark theme, accent color, and launcher icon. You can also change text size, increase contrast, reduce transparency, or limit motion.

## Accounts, backups, and privacy

| Account | Where your collection lives |
| --- | --- |
| Guest | On the current device. Export a backup before linking an account. |
| Local email account | On the current device, separate from other accounts. |
| Google account | Synced across devices through Firebase and Cloud Firestore. |

- In Settings, export your collection as a **JSON backup**. Save a copy outside the app so you can restore it on another device.
- When you save a **rating or review**, it may appear in Community. Use private notes for thoughts you want to keep to yourself.
- A Google account lets you **publish a list**. Readers can see its name, description, and comics. Your notes and reading progress stay private.

## Development

Quadrinheiro is a native Android app built with **Kotlin**, **Jetpack Compose**, and **Material 3**. It uses Coil for images, Jetpack Glance for widgets, and a Cloudflare Worker for catalog requests.

### Build a debug APK

Install **JDK 21**, **Gradle 9.3.1**, and **Android SDK Platform 36.1**. To match a published APK, check out its [release tag](https://github.com/felipemloiola/Quadrinheiro/releases).

```sh
git clone https://github.com/felipemloiola/Quadrinheiro.git
cd Quadrinheiro
```

1. Open the project in Android Studio and set the Android SDK location.
2. If the repository root has no `debug.keystore`, generate one using the command below. The debug build uses the same alias and development credentials as [CI](.github/workflows/ci-pr.yml).

   ```sh
   keytool -genkeypair -keystore debug.keystore -storetype JKS \
     -storepass android -keypass android -alias androiddebugkey \
     -keyalg RSA -keysize 2048 -validity 10000 \
     -dname "CN=Android Debug,O=Android,C=US"
   ```

3. For Firebase features, register `com.aistudio.quadrinheiro.lqglas` in your Firebase project. Place its configuration in `app/google-services.json` and set `firestore_database_id` in [the Firebase resources](app/src/main/res/values/firebase_applet_config.xml) to your Firestore database ID.
4. For Google sign-in, enable the Google provider, register the debug certificate fingerprints, and use a configuration that includes the Web OAuth client.

Build the APK from the repository root.

```sh
gradle :app:assembleDebug
```

Gradle writes the APK to `app/build/outputs/apk/debug/`. Keep signing files and local Firebase configuration out of version control.

### Run tests

Run these commands from the repository root. The catalog suite uses Node.js 22 in CI.

```sh
node --test catalog-service/test/*.test.cjs
gradle :app:testDebugUnitTest
gradle :app:connectedDebugAndroidTest
```

Instrumented tests require a connected Android device or emulator. For tests that exercise Firebase Authentication and Firestore rules, see the [emulator configuration](firebase.ci.json) and the [pull request workflow](.github/workflows/ci-pr.yml).

### Project structure

| Location | What it contains |
| --- | --- |
| [Android app](app/src/main/java/com/example/) | Screens, UI components, themes, reading controls, widgets, and the APK updater |
| [Data layer](app/src/main/java/com/example/data/) | Catalog search, recommendations, account storage, and synchronization |
| [Catalog service](catalog-service/) | Cloudflare Worker, provider integrations, cache, and tests |
| [Macrobenchmarks](macrobenchmark/) | Android performance benchmarks |
| [Release workflow](.github/workflows/release-apk.yml) | APK signing, verification, and release publishing |

Catalog sources include Metron, Comic Vine, Open Library, and Google Books. The Superhero API supplies character data. Coverage varies by edition. Keep provider credentials in Cloudflare secrets and out of the APK. See the [catalog setup guide](catalog-service/README.md) for deployment instructions.

## Support and credits

[Report a bug](https://github.com/felipemloiola/Quadrinheiro/issues/new) with the app version, device model, Android version, and steps to reproduce it. Remove personal information from screenshots and logs before posting.

Created by [Felipe Loiola](https://github.com/felipemloiola). The interface incorporates work from [AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass). See the [third-party notices](THIRD_PARTY_NOTICES.md) and [license files](licenses/).

**All rights reserved.** Public access to the source code does not grant permission to redistribute the app or its source. Third-party materials remain subject to their respective licenses.

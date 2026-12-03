# Palette Tone

Palette Tone displays a still image as a live wallpaper and supplies Android with a chosen color for Material You. It includes a color square, exact RGB input, and 100 presets arranged from dark to light. It requires Android 12 or later and supports wallpaper changes without root or ADB.

Download the APK from **Releases**. Open the app, select a color, and tap **Apply wallpaper**. Confirm in the system wallpaper preview. Android and HyperOS decide how the reported color is used.

Open the project in Android Studio with JDK 17 and Android SDK 36. With Gradle 8.11.1 installed, run `gradle :app:assembleDebug` to build a debug APK.

The **Build signed APK** action builds and signs a release APK for download from the workflow run. Increment `versionCode` and `versionName` in `app/build.gradle` before releasing an update.

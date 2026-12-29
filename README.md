# PDFWall 2.2

Android 8+ static PDF home wallpaper with a 4 × 2 page widget. Updating from 0.1 removes the old live wallpaper service, so Android may show a default wallpaper until you apply a page. A prior private current.pdf and page index are reused.

1. Set a separate lock screen photo if the app cannot detect one. PDFWall only requests FLAG_SYSTEM.
2. Choose an unlocked, trusted PDF. Browse or enter a page number and press Done to preview. Adjust the appearance and tap Set home wallpaper. A private local copy replaces the previous PDF on import.
3. Add PDFWall pages from the launcher widget list near the bottom of an otherwise clear screen. Tap ‹ or › to change pages or the counter to open the app. If you change the system wallpaper manually, reapply a page to reactivate navigation.
4. Check both screens using a non-sensitive sample. Verify the first and last page stop, reopen the app to check the saved page, and check a landscape page. Widen margins if OxygenOS zooms the wallpaper. Turn off trimming if faint marks are lost. Inversion also affects pictures.

Portrait layout. The preview approximates launcher framing. The system keeps a static image even after the app is removed. Change the wallpaper manually to remove that image.

## Build on Linux

Use Java 21, zip, OpenSSL, Android SDK platform 35, build tools 35.0.0 and Kotlin CLI 2.0.21.

    export BUILD_TOOLS="$ANDROID_HOME/build-tools/35.0.0"
    export ANDROID_JAR="$ANDROID_HOME/platforms/android-35/android.jar"
    export KOTLIN_HOME=/path/to/kotlinc
    bash build.sh

The test APK is in out/PDFWall.apk. Keep out/ private as it contains a generated local signing key and password. A fresh source build uses a different key and requires uninstalling the supplied test build first, which removes its data.

## Zoom
Use − and + on the widget for 25 percentage point steps from 100% to 400%. Wait for each wallpaper change. Tap the counter to open the app, pinch or use the buttons, drag the preview to frame a region and tap Set home wallpaper. Tap Fit and apply to reset. Zoom and relative framing carry across pages. A newly imported PDF starts at 100%. If upgrading, widen or re-add the widget. The static wallpaper itself does not receive touch gestures.

Run geometry checks with

    "$KOTLIN_HOME/bin/kotlinc" Viewport.kt tests/Check.kt -include-runtime -d out/tests.jar
    java -jar out/tests.jar

## Pan on the home screen
Remove and re-add the PDFWall pages widget if the old one-row layout remains. Leave two rows free below the reading area. Tap + to magnify. The bottom row moves the viewing area left, up, down or right in 20% steps, limited to the page edge. Wait for each wallpaper change. A dim arrow means that axis already fits or you reached its edge. Reset returns to 100% on the same page. The current position is saved after successful changes.

Down at bottom opens next page is optional and off by default. When enabled, pressing Down with no more vertical space opens the next page at the upper left, keeping magnification. This also applies if the entire height fits. The last page never wraps.
# PDFWall

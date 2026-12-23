# CaptureFlow 1.0

A new standalone Android 10+ screenshot utility. Package: com.pamin.captureflow. No account, ads, analytics or backend. Captured images are stored on-device in Pictures/CaptureFlow.

## How to use
1. Open CaptureFlow and enable the floating button (Android Settings > Display over other apps).
2. Tap Start screen capture and confirm Android's screen-sharing prompt.
3. Go to the desired app. Tap the floating button to capture the visible screen. Drag to reposition it. Long-press to open scrolling screenshot controls and stop capture.
4. Long screenshot: long-press, select Add scroll frame, scroll manually so successive views overlap, add another frame, repeat, then Save long image. The app matches overlaps; if none matches it appends frames. Avoid rotating the phone during a stitch. The maximum is 18 megapixels or 24,000 pixels high.
5. Web page: open the Web page tab, enter an HTTPS address, wait for load, tap Save full page. Sharing a web URL to CaptureFlow also works. Lazy-loaded or sticky content may differ from the visible page; scroll through the page first if needed. Very long pages are capped at 24,000 source pixels and downscaled as needed.
6. Gallery: tap any saved image to open, share, crop (saves a separate copy), or delete. Images also appear in the phone gallery.
7. Stop screen capture when done. Capturing protected content (DRM/secure banking windows) is intentionally not supported. Notifications are optional when the overlay is enabled. If the overlay cannot be used, notification actions work; close the notification shade after tapping Capture or Add scroll frame, and use the home screen to save the long image.

## Build
Use Android Studio with Android SDK 35 and JDK 17, or Gradle 8.9 with Android SDK 35 installed:
```sh
gradle :app:assembleDebug
```
Output app/build/outputs/apk/debug/app-debug.apk. The included GitHub Actions workflow builds and verifies a debug-signed APK. The APK is intended for personal sideloading; production distribution requires a release signing key. GitHub runner debug signing keys can differ between builds, so a future build might require uninstalling the old version first.

## Privacy
Android's screen-sharing consent is required each session; the foreground service and Android screen-capture indicator remain visible while active. Screen frames are kept temporarily in memory and saved only when requested. No accessibility service, background uploads or bypass of FLAG_SECURE. HTTPS browsing uses the device WebView.

## CaptureFlow Auto 1.1
The Auto edition installs beside the original app (different application ID, preserving the previous installation). Open it, enable the dedicated CaptureFlow Auto Scroll accessibility service, and start the usual screen-projection session. Navigate to the top of the desired scrollable page. Long-press the floating capture button and choose **Auto scroll to end**. The app takes a first screenshot, performs slow upward swipe gestures, compares and joins successive frames, and automatically saves after two unchanged captures. Tap the stop-square on the floating control between frames or the notification's **Stop & save** action to finish early.

Automatic mode is gesture-only (no accessibility window content access). It stops and saves a partial image if it cannot match the next frame, if the display changes, or at the 50-frame / 3-minute / image-size limits. Infinite feeds, nested scrollers, sticky headers, animations, and protected screens can limit capture quality. Normal screen and manual capture remain available. Long images are proportionally scaled as necessary to stay within 14 MP / 32,000 px. Screenshots remain in Pictures/CaptureFlow.

## Auto 1.2 — early-stop regression fix
This version adds a gesture-only scroll-event counter (numeric movement metadata, no node/text access), four stationary checks across multiple swipe positions, retries cancelled gestures, and continues after uncertain overlap by preserving the whole frame instead of stopping. Long pages can be split into multiple PNGs; safety cap is 180 frames or 12 minutes. Imperfect joins may duplicate content, but the algorithm no longer intentionally discards a mismatched frame. The built-in **Test auto-scroll** page has eight sections and a purple END marker. The 1.2 package installs alongside 1.1 to avoid debug-signing conflicts; stop the old capture session before using the new edition.

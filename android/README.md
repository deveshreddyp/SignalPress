# Signal Press for Android

A phone-only front camera build of the postcard studio. Android 10+ and ARM64. This version uses SmartSpectra Android 3.5.0, with the local WebView rendering art and the single-switch game. It requires no desktop server.

## Version 1.3 camera startup

Open **Signal Press 1.3**. Choose **Open studio · SDK camera** first. This uses SmartSpectra’s built-in capture path. CameraX is a second option that rotates front-camera images upright and sends them to SmartSpectra on a worker thread. Both wait for Android to return to the foreground after a camera permission prompt. Only one path is active at a time.

If the studio closes, reopen the app and note the last step before retrying. The separate launcher reads a small, overwritten local status file. It contains a mode, a startup stage and sometimes an exception class. No key, frames or raw error messages are saved there. Clear app data or uninstall to remove this file. P codes describe permissions, S codes describe the SDK, X codes describe CameraX and L1 marks receipt of landmarks. A step indicates where processing reached and cannot by itself diagnose the cause of a crash.

This test package has a separate application ID (studio.signalpress.trial4) so you can keep the original installed. No Play Store release is intended.

## If the camera stops

A previous X3 message meant a CameraX frame was rejected. It did not identify the reason. In 1.3, the error includes the SDK code when available. Use the alternate camera button if offered, or return to the launcher with Android Back and select the other mode. A new camera session requires consent and key entry again. If a problem persists, share just the error, your phone model, Android version and chosen camera mode.

CameraX skips duplicate or out-of-order timestamps. Twelve consecutive invalid timestamps or a gap over two seconds since the last accepted frame ends the session and requires a fresh start. The first three consecutive conversion or non-monotonic timestamp failures can recover. A fourth failure stops capture. Recording requires a live tilt sample. A signal interruption cancels a pending stamp.

## Diagnosing a close after consent

Tap Use camera → Allow setup. Approve Android camera permission. Android automatically loads the Presage initializer at studio launch. The studio waits for foreground state after permission before requesting the key. The second screen accepts manual input or Paste key. Only that button requests clipboard text. Continue checks for empty input, web links and whitespace locally. Start camera applies the key and starts measurement. The app uses extracted native libraries in this test build.

If the studio closes, reopen Signal Press 1.3 before opening the studio again. Report the last step. K1 indicates key entry, K2 indicates the confirmation screen and K3 indicates applying the key to the SDK. S0 indicates studio startup, S1 indicates access to the shared SDK and S3 indicates engine start. On supported versions of Android the launcher can show a previous studio exit category. The category may be from an older session. If the Android exception handler runs, the status file can contain the Java exception class and top method name, with no exception message, credentials or frame data. Only share the diagnostic text.

## Getting a live take

1. Use [Presage](https://physiology.presagetech.com/) to get your own key. Keep the key private. Never record it.
2. Prop your phone upright at eye level in even light and sit alone. Tap Use camera and Allow setup, grant camera permission, enter the key in the protected Android dialog, tap Continue and Start camera. Wait for Live and a moving angle. Recenter under Adjust controls if necessary.
3. Tap Record trial. The order is Backwaters, Mulberry, Wish you were here. Wait for each row to highlight, tilt gently toward either shoulder, hold until Armed, then return to your resting position. Skip any movement that feels uncomfortable. A missed row comes around again.
4. Hold the completed art on screen for two seconds. Tap Stop recording. Tap Save video and wait for the saved message, then Save results. Check Downloads for .webm and .json. Review the video and check for unrelated private information before sharing. If the phone reports results only, use Android Screen Record after key entry with audio off. Android may interrupt the camera on app switching. Return to the app, verify Live and restart the trial.
5. Optional second take. While holding a selection briefly turn away before confirming. Show that tracking pauses, then return to center, recalibrate and retry. Report what actually happened.

## Data and limitations

The Android SDK processes front camera frames. The app asks for FACE_LANDMARKS, disables optional telemetry and uses SDK authentication and services over the internet. The key is entered at runtime and is not saved by the app to disk. Use Android Force stop to clear process memory. Landmark geometry stays in memory. Only a relative roll angle, elapsed time, point count and tracking feedback are sent to bundled local UI code. No microphone capture. The opt-in recording is a canvas video of art, prompts and tilt. Trial results include times, settings, selected and target rows, cancellations and tracking interruptions. Downloaded files remain until deleted. No automatic upload. Stop camera, leave the app or wait five minutes to end capture. The recording limit is two minutes. Physical device performance and SDK entitlement must be verified on the target phone.

## Build

Open this directory as a standalone project using JDK 17, Gradle 8.13, Android SDK platform 36.1 and Build Tools 35.0.0. Run gradle assembleDebug for a local developer build. Use a private signing key for release distribution. Never commit credentials. Camera and network access are required for SDK mode. The practice interface works offline.


## Testing the CameraX timestamp and rejection rules

Run from this directory with a JDK. The checks use simulated timestamps and error codes.

```sh
javac -d build/gatetest src/main/java/studio/signalpress/FrameGate.java src/test/java/studio/signalpress/FrameGateTest.java
java -ea -cp build/gatetest studio.signalpress.FrameGateTest
```

# Signal Press for Android

A phone-only front camera build of the postcard studio. Android 10+ and ARM64. This version uses SmartSpectra Android 3.5.0, with the local WebView rendering art and the single-switch game. It requires no desktop server.

## Start Signal Press 1.4

1. Copy your own [Presage](https://physiology.presagetech.com/) API key privately. Keep the phone online.
2. Open **Signal Press 1.4**. Tap **Set up camera**, then **Allow setup** if you agree. Allow camera access while using the app. If you opened the practice studio first, tap **Use camera** in its top right corner.
3. Tap **Paste key** and **Start camera**. Sit alone, facing the light, with your phone upright. Keep your head level until the status reads **Live**. Gently tilt toward either shoulder and check that the angle changes. The app only enables recording after receiving a live tilt.
4. If the camera fails, read the message. For a session error, tap **Check phone** if available and **Run check**. Wait for the status and follow the recommendation. This is a separate compatibility check using the front camera and your current key. It does not start a trial. A Ready verdict does not prove that live tracking works. Only share the verdict and short error code. Keep your key private.

The default is the SDK front camera. CameraX appears only as **Try backup camera** after a supported failure. From the studio, **Use camera** always returns to the main path. The backup requires new consent and key entry.

## Diagnostics

In version 1.3, X3 meant CameraX had a rejected frame. INVALID_STATE does not identify the exact cause. Version 1.4 checks for a running SDK session after startup, ignores frames outside that session, waits for shutdown and reset before restarting, and reports the observed processing status. A first frame may be rejected even after startup. If no face landmarks arrive within 60 seconds, the app ends the attempt.

The camera check uses the [Presage readiness API](https://presagetech.com/docs/smartspectra-sdk/device-readiness) after an explicit tap. It runs on the built-in camera only. Optional telemetry is disabled. The readiness explanation displays locally. The status file records the verdict only.

If the studio closes, reopen the app and note the last step before retrying. The separate launcher reads a small, overwritten local status file. It contains a mode, a startup stage and sometimes an exception class. No key, frames or raw error messages are saved there. Clear app data or uninstall to remove this file. P codes describe permissions, S codes describe the SDK, X codes describe CameraX and L1 marks receipt of landmarks. A step indicates where processing reached and cannot by itself diagnose the cause of a crash.

This test package has a separate application ID (studio.signalpress.trial5) so you can keep the original installed. No Play Store release is intended.

CameraX skips duplicate or out-of-order timestamps. Twelve consecutive invalid timestamps or a gap over two seconds since the last accepted frame ends the session and requires a fresh start. The first three consecutive conversion or non-monotonic timestamp failures can recover. A fourth failure stops capture. Recording requires a live tilt sample. A signal interruption cancels a pending stamp.

## Getting a live take

1. Use [Presage](https://physiology.presagetech.com/) to get your own key. Keep the key private. Never record it.
2. Prop your phone upright at eye level in even light and sit alone. Follow the camera setup above. Wait for Live and a moving angle. Recenter under Adjust controls if necessary.
3. Tap Record trial. The order is Backwaters, Mulberry, Wish you were here. Wait for each row to highlight, tilt gently toward either shoulder, hold until Armed, then return to your resting position. Skip any movement that feels uncomfortable. A missed row comes around again.
4. Hold the completed art on screen for two seconds. Tap Stop recording. Tap Save video and wait for the saved message, then Save results. Check Downloads for .webm and .json. Review the video and check for unrelated private information before sharing. If the phone reports results only, use Android Screen Record after key entry with audio off. Android may interrupt the camera on app switching. Return to the app, verify Live and restart the trial.
5. Optional second take. While holding a selection briefly turn away before confirming. Show that tracking pauses, then return to center, recalibrate and retry. Report what actually happened.

## Data and limitations

The Android SDK processes front camera frames. The app asks for FACE_LANDMARKS, disables optional telemetry and uses SDK authentication and services over the internet. The key is entered at runtime and is not saved by the app to disk. Use Android Force stop to clear process memory. Landmark geometry stays in memory. Only a relative roll angle, elapsed time, point count and tracking feedback are sent to bundled local UI code. No microphone capture. The opt-in recording is a canvas video of art, prompts and tilt. Trial results include times, settings, selected and target rows, cancellations and tracking interruptions. Downloaded files remain until deleted. No automatic upload. Stop camera, leave the app or wait five minutes to end capture. The recording limit is two minutes. Physical device performance and SDK entitlement must be verified on the target phone.

## Build

Open this directory as a standalone project using JDK 17, Gradle 8.13, Android SDK platform 36.1 and Build Tools 35.0.0. Run gradle assembleDebug for a local developer build. Use a private signing key for release distribution. Never commit credentials. Camera and network access are required for SDK mode. The practice interface works offline.


## Test the session and timestamp rules

Run from this directory with a JDK. The checks use simulated timestamps and error codes.

```sh
javac -d build/gatetest src/main/java/studio/signalpress/*Gate.java src/test/java/studio/signalpress/*GateTest.java
java -ea -cp build/gatetest studio.signalpress.FrameGateTest
java -ea -cp build/gatetest studio.signalpress.SessionGateTest
```

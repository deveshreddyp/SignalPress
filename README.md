# Signal Press

A postcard studio and three-order print game operated with a single switch. Choose one of three scenes, inks and messages for 27 possible prints. Save a finished 1880 × 1416 PNG. [Watch the 28-second demo](SignalPress-Demo.mp4). An Android camera trial recorded changing tilt with no selection. A separate keyboard trial completed the first order. A full camera-controlled order remains unverified.

[Watch the 36-second practice walkthrough](https://github.com/deveshreddyp/SignalPress/raw/refs/heads/main/practice.mp4) · [Download the source](https://github.com/deveshreddyp/SignalPress/archive/refs/heads/main.zip)

![Studio in practice mode](studio.jpg)

## Phone-only edition

[Android source and recording guide](android/README.md) · Android 10+ on ARM64. This edition uses the native SmartSpectra SDK and front camera. The trial recorder exports a video and a results file to Downloads. The first 15 seconds of the demo show the phone's SDK camera and changing roll angle. The second part shows the same app's practice mode driven by the Space key.

## Practice

Open index.html in a desktop browser. Wait for the arrow, hold Space with the page or switch focused, then release when armed. You can also press the switch with a pointer or tap rows. P pauses scanning. Try a dropout while holding Space. Watch the pending impression clear. In Studio, scan to the fourth row to undo a layer. In Print challenge, match the listed order. A mismatch allows another try.

## Camera setup

Use a desktop with a webcam, network access, Node.js 22.9 or later and npm. Check [Presage](https://smartspectra.presagetech.com/) for supported SDK platforms. Native dependencies are large. Close other apps using the webcam.

1. Extract the folder. Open a terminal there. Run `npm ci`, then `npm test` and `npm run check`. Confirm at least one camera appears.
2. Get your own [Presage key](https://physiology.presagetech.com/). Copy .env.example to .env and paste the key after the equals sign. Keep .env local. Never include it in a recording, post or archive.
3. Run `npm start`. Open http://127.0.0.1:4188 in Chrome or Edge. Other addresses use practice mode. On Windows you can instead run Start-Windows.cmd after installing Node. It installs dependencies on first use and opens a new .env in Notepad.
4. Choose Use camera, review the consent prompt, and opt in only if comfortable. Allow camera access to Node in OS settings. Sit alone in even light, face forward and rest for a second. Wait for Live and a changing angle. If calibration stalls, improve lighting, recenter and check key/network access. Never describe practice as live.
5. Tilt comfortably toward either shoulder to freeze the highlighted row. Hold until armed and return to center. Adjust scan speed, angle and dwell below the print. Use manual controls if uncomfortable. Esc stops capture. Hiding the tab ends capture. Sessions time out at five minutes. Close with Ctrl+C.

## What runs where

camera.js starts SmartSpectra 3.5.0 in a child process and requests FACE_LANDMARKS. sensor.js decodes the latest landmark set and establishes a neutral reference. engine.js estimates relative roll from centered points and tests dwell, direction and return. server.js sends status, timestamps, point counts and angle to the local page. app.js controls scanning and art.js draws the original SVG. The app saves no webcam frames or landmark files. The downloadable print contains only art. The local process uses Presage services for SDK operations including authentication. Optional telemetry is disabled. Review [SDK privacy](https://smartspectra.presagetech.com/docs/telemetry-and-privacy/). This is an experimental input method. No clinical or population-level accessibility claims.

## Evidence

Run npm test to reproduce six tests, including artificial packets serialized with the SDK schema. Seed 42 generates 25 variations each of left, right, short bump, gap, unstable frame, rest, reversal and excessive hold. The comparator triggers on the first absolute angle of at least 8 degrees. Both detected 50/50 intended streams. The guarded switch fired exactly once per intended stream and fired in 0/150 negative streams. The comparator fired in 125/150 negative streams. These are designed regression cases with small jitter. They do not measure human accuracy, comfort, real SDK tracking or camera latency.


A second suite covers 72 combinations of frame rate, dwell, angle and direction with smooth ramps and jitter. A third interrupts a pending gesture at 21 different offsets. Run all tests with npm test.

## Use a phone as the webcam

On Windows 11, pair your Android phone with Link to Windows. Under Settings → Bluetooth & devices → Mobile devices → Manage devices, enable **Use as connected camera**. Grant camera access on the phone. Close other camera apps. Run the studio on the PC, click **Use camera → List cameras**, choose the linked phone by name, then confirm consent. Accept the connection on the phone if prompted. The SDK must enumerate the device. A missing phone may require a USB webcam mode supported by your phone or a different camera. Changing devices requires renewed consent. The browser sends your choice only to the local server. Device labels are excluded from the exported report.

## Record a real trial

Use a desktop Chromium browser. Read the consent prompt, enable the camera and wait for Live. Select **Record trial**. This resets the print challenge and starts a 120-second local recording of the rendered card, live tilt graph, choices and prompts. There is no face, microphone or desktop capture. Follow the order **Backwaters → Mulberry → Wish you were here**. Choose Next order by tilting if you want to continue. Use **Stop recording** while the completed print is visible. Save both video and results before closing the tab. Press Esc to stop the webcam.

The WebM includes the tilt trace. The JSON contains settings, elapsed times, targets, selections, cancellations and signal losses. Each matched or mismatched selection counts once. Missed windows and user intent cannot be inferred automatically. Manual row selection stops recording before counting that action. The browser holds outputs in memory until replacement or page close. Downloaded copies remain until you delete them. Review before sharing. No runtime AI service is called by the application.

### Test the full game offline

With Python Playwright and Chromium installed, run `python test-studio.py` from the repository. Set the optional CHROMIUM environment variable to use an existing Chromium executable. The test drives the desktop and Android HTML interfaces with synthetic angles. Each cancels one interrupted gesture and completes three orders (nine layers). It fixes focus to the requested choice, so this checks gesture handling and game transitions only. It cannot measure timing skill, accessibility or actual camera performance. The Android HTML test runs in Chromium outside the native application.

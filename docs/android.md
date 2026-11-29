# DropI for Android and Wear OS

Open the `android/` directory as one Gradle project. `:mobile` is the Jetpack Compose phone app (`dev.lopix.dropi.mobile`). `:wear` is the Compose for Wear OS watch app (`dev.lopix.dropi.wear`). Each opens its own launcher activity. The watch declares standalone support and uses the same direct HTTP client as the phone. `:core` is a JVM module for capture payloads, the bearer-authenticated API client, and the durable queue interface.

The phone app supports text and voice capture, connection setup, and the shared inbox. The watch opens directly to voice and text capture and has its own connection setup.

## SDK and build tools

Both apps use **minSdk 31**, **compileSdk 35**, and **targetSdk 35**. API 31 supports Android 12 on the phone and provides the on-device recognizer availability API. API 35 uses the available stable platform and meets the selected Compose dependencies' build requirements. A Galaxy Watch8 running Wear OS 6 (API 36) can install an app targeting API 35. Confirm the actual OS and runtime behavior on the watch. [Samsung Galaxy Watch8 specifications](https://news.samsung.com/global/samsung-galaxy-watch8-series-ultra-comfort-from-sleep-to-workout) · [Android guidance for Wear OS 6](https://developer.android.com/training/wearables/versions/6/setup)

The project pins Gradle 8.13, Android Gradle Plugin 8.13.2, Kotlin and its Compose compiler plugin 2.2.21, the Compose BOM, and Wear Compose in `android/gradle/libs.versions.toml`. Run Gradle with JDK 17 and install Android SDK Platform 35, Android SDK Build-Tools 35.0.0, and Android SDK Platform-Tools. [Android Gradle Plugin compatibility](https://developer.android.com/build/releases/agp-8-13-0-release-notes)

In Android Studio, use **File → Open** on `C:\lopix\dropI\android`. In **SDK Manager**, select Android API 35 and the required tools. In **Settings → Build, Execution, Deployment → Build Tools → Gradle**, select JDK 17 as the Gradle JDK. Sync the project and select the `mobile` or `wear` run configuration and a matching device.

From the repository root in PowerShell, set the process variables to installed locations. Android Studio typically places its SDK under `%LOCALAPPDATA%\Android\Sdk`. Its SDK Manager shows the exact path. Set `JAVA_HOME` to a JDK 17 directory containing `bin\java.exe`.

```powershell
$env:JAVA_HOME = Read-Host 'JDK 17 directory'
$env:ANDROID_HOME = Read-Host 'Android SDK directory'
Set-Location android
.\gradlew.bat --version
.\gradlew.bat projects :core:test :mobile:testDebugUnitTest :wear:testDebugUnitTest :mobile:assembleDebug :wear:assembleDebug
Get-ChildItem -Path mobile\build\outputs\apk,wear\build\outputs\apk -Filter '*-debug.apk' -File -Recurse |
    Select-Object -ExpandProperty FullName
```

## Install and launch with ADB

On the phone, enable Developer options and USB debugging, connect it with a data-capable USB cable, then accept its debugging prompt. On the watch, enable Developer options and **Wireless debugging**. Keep the PC and watch on the same Wi-Fi network. Use the watch's **Pair new device** menu and run `adb pair` against the pairing address. Then use `adb connect` with the connection address shown on the main Wireless debugging screen. These ports can differ. [ADB device setup](https://developer.android.com/tools/adb#connect-to-a-device-over-wi-fi) · [Wear OS wireless debugging](https://developer.android.com/training/wearables/get-started/debugging)

Run from `android/` after a successful build. Use SDK Platform-Tools' `adb.exe` or the existing standalone `C:\lopix\android-tools\platform-tools\adb.exe`. Enter the exact serial from `adb devices -l` for each target.

```powershell
$adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
# For a watch paired over Wi-Fi, run these when establishing the connection.
& $adb pair (Read-Host 'Watch pairing IP:port')
& $adb connect (Read-Host 'Watch debugging IP:port')
& $adb devices -l

$phone = Read-Host 'Phone serial'
$watch = Read-Host 'Watch serial'
$mobileApk = Get-ChildItem mobile\build\outputs\apk\debug -Filter '*.apk' -File
$wearApk = Get-ChildItem wear\build\outputs\apk\debug -Filter '*.apk' -File
& $adb -s $phone install -r $mobileApk.FullName
& $adb -s $phone shell am start -n dev.lopix.dropi.mobile/.MainActivity
& $adb -s $watch install -r $wearApk.FullName
& $adb -s $watch shell am start -n dev.lopix.dropi.wear/.MainActivity
```

## Phone capture checks

1. Open **Connection** and enter your server's HTTPS URL ending in `/api/v1` and its provisioned device token. Save the connection, then open **Inbox** to verify access. From **Capture**, save a short typed drop and check for **Synced**. Open it in **Inbox**, edit the display text, copy it, and check the unchanged original. Confirm the same drop in the web inbox, then delete the disposable test drop.
2. From an empty capture editor, tap **Speak**, allow the microphone, and say a disposable phrase in the device language. Note whether partial text appears. After the final transcript arrives, correct **Display text** and save. Open the saved voice drop to confirm that the first final transcript is still the original. Try canceling a second attempt, then type a thought. For the offline speech check, turn on airplane mode, turn off Wi-Fi and Bluetooth, and repeat with a fresh phrase. Only a usable final transcript establishes offline recognition for that device, language, and provider.

The phone uses Android's on-device recognizer when it reports availability. The system recognizer can be used when the device has no on-device service or when the app offers it after a local recognition error. The system recognizer may use a network service. Partial text depends on the recognizer. [Android speech recognizer reference](https://developer.android.com/reference/android/speech/SpeechRecognizer)

Drops pending in the phone app are held in memory. Keep the process open and use **Retry sync** after reconnecting or correcting the token. A retry sends the original ID, timestamp, and payload. Acknowledged drops appear in the Inbox. Copy pending text before closing the app if you need to preserve it. S3.4 adds durable storage and background retry.

## Galaxy Watch8 capture checks

1. Install the watch APK over wireless ADB and launch **DropI for Wear OS**. Scroll to **Connection**. Enter the HTTPS API URL ending in `/api/v1` and the case-sensitive device token in the masked field. Use the keyboard's **Done** action to commit each field, then tap **Save connection**. Enter the token privately on the watch, using the keyboard's symbols and uppercase keys as needed. The watch encrypts the saved token with its Android Keystore key.
2. With the watch on its own Wi-Fi or supported cellular network, turn off Bluetooth and leave the DropI phone app closed. Tap **Speak** and say a disposable phrase. Inspect the final transcript, use **Edit text** to make a small correction, and tap **Save**. Check for **Synced** and verify `wear` and `voice` in the shared Inbox along with both versions of the text. Try **Type** with the watch keyboard. Cancel one attempt and check that it produces no drop. Check that the buttons and longer transcripts stay usable when scrolled on the round screen. [Wear OS standalone networking](https://developer.android.com/training/wearables/data/network-communication)
3. Turn on airplane mode and make sure the radios are off. Type and save a new disposable thought. Confirm that it stays pending. Reconnect the watch and tap **Retry sync** before closing the app. Check that the Inbox shows one record with the original capture time. To test speech independently of sync, try **Speak** with the radios off and count only a usable final transcript as success. Return to **Type** if recognition fails.
4. To assign the launcher shortcut, open Samsung **Settings → Buttons and gestures → Home button → Double press** and choose **DropI for Wear OS** if it is listed. Double-press Home to confirm the app opens. [Samsung Galaxy Watch8 button settings](https://www.samsung.com/us/support/answer/ANS10006886/)

**Speak** delegates to the installed Wear OS speech activity in the watch language. The delegated result contains final text. Microphone access is handled by the system activity. **Type** uses the Wear OS text entry activity, with the watch keyboard available directly in DropI if the activity is missing. Corrections use the watch keyboard and keep the original text. Watch8 transcription and offline speech need a physical-device check. [Wear OS voice input](https://developer.android.com/training/wearables/user-input/voice) · [Wear OS text entry](https://developer.android.com/reference/kotlin/androidx/wear/input/RemoteInputIntentHelper)

Pending watch drops live in the current app process. **Synced** means the server acknowledged the drop. Keep the app open until pending drops sync. Durable queuing and background retry belong to S3.4.

## API and local HTTP

`CaptureApiConfig` takes a base URL ending in `/api/v1` and a token provider. On each device, **Connection** stores the token encrypted with a device-local Android Keystore key. Enter a replacement token in the same screen after rotating it on the server. A pending submission stays bound to the URL it was sent to. Sync or discard pending drops before switching the URL. The shared client follows the [capture API contract](api.md), including server ownership of `received_at`.

Release builds require HTTPS. For a disposable local test with a debug build, enter an `http://` API URL on a private IPv4 or loopback destination. On the LAN, use the PC's private IPv4 and the API port, for example `http://<pc-private-ip>:8019/api/v1`. An Android emulator can reach host loopback at `10.0.2.2`. Use disposable credentials and captures for these cleartext tests.

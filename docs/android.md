# DropI for Android and Wear OS

Open the `android/` directory as one Gradle project. `:mobile` is the Jetpack Compose phone app (`dev.lopix.dropi.mobile`). `:wear` is the Compose for Wear OS watch app (`dev.lopix.dropi.wear`). Each opens its own launcher activity. The watch declares standalone support and uses the same direct HTTP client as the phone. `:core` is a JVM module for capture payloads, the bearer-authenticated API client, and the durable queue interface.

The phone app supports text and voice capture, connection setup, and the shared inbox. The watch still provides its S3.1 shell and debug speech check.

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
.\gradlew.bat projects :core:test :mobile:testDebugUnitTest :mobile:assembleDebug :wear:assembleDebug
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

## Watch speech diagnostic

1. Launch the debug app online. Note the OS version, requested language tag, and the reported **Default** and **On-device** availability. Say a short disposable phrase with **Test default**. Allow the microphone when prompted. Record whether you saw partial text and whether intelligible final text arrived. The default recognizer can use a network service. On the watch, also try **System speech**. That button opens the Wear OS speech activity and reports its final result or an error. It can be available independently of the direct recognizer. [Wear OS voice input](https://developer.android.com/training/wearables/user-input/voice)
2. On API 33 or higher, use **Check languages** when offered. The app queries the on-device recognizer if available, otherwise the default service. It shows group counts and tags matching the requested language, including regional variants. The app uses the device locale as a BCP 47 tag. Change the device language and reopen the app to probe another language. An unavailable language report can mean the provider declines the query. On Android 12, test each language directly because the report API is absent. [Android speech recognizer reference](https://developer.android.com/reference/android/speech/SpeechRecognizer)
3. When **Test on-device** is available, try it online first. Then enable airplane mode, turn off Wi-Fi, Bluetooth, and any other active network connection, and repeat with a fresh phrase. On the watch, repeat **System speech** separately if the activity was available online. Start the test from the app launcher if this disconnects wireless ADB. Count an intelligible final transcript as success for that recognizer and language. Availability flags, language reports, and partial callbacks alone do not establish offline speech support. The diagnostic requests partial results from the direct recognizers, and providers can return only a final result. [Android recognition support reference](https://developer.android.com/reference/android/speech/RecognitionSupport)
4. If speech is unavailable or fails, type a disposable thought with the device keyboard in the diagnostic field. If the watch keyboard is unavailable, enable a local keyboard in the watch settings and repeat. The test field and transcript live in the screen's memory. The app does not download language models or store diagnostic input. Record the actual text-entry result independently from speech.

## API and local HTTP

`CaptureApiConfig` takes a base URL ending in `/api/v1` and a token provider. On the phone, **Connection** stores the token encrypted with an Android Keystore key. Supply a replacement token in the same screen after rotating it on the server. A pending submission stays bound to the URL it was sent to. Sync or discard pending drops before switching the URL. The shared client follows the [capture API contract](api.md), including server ownership of `received_at`.

Release builds require HTTPS. For a disposable local test with a debug build, enter an `http://` API URL on a private IPv4 or loopback destination. On the LAN, use the PC's private IPv4 and the API port, for example `http://<pc-private-ip>:8019/api/v1`. An Android emulator can reach host loopback at `10.0.2.2`. Use disposable credentials and captures for these cleartext tests.

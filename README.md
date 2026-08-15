# PythosX TaskMitra — Offline Android Edition

This is the native Android version for an old Samsung phone.

## What it does

- Completely offline speech recognition after installation/model setup
- Uses Vosk offline speech recognition
- Uses the Indian-English small model
- Hold microphone button -> speak -> release -> command executes
- Stores tasks locally on the phone
- Notification exactly 5 minutes before a task
- Vibration reminder
- Re-schedules reminders after phone reboot
- Offline text-to-speech uses the Android TTS engine if an offline voice is installed
- No server/API is used for speech recognition

Vosk's official model list describes `vosk-model-small-en-in-0.4` as a 36 MB lightweight Indian-English model for mobile applications. Small models are intended for mobile devices. 

## Why this is better than the website

The browser SpeechRecognition API can choose an online recognition service. This native version embeds the Vosk recognition engine and model into the APK, so recognition itself does not need Wi-Fi or mobile data.

## Build without a laptop

This project includes GitHub Actions. The workflow pins Gradle to 8.2.1 because AGP 8.2 requires Gradle 8.2.x, avoiding newer Gradle incompatibility.

1. Create a GitHub repository.
2. Upload this entire project.
3. Push to the `main` branch.
4. Open the repository's `Actions` tab.
5. Open `Build TaskMitra APK`.
6. Run it if necessary using `Run workflow`.
7. Wait for the green build.
8. Open the completed workflow.
9. Download the artifact named:
   `PythosX-TaskMitra-Offline-APK`
10. Extract it and install `app-debug.apk` on the Samsung A2 Core.

The first build needs internet because GitHub Actions downloads Gradle dependencies and the speech model. After the APK is installed, the recognition model is local to the phone.

## Supported commands

Say:

- "add task study at 7 PM"
- "add task exercise at 6 AM"
- "add task homework tomorrow at 8 AM"
- "what are my tasks"
- "what is my next task"
- "complete task study"
- "delete task study"

## Reminder

A task at 7:00 PM creates a reminder at 6:55 PM.

The reminder uses Android AlarmManager and a notification channel with vibration.

## Important A2 Core limitation

The A2 Core is a low-end/old device, so use the small model. Vosk reports that small models are around 50 MB and can require around 300 MB of runtime memory. The Indian-English small model is listed at 36 MB. 

Keep commands short for best performance.

## Offline guarantee

Speech recognition:
YES — Vosk model is local.

Task database:
YES — local SharedPreferences.

5-minute reminders:
YES — Android AlarmManager, including rescheduling after reboot.

Internet:
NOT required after installation.

The app does not contact a speech API.

## Model

The GitHub Actions workflow downloads:

https://alphacephei.com/vosk/models/vosk-model-small-en-in-0.4.zip

and packages it into:

app/src/main/assets/model/

Do not replace it with the 1 GB Indian-English model on the A2 Core.

## Sources

Vosk Android:
https://alphacephei.com/vosk/android

Vosk models:
https://alphacephei.com/vosk/models


## Build fix in this version

The workflow uses Gradle 8.2.1 with Android Gradle Plugin 8.2.2. Do not replace the pinned Gradle version with the latest Gradle version for this project.

The workflow also creates the Vosk `uuid` file required by Android model unpacking and the app correctly stores the unpacked `Model` instance before starting recognition.

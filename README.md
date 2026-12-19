# Glyph Bot 🤖

Your Nothing Phone (4a) becomes a robot. It listens for **keywords**, answers in a **robot voice**,
and its **Glyph LEDs flash while it talks**. A robot face on screen shows the same lights.

## Keywords it understands

| Say… | Robot does |
|---|---|
| hello / hi / hey | Greets you |
| what's your name / who are you | Introduces itself |
| how are you | Status report |
| what time is it | Tells the time |
| what's the date / what day | Tells the date |
| battery | Battery level |
| lights on / lights off | All 6 Glyph LEDs on or off |
| dance / party | LED dance show + beep boop |
| countdown / launch | Counts 6 → 1 with the LEDs, then LIFTOFF |
| tell me a joke | Robot joke |
| thank you / good robot | You're welcome |
| help | Lists its commands |
| go to sleep / goodbye | Stops listening |

**Add your own:** open `app/src/main/java/com/glyphbot/Brain.kt` and copy any `Command(...)` line.

## Easiest: build in the cloud (no Android Studio needed)

1. Make a free account at https://github.com and create a new repository (e.g. `GlyphBot`).
2. Upload everything inside this `GlyphBot` folder, **including the `.github` folder**.
3. GitHub builds the app automatically (it also downloads the Glyph SDK by itself).
   Open the **Actions** tab, wait for the green ✓ (about 3–5 minutes).
4. Click the finished run → scroll to **Artifacts** → download **GlyphBot-apk** on your phone.
   It's a .zip, so open it and tap `app-debug.apk` to install (allow "install unknown apps").
5. Turn on Glyph debug mode once (see step 5 below; you only need the small **adb** tool,
   "SDK Platform-Tools" from https://developer.android.com/tools/releases/platform-tools).

Every time you change the code and upload again, a new APK is built.
Each cloud build is signed with a new key, so **uninstall the old Glyph Bot before installing a new one**.

## Setup with Android Studio (alternative)

1. **Install Android Studio** from https://developer.android.com/studio
2. **Get the Glyph SDK:** download the `.aar` file from
   https://github.com/Nothing-Developer-Programme/Glyph-Developer-Kit
   and put it in `GlyphBot/app/libs/`.
3. **Phone: turn on Developer options:** Settings → About phone → tap *Build number* 7 times.
   Then Settings → System → Developer options → turn on **USB debugging**.
4. **Connect the phone** to the PC with a USB cable and allow the "USB debugging" popup on the phone.
5. **Turn on Glyph debug mode** (lets the app use the LEDs without an API key; lasts 48 hours).
   In Android Studio open the **Terminal** tab and run:
   ```
   adb shell settings put global nt_glyph_interface_debug_enable 1
   ```
   (If `adb` isn't found, use the full path: `%LOCALAPPDATA%\Android\Sdk\platform-tools\adb`.)
6. **Open the `GlyphBot` folder** in Android Studio (File → Open), wait for Gradle sync to finish,
   pick your phone at the top, and press the green ▶ Run button.
7. On the phone: tap **WAKE UP**, allow the microphone, and say **"hello"**.

## Tips
- The LEDs only work while the app is open on screen (Nothing's rule for third-party apps).
- Debug mode turns itself off after 48 hours. Run the `adb` command from step 5 again.
- Change the robot sound in `RobotVoice.kt`: `pitch` (lower = deeper) and `speed`.
- No mic handy? Type a command in the box and tap SEND.
- Later we can connect this to the UNO Q robot body so keywords also make it move.

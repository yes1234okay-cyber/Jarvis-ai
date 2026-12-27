# JARVIS Mobile (Android app not yet compiled; see Testing)
## Get the APK without a PC
1. Create a private GitHub repository and upload these files, keeping the folders. The hidden `.github` folder is required: if upload skips it, use Add file > Create new file, name it `.github/workflows/apk.yml`, and paste the contents.
2. Actions tab > Build APK. When green, download `jarvis-apk`, unzip, and open the APK on your phone (allow installing from that app).
3. If it is red, copy the error log and send it to Claude.

Android Studio instead: open the folder, then Build > Build APK(s).
A debug APK from a new GitHub build may need the old one uninstalled first (this erases history).

## Turn on AI (Cloudflare Workers free plan)
1. Get a Gemini API key from Google AI Studio.
2. In Cloudflare, create a Worker and paste `backend/worker.js`.
3. In the Worker's settings add secrets `GEMINI_API_KEY` and `APP_TOKEN` (a long password you invent).
4. In the app's Settings enter the Worker URL and that password, then Save.

Free tiers have limits, and Google may use free-tier chats to improve its products.

## Commands
"open YouTube", "open example.com", "open settings", "call 5551234" (opens dialer), "set alarm for 7:30 pm", "remind me at 6 pm to stretch" (clock alarm), "time", "date", "battery".

## Not in version 1
Background "Hey JARVIS" wake word, TV, Alexa, smart home. New commands go in `Commands.kt`.

## Testing
Command parsing, the HTTPS check and the backend were run outside Android. The UI, Room, Keystore, voice and APK build have not been run.
Build locally with `./gradlew testDebugUnitTest assembleDebug` (Windows: `gradlew.bat`).

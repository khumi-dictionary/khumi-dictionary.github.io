# Khumi Dictionary · ခူမီး အဘိဓာန်

An open Khumi dictionary app for Android, laid out like an Oxford dictionary,
with meanings in Burmese, English, German, Thai, Japanese, Korean, Chinese,
Malay, Hindi, Bengali, Mizo and Lai (Hakha Chin).
Edited and published by **Khumi Newsbox** (#Khuminewsbox).

- **Oxford-style entries:** headword, pronunciation (IPA), part of speech in English and Burmese, numbered meanings, example sentences, origin, usage notes and related words.
- **Twelve languages:** Khumi, Burmese, English, German, Thai, Japanese, Korean, Chinese, Malay, Hindi, Bengali, Mizo and Lai (Hakha Chin).
- **Starter words built in** (`app/src/main/assets/seed.json`): days, months, year names and star names from the Khumi Newsbox chart.
- **Search in all thirteen languages** from one search box. Results are ranked: exact word first, then words that start with what you typed, then words that contain it. Several meanings separated by commas (`house, home`) are each searchable.
- **Anyone can add and correct words.** Words are stored in a shared online database (Firebase Cloud Firestore) and appear on everyone's phone in real time.
- **Works offline.** Words already downloaded stay searchable without internet, and words added offline are uploaded when the phone reconnects.
- The app interface is in English, or in Burmese when the phone's language is set to Burmese.
- Nobody can delete words from the app. A bad edit is fixed by editing it again; you can delete entries yourself in the Firebase console.

Every entry needs a **Khumi** headword and at least one meaning in **English** or **Burmese**; everything else is optional.

---

## Download

- **Android app:** https://github.com/khumi-dictionary/khumi-dictionary.github.io/releases/latest/download/khumi-dictionary.apk
- **Website (Windows, Mac, iPad, any phone):** https://khumi-dictionary.github.io/

## 1. Get an APK without installing anything (GitHub)

1. Create a free account at github.com and make a new repository (for example `khumi-dictionary`).
2. Upload all files from this folder to it (on the repository page: **Add file → Upload files**; drag in the folder contents, including the hidden `.github` folder).
3. Open the **Actions** tab. The "Build APK" workflow runs by itself (about 5 minutes).
4. Open the finished run and download **khumi-dictionary-apk** at the bottom. Unzip it and copy `app-debug.apk` to an Android phone (Android 8 or newer). Opening it installs the app; allow "install unknown apps" when asked.

Without Firebase (step 2) the app runs in **offline mode**: it works, but words are saved only on that phone.

## 2. Turn on the shared community dictionary (Firebase, free)

1. Go to console.firebase.google.com → **Create a project** (Google Analytics is not needed).
2. **Build → Firestore Database → Create database.** Choose a location close to your users (for example `asia-southeast1`, Singapore), start in production mode.
3. In Firestore, open the **Rules** tab, replace the text with the contents of `firestore.rules` from this folder, and press **Publish**.
4. **Build → Authentication → Get started → Sign-in method → Anonymous → Enable.** (Contributors don't need accounts; each phone gets an anonymous id so edits can be traced.)
5. **Project settings → Your apps → Add app → Android.** Package name: `org.khumi.dictionary`. Download **google-services.json**.
6. Give the file to the build:
   - **GitHub:** repository **Settings → Secrets and variables → Actions → New repository secret**. Name: `GOOGLE_SERVICES_JSON`. Value: paste the whole content of google-services.json. Then re-run the workflow in **Actions**.
   - **Android Studio:** put the file at `app/google-services.json`.

Open the app's **ⓘ About** screen to check: it says "Shared dictionary" when Firebase is connected.

## 3. Work on the code in Android Studio

Open this folder in Android Studio (Ladybug or newer), wait for Gradle sync, and press **Run**. Requires JDK 17 (bundled with Android Studio).

| File | What it does |
|---|---|
| `app/src/main/java/org/khumi/dictionary/data/Search.kt` | Three-language search and ranking |
| `data/FirestoreRepository.kt` | Shared online storage |
| `data/LocalRepository.kt` | Offline-only storage (used when Firebase is not set up) |
| `ui/DictionaryScreen.kt`, `ui/Dialogs.kt` | Screens: word list, word details, add/edit form, About |
| `res/values/strings.xml`, `res/values-my/strings.xml` | English and Burmese interface text |
| `firestore.rules` | Who may read and write the database |

## Notes

- **Use Unicode Burmese, not Zawgyi.** Text typed with a Zawgyi keyboard looks right on Zawgyi phones but is stored as different characters, so search won't find it. Most current keyboards (Gboard Myanmar, Frozen Unicode keyboard) type Unicode.
- **Costs:** Firebase's free plan allows 50,000 document reads per day. The app downloads the whole word list when it opens, so with, say, 2,000 words that is about 25 app openings per day before reads go over the free limit (reads are cheap after that, but you need a billing account). If the dictionary grows large, the next step is to download only changed words.
- **Ideas for the next version:** part of speech and example sentences, pronunciation/IPA, edit history with an "undo" button, CSV import/export, moderator accounts.

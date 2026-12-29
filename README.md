# Daily

Your money and your habits in one small Android app, with a box for the home screen. No account, no ads, and it cannot use the internet.

<p>
  <img src="docs/images/today.png" width="215" alt="Today: what you spent, and your habits">
  <img src="docs/images/habits.png" width="215" alt="Your habits, with their own days">
  <img src="docs/images/month.png" width="215" alt="A month: where the money went">
  <img src="docs/images/planner.png" width="215" alt="The 30-day planner, in Kurdish">
</p>

## What it does

**Money**
- Write `5000 lunch`, `lunch 5k` or `٥٠٠٠ نان`. The app finds the amount and guesses the category. If you change the category once, it remembers.
- Every month shows the total and where the money went. Amounts are in Iraqi dinar.

**Habits**
- Write a name, choose for how long, tap Start. `Gym 40 days` works in one line.
- Or something with an end: `Book 300 pages 20 days`. It says how many pages are left for today.
- Ill or travelling? Those days don't count as missed.
- See the whole year of a habit. When everything of the day is done, the banknote gets a gold strip.

**The box on the home screen** shows what you spent today and your habits. You can tick them there.

**A 30-day planner**, if you want it: stars for the five prayers, points for study, Quran and good deeds, a table of the 30 days, and a page where you talk to God. The planner is in Kurdish (Sorani), the rest of the app is in English.

**A reminder in the evening**, only when something is still open. It never shows what you wrote.

## Your entries

- Everything stays on your phone. The app doesn't even ask Android for the internet.
- It keeps a copy in the folder Documents, Daily, so that you can bring everything back after deleting the app. It is a normal text file that also has what you write in the planner. Other apps that may open all your files can read it. You can turn the copy off in Settings.
- Android's own backup can include your entries, but only when it is encrypted.

## Put it on your phone

You need Android 12 or newer. There is no ready-made app file yet, so you build it once. For that you need [JDK 17 or newer](https://adoptium.net) and the Android SDK (platform 36), which comes with [Android Studio](https://developer.android.com/studio).

1. Get this repository: the green **Code** button, then **Download ZIP**, and unpack it. Or `git clone https://github.com/Sa3hand/daily-app.git`.
2. Open the folder `android` in Android Studio, wait until it is ready, connect your phone and press Run.

Or without Android Studio:

```sh
cd android
gradlew.bat assembleRelease
```

Then put `android/app/build/outputs/apk/release/app-release.apk` on your phone and tap it. If it can't find the Android SDK, set `ANDROID_HOME` to its folder.

**Before you use it for real, make your own key.** Android only installs an update over the old app when both have the same key. How to: [docs/how-it-works.md](docs/how-it-works.md#your-own-key).

## Good to know

This was made for one person, and I share it because it may help others. It is tested on a computer with Android 16's own code and in a real browser. Other phones than a Pixel may show small differences.

## For developers

How the parts fit together, the file format and the tests: [docs/how-it-works.md](docs/how-it-works.md).

## Licence

[MIT](LICENSE): use it, change it and share it, also in your own projects. The font `arabic.ttf` is Noto Sans Arabic by The Noto Project Authors, under the [SIL Open Font License 1.1](https://scripts.sil.org/OFL). The verses are from the Quran. The banknote and the seals were drawn for this app. Built with the help of Claude Code.

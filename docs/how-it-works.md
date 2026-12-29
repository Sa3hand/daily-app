# How Daily works

The pages are local web pages in a WebView. Everything else is Kotlin without AndroidX: saving, counting, the box, the window for a new entry, and reminders. The page gets one JSON state and sends back actions. All counting is in `core`, which knows nothing about Android.

## The parts

| Place | What it does |
|---|---|
| `core/Book`, `Format`, `Merge` | The book: entries, habits, ticks, trackers, goals, planner. How it is written, read, and joined with a copy |
| `core/Reading` | Understands `5000 lunch`, `Gym 40 days` and `Book 300 pages 20 days`, also with ٠-٩ |
| `core/Doing` | Every change that a page can ask for |
| `core/State`, `Sums`, `Trackers`, `Off`, `Year`, `Planner` | What the pages show |
| `MainActivity`, `AddActivity`, `Box`, `Clock`, `Copies`, `Feel` | The page, the entry window, the home screen box, reminders, the copy in Documents, vibration |
| `assets/app` | The pages, in plain JavaScript. `patterns.js` and some drawables are made by `draw/patterns.py` |

## The file

One text file in UTF-8, one line for each thing, with tabs between the parts and a random ID for each entry and habit. A new file is written, flushed and then renamed; the one before is kept. A file that cannot be read is set aside, never overwritten. A copy is joined by ID, so nothing comes twice and nothing that is there changes.

## Words for the planner

The planner has no words of its own for each day. You can add a sentence and a verse for each of the 30 days, and a guidance, in `assets/app/planner-texts.js`. The file shows how. Only share texts that you are allowed to share.

## Your own key

Make it once, outside of git, and keep a second copy somewhere safe. Without it you can never update the app on your phone again without deleting it.

```sh
mkdir keys
keytool -genkeypair -keystore keys/daily.p12 -storetype PKCS12 -alias daily -keyalg RSA -keysize 4096 -validity 20000
```

It asks for a password. Write the same one into the file `keys/key.properties`:

```
password=your password
```

Git ignores the folder `keys`. When it is there, the build uses it. Without it, the build uses the key that Android's tools made for your computer.

## Tests

They run on Windows in Git Bash, and need Python, Java and Microsoft Edge.

```sh
sh check/run.sh                 # the app, with Robolectric on Android 16's own code
python check/pages.py           # the pages in Edge, with the real counting behind them
sh check/file.sh FILE.apk "4 0.3.1"
```

The first one downloads Robolectric and a copy of Android 16 for the tests, about 0.5 GB. Run it before the second one, because the pages use what it builds. All pictures land in `tools/pictures`. To look at the pages yourself, run `sh check/serve.sh` and open `http://127.0.0.1:8932/look/example/index.html`.

`file.sh` needs `aapt2` from the SDK's `build-tools` in the PATH. To check your own key too, set `OWN_KEY` to its SHA-256 (with `apksigner` in the PATH).

## Learned on the way

- A tick from the box carries the state it wants, not "switch". So a double tap, or an old picture after midnight, cannot do the opposite.
- A habit that is linked to a part of the planner has one truth: the sheet of the planner on its days, a tick on all others.
- Save what somebody writes for the day on which the page was opened, also after midnight.
- Random changes with a fixed seed, and then opening every page, found a mistake that hundreds of written checks did not.
- `hasFragileUserData` makes Android ask whether to keep the data when the app is deleted.

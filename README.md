# 🐾 WalkKittie

[![Download on Google Play](https://img.shields.io/badge/Download_on_Google_Play-2ECC71?style=for-the-badge&logo=google-play&logoColor=white)](https://play.google.com/store/apps/details?id=com.mert.paticat)

![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-4285F4?style=for-the-badge&logo=android&logoColor=white)
![Material 3](https://img.shields.io/badge/Material%203-7C4DFF?style=for-the-badge&logo=materialdesign&logoColor=white)

**WalkKittie** is a virtual pet that lives on your steps. Walk during the day and your cat stays fed, happy and dressed up. Available in Turkish and English.

<p align="center">
  <img src="design/store/final/en/phone_01_today.png" width="19%" />
  <img src="design/store/final/en/phone_02_cat.png" width="19%" />
  <img src="design/store/final/en/phone_03_walk.png" width="19%" />
  <img src="design/store/final/en/phone_04_places.png" width="19%" />
  <img src="design/store/final/en/phone_05_lake.png" width="19%" />
</p>

No ads, no tracking, no account. The app does not even request the internet permission: everything stays on your phone.

---

## ✨ Features

### 🚶 Steps, counted for you
* Steps are counted in the background with the phone's step sensor, with low battery use.
* Daily totals survive reboots, and gold for a step is never paid twice.
* A daily step goal, a streak, and **Paw Shields** that protect the streak on a missed day.

### 🏃 Active walks
* Start a walk with an optional time target. Your pace sets the reward: brisk walking pays 1.5× gold and **Super paws** pace pays 2×.
* Walks over 500 steps earn **paw tokens**. A walk shows as a Live Update notification on Android 16+.

### 🐱 Your cat
* A living sticker cat: it blinks, meows when you pet it and steps along with you on walks.
* Hunger and mood go down over time. Buy food with the gold you walked for and feed it from the pantry.
* Five coat colours (free), hats and places to unlock in the wardrobe.
* A bond that grows from *New friend* to *Soul mate* as you walk together.

### 🎣 Play time
Four mini games with their own lit, layered scenes (rebuilt in 2.2):
* **Lakeside**: your cat holds the rod on the pier; spend a paw token to cast, and collect all 12 fish species.
* **Trail puzzle**: a new path puzzle every day.
* **Firefly night**: a 45-second arcade round with a leaping cat.
* **Purr break**: a guided breathing break with your purring cat.

### 📒 History and sticker album
* Weekly and monthly step charts, lifetime totals and recent walks.
* 14 milestone stickers, from your first 1,000 steps to 500 km.

### 🧩 Widgets
* Cat, progress ring and scene widgets for the home screen.

---

## 🪙 Economy

Walking is the main way to earn gold. Every mini game that pays gold without a token has a daily cap, so nothing can be farmed by leaving the phone alone. All constants live in `EconomyConfig`.

| Source | Gold |
| --- | --- |
| Steps | 1 per 150 steps (walks: 1.5× brisk, 2× Super paws) |
| Daily step goal | 25 + 1 paw token |
| Daily mini goal | 15 |
| Trail puzzle | 10 a day |
| Firefly night | up to 15 a day |
| Purr break | up to 10 a day |
| Milestone stickers | 15 to 200 each |

Gold goes to food, Paw Shields (40), paw tokens (30, up to 3 a day), and wardrobe items (hats 120 to 500, places 300 to 900). A walker at the default 8,000-step goal can buy the first hat in the first days and the whole wardrobe in about six weeks. Unit tests keep these limits in place.

---

## 🛠️ Technical details

* **Language:** Kotlin
* **UI:** Jetpack Compose with a custom "sticker storybook" design system (`ui/designsystem`), light and dark themes, Baloo 2 and Nunito fonts
* **Architecture:** Clean Architecture + MVVM (Room/DataStore → repositories → `@HiltViewModel` `StateFlow` → Compose)
* **Persistence:** Room and DataStore
* **Dependency injection:** Hilt
* **Background work:** a foreground step service, WorkManager (cat status, service watchdog) and coroutines
* **Widgets:** Jetpack Glance
* **Art:** cat poses, coats and stickers generated with Google Flow (Nano Banana), cut out and exported to WebP by the scripts in `.claude/skills/kittie-assets/scripts`; frame animations (blink, meow, walk) are swapped in `LivingCat`

### Build

```bash
./gradlew assembleDebug        # debug APK
./gradlew testDebugUnitTest    # unit tests
```

### Store images

The Play Store screenshots are taken on the emulator with made-up demo data. A debug-only receiver (`app/src/debug/.../demo/DemoDataReceiver.kt`, not included in release builds) fills the app with a six-week player, and `design/store/render.py` frames the captures:

```bash
adb shell am broadcast -n com.mert.paticat/.demo.DemoDataReceiver -a com.mert.paticat.demo.SEED --es lang en
python design/store/render.py   # → design/store/final/{tr,en}/
```

---

## 🔒 Privacy

WalkKittie has no ads, analytics or network SDKs. See the [privacy policy](docs/privacy-policy.html).

## 📄 License

This project is part of my portfolio. Feel free to review the code for learning purposes.

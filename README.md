# Emberpick: an ad-free Fire TV launcher with recommendations

[![Licence: GPL-3.0-or-later](https://img.shields.io/badge/licence-GPL--3.0--or--later-blue.svg)](LICENSE)
[![Latest release](https://img.shields.io/github/v/release/vinimvarjao/emberpick)](https://github.com/vinimvarjao/emberpick/releases/latest)

**Emberpick is a free, open-source replacement home screen for Amazon Fire TV and Fire TV
Stick. It has no advertising rows and no auto-playing trailers, and it takes over the Home
button. It also helps you decide what to watch: it finds where a title streams on the apps you
have, and suggests new ones from what you rated.** No root, nothing uninstalled, everything
undoable. English · [Português (Brasil)](README.pt-BR.md)

## At a glance

| | |
|---|---|
| **What it is** | A launcher (home screen) app for Fire TV, plus a debloater and a TV health check |
| **Cost / licence** | Free, [GPL-3.0-or-later](LICENSE), no account, no analytics |
| **Works on** | Fire TV Sticks and Fire TV Edition TVs (Android 5.1 / Fire OS 5 and later; see [Device testing](#device-testing)) |
| **Needs root?** | No. Setup uses ADB, from the TV itself or from a computer |
| **Recommendations** | Rate titles, get picks with a reason ("Because you loved …"); a *Together* profile blends everyone's taste |
| **Where to watch** | Shows which of **your installed apps** has a title, and what else carries it |
| **Languages** | English, Português (Brasil), Français, Deutsch, Español, 繁體中文 |
| **Install** | Sideload `emberpick.apk` from the [latest release](https://github.com/vinimvarjao/emberpick/releases/latest) |

## What does Emberpick do?

- **Replaces Amazon's home screen.** Your HDMI inputs, your apps and nothing else: no
  sponsored banner, no promoted rows, no video that starts by itself.
- **Takes over the Home button**, which Fire OS normally pins to Amazon's launcher. Pressing
  Home opens Emberpick in about 170 ms.
- **Recommends what to watch.** Rate a title *Loved it*, *Liked it* or *Not for me*;
  Emberpick learns each profile's taste and suggests titles on the home screen, each with the
  reason it was picked. *What to watch now?* picks one of them at random.
- **Tells you where to watch.** Search a title and see which of your installed apps carries
  it, and open it there. It also lists what else has it (subscription, free with ads, rent or
  buy).
- **Debloats safely.** Switches off dozens of vetted Amazon packages, each with a plain-English
  description. Nothing is uninstalled and any package can be switched back on.
- **Checks the TV's health:** animation speed, ad-tracking settings, the screensaver, which
  Amazon telemetry packages are running, free memory and storage.

<img src="screenshots/home.jpg" alt="Emberpick home screen on a Fire TV Stick: the user's apps in one row, then a Recommended for you row and a Watch later row, with the profile, Search, Explore, Bluetooth, TV settings and Customize buttons at the top. No ads." width="800">

Emberpick on a Fire TV Stick, in the **Shelf** layout (Portuguese interface; it follows the
TV's language).

<img src="screenshots/cinema.jpg" alt="The Cinema layout: a suggestion large at the top with its year, rating and why it was picked, and the recommendations row below it." width="400"> <img src="screenshots/my-screen.jpg" alt="The My screen page over the home screen, listing the Shelf, Cinema, Window and Calm layouts and a size setting." width="400">

## How do the recommendations work?

Discover is built into the launcher; it needs no other app and no account.

1. **Pick who is watching.** Up to six profiles, each with a name and an icon; add, edit or
   remove them from the profile button at the top. With two or more there is also *Together*,
   which blends their tastes and avoids anything any of them rated *Not for me*.
2. **Rate titles.** *Loved it*, *Liked it*, *Not for me*, *Watched*, or *Watch later*.
   Ratings, lists and searches stay on the TV.
3. **Get picks.** The *For You* ranking weighs what a profile loved and liked, skips what it
   already rated, adds a few titles *off your usual path*, and changes with the days. Each pick
   says why it is there. *Not interested* removes one.
4. **Explore.** Browse by kind (movies, series, animation, documentaries), genre and order
   (trending or for you), as a list or as thumbnails.
5. **Lists.** *To watch later* and *To rewatch* (what you rated Loved or Liked) sit on the
   home screen next to the picks. A switch turns the home screen's own requests off.
6. **Continue watching.** A row per profile with what it is in the middle of, shown only when
   there is something (not in the Calm layout, which shows just the apps). Hold OK (or Menu) on a title to move it to another profile, mark it as
   finished or remove it. When something ends, Emberpick asks what you thought, which feeds the
   picks. By default it knows only the titles opened from Emberpick; *Recognise what plays in the
   apps* (Discover) adds those started inside an app, if that app tells Android their name.

<img src="screenshots/title.jpg" alt="A title page in Emberpick: synopsis, a button that says which of your apps has it (Netflix, subscription), trailer, rating buttons and the reason it was suggested." width="400"> <img src="screenshots/explore.jpg" alt="Explore in Emberpick: filters for kind, genre, order and layout, then a list of suggested titles with the reason under each one." width="400">

Titles come from Cinemeta (the Stremio catalogue) and pictures from Metahub. *Where to watch*
comes from JustWatch's **unofficial** API, so it can break without notice; when it does, TMDB
takes over if you give it a key. TMDB is optional: save a free key in
`/sdcard/Emberpick/tmdb-key.txt` to get Portuguese titles and synopses and a reserve for
*where to watch*. [SECURITY.md](SECURITY.md) lists exactly what each service sees.

## What else is in it?

- **My screen** (Customize → My screen), with four layouts that preview as you move over
  them: **Shelf** (apps first), **Cinema** (a suggestion large at the top), **Window** (a
  large clock and your background, apps below) and **Calm** (a few very large tiles). Size,
  accent colour, background and which rows appear are set there too. Each profile keeps its
  own.
- **Backgrounds.** *Reflection* (the default) takes its colours from the title or app in focus.
  There are also Emberpick's own dark ground, seven colours, eight built-in landscapes
  (four drawn, four photos), [your own photo](#your-own-background-photo), or Bing's image of
  the day.
- **HDMI and Composite inputs as tiles**, so switching source is one press from home.
- **A Live TV tile** on TVs with a built-in tuner, while Amazon's Live TV app is switched
  on. It opens Live TV on the last channel you watched. **Live TV first** (Settings → Home
  screen) makes it a large tile at the top, and the Home button always lands on it.
- **Apps in the order you use them**, counted on the TV itself, or A–Z. **Pin** the ones
  you want first: press MENU on a tile (or hold Select) for its menu, then **Pin to front**
  or **Move**. **Hide** anything you do not want to see from the same menu.
- **Rename an input** from the same menu, so HDMI 1 can read PlayStation. The tile keeps
  its place and its icon.
- **Hidden apps.** A new install starts with some Amazon system apps and stores hidden. The
  *Hidden apps* tile opens any hidden app without bringing it back.
- **Optional extras** on the Settings → Home screen page: the date beside the clock, non-TV
  apps as wide tiles, all apps in one row instead of TV apps and the rest apart, and Fire
  TV's own icons for Amazon Home, Settings and TV Health.
- **A quick Bluetooth page** (the Bluetooth button at the top): connect or disconnect a
  paired speaker or headphones with one press.
- **Sound, over any app** (Settings → Sound and Bluetooth). A line of light shows the volume
  when the Fire TV controls it, as with most Bluetooth speakers. A small card says when a
  Bluetooth speaker or headphones drop, and OK reconnects; for those few seconds the remote
  belongs to the card, unless the MENU option is on. Optionally, hold MENU anywhere to choose
  the sound output; this is off by default because it passes every key press through
  Emberpick ([SECURITY.md](SECURITY.md)). None of these work on Fire OS 6.

  <img src="screenshots/bluetooth-notice.jpg" alt="Over a film's page, a notice at the top right says the Echo Dot disconnected and offers to reconnect it with OK, above a line of light that runs down." width="390"> <img src="screenshots/volume-light.jpg" alt="The volume light: a line of orange light along the bottom of the screen, opening from the centre, showing the volume." width="390">

- **Fire TV's own settings screens** (Settings → Fire TV settings): Network, Controllers &
  Bluetooth, Applications, My Fire TV, Display mirroring, Equipment control, Help and the
  rest, each opened straight from Emberpick where the TV allows it.
- **Settings opens over the home screen**, so changes to the background, columns, clock and
  sections show behind it as you make them.
- **Closes apps when you leave them** (Settings → Close apps when you leave; off by default).
  About two minutes after you return to the home screen, the video apps you opened are closed,
  so they stop using the TV's memory. Logins and data are kept. Apps that are playing,
  or running a background task such as a download, and games, are left alone, and you can exempt any app. It uses the on-device
  tunnel: switching it on asks for the two approvals, once. It does nothing while another VPN
  is on.
- **Settings backup.** Your settings, ratings and lists are saved to
  `/sdcard/Emberpick/settings-backup.json` and come back after a reinstall. This needs storage
  access to be granted; see [SECURITY.md](SECURITY.md).
- **No computer needed.** The on-device tunnel lets the app switch on the Home button,
  grant itself the permissions it needs and run Debloat, all from the remote. It is off
  until you turn it on and shuts down when the work is done. A few commands from a
  computer do the same job if you would rather not use it.
- **Updates itself.** It checks this repository's releases once a day and installs a new
  version only when you press Install, and only if it is signed with the same key.
- **[Simple mode](#setting-it-up-for-someone-else)** for a TV you set up for someone else:
  Settings is out of sight, nothing can be hidden by accident, and there are no update
  pop-ups.

<img src="screenshots/settings.jpg" alt="Emberpick's settings panel over the home screen: My screen, home screen, background, language and Simple mode." width="400"> <img src="screenshots/tv-health.jpg" alt="TV Health in Emberpick showing the Home-button redirect as active." width="400">

## Device testing

The features here, including Discover, recommendations, profiles and the launcher itself, are
used daily by the maintainer on their own Fire TV (first row below), from setup to everyday
use. The recommendation ranking also has a replay test (`tools/TestForYou.java`).

The launcher, Home-button, Debloat and setup code come from the project Emberpick is derived
from (see [Origin and credits](#origin-and-credits)). The other rows are the testing reported
there, on real hardware.

| Device | Model | Fire OS | Verified |
|---|---|---|---|
| Amazon Fire TV Stick (maintainer's own) | `AFTSSS` | 7.7.1.8 (Android 9) | Maintainer: every feature, in daily use, including Discover and recommendations |
| Insignia F30-Series Fire TV Edition | `AFTDCT31` | 7.7.1.5 | Everything: launcher, Home button, HDMI/Composite tiles, Settings, TV Health, Debloat, and setup without a computer |
| Amazon Fire TV Stick | `AFTSSS` | 7.7.1.6 | Setup without a computer: key approval, permissions, automatic shutdown of the tunnel |
| Amazon Fire TV Stick 4K (2nd gen) | `AFTKM` | 8.1.8.5 | User report: Home button, Debloat, several reboots, a background photo sent from a computer |
| Hisense 65U65SFC Pro (Fire TV Edition) | `AFTCIBFBD1` | 8.1.8.0 | User report: Home button, Debloat, a full reboot |
| TCL 40V5D (Fire TV Edition) | `AFTTIFB900` | 14 (build SL14SHIP1021.86N) | User report: Home button, Debloat, TV Health, a full reboot, HDMI/Composite tiles; Amazon's launcher switched off and back on |
| Panasonic OLED Fire TV TV-65Z95BGT | `AFTGOLDFF` | 8.1.8.5 | User report: Home button, setup without a computer, TV Health, Debloat, HDMI inputs |

Other devices are *expected* to work but are unverified. Debloat's list of packages was
checked by hand on the Insignia TV above. Other models and Fire OS versions may use
different package names. Anything on the list that your TV does not have is shown as "not
present" and skipped, and packages the list does not know about are only reachable through
**Browse every system app**, which locks anything the system is using but cannot tell you what
is safe to switch off. If your TV's packages differ, please open an issue with your model and
the output of `adb shell pm list packages -s` (system packages only, so it does not list the
apps you installed).

## Install

Download `emberpick.apk` from the [latest release](https://github.com/vinimvarjao/emberpick/releases/latest)
and sideload it: `adb install emberpick.apk` from a computer, or the Downloader app on the
TV. When its home screen comes up, the app checks that release page (at most once a day,
and never in [Simple mode](#setting-it-up-for-someone-else)) and shows a new version once,
with **Install now**, **Later** and **Skip this version**.
Settings → **Check for updates** checks straight away. It never installs one until you press
**Install now**.

Without the on-device tunnel, an update goes through Fire OS's installer, which first needs
Emberpick allowed to install apps: in the TV's Settings, **Device & Software** (**My Fire TV**
on some models) → **Developer options** → **Install unknown apps** → **Emberpick**. The
update page tells you when this is needed.

## Setup

Fire OS does not list Emberpick under Settings → Accessibility, so the Home button has to
be switched on over ADB, the TV's debugging connection. You can do that from the TV itself
or from a computer. Without it Emberpick still works as an app you open from Amazon's app
row; only the Home button needs it.

The accessibility service is how the app learns that Home was pressed. It sees only which
app came to the front: it cannot read what is on screen, and receives key presses only if you
switch on **Hold MENU for sound outputs**, which is off by default.

### From the TV, no computer

1. Turn on **ADB debugging** under Settings → My Fire TV → Developer options. If Developer
   options is not there, open My Fire TV → About and press Select on the device name seven
   times.
2. Open **Emberpick** from Amazon's app row. The first-run setup walks you through the
   rest, then lets you choose the background with your own home screen beside the
   choices. Later, the same steps are under **Settings** → **Setup**, and
   **Run setup again** in Settings opens the guide from the start.
3. Select **Set it up** (or **On-device tunnel (advanced)** in Setup) and accept Android's
   VPN prompt. In both prompts, press Down to reach OK.
4. The TV asks whether to allow the app's ADB key. Check that the fingerprint matches the
   one Emberpick shows, tick **Always allow from this computer**, then select OK. Without
   the tick, the TV asks again every time the app connects.
5. The first-run setup then switches the Home button on by itself. In Setup, select
   **Finish setup automatically**, which also grants the permissions TV Health, Debloat
   and the Home button need.
6. Press Home.

The tunnel runs only while the app is making changes and shuts itself off afterwards.
[SECURITY.md](SECURITY.md) explains what the app can access and what goes over the network.
Some Amazon packages switch themselves back on after a restart; with **Re-apply after
reboot** on (the default), Emberpick switches them off again about a minute after the TV
starts, which needs ADB debugging left on. Firmware updates can also switch packages back
on; with **Warn if the system undoes Debloat** on (off by default), the home screen shows a
tile for ten seconds offering to switch them off again.

If the Home button ever goes back to Amazon's home screen, for example after an update,
select **Finish setup automatically** again.
### From a computer

```sh
adb connect <your TV's address>          # shown on the Commands page in the app
adb shell settings put secure enabled_accessibility_services app.emberpick.launcher/app.emberpick.launcher.HomeRedirectService
adb shell settings put secure accessibility_enabled 1
adb shell pm grant app.emberpick.launcher android.permission.WRITE_SECURE_SETTINGS
adb shell pm grant app.emberpick.launcher android.permission.READ_LOGS
```

The first two commands switch the Home button on; the first replaces any other
accessibility service you have switched on. The first grant lets TV Health change settings
from the remote. The second lets Emberpick catch the Home press early, so Amazon's home
screen does not flash first, and makes Home work while Amazon's home screen is showing.
On Fire OS 6, which refuses the accessibility service, also run

```sh
adb shell appops set app.emberpick.launcher SYSTEM_ALERT_WINDOW allow
```

so Emberpick can show its grid at once instead of after Fire OS's few seconds' hold (see
[How the Home button works](#how-the-home-button-works)).
To switch packages off, open **Commands for a computer** in the app: it lists exactly the
commands still needed on your TV.

## Your own background photo

Settings → Background → **Landscapes** lists eight pictures that ship with the app: four
drawn, four photos (their sources are in [LANDSCAPES.md](LANDSCAPES.md)). One press makes one
the background; **Photo dimming** applies to it too. A photo of your own, sent as below, is
kept while a landscape is shown, and selecting **Photo** brings it back.

### From the TV, no computer

Save a JPEG or PNG to the TV's Download folder; the Downloader app and the Silk browser both
save there. Then open Settings → Background → **Choose a photo on this TV**, pick the picture, and it
becomes the background. Emberpick looks in Download and hands the picture over through its
on-device tunnel, so this needs the tunnel set up (see [Setup](#setup)) but no storage
permission. Pictures whose names contain characters other than letters, numbers, spaces,
dots, dashes, brackets or `+` are not listed, and the page says how many were left out:
the name goes into a shell command, so anything unusual is skipped rather than escaped.

### From a computer

Send a JPEG or PNG to the TV from a computer, in two steps. The first copies it to the TV's
Download folder; the second hands it to Emberpick, which keeps its own copy in private
storage. No storage permission is needed, and this works on Fire OS 7 and 8:

```sh
adb push background.jpg /sdcard/Download/
adb shell "content write --uri content://app.emberpick.launcher.background/photo < /sdcard/Download/background.jpg"
```

Then open Settings → **Background** and select **Photo** in the list. Any size or shape
works: the picture
is scaled and cropped to fill the screen, and only that screen-sized copy is kept in
memory. **Photo dimming** darkens it (Off, Light or Dark) so the labels stay readable;
Light is the default.

- **To change the picture**, run both commands again with the new file. It shows on the
  next Home press. Emberpick only replaces the old picture once the new one has arrived
  whole and reads as an image; anything else is discarded, and the log says why.
- **To remove it:** `adb shell content delete --uri content://app.emberpick.launcher.background/photo`.
  The background is then black, and the Settings row says there is no file.
- Run the second command on the TV, as shown, rather than piping the file from your
  computer (`adb shell "content write …" < background.jpg`): piped from a Windows computer,
  the file arrived damaged in testing.

The picture is removed when Emberpick is uninstalled.

## Setting it up for someone else

Choose **Simple mode** in the first-run setup (or switch it on later in Settings) when
the TV is for someone who just wants to watch it, such as a parent or grandparent.

- **The Settings and TV Health tiles are hidden.** To open Settings, press **Menu (☰)
  five times in a row** on the home screen. Setup has you try it before you finish. Every
  Amazon Fire TV remote has a Menu button; a TV's own remote may not send it.
- **Menu and holding Select no longer hide tiles,** so nothing disappears by accident.
  Hide what you want before you switch it on, or open Settings to change it later.
- **The layout you chose stays.** The bar at the top keeps its clock and date and loses its
  buttons, and there is no *Hidden apps* tile.
- **No update pop-ups.** Emberpick does not check for updates by itself; use *Check for
  updates* in Settings when you visit.
- **When turned on during setup, it switches off Debloat's safe list** (what the *Switch off
  everything marked safe* button does: ads, telemetry, tutorials and demo content), except
  Amazon Photos, which stays on for family pictures. Alexa is left on too, since asking
  for a show by voice is often easier than finding it with the remote. This needs the
  on-device tunnel; without it, use the button in Debloat later (which does include Amazon
  Photos). Turning Simple mode on or off in Settings does not change Debloat.

Things to know before you leave the TV:

- If Fire OS ever switches Emberpick's Home button off (it can after a Fire OS update),
  the *Finish setup* page appears on its own. That page is the sign the TV needs you.
- Some Android versions forget an "Always allow" debugging key that has not been used for
  some days. If that happens and **Re-apply after reboot** later needs to switch something
  off again, the TV's key prompt could appear on screen. This has not been seen on the test
  TV (Fire OS 7) and has not been tested on Fire OS 8.

## Removing Emberpick

1. Open **Debloat** and select **Undo everything this app switched off**. This switches
   back on exactly the packages Emberpick turned off. Uninstalling the app does *not* do
   this for you. If you switched off Amazon's launcher, this step matters most: without
   it the TV is left with no home screen until a computer switches the launcher back on.
2. If you used the on-device tunnel, select **Forget our key** in Setup, then revoke the
   TV's copy under Settings → My Fire TV → Developer options, and turn ADB debugging off.
3. Uninstall Emberpick under Settings → Applications → Manage Installed Applications.

Uninstalling also removes the accessibility service, so the Home button goes back to
Amazon's home screen straight away.

**To keep Emberpick but give the Home button back to Amazon,** select **Turn off the Home
button** in Settings or Setup (press it twice to confirm). Emberpick stays installed as an
ordinary app. **Re-apply after reboot** stops while the Home button is off. To turn it back
on, select **Finish setup automatically** in Setup, which needs ADB debugging still on. This
switch needs Fire OS 6 or later. To visit Amazon's home screen for a moment without turning
anything off, use the **Amazon Home** tile.

## How the Home button works

Fire OS does not let any app replace Amazon's launcher as the system home screen, so
Emberpick uses an accessibility service to notice when Amazon's launcher comes to the
front, and covers it straight away.

Fire OS holds back app launches for several seconds after a Home press, so Emberpick shows
its home screen as an overlay window, which is not held back. Its normal screen takes over
once Fire OS allows it, keeping the selected tile, the scroll position and any page you
opened, such as Settings.

The overlay is an accessibility overlay, which needs no extra permission.

The accessibility service only hears about Amazon's launcher once its screen is being
drawn, which is a few hundred milliseconds too late to hide it. The system log records the
Home press earlier, as the system starts Amazon's launcher, so a small separate process
watches the log for that one line and the overlay goes up first. It is also the only way to
notice a Home press made while Amazon's home screen is already in front, since that changes
no window. That needs `READ_LOGS`, which setup grants over ADB; [SECURITY.md](SECURITY.md)
says exactly what is read.

Fire OS 6 does not bind third-party accessibility services at all, so there the log watcher
alone notices the Home press, and the overlay is a system-alert window, which needs
`SYSTEM_ALERT_WINDOW` (`appops set ... SYSTEM_ALERT_WINDOW allow`). Nothing an app can do on
Fire OS 6 lifts the hold on app launches (a `PendingIntent`, an alarm and moving a task are
held too), and without the overlay Emberpick appears only after it. While the overlay
is in use, the Home watch runs as a foreground service, so it is not slowed down while
another app is in front. An app picked on the overlay starts when the hold ends; the overlay
stays until it has had time to draw, since Fire OS 6 does not let apps read when another
app's window is drawn.

## Known limitations

- **Without `READ_LOGS`, Amazon's home screen shows for a moment** on each Home press, and
  Home does nothing while Amazon's home screen is already showing (open any app, then press
  Home). Setup grants it.
- **With it, the screen can still go black for a moment** between the app you leave and
  Emberpick: usually under a quarter of a second, longer on the first press after an
  update. Pressing Home while Emberpick itself is in front can still show Amazon's home
  briefly, because Amazon's screen comes back quickly from there.
- **The Amazon Home tile pauses Emberpick for 30 seconds.** After that, Emberpick may take
  over again while you are still browsing Amazon's home screen. Pressing Home brings
  Emberpick back at any time.
- **On Fire OS 7, Back from a Settings page can land on Emberpick.** Amazon's main Settings
  screen there is a tab of its home screen, so going back to it from a page such as Network
  looks the same as going home. Open Settings again to carry on.

## Building

Only needed if you want to build the app from source; to use Emberpick, install the signed
`emberpick.apk` from the [releases](https://github.com/vinimvarjao/emberpick/releases/latest).
No Gradle, no dependencies, under ten seconds:

```sh
./build.sh            # build + sign
./build.sh install    # and adb install -r
```

On Windows without Git Bash, `build.ps1` does the same from PowerShell:

```powershell
powershell -ExecutionPolicy Bypass -File build.ps1            # build + sign
powershell -ExecutionPolicy Bypass -File build.ps1 install    # and adb install -r
```

The two scripts must make the same APK, byte for byte. After changing either one, run
`tools/test-builds.sh` from Git Bash: it builds with each script, under Windows PowerShell
and PowerShell 7, in a few different setups, and compares the results.

The build also draws the four `assets/landscape_drawn_*.jpg` pictures with
`tools/MakeLandscapes.java` (from fixed seeds, so every build draws the same ones); they are
not committed. The four photos beside them are.

Needs the Android SDK (`build-tools/36.1.0`, `platforms/android-34`) and a JDK. The signing
key is **not** in this repository; `build.sh` looks for `~/.emberpick-keys/` or the
`EMBERPICK_KEYSTORE` / `EMBERPICK_KEYPASS` environment variables (to make your own key,
see [Building and signing your own copy](#building-and-signing-your-own-copy)). Set
`ADB_TARGET` to your TV's `ip:port` for `./build.sh install`.

The ADB client is written from the AOSP sources (`system/core/adb`,
`libcrypto_utils/android_pubkey.c`); no code is copied.

## AI assistants

Notes for coding agents, and for anyone else picking this repository up cold.

### Where things are

There is no Gradle; everything is in `src/app/emberpick/launcher/`. Each class starts with a
comment explaining why it exists. Read it before changing the class.

| Area | Classes |
|---|---|
| Home screen | `MainActivity`, `HomeGrid` (the UI, shared by the activity and the overlay), `AppModel` (tiles, artwork, order), `Backgrounds` (presets, the landscapes and the photo), `BackgroundProvider` (receives the photo over adb), `UsageTracker`, `HdmiActivity`, `BootReceiver` |
| Layouts and look | `Glow` (the light under what is focused, and the look over other apps), `Look` and `LookPanel` (the four layouts), `Hero` (Cinema's large suggestion), `Reflex` (the Reflection background), `Theme`, `ProfilesPanel`, `BluetoothPanel` |
| Discover | `DiscoverPanel`, `ExplorePanel` and `TitlePage` (pages), `Taste` (ratings and lists), `ForYou` and `Recs` (ranking and picks), `Cinemeta`, `Tmdb` and `Where` (catalogue and where to watch) |
| Home button | `HomeRedirectService` (accessibility service and overlay; its timings are deliberate), `HomeKeyWatcher` (Home presses, from the system log) |
| Sound | `SoundCard` (the Bluetooth notice and the output list, over any app), `VolumeLight`, `BluetoothAudio` (connects and disconnects; also used by `BluetoothPanel`) |
| Pages | `Panel` (the settings page: a sheet over the home screen, or a full page with an explanation pane), `OnboardingPanel` (first-run setup), `SetupPanel`, `SettingsPanel`, `HealthPanel` (TV Health), `DebloatPanel`, `CommandsPanel`, `UpdatePanel`, `PhotoPanel` (choose a photo on the TV) |
| ADB | `AdbBridge` (one worker thread, link state, command batches), `AdbConnection` (the client), `AdbCrypto` (the key), `TunnelVpnService` and `VpnSetupActivity` (the on-device tunnel) |
| Closing apps | `AppCloser` (when to close, which apps, and the shell command that checks and closes) |
| Continue watching | `Watching` (what each profile is in the middle of, and the opinion asked at the end), `SessionAccess` (the media sessions of the video apps) |
| Debloat list | `Debloat` (the package catalogue, the never-touch lists, live locks) |
| Updates | `UpdateChecker` (the GitHub repo is `UpdateChecker.REPO`), `UpdateInstaller`, `UpdateFileProvider` |
| Preferences | `Prefs` |

### Building and signing your own copy

`./build.sh` needs a JDK (11 or newer), Android build-tools 36.1.0 and platform android-34.
It has been run on Linux and on Windows (Git Bash); it picks the right tool names for macOS
too, but that is untested. `minSdk` is 22 and `targetSdk` is 28. Do not raise
`targetSdk`: newer levels tighten the background-start rules the Home button relies on.

The release signing key is not in the repository. To build your own, make a key once:

```sh
mkdir -p ~/.emberpick-keys
keytool -genkeypair -keystore ~/.emberpick-keys/emberpick-release.keystore \
  -alias emberpick -keyalg RSA -keysize 2048 -validity 10000
export EMBERPICK_KEYPASS='<the password you chose>'
./build.sh
```

A build signed with your own key cannot install over an official one (or the other way
round), so uninstall first. Uninstalling loses Emberpick's record of what it switched off,
so run **Undo everything this app switched off** in Debloat before you do.

### Debugging on a TV

Test on real Fire TV hardware. The behaviour this app works around (Amazon's pinned home
screen, the delay on app starts after Home, protected packages, the missing Accessibility
entry) does not exist on an emulator or stock Android.

```sh
adb connect <tv-ip>:5555
adb logcat -s Emberpick                                        # every log line uses this tag
adb shell settings get secure enabled_accessibility_services   # is the Home button switched on?
adb shell dumpsys accessibility                                # ...and running? look for label=Emberpick
adb shell dumpsys activity activities | grep mResumedActivity  # what is on screen
adb shell pm list packages -d                                  # what is switched off
adb exec-out screencap -p > screen.png
```

Log lines worth knowing: `HomeRedirectService connected` (the service started),
`Home pressed` then `overlay shown in … ms` (one Home press, caught by `HomeKeyWatcher`),
`dispatchLag=…` (Amazon's launcher reached the front), `handing off to activity`,
`foreground is now …, removing overlay`, `tunnel up`, `adb connected`, `adb idle, closing`,
`package change […], grid unchanged` or `…, reloading model once` (package and HDMI input
events, gathered for 1.5 seconds; inputs are listed as `input:…`), `opening Settings (key … from device …, source …)` (device -1 is an
injected key rather than the remote, and `(HDMI-CEC)` marks one sent over HDMI),
`update check: …` (the result of each check for a new release).

Things that look like bugs but are Fire OS:

- Fire OS's Accessibility menu does not list third-party services. The service has to be
  switched on over ADB.
- The system's Home broadcast is restricted to Amazon-signed apps, and the accessibility
  event for Amazon's launcher arrives as its screen is drawn (and not at all if it is
  already in front). The earliest trace an app can read is the
  `START ... cat=[android.intent.category.HOME] ... from uid 1000` line in the system log
  (tagged ActivityManager on Fire OS 7 and ActivityTaskManager on Fire OS 8, where some
  TVs log it `from uid 0`), which is what `HomeKeyWatcher` looks for. `READ_LOGS` takes effect only in a process
  started after the grant, which is why the watcher runs in its own process (`:homekey`).
- Some Amazon apps, such as Luna, handle Home themselves (`CustomHomeButtonHandler:
  Bypassing HOME key` in the log) and then start the home screen under their own uid, so a
  HOME start from the app in front counts as a press too. That hook needs an Amazon-only
  permission, so Emberpick cannot use it for its own screens.
- Amazon's Settings opens by starting the home screen under its own uid
  (`com.amazon.tv.settings.v2`), then its settings page. That HOME start is not a press, and
  for a few seconds after it Amazon's home windows do not bring Emberpick back.
- Fire OS refuses an ADB connection that starts on the TV itself; that is why the tunnel
  exists. The connection over Wi-Fi from a computer also drops often, so reconnect before
  each command when scripting.
- `pm disable-user` on some Amazon packages fails with "Cannot disable a protected
  package". Batches carry on past it, and TV Health counts those as protected.
- In the system VPN and USB-debugging prompts, no button has focus at first. Press Down to
  reach OK.
- `uiautomator dump` cannot read Emberpick's windows. Use screenshots.

Emberpick pauses the Home redirect while the user is on a setup screen (settings, VPN
prompt, key prompt), and lifts the pause when they come back. If Home "does nothing" during
testing, check whether a pause is active before suspecting the service.

### Rules for changes

- **Debloat list:** add a package only after switching it off, restarting the TV and
  switching it back on, on a real device, with nothing broken. Say which device in the
  pull request. `SAFE` entries are included in the one-press switch-off; anything with a
  visible side effect is `CAUTION`. Never add anything on the never-touch lists.
- Everything the app changes must be reversible from the app.
- Keep the accessibility service as narrow as it is (`canRetrieveWindowContent="false"`,
  no package filter, key filtering only while the user has *Hold MENU* on, and then only for
  the keys listed there). [SECURITY.md](SECURITY.md) promises this.
- **Release notes** appear as raw text in the app's Update available page, so write them
  as plain text: no Markdown links, code spans or headings. Bump `versionCode` and
  `versionName` in `AndroidManifest.xml`; the app compares the release tag (`v0.4.0`) with
  `versionName`.
- Describe only what you have tested. "Should work on X" belongs in a pull request
  description, not in the README.

### Tested Emberpick on a device not in the table?

Open a pull request that adds a row to **Device testing** above:

- the device's name;
- the model, from `adb shell getprop ro.product.model`;
- the Fire OS version, from `adb shell getprop ro.build.version.name`;
- what you checked: the launcher, the Home button, setup from the TV, TV Health, Debloat.

Only list what you actually tried. If Debloat shows rows as "not present", or the TV has
Amazon packages the list does not know about, attach the output of
`adb shell pm list packages -s` (system packages only, so it does not list the apps you
installed).


## Licence

GPL-3.0-or-later. See [LICENSE](LICENSE). This notice and the copyright lines in the source
files, including "Copyright (C) 2026 Homestead contributors", stay as they are; see
[NOTICE](NOTICE).

This app can change system settings and package states on your television. Keeping it
copyleft means anyone shipping a modified build has to publish what they changed, and you
can read exactly what it does before you let it near your TV. That matters more here than
it would for an ordinary app.

## Data sources and trademarks

Catalogue by [Cinemeta](https://v3-cinemeta.strem.io) (Stremio), pictures by Metahub, and
where to watch by [JustWatch](https://www.justwatch.com) (unofficial API, no affiliation).
This product uses the TMDB API but is not endorsed or certified by TMDB.
Amazon, Fire TV and Fire OS are trademarks of Amazon.com, Inc. Emberpick is an independent
project and is not affiliated with, endorsed by or sponsored by Amazon, TMDB, JustWatch or
Stremio.

## Also in the Ember family

[**Embercine**](https://github.com/vinimvarjao/Embercine) is a media app for Android TV and Fire
TV with Emberpick's warm, dark look: an unofficial fork of
[NuvioTV](https://github.com/NuvioMedia/NuvioTV), GPL-3.0, with no content included. It is a
separate app; Emberpick does not need it.

## Origin and credits

Emberpick began as a copy of [Homestead](https://github.com/Sarg338/Homestead) by Sarg338 and
its contributors, a Fire TV launcher licensed GPL-3.0-or-later, and keeps its launcher,
Home-button, Debloat and TV Health code. Thank you to them. What was added or changed here,
and when, is in [NOTICE](NOTICE) and in this repository's history, which includes the
original commits.

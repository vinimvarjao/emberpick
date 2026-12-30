# Security

This app replaces your television's home screen and can change system settings on it. That
warrants being explicit about what it has, what it does with it, and where the boundaries
are.

## What the app holds

| Capability | Why | Notes |
|---|---|---|
| Accessibility service | The only way to learn the Home button was pressed | `canRetrieveWindowContent="false"`, no package filter. It receives *which app came to the foreground*. It receives key presses only while **Hold MENU for sound outputs** is on, which it is not unless you switch it on; see *The accessibility service* below. |
| `INTERNET` | The on-device ADB client, update check and optional Bing wallpaper | Three uses, all listed under *What goes over the network* below. Nothing is uploaded and there are no analytics. |
| `WRITE_SECURE_SETTINGS` | Optional. TV Health applies animation-scale and ad-tracking settings | Declared but not held unless you grant it with `pm grant` (or the on-device tunnel grants it). Without it those pages are read-only and show the command instead. |
| `READ_LOGS` | Optional. Lets Emberpick cover Amazon's home screen before it appears, and makes Home work while Amazon's home screen is showing | Declared but not held unless you grant it with `pm grant` (setup does this over the tunnel). See *The system log* below. |
| `SYSTEM_ALERT_WINDOW` | Fallback only | The overlay normally uses `TYPE_ACCESSIBILITY_OVERLAY`, which needs no permission. Declared for devices that refuse that window type. |
| Notification access | Optional. **Recognise what plays in the apps** | Not held unless you switch that option on (Discover), which allows it over the ADB link. Android asks for it before an app may see other apps' media sessions, the only thing Emberpick uses it for. The access itself would also allow reading notifications; Emberpick has no code that does. See *What is being watched* below. |
| `BLUETOOTH`, `BLUETOOTH_ADMIN` | Bluetooth page, Bluetooth notice, sound output list | Lists paired devices, and connects or disconnects a speaker or headphones only when you press OK. While Emberpick runs it is also told by Android when a Bluetooth audio device connects or disconnects, to show the notice (which can be turned off) and the volume light. Nothing is recorded or sent anywhere. |
| `PACKAGE_USAGE_STATS` | Optional, unused in practice | Ordering is tracked internally; this is only read if the appop happens to be granted, to pick up launches predating install. |
| `RECEIVE_BOOT_COMPLETED` | Open the launcher at boot | |
| `READ_/WRITE_EXTERNAL_STORAGE` | Optional. Settings backup | Declared but not held unless you grant it with `pm grant`. Writes `/sdcard/Emberpick/settings-backup.json` with the preferences only (never the ADB key, nor **Hold MENU for sound outputs**, which is only turned on by hand), and reads it back on a fresh install. The preferences include the ratings and lists of the Discover profiles; the file is readable by any app that holds storage access. |
| `REQUEST_INSTALL_PACKAGES` | Update fallback only | Lets the app hand a downloaded update to the system installer when the tunnel is not set up. The system installer still shows its own confirmation. |

## What goes over the network

The app has these network behaviours, and no others:

- **Update check.** At most once a day, when the home screen opens or comes back, and
  whenever you press *Check for updates* in Settings, one unauthenticated HTTPS GET to
  `https://api.github.com/repos/vinimvarjao/emberpick/releases/latest`. It carries no token, no
  device identifier and nothing about your TV beyond what any HTTPS request carries. The
  APK itself is downloaded only when you choose *Install now*, into the app's private storage;
  the download stops if it grows past the size the release declared, and the file is refused
  unless it is signed by the same certificate as the installed app.
- **The ADB client.** Connects only to this television's own `adbd`, directly or through
  a local tunnel on the TV. It never leaves the device. The tunnel is a VPN that routes only
  its own private subnet. Updates and re-apply after reboot do not start it while another
  VPN is running, so they never interrupt one you use.
- **Optional Bing wallpaper.** Only after you choose *Bing image of the day* in Background,
  Emberpick makes unauthenticated HTTPS requests to `www.bing.com` when the home screen
  opens: one for the day's entry and, when that names an image it does not have yet, one for
  the image. The request for the entry names a region, such as `en-US`: the TV's language
  and country, or the region you pick under *Bing region*. It then waits until Bing's next
  image is due, about once a day. A failure can retry after an hour, or at once when you
  select the row again or change the region. It accepts HTTPS responses from Bing only,
  limits the metadata to 256 KB and the image to 16 MB, verifies that it is a usable image,
  then replaces a separate app-private cache. A failed response keeps the previous cache.
  Apart from that region code, no photo, identifier or other TV information is uploaded.

- **Film and series information (Discover, Explore and picks).** Only the
  Discover, Explore and home-screen picks features talk to these services, and the home screen's
  own requests can be turned off under *Discover > Picks on the home screen*:
  - `v3-cinemeta.strem.io` and `images.metahub.space`: search text, an IMDb id or a genre name
    (the genres asked for are, indirectly, the ones a profile likes most), and picture downloads.
  - `apis.justwatch.com` (unofficial) and `api.themoviedb.org` (only with a key you save in
    `/sdcard/Emberpick/tmdb-key.txt`): a title's name and IMDb id, to learn where it is shown and
    its Portuguese text. For the picks, `api.themoviedb.org` is also asked for the titles similar
    to those a profile rated: it sees which titles are asked about, not the ratings. Nothing about the TV or the person is sent beyond what any HTTPS request
    carries (the address and the client name "Emberpick").
  Which picks had the focus, and on how many days, is kept on the TV for three weeks, outside the settings backup.
  Your ratings, lists and searches stay on the TV, except that they are part of the settings
  backup below.

  With **Recognise what plays in the apps** on, the name an app gives for what it is playing is
  searched for in Cinemeta and, if needed, JustWatch, so those services see that name.

There is no telemetry, no crash reporting and no analytics of any kind.

`android:allowBackup="false"` — so `adb backup` cannot lift the app's private data, which
includes the ADB key described below.

## What is being watched

The *Continue watching* row keeps, per profile and on the TV only, the titles in progress: name,
app, minutes watched and when. It is not part of the settings backup. Switching the row off in
Discover stops the recording. A title gets in when it was opened from Emberpick and its app then
stayed in front, with sound playing, for a few minutes.

**Recognise what plays in the apps** is off by default. With it on, once a minute while one of the
supported video apps is in front, Emberpick reads the media session of that app: the names, video
id, position, length and play state it published. Window contents and notifications are never read.
Switching it off (or switching the row off) gives the notification access back over the ADB link;
if the link is not available then, turn it off in the TV's settings.

## The accessibility service

Accessibility is the standard escape hatch for a third-party launcher on Fire OS, and it is
also the standard way malware gets a foothold on Android, so: this service subscribes only
to `typeWindowStateChanged` and declares `canRetrieveWindowContent="false"`. It cannot read
the contents of any window.

**Key presses.** The service declares `canRequestFilterKeyEvents`, which lets it *ask* for key
presses. It asks only while **Hold MENU for sound outputs** (Settings → Sound and Bluetooth)
is on. That option is off by default. While it is on:

- Android passes every key press on the device through Emberpick before the app in front gets
  it. That includes keys from a keyboard paired with the TV, so what is typed on one passes
  through too.
- Emberpick acts on MENU (to notice that it is held) and, only while the card about a dropped
  Bluetooth device is on screen, on OK and Back. Any other key only ends a hold in progress.
  Everything else goes on to the app.
- No key is stored, logged or sent anywhere. The code is `SoundCard.onKey`.

Switching the option off withdraws the request at once, and no key reaches the app that way
again. The volume light and the Bluetooth notice do not need it.

## The system log

The earliest sign of a Home press an app can see is one line in the system log, written as
the system starts Amazon's home screen and before that screen draws. A press made while
Amazon's home screen is already in front leaves no other trace at all. So with `READ_LOGS`
granted, a small background process (`:homekey`) reads the log to catch it.

Be clear about what that permission is: `READ_LOGS` lets an app read the TV's whole system
log, which can include details from other apps. Emberpick asks `logcat` for only the
`ActivityManager` lines in the `system` buffer, acts only on a HOME intent started by the
system itself or by the app in front (some Amazon apps, such as Luna, pass Home on that
way), and does not keep, store or send any of it. Any app can write a line that looks like
one of these, so the text alone is not trusted: the system stamps every log entry with the
identity of the process that wrote it, and only entries written by the system's own process
count. Nothing is read when the permission is not granted. To take it away:

    adb shell pm revoke app.emberpick.launcher android.permission.READ_LOGS

After the TV next restarts, Amazon's home screen shows for a moment on each Home press
again and Home does nothing on Amazon's home screen; everything else keeps working.

## The ADB key

The app can generate an RSA-2048 key and offer it to the television's own `adbd`, so that
setup and the tuning steps do not need a computer. If you enable that:

- The key is generated **on the device** and never leaves it.
- It is stored in app-private storage, and `allowBackup` is off.
- **The television**, not this app, shows the approval dialog. The app displays the same
  fingerprint beforehand so you can compare them.
- It is off by default and only ever starts from an explicit action in Setup.
- Setup has a **Forget our key** action. Revoke the TV's copy separately under
  Settings → My Fire TV → Developer options → Revoke ADB authorisations.

Understand the trade: an authorised ADB key is `shell`-level access to your TV. If this app
were compromised, so is that. It also requires ADB debugging to stay switched on, which
means anything on your local network can attempt to connect to the TV. Leave it off unless
you want it.

## Package changes

The only lasting package changes the app makes are `pm disable-user --user 0` and `pm enable`.
It does not call `pm uninstall` anywhere, and it does not clear app data. Every change is reversible, and
Setup records which packages *this app* disabled so "undo everything" restores exactly
those and nothing else.

A hard protection list refuses to touch anything the system is currently relying on. That
list is computed at runtime, not guessed from package names: the active input methods, the
TV input services that drive HDMI, the registered home screens, active device admins and
the enabled accessibility services are all queried from the platform and excluded, on top
of a fixed list of core components. `com.amazon.ceviche` is permanently excluded because
disabling it crash-loops Amazon's launcher.

### Closing apps

*Close apps when you leave* (Settings, off by default) also runs `am force-stop`, which ends an
app until it is opened again and keeps its data. It runs through the on-device tunnel, about
two minutes after you return to the home screen and only while the home screen is in front, on
the TV apps you opened since. It never closes Emberpick, home screens, Amazon or system apps
(except Prime Video, Netflix and YouTube, which some TVs ship that way), games, or any app that
offers a VPN, a keyboard or an accessibility service. Nothing is closed unless the home screen still has focus, and an app
running a foreground service (how Android apps usually play or download in the background) is
left alone; a download done without one is not detected. If the TV no longer accepts the ADB key it gives up without
raising the approval dialog, and it does not start while another VPN is running. To know what
was opened it uses the window events described above; the list is kept in memory only.

## The background photo endpoint

`BackgroundProvider` (authority `app.emberpick.launcher.background`) is the one component
other processes can reach besides the launcher activity, the accessibility service and the
boot receiver. It exists so `adb shell content write` can hand Emberpick a background photo
on Fire OS 8, where adb may not write into the app's folder. It is exported because the
shell runs as its own user, and it limits itself instead:

- Every call is refused unless it comes from adb's shell user (uid 2000) or root. Any app,
  including Emberpick's own uid, gets a `SecurityException`; this was checked on the test
  TV.
- It is write-only. Opening it for reading, querying it, or asking for any path other than
  `/photo` fails, so nothing can be read back through it.
- A transfer goes to a temporary file and replaces the photo only if it arrives within
  25 MB and decodes as an image; anything else is discarded.
- The photo is kept in the app's private storage, which only Emberpick can read. Up to 1.7.1
  a photo was also read from the app's folder on shared storage, which any app holding the
  storage permission can write to; that folder is no longer read. A photo already in it is
  copied into private storage once, the first time 1.7.2 starts.

**Choose a photo on this TV** uses the same endpoint from inside the app. Emberpick holds no
storage permission, so it runs two commands through its on-device tunnel: `ls` of
`/sdcard/Download`, and `content write` of the chosen file into the endpoint. A file name is
used only if it consists of letters, numbers, spaces, dots, dashes, underscores, brackets and
`+` and ends in `.jpg`, `.jpeg` or `.png`, and it is single-quoted in the command; any other name
is left out, so a file name cannot add to the command. Like every tunnel use, the tunnel
is up only while this runs and for the short idle period after.

## Signing

Releases are signed with a key held outside this repository. The signing certificate's
SHA-256 fingerprint is:

    46358e1444df2ef5d691d4539777b6c87d51f54e4cb72289a79fc9652fa1d815

This is the key since 0.2.0. Versions 0.1.0 and 0.1.1 were signed with an earlier one, which was
lost, so they have to be uninstalled before a newer version is installed.

Before the first install, check a downloaded APK with `apksigner verify --print-certs
emberpick.apk` (apksigner ships with the Android build-tools) and compare the "Signer #1
certificate SHA-256 digest" line with the value above. After that first install, Android
itself refuses any update signed with a different key, and the in-app updater checks the
same thing before it hands a download to the installer, so a release signed with any other
key cannot be delivered through it.

## Reporting

Open an issue. If it is something that should not be public, say so in the issue without
the details and a private channel can be arranged.

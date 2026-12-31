<img src="docs/images/logo.svg" width="112" alt="Seer logo: a crystal ball with a play button">

# Seer for Android

Browse movies and TV shows, request what you want to watch, and approve requests from your phone.

Seer is an Android app for people who use [Seerr](https://github.com/seerr-team/seerr) or [Ombi](https://github.com/Ombi-app/Ombi), the self-hosted servers that handle media requests for Plex and other media servers. The app talks directly to your own server and finds out by itself which of the two it is.

| Browse | Request | Approve |
| :---: | :---: | :---: |
| <img src="docs/images/browse.jpg" width="240" alt="A grid of popular movies with their status"> | <img src="docs/images/request.jpg" width="240" alt="Details of a movie with a Request Movie button"> | <img src="docs/images/approve.jpg" width="240" alt="Pending requests with Approve and Decline buttons"> |

## What it does

- **Browse and search** trending, popular, and upcoming movies and TV shows, filter by genre, and jump back into recent searches.
- **Explore title details** with trailers, IMDb/TMDB links, recommendations, cast filmographies, and issue reporting (Seerr).
- **Request in two taps.** Open a title and tap Request, or long-press its poster. For shows, pick the seasons you want; users with advanced permission in Seerr can choose the Radarr/Sonarr server, profile, and root folder.
- **See the real status.** Titles you already have, or that are already requested, are marked so nobody asks twice.
- **Fit more on the screen.** Tap the grid button in Movies or TV and drag the slider to choose between four card sizes.
- **Approve, decline, or cancel** with a button or a swipe (with optional decline reason on Ombi) and 5 seconds to undo. Requests paginate with a **Declined** filter.
- **Stay connected anywhere** with automatic local-to-remote fallback URLs, multiple saved server profiles, and Android Keystore encryption for credentials at rest.
- **Get alerts** about new requests, and when your own request is approved, declined or available.
- **Quick access everywhere** with a Jetpack Glance home screen widget, launcher shortcuts (**Search media**, **Requests**), adaptive tablet/foldable navigation rail & two-pane Requests layout, and Android TV launcher support.

What you can do follows your permissions on the server. People who can't approve requests only see their own.

## What you need

- A phone or tablet with Android 11 or newer
- A Seerr or Ombi 4 server that your phone can reach, at home or over the internet

## Install

1. Open the [latest release](https://github.com/tibrusjer/Seer/releases/latest) on your phone and download the file that ends in `.apk`.
2. Open the file. The first time, Android asks if your browser may install apps. Allow it, then tap **Install**.

Seer isn't in the Play Store, so it looks here for new versions when it starts. When there is one, tap **Update**. You stay signed in. You can also check yourself in the **Settings** tab.

## Sign in

1. Tap **Sign in with Plex**. The app shows a 4-character code.
2. Tap **Open in browser** and approve it. You can also open [plex.tv/link](https://plex.tv/link) on any other phone or computer and type the code there.
3. That's it. The app finds a Seerr or Ombi server that runs on the same machine as your Plex server. If yours runs somewhere else, the app asks for its address, such as `http://192.168.1.100:5055`.

Your Plex account has to be a user on the server. In Ombi, an admin can import Plex users.

Don't use Plex? Tap **Other ways to sign in**:

- **API key** works for both servers. The key is under **Settings › General** in Seerr and **Settings › Configuration › General** in Ombi.
- **Ombi account** signs you in with your username and password from Ombi.

## Seerr or Ombi?

The app works the same with both, with a few differences that come from the servers:

| | Seerr | Ombi |
| --- | --- | --- |
| Alerts | Right away, or every 15 minutes | Every 15 minutes or more |
| Shows in 4K | Yes, if turned on | No, only movies |
| Declined titles | Can be requested again | Can't be requested again |

Music requests in Ombi aren't supported.

## Get alerts right away

Without setup, the app checks for news in the background, which can take 15 minutes or more. For instant alerts from Seerr, an admin does this once:

1. Open Seerr in a browser.
2. Go to **Settings › Notifications › Web Push**.
3. Turn it on and save.

Instant alerts need Google Play services on the phone. The **Settings** tab in the app shows whether they are on.

## If something doesn't work

| Problem | Try this |
| --- | --- |
| "Can't reach Seerr" or "Can't reach Ombi" | Check that the phone is on the same network as the server, or that the server can be reached from the internet. |
| The server isn't found after signing in | Enter its address yourself, including the port. Seerr normally uses `5055`, Ombi `3579` or `5000`. |
| The Plex code has expired | Codes last 15 minutes. Tap **Try again** for a new one. |
| No alerts | Allow notifications for the app in Android's settings. |
| No Approve button | Your account needs permission to manage requests in Seerr, or the Admin or Power User role in Ombi. |

## Privacy

Your sign-in is stored on your phone and left out of Google backups. Your Ombi password isn't stored. The app connects to your server, to Plex when you sign in, to TMDB for images, and to GitHub to look for new versions. Instant alerts are encrypted and delivered through Google's push service. There are no ads and no analytics.

## For developers

The app is written in Kotlin with Jetpack Compose, Material 3 and Navigation 3.

```
./gradlew :app:assembleDebug        # build
./gradlew :app:testDebugUnitTest    # unit tests
```

On Windows, use `gradlew.bat` instead of `./gradlew`.

The debug build is called Seer Debug and installs beside the released app. It doesn't look for updates.

To publish a version, raise `versionCode` and `versionName` in `app/build.gradle.kts`, run `:app:assembleRelease`, and attach the APK to a GitHub release with a tag like `v1.3`. The app shows the release text up to a line with `---`. Releases are signed with a key in `~/.android/seer-release`. Without it, the APK comes out unsigned.

---

This is an independent project. It is not made or endorsed by Seerr, Ombi, Plex or TMDB.

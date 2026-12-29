# Lark

A Material 3 Expressive Android app for reading Twitter through
[nitter](https://github.com/ricardo-duarte-av/nitter). No Twitter account needed:
follows, saved lists and bookmarks stay on the device.

- Opens `x.com`, `twitter.com` and `t.co` links, and shares from other apps
- Works with instances behind HTTP basic authentication
- Home feed, search, profiles, threads, articles, lists, communities, broadcasts
  and spaces

> [!IMPORTANT]
> A standard nitter instance will **not** work with Lark. Lark reads everything
> through a JSON API for apps, which regular nitter doesn't have: the instance has
> to run [this version of nitter](https://github.com/ricardo-duarte-av/nitter).
> Lark tests an address before saving it, and says so when the API is missing.

## Screenshots

| Home | Tweet | Profile |
| --- | --- | --- |
| ![Home](https://raw.githubusercontent.com/ricardo-duarte-av/lark/screenshots/phone/1-home.png) | ![Tweet](https://raw.githubusercontent.com/ricardo-duarte-av/lark/screenshots/phone-dark/2-tweet.png) | ![Profile](https://raw.githubusercontent.com/ricardo-duarte-av/lark/screenshots/phone/3-profile.png) |

More, including tablets, are on the
[screenshots branch](https://github.com/ricardo-duarte-av/lark/tree/screenshots). They are taken by
`.github/workflows/screenshots.yml` on every push to `main`.

## Opening links

Android only lets apps handle links of websites they own without asking, so this
has to be allowed once: Settings → Open Twitter links in Lark → Add link.

## Development

CI does all the work, see `.github/workflows/ci.yml`:

| Push | Result |
| --- | --- |
| Any branch | Detekt, lint, tests, and a signed prerelease |
| Tag `v1.2.3` | The same as a full release, plus the Play Store's internal testing track |

Screenshots come from Robolectric tests against a fake instance, in
`app/src/test/kotlin/pt/aguiarvieira/lark/Screenshots.kt`. They only run with
`-Pscreenshots`, which leaves the pictures in `app/build/screenshots`:

```sh
./gradlew :app:testDebugUnitTest -Pscreenshots
```

Play Store uploads need the `PLAY_SERVICE_ACCOUNT_JSON` secret, and are skipped
without it. The first bundle has to be uploaded by hand. While the app is still a
draft in the Play Console, set the repository variable `PLAY_RELEASE_STATUS` to
`draft`.

`./gradlew detekt -Pdetekt.autoCorrect` fixes most formatting problems.

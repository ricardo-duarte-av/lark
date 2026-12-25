# Lark

A Material 3 Expressive Android app for reading Twitter through
[nitter](https://github.com/ricardo-duarte-av/nitter). No Twitter account needed:
follows, saved lists and bookmarks stay on the device.

- Opens `x.com`, `twitter.com` and `t.co` links, and shares from other apps
- Works with any nitter that has the JSON API, including those behind HTTP
  basic authentication
- Home feed, search, profiles, threads, articles, lists, communities, broadcasts
  and spaces

## Opening links

Android only lets apps handle links of websites they own without asking, so this
has to be allowed once: Settings → Open Twitter links in Lark → Add link.

## Development

CI does all the work, see `.github/workflows/ci.yml`:

| Push | Result |
| --- | --- |
| Any branch | Detekt, lint, tests, and a signed prerelease |
| Tag `v1.2.3` | The same as a full release, plus the Play Store's internal testing track |

Play Store uploads need the `PLAY_SERVICE_ACCOUNT_JSON` secret, and are skipped
without it. The first bundle has to be uploaded by hand. While the app is still a
draft in the Play Console, set the repository variable `PLAY_RELEASE_STATUS` to
`draft`.

`./gradlew detekt -Pdetekt.autoCorrect` fixes most formatting problems.

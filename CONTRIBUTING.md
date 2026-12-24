# Contributing

*Po polsku w skrócie: tytuł PR musi być w formacie Conventional Commits (`feat:`, `fix:`...); przed PR uruchom lokalnie komendę z CI.*

## PR title = commit message

PRs are squash-merged, so the **PR title becomes the commit** on `main`. The `PR title` check fails if the title is not a [Conventional Commit](https://www.conventionalcommits.org/):

`feat:`, `fix:`, `perf:`, `docs:`, `ci:`, `chore:`, `refactor:`, `test:` - for example `fix: count partial refuels in the current tank`. Add `!` (`feat!: ...`) or a `BREAKING CHANGE:` footer for a breaking change.

## Checks before a PR

Same as CI ([`ci.yml`](.github/workflows/ci.yml)), JDK 21:

```bash
./gradlew testGithubDebugUnitTest testPlayDebugUnitTest --tests '*PlayVariantTest' lintGithubDebug lintPlayDebug assembleDebug
```

The tests also render the screens to `app/build/screens/`, so UI changes can be looked at without a phone.

Describe what changes for the user in [CHANGELOG.md](CHANGELOG.md), in Polish, like the app. The section of the newest version becomes the release description and the list of changes shown in the app.

Never commit keystores, `local.properties` or other secrets.

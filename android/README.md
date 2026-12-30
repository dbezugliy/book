# Book Club for Android

The website as an app. Every build copies `index.html` and `Boldstrom.otf` from the top of the repository, so a change to the site is also a change to the app. Books come live from the same database, so edits show up in both right away. The last book seen stays readable without a connection.

## Releasing an update

One-time setup:

1. Run `setup-signing.ps1` and back up the folder it creates. Losing that key means uninstalling the app to update it.
2. On GitHub: Settings, Secrets and variables, Actions. Add `KEYSTORE_BASE64` and `KEYSTORE_PASSWORD` from the matching .txt files.
3. On the phone: in Obtainium, tap Add App and paste the repository URL.

Every update after that: commit, push, then push a version tag.

    git tag v1.0.1
    git push origin v1.0.1

GitHub Actions builds, signs and publishes the APK, and Obtainium offers it as an update. Pushing without a tag updates only the website.

## Development

    ./gradlew assembleDebug    # "Book Club (test)", installs next to the release

The test build uses the real database: anything edited in it changes the live book.

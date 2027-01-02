# Sudoku

Sudoku is a clean, offline, ad-free Android Sudoku app. It supports Classic, Killer, and Greater Than puzzle modes across seven difficulty levels.

The app includes step-by-step hints, interactive solving lessons, 10 paired light and dark themes, multiple saved games, and local progress storage with Room and DataStore.

## Screenshots

| Home | Game | Learn | Statistics | Settings |
| :---: | :---: | :---: | :---: | :---: |
| ![Home](fastlane/metadata/android/en-US/images/phoneScreenshots/1.png) | ![Game](fastlane/metadata/android/en-US/images/phoneScreenshots/2.png) | ![Learn](fastlane/metadata/android/en-US/images/phoneScreenshots/3.png) | ![Statistics](fastlane/metadata/android/en-US/images/phoneScreenshots/4.png) | ![Settings](fastlane/metadata/android/en-US/images/phoneScreenshots/5.png) |

## Latest Release (`v2.6.0`)

- **Completed-Digit Wave Animation**: Placing the 9th copy of a digit triggers a staggered wave pulse across all 9 matching board cells and the keypad key.
- **Logical Hint Explanations**: Revealed hints now cite exact blocking peers for Naked/Hidden Singles and trace **Forcing Chain** contradiction proofs instead of vague solver fallbacks.
- **History Management & Auto-Prune**: Added an auto-prune setting in **Settings → History & Storage** (with a warning for high or unlimited limits) that keeps aggregate stats and best games intact.
- **Scrollable History Sub-Window & Pagination**: Expanded difficulty cards now scroll in a compact sub-window paginated at 20 rows per page (`Show more`).
- **Swipe-to-Delete & Clear Controls**: Added single-row swipe-to-delete plus **Clear** buttons for each difficulty, each mode, and all history with irreversible confirmation dialogs.
- **Larger `Notes + Pin` Bar**: Increased the `Notes + Pin` bar to `28.dp` in both portrait and landscape layouts for easier tapping.
- **Statistics Table Color Fix**: Unified the text color across all columns in the highlighted best-time row.
- **Cell Hold for All Notes**: Hold any empty cell when Pin mode is off to open the notes pop-up, with updated mode tips.
- **Expanded Statistics Table**: Added `Date`, `Time`, `Hints`, and `Errors` columns with aligned numbers and highlighted best times.
- **Request a Feature**: Added a **Request a Feature** option in **Settings → About** that opens a pre-filled GitHub Issue in your browser.
- **Reordered Toolbar & `Notes + Pin` Bar**: Placed **Erase** on the left (top in landscape), swapped **Pin** and **Auto**, and added a spanning `Notes + Pin` bar to toggle both modes together.
- **Exclusive Candidate Indicator**: Optional top-right keypad badge (off by default in **Settings**) shows how many 3×3 boxes still need user-placed notes for each digit.
- **Pin + Notes Hold Action**: Hold a cell when Pin and Notes modes are active to place the pinned digit directly.
- **Separate Auto Notes & Persistent Undo/Redo**: Auto-placed notes toggle independently of user notes, removed auto-notes stay removed, and full undo/redo history persists across auto-pauses and multiple started games.
- **Responsive Landscape Layout**: Height-fitted board, 3×3 keypad, and vertical right-side toolbar.
- **Themes, Learn & Stats**: Paired light/dark theme grid (`Ink Dusk`, `Sage Dark`, `Desert Dusk`, `Midnight`, `Rosewood Dusk`), interactive Quick Check drills, and expandable per-game history in Statistics.

## Download and Install

You can download the signed APK from [GitHub Releases](https://github.com/st93kl/Sudoku/releases) or install via **Komi Store**.

1. Open the [Releases](https://github.com/st93kl/Sudoku/releases) page on your Android device.
2. Download `app-release.apk` from the latest release.
3. Open the downloaded file to install the app.

## Build and Release

- See [CONTRIBUTING.md](CONTRIBUTING.md) for SDK requirements, debug builds, and release signing instructions.
- See [RELEASING.md](RELEASING.md) for the GitHub release workflow and tag checklist.

## License

This project uses the GNU General Public License v3.0 or later (`GPL-3.0-or-later`). See [LICENSE](LICENSE) for the full text.

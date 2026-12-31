# Changelog

All notable changes to this project are documented here.

## [Unreleased]

### Fixed

- README: the Python test count is the 84 the runner prints.

## [0.0.9] - The watch shows what happened with an order

### Added

- **The watch shows what happened with an order:** after a confirmation the phone answers done or not done, and both watch apps show it, in the eight languages. After a failure the button comes back. It needs a phone app that sends the answer.

### Changed

- The test counts and figures of the README match what runs now.

## [0.0.8] - Confirming from far away and stricter version checks

### Fixed

- **Confirming with the phone far away no longer freezes the screen** of the Wear OS watch.
- **Listening to only one phone** is remembered after the app is closed.
- **The contract check counts the length of a text as the watches do,** so an emoji counts twice.
- **The version code check fails when the published version cannot be read,** instead of passing.
- **Building:** the Gradle download is checked against its hash, signing files are ignored by Git, a pull request now builds the Wear OS app and tests the Swift core, and the Apple Watch build number is written once.
- **The watch no longer says "Confirmed" when it only sent the answer:** it says it was sent to the phone, because the phone may still refuse it (locked, server down or alert expired).
- **What has been proven on real hardware:** the manifest says bench evidence: the Wear OS app has been tried on a real watch; the Apple Watch app has not.

## [0.0.7] - Gap tests of the watch core, the author header on every code file and the standard build-test launchers

### Added

- **Second round of gap tests of the watch core (11 new):** the Kotlin tests now also try who the session listens to (not bound, bound, another phone trying to free it, a sender with other letter case or empty), what the watch does with every kind of message accepted or not (including the solar view and the acknowledgement, which raise nothing), the exact prefix of the events of the battery service mode, a notification number that is never negative even for the smallest hash, the solar view of the session while off, expired and switched off, messages on other paths while on, a final or leading line break in a message or an offer, and the order of the keys of a message.
- **Tests of the exact limits of the watch core (44 new):** the Kotlin tests now try both sides of every limit of the messages (length of the raw text, of the id, of the title and of the text, the time to live, whole numbers that are not whole or not of `Int` range, flags that are not real booleans, case of the type and of the severity, missing fields), the edges of the inbox (limit of alerts with only critical ones, expired alerts not counting, an alert sent again, the switch said twice, the solar view and its time) and of the update from the phone (limits of the offer, the room judged to the byte, files of the size of the buffer, tiny pieces, one byte short or long, a flipped bit, a stream that never ends, a target that cannot be written, the certificate of the installer).
- The standard `build-test` launchers (`build-test.sh` and `build-test.bat`) are added, as in the other A.R.M.O.R. projects; they run the shared non-mutating workflow and leave the version, manifest and CHANGELOG unchanged.

### Changed

- **The workflows that fetch other repositories try a failed clone again:** up to three attempts with a short wait, so a network hiccup no longer turns the run red. The main workflow is generated again from the shared template.

- **The code files carry the header of authorship:** the name of the repository and the path of the file, the author with the mail and the licence, in the comment style of each language (comments only, no change of behaviour).

- The READMEs state the current number of tests (225: 96 in Python and 129 in Kotlin).
- The test counts in the eight README files are updated to the current ones (129 Kotlin tests, 210 in all).
- The name and e-mail of the author are now in the file headers and at the start of the README.
- The build now measures the coverage of the tests of the Kotlin core (JaCoCo): the totals are printed in the log of the build and a report per file is written to `build/reports/jacoco/test`. No floor is set yet.

- The generated README files (eight languages) are regenerated from the current sources, so the figures they state (test counts and the like) match the repository again.
- **A confirmation from the watch needs the phone unlocked:** while the phone is locked and the person asked for the unlock before an alarm is confirmed (on by default in the Android and iPhone apps), the phone takes no `alert_ack` and the alarm stays open to be confirmed on the phone. The contract does not change. The simulated phone has the rule (locked, with the switch on or off) with two new scenarios in Kotlin and their Python twins, and the notes of the protocol say so. This replaces the known limit noted before.
- **The warnings of the battery service mode can name the make of the battery:** the phones (Android and iPhone) now write the group as `node/group (Make)` inside the text of the alert when the server says the make; the watch shows the text as it is, so its contract and its code do not change. The notes of the protocol say so and a test keeps the limit of the text.

- **No workflow runs on a timer any more:** the scheduled triggers (and the notice sent to the central dashboard, where there was one) are removed, so GitHub Actions only works on the software of this repository when it changes or when a person starts it.

## [0.0.6] - Notices of the battery service mode on both watches and update from the phone

- **The release build of the Wear OS app passes its lint check again:** the app now names the fragment library (1.8.9) itself, so the permission request for notices in `MainActivity` no longer meets an older version brought in by the Data Layer library, which made `lintVitalRelease` stop the build.
- **The README tells what the Apple Watch app does with the events of the battery service mode:** the same events as on Wear OS, a local notification with no sound and one, two or three taps of the wrist, never an offer to confirm; not built yet. In the eight languages.
- **The Apple Watch app warns of every event of the battery service mode too (not built yet: waiting for a Mac):** a port of the Wear OS notification. The Swift core knows the events by the prefix `svc-` of their id and the strength by their severity (soft, stronger, strongest), a session hands the screen of the app the notification to raise or to take away, an event of the mode never offers to confirm (whatever the message says) and the app raises a local notification with no sound and one, two or three taps of the wrist. Tests of the core and a check that it agrees with the Kotlin core are added; none of it has been built or worn on a watch.
- **The README says what the watch now does with a notification:** the Wear OS app warns of the events of the battery service mode with a notification of its own and a soft, stronger or strongest vibration and no sound, and still raises nothing for any other alert; it was saying that the app has no notification or vibration of its own. In the eight languages. The test counts are the measured ones.
- **The watch warns of every event of the battery service mode (Wear OS):** a session opened, closed or cancelled, a question of the node waiting for an answer (a new serial to register, a serial, count or voltage that does not match, the cable), the time of a session over, a group that stops reading because of the maintenance, an order that was refused and a cut in the chain of a group. The phone sends each as an ordinary alert whose id starts with `svc-` (the contract does not change) and the watch raises a notification even with the screen closed: a soft vibration for every event, a stronger one for the questions and the time over, the strongest for a cut in the chain, each on its own notification channel (named in the eight languages) with no sound. An event of the mode never offers to confirm, whatever the message says, and nothing goes back to the phone: the watch only warns. Every other alert still raises nothing. The permission to notify is asked once on Wear OS 13 and later; without it the alerts stay on the screen. Tests cover the strengths, the notifications raised and taken away, the sender binding and the contract limits of the ids.

- **The watch app can be updated from the phone (Wear OS):** the phone offers the newer version it got from the machine of the house, the watch asks for the file only when it is newer and fits, checks its size, SHA-256, application identifier, version code and signing certificate itself, and shows a button; nothing is installed until it is pressed and the system asks too. Needs the phone app that sends it. New permission to request the installation of packages. Contract `docs/watch_update_contract.json`. Tested on a computer; never run on a watch. The Apple Watch app cannot be updated this way: the system does not allow it.

## [0.0.5] - Builds from any server that hosts the project

- The CI fetches the sibling repositories from the server and the owner it runs on, so it also works on a copy of the ecosystem hosted somewhere else.
- **A very short solar view:** when the phone sends it (only while the watch option is on), the watch shows where the house is fed from, the panel power, the energy of the day and the battery under the alerts. The phone writes the texts; the watch keeps them in memory for ten minutes at most and forgets them when the option goes off. New message `solar` of the contract; an older watch app ignores it. Display only. Tested in memory; never run on a watch.

## [0.0.4] - The watch says what it shows and keeps, a new application identifier and current shared tools

- **What the watch shows on its own is said as it is:** the app raises no notification, sound or vibration of its own and shows an alert on its screen only while it is open and reachable; a buzz on the wrist is the system copying the notification of the phone, and an alert not delivered live is not kept for later.
- **What the watch keeps is said as it is:** the Wear OS app keeps one thing, the choice to listen to one phone (`bindSender`), and no alert, session or key; the Apple Watch app keeps nothing.
- **Known limit:** a confirmation sent from a watch does not consult the option of the phone of confirming only with it unlocked.
- **Reinstall the app on the watch:** its application identifier is now the one of the phone app (`es.electrohobby3d.armor`), which Wear OS requires for the two to exchange messages. It does not update the former app: uninstall that one from the watch, install the new one and switch the watch option on again on the phone. Both must be signed with the same key. Not tried on a watch.
- **The shared tools read the output of processes as UTF-8:** `tools/status_lights.py`, `tools/sync_manifests.py` and `tools/universal_readme_check.py` are the current copies; on Windows a character outside the code page no longer breaks a check.
- **The shared project tool is the current one:** the copy follows the shared repository, which now knows the new solar panel node.
- **The copy of the shared validator is current:** `tools/armor_ci_validate.py` now also checks with `node --check` that the scripts served to a browser parse, in a repository that has them under `panel/` or `public/`.

## [0.0.3] - Single-phone binding, a self-declared confirmation target, an in-memory fault simulation and a Wear OS release build

- **The structure generator can write a figure read from the code:** `tools/make_structure.py` resolves `{{fact:NAME|LAST}}` in the descriptions of `docs/structure.json` where the documentation tools are next to the repository, and writes LAST (the figure it had when last written) everywhere else, so a repository still builds on its own.
- **The Security and Updates lights of the Project status table follow the evidence ceiling:** they cannot be above what the Hardware row may show for the evidence of the manifest, and Security is never green; the rows that were higher are now orange in the eight READMEs, and `tools/status_lights.py` is the new shared copy.
- **The file tree of the README is drawn from the structure source:** the text tree in the eight READMEs is generated from `docs/structure.json`, the file that also draws the picture, so the two cannot disagree; it lists what the Wear OS and Apple Watch folders hold.
- **The Architecture picture rounds its coordinates to two decimals:** the legend positions no longer carry floating-point noise such as 399.9999999999999, so `make_architecture.py --check` gives the same answer on every machine; the shared tool is the one of ARMOR-COMMON.
- **The shared tools of the manifest and the status lights gain an opt-in strict check of the evidence:** `sync_manifests.py` and `status_lights.py` take `--strict-evidence` (off by default; `ARMOR_STRICT_EVIDENCE=1` switches it on for `armor_ci_validate.py`).
- The watch contract lists a `bindSender` setting (off by default, Wear OS only); the Wear OS app now offers it as a button that keeps the phone that switched the alerts on as the only sender listened to, with its texts in eight languages. The Apple Watch has one paired iPhone and no sender to tell apart.
- **The watch can listen to one phone only:** `WatchSession.bindSender` (off by default, as always) keeps the node that switched the alerts on as the only sender whose alerts are taken until they are switched off, so another node of the Data Layer cannot raise or clear alerts; the service of the Data Layer now hands over the sender of each message.
- **The watch sends the confirmation to the phone app that declares itself, not to any connected device:** the watch app declares a capability and looks for the capability of the phone app among the reachable nodes, and falls back to the connected nodes only when no node declares it. The identifier of the app is not changed. The note on how a message reaches the other side is in the protocol document; it has not been run on a real watch.
- **The whole conversation between phone and watch runs in memory, with faults on purpose:** `Simulation.kt` adds a simulated link (out of range, a message lost on the way, a duplicate, a burst held up and let go in the wrong order), the sending side of the two phone apps (the switch, the alerts, the clear, and a confirmation acted on only for an alert it sent, once, before it expires and only while the option is on) and a simulated server that acknowledges an alarm once; `SimulatedPair` wires them on a clock the test moves and can restart the watch. 14 scenarios in Kotlin (`SimulatedPairTest`) and the same 14 in Python (`tests/test_watch_simulation.py`, `tools/watch_simulation.py`) with every message checked against the contract, and a test that keeps the two sets in step. The manifest says `evidence: simulator`; the Data Layer, WatchConnectivity, the pairing and the screens on a real watch stay to be tried (see `docs/PROTOCOL.md`).
- **The Wear OS app has a release build that is signed outside GitHub:** the release build type of `wear/` has no signing configuration and no list of dependencies in the APK, and the new manual workflow `apk-build.yml` compiles it twice from the commit the run starts from (Gradle, JDK 21, `-ParmorWear`), aligns it, compares the two builds byte by byte, refuses any signature or key, attests the files and uploads them as the artifact `apk-watch-<version>` (a dry run by default; with it off a draft release waits for the approval of the owner). The signed APK is named `ARMOR-WATCH-release.apk`; the way it is built, signed and named is written in `docs/PROTOCOL.md`, and three tests read the workflow and the build file as text (manual, unsigned, built twice, attested, actions pinned by commit, no secrets). Nothing has run on a watch.

## [0.0.2] - The Wear OS app, the Apple Watch app and the watch end of the conversation

- **The Apple Watch app is built inside the iPhone project:** ARMOR-IOS-CONTROL describes the app of `watchos/` as a target of its own Xcode project (companion `es.electrohobby3d.armor.ios`, embedded in the iPhone app, same version and build number) and takes the sources and the Swift core from this repository, so the watch app has one source only. The macOS workflow of ARMOR-IOS-CONTROL builds the iPhone app with the watch inside and the watch app on its own for the watchOS simulator (both pass in GitHub Actions); `watchos-build.yml` keeps building the watch app alone. Nothing changes in the messages or in the rules (off until the iPhone says so, nothing written to the watch, no login, no keys). Evidence: simulator; the pairing with a real iPhone and a real watch is still to be tried.
- **The manifest and the architecture picture speak of the Apple Watch app too:** the notes of `armor.project.json` and the description of `docs/architecture.json` (and its picture) name `watchos/` and the sender of ARMOR-IOS-CONTROL, and no longer say that the iPhone has no counterpart.
- **The Apple Watch app:** `watchos/` holds a Swift package (`ArmorWatchCore`: the messages and their checks, the inbox, the session and the runtime, written from the same contract as the Kotlin core and tested with the same accepted and rejected examples of `docs/watch_alert_contract.json`, 18 tests) and a SwiftUI app (`App/`: the screen, WatchConnectivity and the words in the eight languages) described for XcodeGen (`project.yml`). It follows the family: the rules live in a package with no UI, the app target holds only the screen and what needs the device, and the project is made by XcodeGen and built only on a Mac. Off until the iPhone says otherwise, nothing is written to the watch, no login and no keys; a message that was not delivered live is not queued. The manual workflow `watchos-build.yml` (macOS) runs `swift test` and builds the app for the watchOS simulator (both passed in GitHub Actions). Evidence: simulator; it has never run on a watch or on a Mac of the owner. The sender is in ARMOR-IOS-CONTROL.
- **The manifest and the architecture picture say what exists:** the notes of `armor.project.json`, the description and the screen box of `docs/architecture.json` and its picture no longer say that the Wear OS screen and the Data Layer service are not written: the app is in `wear/` (compiled and unit-tested in GitHub Actions, never run on a watch), the sender is in ARMOR-ANDROID-CONTROL (off by default) and an iPhone has no counterpart because it does not pair with a Wear OS watch.
- **The Wear OS app:** `wear/` is a Compose for Wear OS screen that draws what `WatchSession` says (the alerts, the most serious first, each with a Confirm button until it is confirmed, and a word when the phone is out of reach), the service of the Data Layer that takes the messages of the phone on `/armor/alert` (nothing else) and sends the confirmation back on `/armor/alert/ack`, and a runtime that shares one session between them behind a lock. It has no login, no network of its own and writes nothing to storage; the words are in the eight languages. It is part of the build only with `-ParmorWear` (it needs the Android SDK), and the manual workflow `wear-build.yml` builds it, runs its tests and those of the core and keeps the debug APK for a week. It compiles and passes its tests in GitHub Actions; it has never run on a watch, and the sending side in the phone apps is still to do.
- **The watch end of the conversation, tried against a phone that exists only in memory:** `WatchSession` takes the texts of the phone (only on the path of the alerts, only what the contract allows), keeps the alerts in memory and gives the screen a `WatchScreen` to draw (off, quiet or the alerts, most serious first, each with whether it can be confirmed or already was); `confirm` hands the acknowledgement to the phone once and, when the phone cannot be reached, leaves the button to press again. `SimulatedPhone` records what the watch sends and can be made unreachable. Evidence: simulator; the Wear OS screen and the Data Layer service are still not written.

## [0.0.1] - The message contract between the phone and the watch, and the Kotlin core that reads it

- **The message contract between the phone and the watch:** `docs/watch_alert_contract.json` names the four messages (the switch of the relay, an alert, the clear of an alert and the confirmation the watch sends back), their limits and accepted and rejected examples, and `tools/watch_contract.py` runs them in Python. Everything is off until the phone says the option of the watch is on.
- **The Kotlin core of the watch:** `WatchProtocol` reads and checks every message without ever throwing, and `AlertInbox` keeps the alerts in memory only (most serious first, a limit of eight, an alert that expires disappears, the confirmation goes out once), starting switched off. The tests run the same examples as the contract and the rules of the inbox.
- **The repository and its checks:** manifest, licence, security policy, eight-language README, pictures and the CI baseline of the family.

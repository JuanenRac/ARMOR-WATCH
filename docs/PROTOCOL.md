# Messages between the phone and the watch

The phone is the only side that talks to ARMOR-SERVER. The watch has no session, no password and no key: it shows what the phone sends and sends back one thing, the identifier of the alarm the person confirmed. The file `watch_alert_contract.json` is the contract; the phone apps keep an identical copy and every side runs its examples.

## Off by default

Nothing is shown on the watch until the person turns on the option of the watch alerts in the phone app. While it is off the phone sends nothing, and the watch drops any alert it receives anyway. When the option is switched off again the phone sends `relay` with `enabled: false` and the watch forgets what it was showing.

## Messages

| Type | From | Carries |
|---|---|---|
| `relay` | phone | `enabled`: whether the watch may show alerts |
| `alert` | phone | `alertId`, `severity` (`info`, `warning`, `critical`), `title`, `text`, `needsAck`, `ttlSeconds` |
| `alert_clear` | phone | `alertId`: the alert is over (confirmed elsewhere, expired or cancelled) |
| `solar` | phone | `title`, `text`, `ttlSeconds`: a very short view of the solar equipment, written by the phone from its Solar screen and, as far as its system allows, away from it (the Android app from its background alarm watch, the iPhone app while it is open or a push wakes it); kept in memory, replaced by the next one, shown under the alerts |
| `alert_result` | phone | `alertId`, `done`: what became of a confirmation of the watch (true: the server took it; false: it was not carried out) |
| `alert_ack` | watch | `alertId`: the person confirmed the alarm on the watch |

Every message also carries `protocolVersion` (1). The phone writes `title` and `text` in the language of the person, so the watch has no texts to translate. The limits (`rawMax`, `titleMax`, `textMax`, `ttlSeconds`, `pendingMax`) are in the contract and the Kotlin constants are tested against them.

## What the watch does

* Keeps up to eight alerts in memory, the most serious first; a critical alert is never dropped to make room for a lesser one.
* Removes an alert when its `ttlSeconds` run out or the phone clears it.
* Lets the person confirm an alert with `needsAck`; the confirmation goes out once. The alert stays, marked as sent to the phone, until the answer arrives: done (the line stays for `resultShownSeconds`, even if the clear follows) or not done (the button comes back).
* Raises no notification, sound or vibration of its own for the alerts above: it shows an alert on its screen only while the app is open and reachable (anything that buzzes on the wrist is the system copying the notification of the phone, and with the app closed or out of reach nothing from this app is shown), and writes no alert to storage: the only thing kept is, on Wear OS, the choice `bindSender` of the person (in the private preferences of the app); the Apple Watch app keeps nothing. The one exception is the events of the battery service mode, next.

## The battery service mode: the watch warns of every event

When a battery module of a group is taken away, replaced, added or moved, the phone writes each event of the mode as an ordinary `alert`, with the texts in the language of the person, and gives its `alertId` the prefix `svc-`. The contract does not change: an event is an alert whose id starts with `svc-`, and its `severity` says how hard the wrist is told.

| Event | `severity` | Strength |
|---|---|---|
| a session is opened or closed or cancelled, a group stops reading because of the maintenance, a battery left a group in a move and is in transit, an order of the mode was refused | `info` | soft: one short buzz |
| a question of the node waits for an answer (a new serial to register, a serial or a count that does not match, the voltage, the cable), the time of a session is over | `warning` | stronger: two buzzes |
| a cut in the chain of a battery group | `critical` | the strongest: three long buzzes |

* **Only these raise a notification.** On Wear OS the service of the Data Layer raises a notification (one channel per strength, each with its own vibration, no sound) for an event of the mode even with the screen closed, and takes it away when the phone clears the alert or switches the alerts off. Every other alert still raises nothing. It needs the permission to notify (asked once); without it the alerts are still on the screen.
* **The make of the battery is in the text.** When the server says the make of the battery of the session, the phone writes the group as `node/group (Make)` inside the `text` of the alert (for example `solar-1/battery-1 (Pylontech)`); with no make, or an unknown one, the text has no brackets. The contract does not change (it is still a text of at most 160 characters) and the watch shows the text as it is: it never looks a make up or writes one.
* **It only warns.** An event of the mode never has a Confirm button, whatever `needsAck` says, and nothing is sent back to the phone for it: the watch gives no order to the mode, the person answers on the phone, Studio or the screen of the node.
* **The same rules as any alert:** off until the phone says otherwise, memory only, one phone with `bindSender`, a lifetime (`ttlSeconds`) of at most ten minutes (a question lives the longest), the most serious first.
* **The Apple Watch app does the same**, as a port of this one (`ServiceNotice.swift` in the Swift core, `ServiceNotifier.swift` in the app): a local notification for each event of the mode with the same three strengths, told by taps of the wrist (one, two, three) and no sound, taken away when the phone clears the alert or switches the alerts off, and no Confirm button. Written without a Mac: it has not been built or worn yet.

## What the phone does

* Sends only when the option is on, and never sends the alarm of a duress PIN.
* Checks the `alert_ack` against the alarm and carries it out with its own session; an identifier it does not know is ignored.
* Takes no `alert_ack` while the phone is locked when the person asked for the phone to be unlocked before an alarm is confirmed (the option of the phone apps, on by default): the alarm stays open and the person confirms it on the phone. The watch cannot tell by itself, so its screen says the answer was sent to the phone until the phone says what happened.
* Answers every `alert_ack` it takes while the option is on with `alert_result`, and after a success with `alert_clear`. A watch or a phone of an older version ignores what it does not know: the screen then stays at sent to the phone.
* Sends `alert_clear` when the alarm is confirmed somewhere else.

## The APK of the Wear OS app: how it is built and signed

* **Built in GitHub Actions, signed on the maintainer's machine** (the same chain as ARMOR-ANDROID-CONTROL). The manual workflow `apk-build.yml` (started by hand from main, `dry_run` on by default) compiles `:wear:assembleRelease` with `-ParmorWear` twice, aligns the APK, compares the two results byte by byte, writes `SHA256SUMS` and `build-manifest.json`, attests their provenance and uploads them as the artifact `apk-watch-<version>`. With `dry_run` off, a separate job also prepares a draft release `v<version>` after the owner approves the `release` environment.
* **Unsigned on purpose:** the release build type has no signing configuration and the workflow stops if it finds a keystore or a key setting; the file that leaves Actions is `ARMOR-WATCH-release-unsigned.apk`. The signature (apksigner, the release key of the owner, the same key as the phone app) is made on the maintainer's machine, which also checks the attestation and the hashes first; the key never reaches the repository or GitHub Actions.
* **The name of the signed file is `ARMOR-WATCH-release.apk`**, with its `.sha256`, as an asset of the latest release: this is the exact name that an updater (a tool on the PC, or the phone app) has to ask for. The first installation is done with `adb install` over Wi-Fi or Bluetooth debugging (a phone cannot install an app on a watch by itself); later versions can come through the phone, see the next sections.
* The version is raised before the build (`versionName` in `wear/build.gradle.kts` and the manifest, with a section in the changelog); the workflow stops when they differ. The app is not shrunk (R8 is off) because it is small.

## A newer version of the watch app, through the phone

The watch has no network of its own, so the phone brings the update: it gets the watch APK from ARMOR-SERVER and hands it over. The messages and their examples are in `watch_update_contract.json`.

1. The phone sends `update_offer` (version name and code, size, SHA-256) on `/armor/update/offer`.
2. The watch answers `update_state` on `/armor/update/state`: `send` (it wants the file), `not_newer` or `refused` (no room). Nothing else happens until the person of the phone asks to send it.
3. The phone opens a channel on `/armor/update/apk` and writes the file.
4. The watch keeps it only when it has the offered size and SHA-256, is this application, has the offered version code (higher than its own) and is signed with a certificate of the installed app, and answers `ready` or `failed`.
5. The person presses **Install** on the watch; the system installer asks too. The first time the system may ask to allow this app to install; if the watch has no screen for that, it can be allowed once from a computer with `adb shell appops set es.electrohobby3d.armor REQUEST_INSTALL_PACKAGES allow`.

With `bindSender` on, an offer from another phone than the one that switched the alerts on is ignored. None of this has run on a watch: the proof is to upload a newer watch APK to the server, send it from the phone and install it.

## Not tested yet

The conversation of the watch end is written without Android and tried against a phone that exists only in memory (`WatchSession`, `WatchScreen`, `SimulatedPhone`; evidence: simulator). The Wear OS app (`wear/`: a Compose for Wear OS screen that draws `WatchScreen`, and the Data Layer service, paths `/armor/alert` to the watch and `/armor/alert/ack` to the phone, that calls `WatchSession.onPhoneMessage`) is written, compiles and passes its unit tests in GitHub Actions (`wear-build.yml`), and it has been tried on a real watch. The sending side is in the phone apps and off by default: ARMOR-ANDROID-CONTROL for Wear OS and ARMOR-IOS-CONTROL for the Apple Watch.

## Trying the whole conversation without a watch

`src/main/kotlin/armor/watch/Simulation.kt` (and its Python twin, `tools/watch_simulation.py`) put a phone, a watch, the link between them and a server in memory (evidence: simulator):

* `SimulatedChannel` stands for the Data Layer and for WatchConnectivity, with faults on purpose: out of range (the sender is told), a message lost on the way (the sender is not told), a duplicate, and a burst held up and let go in the wrong order.
* `SimulatedPhoneRelay` is the sending side of the two phone apps: the switch, the alerts (severity, texts cut to the limits, time to live), the clear, and the rule that a confirmation is acted on only for an alert the phone sent, once, before it expires, only while the option is on, and, while the phone is locked, only if the person did not ask for the unlock.
* `SimulatedAlarmServer` is the part of ARMOR-SERVER that the confirmation reaches: an alarm is acknowledged once, or refused (unknown alarm, server down).
* `SimulatedPair` wires them on a clock that only the test moves; `restartWatch()` makes a watch that starts again with nothing in memory.

`SimulatedPairTest` (Kotlin, 16 scenarios) and `tests/test_watch_simulation.py` (the same scenarios in Python, with every message that crosses the link checked against the contract) run them; a test makes sure each Kotlin scenario has its Python twin. `python tools/watch_simulation.py` prints `WATCH_SIMULATION=PASS` after one alarm goes from the phone to the watch and back to the server.

Still to be proved on real hardware: the Data Layer and WatchConnectivity themselves (delivery, latency and what a real watch out of range does), the pairing of a real watch with a real phone, the notification of the system, and the screens on a watch or an emulator. The exact test: pair a watch with a phone running the app, switch the option on, raise an alarm on the server, and check that the alert shows, that the tap acknowledges the alarm once, and that walking out of range makes the button wait.

## Wear OS and Apple Watch: what is the same and what the system changes

* **How a message finds the other app (Wear OS):** each app declares a capability (`armor_watch_alerts` for the watch, `armor_phone_alerts` for the phone) and the sender looks for the nodes that declare the one of the other side; only when none does it uses the connected nodes. The Data Layer only delivers a message to the app of the same application identifier and signature on the other node, so the watch app has the identifier of the phone app (`es.electrohobby3d.armor`) and both releases are signed with the same key. A watch that has the former app (`es.electrohobby3d.armor.watch`) does not update it: uninstall it from the watch, install the new one and switch the watch option on again on the phone. This has not been run on a real watch: that is the first thing to check on real hardware.
* **The same:** the contract (`docs/watch_alert_contract.json`), the messages, the limits, the rules (off until the phone says otherwise, memory only, one confirmation, the phone acts with its own session) and the words in the eight languages. The Kotlin core (`src/`) and the Swift core (`watchos/Sources/`) run the same examples.
* **The carrier:** Wear OS uses the Data Layer (`MessageClient`, the paths `/armor/alert` and `/armor/alert/ack`); the Apple Watch uses WatchConnectivity (`sendMessage` with the keys `path` and `text`). Neither queues an alert that was not delivered live, so a watch that comes back in reach does not show an old alert.
* **The app:** Wear OS is a Gradle project (Compose for Wear OS, built with `-ParmorWear`); the Apple Watch app is a Swift package plus a SwiftUI target described for XcodeGen and built only on a Mac, both on its own (`watchos/project.yml`) and inside the Xcode project of the iPhone app (the target `ArmorWatch` of `ARMOR-IOS-CONTROL/project.yml`, embedded in the app, which reads these sources from a copy of this repository checked out next to it). The iPhone does not talk to a Wear OS watch and the Android phone does not talk to an Apple Watch.
* **The sender (Wear OS only):** the setting `bindSender` of the contract is off by default (any phone in reach may send); the Wear OS app offers it as a button, and on it listens only to the phone that switched the alerts on until they are switched off. The Apple Watch talks to its one paired iPhone and has no sender to tell apart.
* **The clock:** the Kotlin core reads the elapsed time of the system, the Swift one the uptime; both only count seconds forward.
* **What is proved:** the Wear OS app has been tried on a real watch; the Apple Watch app has not. The Apple Watch app is built for the simulator and its core tested on a Mac in GitHub Actions; the app is built inside the iPhone app too (embedded in the Xcode project of ARMOR-IOS-CONTROL, built for the simulator in GitHub Actions), but the pairing of the two has never been tried on a real iPhone and a real watch. The proof on a real watch: pair a Wear OS watch with the phone, switch the option on, raise a test alarm, see it on the watch, confirm it with a tap and see the alarm confirmed in ARMOR-SERVER; then switch the option off and see the alert disappear.

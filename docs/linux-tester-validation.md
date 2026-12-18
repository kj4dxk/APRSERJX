# Linux tester validation — December 6, 2026

Candidate: `2026.12.06.2358`. Platform: permanent Kubuntu 26.04.1,
Plasma X11, Java 25. Scope is Linux only. Tester follow-ups are sent separately after publication.

## Reception and routing

A 400-position burst test reproduced lost incoming stations with the previous
nonblocking receive queue. The same problem appeared onscreen: a controlled feed
sent 403 packets, the monitor counted 403 RX, but only 220 stations were displayed
and 183 drops were reported. The repair applies backpressure rather than
silently discarding positions. Received positions are published before output
routing and before requiring a newly starting port to be in the routing map.

The reported ordinary-position and overlaid-digipeater packet formats are tested
through KISS, AGW and text streams with all transmit routes disabled. Their
positions and overlay symbols survive. Anonymized fixtures are committed;
private mail, captures, settings and test logs are excluded.

Each port now has a Monitor entry. Optional raw RX capture exposes bytes even
when no APRS packet can be decoded. Raw data remains separate from station
processing, APRS invalid-packet classification and transmissions.

## Issue coverage

| Report/request | Result and verification |
| --- | --- |
| Greg: IS-Server to APRS-IS feed cannot Apply | Login/filter retained, blank login seeded, direct draft change and enabled Apply verified onscreen; regression tests pass |
| Greg: no water/quake objects with blank FireNet filter | Blank subscription uses the saved region; controlled feed delivered water, quake and Internet identities without transmit routes. Actual FireNet availability is an external check below |
| Mark: missing ordinary and Mic-E stations | Packet formats, core live-capture replay and all three radio transports tested; burst receive loss reproduced and repaired |
| Greg/Mark: own station waits for an echo | Details use configured fixed coordinates or a current GPS fix; configured own-position details verified onscreen |
| Mark/Rob: GPSD and Linux device paths | Explicit GPSD presentation, portable NMEA TCP encoding, real daemon, Linux pseudo-terminal, checksum/noise, lost-fix and reconnect tests |
| Bob: logs show valid packets but not connection failures | Opening/error/retry LOG streams and raw RX capture are separate from packet records; diagnostics/export tests |
| Greg: station-list detail, scroll position and newest-first behavior | Select received UTC time, path, coordinates, comment or none; scrollbar and configurable recent auto-scroll |
| Greg: ribbon auto-hide | Configurable timeout; zero retains the ribbon; selecting a tab starts a new timeout |
| Mark/Greg: too much space used by controls and forms | Compact rows/ribbon, interface scaling, summarized port status, and reversible map focus/restore |
| Mark: many ports conceal Manage ports | Manage ports precedes per-port switches; individual status lines can be collapsed |
| Mark: custom tile URLs and named providers | Legacy URL syntax normalized; named sources, attribution/link, editing and selection preserve other providers and current viewport |
| Mark: cache location and reuse | Actual cache path and folder opener; bounded standard XYZ PNG/JPEG offline import/export, preserving existing files. Native SQLite/TMS formats require conversion |
| Mark: jumpy custom-server panning | Camera-aligned snapshot preview; serialized/coalesced captures; recently visited raster images retained rather than removed at every viewport edge |
| Mark: click station for details without recentering | Map click opens details; Follow/Locate are explicit; readable icon, distance and bearing retained |
| Mark: crosshairs and location/grid lookup | Center crosshairs, selectable coordinates/grid and zoom-appropriate Maidenhead lines |
| Mark: UTC/current GPS grid for travel | UTC and current GPS grid together; fixed source shows configured station grid; missing current GPS data is identified |
| Mark: icon visibility and gray text | Adjustable icon sizes with matching label clearance/hit targets, high-contrast text and interface scaling |
| Mark: help balloons obscure typing | Five-second delay and suppression while a text field has focus |
| Mark: POS/XML import discovery and hidden Wine files | GPX/POS naming, embedded hidden-folder browser and overlay visibility without removing files; installed browser checked onscreen |
| Mark: About discoverability | Explicit About label in Help; searchable menu entry retained |
| Don: view returns to Florida | Last location/zoom preserved on close/restart without moving configured station position; source changes also preserve the live camera |
| Don: local station lookup | Enter locates received calls independent of category; unknown calls can request their next APRS-IS report without an RF query. Upstream receive filters still determine which packets arrive |
| Greg: weather shown as raw/object data | Conventional timestamped station WX and mandatory unknown slots verified through AX.25 round trip. An explicitly configured object name intentionally remains an object |
| Earlier Full-map, XML altitude/objects, POS and Clear reports | Existing repairs and regressions retained; Basic/Full installed-map clipping tests included |
| Update errors, restart surprise and TOML recovery | In-window recovery and explicit restart choices retained; settings and last-view persistence tested |

## External and hardware limits

The receive-only probe to `firenet.us:14580` was reset by the endpoint. Controlled
regional/object reception passes; the app cannot ensure availability of that
upstream service or a packet that has not reached its port.

No physical TH-D74, TM-D750A, VGC N7500/N7600 or Rob's USB GPS is attached. Their
final device/protocol checks remain with the hardware owners. Don's HP Mint boot
and touchpad settings are not app behavior that can be repaired on this VM.
Kubuntu X11 is used for visible checks; other GPU/Wayland combinations are not
represented as verified.

Four optional public-network/radio-bench checks are skipped in the normal suite.
Regression tests send no RF, beacons or tester messages. Release packages are
also gated by Debian/Ubuntu installation and OpenSUSE RPM/native-library checks
in GitHub Actions.

## Latest Windows UI and shared-core alignment

Ribbon tabs and command groups use the latest APRSERJ64 dimensions and styling.
Operator discovery, unified message inbox/group controls, operator presence,
full-feed archive storage and archived-station map selection are ported to Linux.
The shared core combines current main with Mic-E messaging-capability support;
newer route selection and portable tile ordering are retained. Real pdeffenb and
OpenStreetMap tile requests both returned valid PNG images from Kubuntu.

The integrated build passed 172 desktop and 99 shared-core tests (five optional
checks skipped in the initial run). A saved 11,098-packet APRS-IS capture was
processed successfully: 11,046 positions, 1,734 weather observations and 232
telemetry observations. Real map source switching retained the map center;
Basic and Full modes rendered inside the map panel. The Sources panel is bounded
by available map height, with a persistent Close header and scrollable controls.

Final Kubuntu run: 174 desktop and 99 core tests passed; three hardware/public
transmit checks skipped. The real-feed replay and actual tile adapter test passed.
Onscreen Sources checks confirmed a bounded panel, fixed Close header and access
to the lower fields by scrolling.

## Shared desktop presentation

APRSERJui owns the ribbon, sidebar frame and scrollable form. Both desktop apps
pin the same revision. Sources is a sibling of the map in the right sidebar,
sharing space with Messages. It preserves the saved Messages visibility while
open; closing it restores that layout. The source/cache content scrolls below a
fixed heading and Close control. Tracking maps use the same Sources dock.

## Rob's Wayland follow-up — December 8, 2026

Candidate `2026.12.08.2335` was tested in permanent Kubuntu 26.04.1,
Plasma Wayland, with the Java desktop application running through XWayland.
Rob's latest report confirms the GitHub update/restart, Focus/Restore and both
GPSD and direct NMEA input work for him. His remaining mode-selection report
motivated active-mode labels and explanatory help: Basic and Full deliberately
share the selected raster provider, so similar street imagery is expected.

Wayland now selects compatible map presentation from the first composition,
even with an older `map.snapshot_renderer = false` setting. X11 retains the
saved choice. An isolated profile with that old setting rendered local test
tiles onscreen in Wayland; both modes remained inside the map panel, and
switching preserved the center and zoom. No physical GPS was attached.

The configured public raster server timed out in the first network regression
run and returned HTTP 503 during the initial onscreen check. Local tiles rendered
in the older release too, so the blank map is not evidence of a renderer failure.
The repeat network test used another configured test URL and passed. Provider
availability remains separate from Basic/Full selection.

Regression results: 177 desktop tests passed with three skipped, 100 shared-core
tests passed and two shared-UI tests passed. All three Linux GPS tests ran,
including a real gpsd daemon fixture, serial input and lost-fix/reconnect checks.
The installed-app framebuffer checks passed for Basic, Full and the legacy
Wayland-preference fixture. The latter runs under Xvfb and supplements the real
Wayland onscreen check rather than replacing it.

## Remaining Linux mail audit — December 8, 2026

Candidate `2026.12.08.2355` fixes the remaining Packet Monitor access problem.
With twenty disabled test ports, the preceding release placed Diagnostics beyond
the visible ribbon. The repaired Enables ribbon places Diagnostics before the
variable port switches. In Kubuntu Wayland the monitor button remained visible
and opened its bounded right sidebar with Close accessible. The application-menu
and per-port monitor routes remain available.

The full Kubuntu run passed 177 desktop, 100 core and two shared-UI tests;
three optional desktop checks were skipped. Existing regressions cover Greg's
receive-only FireNet region/Apply change, station weather encoding, own-position
details and cursor-anchored zoom; Mark's padded digipeater and burst reception,
legacy cache URL normalization and offline cache exchange; and Don's last-map
location/zoom restoration without moving the configured station position.

Mike's latest report confirms an in-app upgrade with retained settings and an
RPM installation on Fedora. Don confirms his adjusted mouse/touchpad settings
work. These confirmations do not establish physical-radio compatibility.
Mint boot troubleshooting and radio/USB/Bluetooth bench checks remain external
to this app-only validation. Mark's device-ID database link is a reference,
not evidence of an application failure or an identifier allocation.

## December 11 follow-up candidate

Candidate `2026.12.11.0855` pins APRS core `cd5f0c8`. It adds validated, backed-up
automatic import for recognized older TOML representations and keeps failure
recovery and conversion notices inside the main window. A fixture was generated
by downloading and hash-verifying the actual December 5 `.0742` DEB, extracting
it and launching its settings writer with no credentials and auto-connect off.
The generated original is committed as a regression resource. Every original
value survives modern import; the backup matches its original bytes and a second
load is idempotent. Ordinary `.0742` defaults also load in released `.2355`.
Don's screenshot alone does not establish the exact cause of his individual file;
he has been asked for a sanitized copy and the version/launcher he used.

Additional fixtures cover legacy quoted numeric/boolean types, JSON string lists,
BOM-marked Unicode, preserved unknown extensions and untouched invalid files.
Main-window dimensions/maximized state round-trip through TOML, with existing
screen bounds checks retained.

Managed KISS is exercised through two consecutive initialization/shutdown cycles,
including an explicitly imported binary exit command without duplicate output.
Additional regressions exercise cleanup on Apply and recovery of a modem already
left in KISS when the first ASCII startup command receives no prompt.
The same loopback lab observed the KISS exit frame when the complete application
was terminated. Simply(KISS) remains unmanaged. Physical MFJ 1278T behavior still
needs Greg's check.

A private app profile used four isolated connections: station APRS-IS, an extra
receive-only feed, NMEA GPS and a managed KISS TNC simulator. The built application
emitted station weather through both simulated Internet and RF outputs with
weather symbol, station timestamp and `h00` for 100% humidity, despite a retained
old object name. It counted the station APRS-IS transmission independently of the
extra feed. No public APRS-IS or physical RF transmission was made. Actual Kenwood
D74 recognition remains a hardware check. The status footer scrolls within short
windows, and recovered weather-input errors clear without dismissing other errors.

The full pre-publication Kubuntu Wayland/XWayland suite and installed-package
map/follow checks must pass before release. GitHub additionally gates publishing
on Debian, Ubuntu and OpenSUSE package installation checks.


## December 11 follow-up candidate 2026.12.11.2300

Mail reviewed through Greg's December 11 14:58 EST report. Don confirmed the
.0855 update restarted without errors and has not supplied a failing TOML.
Rob confirmed working GPS and restored size; Greg confirmed D74 station-WX decode
and MFJ command-mode exit/re-entry. No claim is made to have reproduced Don's
original file-specific failure.

- Kubuntu full suite: 199 desktop tests (196 pass, 3 opt-in hardware/public-network
  cases skipped), 106 APRS-core tests and 2 shared-UI tests pass: 304 passed total.
- Onscreen: delete GPS one, Apply immediately without visiting another tab;
  delete selected GPS two, explicitly pause beacons, Apply again. Disk TOML
  retains only the MFJ fixture, fixed position with confirmation false and
  beaconing disabled. Named confirmations remain inside the port editor.
- Background layout changes merge with unrelated edits; a concurrent edit to
  the same key remains a conflict. Unit tests cover repeated Apply, GPS removal
  and Undo, an independent weather SSID, and Home/last-view separation.
- Basic and Full app-image map tests display clipped tiles; Full symbols remain
  pixel-stable across eight clock/status updates. Both renderers follow delayed
  Seattle/New York fixture positions. A legacy Wayland native-rendering preference
  also selects compatible presentation and passes the stability check.
- Documentation build validates 34 chapters, examples and internal links.
- Radio/GPS fixtures use loopback only; no public APRS or physical RF test traffic.

The built application sent station WX as the configured alternate SSID through
both a verified loopback APRS-IS server and decoded KISS frames; both retain h00
for 100% humidity. The configured alternate identity was verified in the input TOML before launch.

Window-level Escape passed in the port editor, Settings and Focus. Opening Sources
from Focus restored the normal layout; Save home persisted the selected view.
These keyboard tests use an isolated X11/KWin display in Kubuntu because the host
VirtualBox keyboard path is unreliable. The visible Wayland checks cover port
selection/deletion, repeated Apply, compact layout, map symbols and status boundaries.


## December 12 selected-station decoded data — 2026.12.12.1000

Greg confirmed the .2300 weather SSID, stable Full-map icons, Home controls,
Escape, unread summary and compact menu. His remaining request was direct decoded
data for a selected station. No newer reports from Rob or Don were present.

Station Details now shows received weather and the latest telemetry by full
identity/SSID, without needing a position or a search through a global report
list. Weather uses the existing unit preferences; telemetry applies received
channel names, units, equations and digital sense. Missing fields stay unknown.
Equal-time telemetry samples prefer the last arrival; out-of-order older samples
do not replace the latest reading. Changing selection resets the details scroll.

Kubuntu suite: 202 desktop cases, 199 passed and 3 opt-in hardware/public-network
cases skipped; 106 APRS-core and 2 shared-UI tests pass (307 total passed). The
initial cold-VM run had a Mic-E reception timeout; three subsequent full runs
passed with the Mic-E implementation unchanged.

Onscreen in Kubuntu/Wayland: select N1CALL-8 from its map symbol and read decoded
weather in the right panel; select N1CALL-7 and read sequence 008, named analog
channels/units and digital bits. Scrolling down then selecting N1CALL-8 restores
weather at the top. Unit fixtures cover positionless weather, h00 = 100%, metric
and US units, missing values, engineering equations, bit sense, timestamp ties,
out-of-order telemetry and SSID isolation. All feed traffic is isolated loopback.

## December 15 portable settings, objects and window placement — 2026.12.15.0700

Kubuntu: 207 desktop cases (202 passed, 5 existing opt-in hardware/capture/network
cases skipped), 106 APRS-core cases and 2 shared-UI cases: 310 passed total.
Regression coverage includes original-profile migration, old updater home
overrides, no-overwrite handling, window coordinates/maximized state, unset
disabled objects, transactional movement, overlapping symbols and weather identity
changes/expiry. The first weather regression fixture had an incorrect sample
field and then an unset account identity; both fixtures were corrected before the
passing full run.

Visible Kubuntu/Wayland: New object opens with no location; choosing a map point
fills coordinates; right-clicking overlapping own-station/TESTOBJ/TESTTWO symbols
offers all identities before their action menus. Move object, Choose from map,
Save writes the chosen coordinates and preserves the other object. Help → About
shows the active TOML path and Open settings folder opens that directory in
Dolphin. The map attribution no longer overlaps the object editor's Save button.

An isolated Kubuntu X11/KWin display verifies text entry, creating TESTNEW, dragging
its symbol, saving the exact resulting coordinates to TOML, then dragging it again
and cancelling without changing the saved object. VirtualBox's host input path
does not reliably forward drag gestures, so the X11 test supplies those gestures.
No public APRS or RF output is enabled in these profiles.

The X11/KWin lifecycle test resizes and moves the real application, sends its normal
window-close event, reopens it and compares the actual client geometry. Both runs
report x=510, y=58, width=1050, height=760; TOML retains normal-frame coordinates
and dimensions without repeated border drift. Bounds and maximized preservation
also have unit coverage.

Installing the candidate DEB in the permanent Kubuntu VM and launching without a
profile override moves the former hidden profile into ~/APRSERJX. Every original
TOML value is retained (new object defaults are added), both SQLite databases and
the launcher remain present, and the old directory becomes a compatibility link.
The installed .0700 application opens its map normally with connections and
beaconing still disabled. Both DEB and RPM build locally; the release workflow
additionally gates publication on Debian, Ubuntu and OpenSUSE installation checks.

No tester replies or other emails are sent for this release.

## December 15 Windows-style Linux updater — 2026.12.15.0750

Compared the latest Windows updater and the shared UpdateRibbon against Linux.
Linux previously started downloading on Check and did not offer download progress
or cancellation. It now checks metadata first, asks Install and restart/Cancel,
reports progress and verification in the shared ribbon, and restarts automatically
after saving the current layout. Errors remain in-window and can be retried.

Kubuntu full suite: 213 desktop cases (208 passed, 5 existing optional cases
skipped), 106 core and 2 shared UI cases: 316 passed total. New regressions cover
metadata-only checking, official DEB/RPM selection, checksum requirements,
download progress, incomplete/stalled reads, prompt cancellation, activation
only after verification, and replacement of incomplete staging directories.

Onscreen on the permanent Kubuntu VM, using a private older-version fixture and
an isolated X11/KWin display: cancelled a delayed check, declined installation,
cancelled an active download, rejected a deliberately wrong checksum, then
retried with the correct checksum and downloaded the actual public .0700 DEB.
The app restarted into .0700 with the same profile, disabled connections and
beaconing, dark theme, maximized window and a sentinel data file intact. No
package was downloaded before confirmation and no cancelled or failed update
was activated. Visible Wayland checks also showed confirmation and progress.

The first restart exposed a service-lifecycle bug: the replacement inherited
the old app's service and was killed when it ended. A replacement now starts in
its own transient desktop-session service when required; the onscreen retry
verified that the new process survives. Startup waits by the previous PID so
independent service launches can still wait for the old profile owner to exit.
The isolated X11 compositor was disabled to obtain correct screenshots; this
was test-display setup, not a change to application rendering defaults.

The .0750 candidate's Settings search finds both Check for updates and Updates;
the search action reports installed/latest versions in its existing window.
A final build while the extra map window was running hit the existing history
restoration test's five-second wait for a fresh station. After closing the extra
display, the unchanged complete test suite passed again; no updater test failed.

No emails are sent.

## December 18 weather-symbol artwork — 2026.12.18.0750

Greg's Windows comparison showed a primary weather-station symbol that looked
like a seismic waveform. The Linux and Windows primary/5f.svg assets had the
same waveform-like artwork. Replace the Linux artwork with separate white WX
letter paths on the same blue circle. No decoder, symbol-table selection,
earthquake SVG or alternate/overlaid weather base is changed.

The new WeatherSymbolRenderingTest first failed against the original artwork,
then passed with the replacement. It renders the real bundled SVG through
StationSymbols at 24, 32 and 48 pixels and checks separated readable lettering
and the blue background. Packet fixtures retain primary weather /_, alternate
earthquake Q and numbered weather overlays as distinct symbols. A first targeted
Gradle invocation also selected the shared UI test task, which has no matching
test; the corrected :test invocation reproduced the actual artwork failure.

The complete Kubuntu run passes: 215 desktop cases (210 passed, five existing
optional skips), 106 core and two shared UI cases — 318 passed total. The test
app image is built from the changed resources. Basic and Full map screenshots
from isolated Kubuntu X11/KWin profiles show WXBLUE, a numbered WXOVERLAY and
the distinct QUAKE symbol, with local test tiles and all connections/beaconing
disabled. These checks cover the candidate for 2026.12.18.0750; the preceding
2026.12.15.0750 release retains the older artwork. Publication is gated on the
normal Debian, Ubuntu and OpenSUSE package checks. No emails are sent.

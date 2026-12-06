# Linux tester repairs — December 6, 2026

Build: `2026.12.06.1413`. Validation platform: permanently installed Kubuntu
26.04.1 in VirtualBox, Plasma X11, Java 25. No tester emails were sent.

Final automated result: **147 desktop tests passed, 4 optional tests skipped;
97 shared-core tests passed**, with no failures or errors. The desktop suite
also replayed the private APRS-IS capture; packet logs and local profiles are
excluded from the repository.

The DEB (`26.12.9493`) was installed over the previous package. The installed
application opened its inline XML browser with hidden directories visible and
no additional file-selection window. A recursive comparison confirmed that
every pre-existing user setting was retained, apart from the independently
saved last-map viewport. The canonical user profile was restarted afterward.

## Repaired behavior

| Report | Change | Evidence |
| --- | --- | --- |
| IS-Server → APRS-IS feed leaves Apply disabled | Preserve the login/filter, fill an empty login from the account, and edit the transaction immediately without another confirmation window | Three feed regression tests failed before the repair and passed afterward; onscreen conversion enabled Apply and saved successfully |
| FireNet connection has no regional traffic | An empty feed filter subscribes to the saved receive region; explicit filters remain unchanged. Receive framing uses the shared byte-safe APRS-IS decoder | Loopback feed delivered water/quake objects and an Internet station identity; all three appeared onscreen with transmit routes disabled and TX count zero |
| Own station waits for an Internet position echo | Details use the selected current GPS fix or configured fixed position, without inserting a fabricated received report | Regression test plus onscreen own-station coordinates labeled “configured station position” |
| GPSD becomes an unexplained NMEA port | Present GPSD explicitly, retain its endpoint/watch command, and keep it receive only | Real gpsd daemon with generated checksummed NMEA; both direct GPSD and converted port yielded the expected fix; lost-fix/reconnect and Linux pseudo-terminal tests |
| GPSD settings must remain portable | Serialize GPSD as NMEA TCP with a preserved `gpsd_service` extension; Linux restores the explicit presentation | TOML round-trip regression; no Windows source changes |
| Station icon selection moves the map | Open station details from icon selection; camera movement remains explicit through Follow, Home or Locate | Onscreen station details included icon, coordinates, distance and bearing; map stayed at its existing view |
| Wheel zoom moves the location under the pointer | Anchor software/raster wheel zoom at the cursor | Geographic regression across zoom-in and zoom-out |
| Hidden Wine files and POS imports are hard to find | Inline XML/GPX/POS browser includes hidden folders; GPX/POS overlays have a visibility switch that retains their file list | Filesystem regression covers `.wine`, case-insensitive POS extension and unsupported-file filtering |
| Many ports push Manage ports out of reach | Put Manage ports before the per-port controls in the scrollable ribbon | Onscreen workspace entry remains ahead of the individual port switches |
| Hover help interrupts input | Five-second delay; focused text fields suppress hover content | Compiled Compose controls; input/focus handlers retained |
| Radio shows weather as raw/object information | Emit conventional timestamped own-station weather with mandatory unknown gust/temperature slots and conventional field order. A nonempty configured weather object name deliberately remains an object | Exact wire-format assertions and AX.25 encode/decode weather round trip; physical TH-D74 behavior is not claimed verified |

## Verification limits and remaining requests

The actual `firenet.us:14580` endpoint reset the receive-only probe connection
from Kubuntu. Controlled feed reception passes, but live FireNet water/quake
availability remains unconfirmed. A custom feed filter can request a broader
area or object selection than the default saved region.

No physical TH-D74, TM-D750A or VGC N7500/N7600 was attached. Bluetooth device
protocol/setup and final radio-display compatibility still require those devices.
Another tester's Mint boot and touchpad behavior cannot be reproduced in this VM.

The following UI enhancement requests are still open, rather than represented as
completed bug fixes: arbitrary named map-source management, crosshairs/grid lines,
UTC/GPS grid status, global icon scaling/contrast controls, and further compact
layout work. Existing configured map sources and cache formats are preserved;
cache interchange with other programs has not been established.

Four optional tests require a Dire Wolf bench, moving/public-network traffic, or
an explicitly enabled external tile adapter and are skipped in the normal suite.
No RF packets, beacons or tester messages are sent by these regression tests.

## Follow-up audit

The December 1–6 Linux tester conversations and the forum port-logging discussion
were rechecked after the build. This is an issue inventory, not a claim that all
reported behavior has been resolved on each tester's hardware.

| Additional report or gap | Audited status |
| --- | --- |
| Basic/Full map overlap, missing tiles and Full-map wheel zoom | Earlier repairs remain included. Kubuntu X11 maps have been exercised; the latest installed smoke check used the user's saved Basic-map profile. Wayland and every tester GPU are not verified. |
| Linux serial device paths and corrupted GPSD input | Linux pseudo-terminal, real gpsd, invalid/checksum/noise, lost-fix and reconnect tests pass. Rob's physical USB receiver remains unverified. |
| APRSIS32 XML ports, altitude and objects; POS parsing; Clear received stations | Existing implementations and regressions remain included. Mark confirmed POS loading; his two malformed coordinate rows are reported rather than guessed. |
| Update restart surprise, search/discovery, settings retention | Explicit in-window restart choices and searchable updates remain included; installed upgrade retained settings. A complete in-app download-to-restart cycle for `.1413` has not been run against a published `.1413` release. |
| About is hard to find | Available through Search/menu; the Help ribbon still labels its entry Version. Discoverability is only partly addressed. |
| Port startup/error logging, rather than valid packets alone | Linux already records opening, serial error code/location and retry diagnostics in Ports and LOG monitor streams. Both diagnostics regression tests pass. TM-D750A hardware and Windows behavior were not rechecked. |
| Finding a local callsign and nearby stations | The saved map view fix does not prove station discovery or server-filter coverage. Don's specific locate/local-traffic complaint needs a separate check. |
| Large bottom form and insufficient map space | Moving Manage ports and earlier ribbon reduction are partial fixes. The bottom-form complaint and overall compact layout remain open. |
| Custom-server snapshot panning is jumpy | URL normalization does not establish a renderer performance fix. This specific reproduction remains open. |
| Map/cache sources and sharing | Multiple named sources, a clear cache-location workflow and cross-program cache interoperability remain open. |
| RPM and older-distribution coverage | Existing RPM support was confirmed by Greg on OpenSUSE. This new local package validation was DEB/Kubuntu, not a new OpenSUSE RPM installation. |
| Desktop launcher/menu behavior | A native launcher is packaged and used in Kubuntu. Fresh Debian 12/Mint desktop-menu discovery has not been repeated in this audit. |
| Newest release availability | `.1413` is built, installed in Kubuntu and committed; it has not been published as a GitHub release. |

The Linux desktop GitHub workflow passed for commit `22ecacb`. The manual
workflow exposed a missing navigation entry for this validation page; the
follow-up adds that entry and refreshes generated port references.
The repaired manual build passed in Kubuntu: 32 chapters, configuration examples,
local links, anchors and offline links validated, with 172 search entries.

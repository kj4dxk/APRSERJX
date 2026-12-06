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

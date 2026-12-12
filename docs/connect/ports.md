# Add and manage device ports

A **protocol** describes the bytes (NMEA, KISS, AGW, text monitor). A **connection** describes how those bytes travel (serial COM or TCP). A TCP KISS connection is still KISS, not APRS-IS.

## Add a port

For APRSIS32 migration, open **Configure → Radio & GPS ports → Import XML…**. Supported RFPort records are added to the editable draft, with saved enable/transmit choices and paths. Review device names and routing, then **Apply**. Windows COM names need the appropriate Linux device path. Unsupported device formats, commands or digipeater transforms are reported for manual setup. The station-login XML importer continues to import login fields separately.

1. Select **Ports → Add port**.
2. Choose a profile close to your hardware. Give the port a descriptive, unique name.
3. Select its serial device and baud rate, or enter its TCP host and port.
4. Review receive/transmit capabilities, routing switches and paths.
5. Complete the setup, inspect the draft diagram, then select **Apply**.
6. Check the saved connection's live status and counters. For NMEA, wait for a fix; for a radio, inspect actual decoded packets.

Serial discovery lists devices without opening each one. A manually entered COM port is supported. Completed setups default enabled; saved unconfigured templates stay disabled.

## Network adapters

Open **Settings → Network adapters & recovery** to choose an adapter for APRS-IS, outbound TCP devices, map tiles, or web services. **Automatic** starts with the Windows default route, tries other available adapters after a connection failure, and remembers the working route for each server during this session. **System default** leaves the choice to Windows. Selecting a specific adapter keeps that category on the selected adapter. Loopback connections stay on loopback.

**Test network adapters** checks the configured endpoints over the available adapters. TCP tests open and close a socket without logging in, sending TNC commands, or transmitting packets. Tile tests request an image. Serial and Bluetooth ports and local service listeners use their own device or listener settings.

## Choose a protocol

| Protocol family | Use |
| --- | --- |
| NMEA | GPS sentences; no RF transmission |
| Simply(KISS), KISS | AX.25 UI frames through a KISS TNC; profile command sequences differ |
| AEA PK-88 (KISS) | PK-88 firmware that enters KISS immediately on `KISS ON` |
| AGW | TCP connection to an AGW-compatible packet engine; optional username/password and radio channel |
| KWD700(KISS), KWD700(RO+GPS) | Kenwood D700 KISS or receive-only monitor/GPS profile |
| KWD710(APRS), KWD710(Pkt) | Kenwood D710 APRS/packet command and monitor workflows |
| CONVerse, TEXT | Supported text-mode TNC/monitor input and output |
| FTM350v1.3(RO) | Receive-only Yaesu monitor profile |
| Weather | Read-only weather data input |
| Service protocols | [CWOP, local servers and UDP](local-services.md) |

A profile existing in the list is not proof that every firmware revision has been tested. Hardware-specific command/baud/mode settings still have to match the actual device. Bluetooth SPP can be used through its Windows outgoing COM port; BLE-only devices need an appropriate bridge.

## Understand and edit the diagram

Select a port to emphasize its wires. **Show all wires** displays the wider setup. The inspector holds connection details and routing switches. **Wire digipeater outputs** enters click-to-connect mode; select destinations and then **Done wiring**. **Object routes** has a separate output matrix.

Solid wires mean eligible under the draft settings. Dashed wires mean a configured route is blocked by a setting or missing rule. Live connection state and counters are separate. A draft wire is not an instruction that has already been applied.

## Change, rename or remove a port

Edit the draft, use **Undo/Redo** if needed, and select **Apply** when satisfied. Apply reloads configured connections, so an edited device may reconnect. Renames update references. Deleting the last selected object/digital RF destination disables that output rather than widening it to all ports.

Changing a protocol restores that profile's protocol/routing defaults while retaining connection identity fields for review. Inspect the resulting wires before Apply. Do not assume an old digipeater route remains valid for a receive-only replacement profile.

## Command sequences and limits

### AEA PK-88

Choose **AEA PK-88 (KISS)** for later firmware with the behavior described in Appendix F. Use the Windows COM port, match the PK-88's terminal baud rate, and use KISS channel 0. APRSERJ64 opens serial ports with 8 data bits, no parity and one stop bit. The serial baud rate is separate from the radio packet rate.

The profile sends three Ctrl+C bytes together to recover command mode when reconnecting, checks for a prompt, then sends `KISS ON`. Later firmware switches to binary KISS immediately. Incoming RF traffic can interrupt the escape sequence, so retry during a quiet interval. If you get a timeout, check the COM port, RS-232 cable, terminal baud and format, and whether the PK-88 responds to a terminal at those settings. If needed, finish terminal autobaud setup and close the terminal before opening the port in APRSERJ64.

For earlier firmware that requires a separate `HOST ON`, enter KISS using the procedure under **KISS** in AEA's command summary, then close the terminal and select **Simply(KISS)**. Use **Simply(KISS)** for a PK-88 that has already been put into KISS and should stay there. Check decoded packet counts to verify reception.

APRSIS32 offered similar generic options. **Simply KISS** accepted binary KISS directly and **KISS** allowed custom XML open and close commands. Its default command sequence targeted Tiny-2-style TNCs. APRSERJ64's PK-88 profile provides a starting sequence with editable commands in the port inspector.

[AEA PK-88 Operating Manual, Appendix F](https://www.dl0bn.de/dc7xj/Anleitungen/AEA%20PK-88%20Manual.pdf) · [AEA early firmware command summary](https://www.repeater-builder.com/aea/pdf/aea-pk-88-user-manual.pdf) · [APRSIS32 KISS port documentation](https://aprsisce.wikidot.com/port-kiss)

### Advanced port settings

Advanced port fields include open/close commands, expected response text, command delay/timeouts, KISS parameters and transmit rate limits. Command entries can use `command|expected-response`; escaped carriage returns belong inside quoted TOML strings. Start with the selected profile's values and change only what the device requires.

See [routing](routing.md), [port settings reference](../reference/ports.md), and [device troubleshooting](../help/troubleshooting.md#gps-or-radio-port-will-not-connect).


## Monitor incoming data before it reaches the map

Open **Enables → Packet monitor** for all ports. Diagnostics precedes the
individual port switches, so a long list of ports does not hide the monitor.
The application menu also offers **Packet monitor**.

Select a port and choose **Monitor this port**. The view combines its received
packets and connection/error logs. Enable **Capture raw input** in the port draft,
then Apply, to also see incoming bytes that cannot yet be decoded as APRS.
Control and binary bytes are escaped. Raw receive records are not transmitted,
archived as station reports, or counted as invalid APRS packets merely because
they are binary. Stop capture by clearing the switch and applying again.

Display categories and age limits can hide positions; RF gating and digipeater
output rules do not suppress valid incoming positions. If the missing packet is
absent even from raw input, investigate the upstream modem/feed and selected
channel before changing map filters.

GPSD appears explicitly in the port profile selector. Its portable file uses a
standard NMEA TCP connection plus a preserved GPSD presentation extension, so
APRSERJ64 can still open it. The endpoint and WATCH command remain editable.

## Managed KISS shutdown and connection statistics

The **KISS** profile manages entry into and exit from command mode. Under Advanced
device settings, **Return managed KISS TNC to command mode on close** enables the
standard `C0 FF C0` exit frame. **Simply(KISS)** leaves a modem already in KISS
mode unchanged. Existing explicit close commands are retained; an explicit exit
frame is not duplicated. Binary legacy XML commands import as portable strings
such as `hex:C0 FF C0`; ordinary ASCII commands and response waits still work.
Normal close/restart and process termination attempt cleanup before releasing
the device. Power loss and forced process killing cannot run close commands.
Apply also cleans up retiring connections. If the initial command prompt times
out on a managed KISS connection, the app tries the standard exit sequence and
retries that startup command once, covering a modem left in KISS by an older copy.

**Station APRS-IS** is the connection configured in Station setup. Its RX/TX counts
are distinct from an additional **APRS-IS feed**, which is intentionally receive
only. A normal station login does not need a second feed to transmit. Connection
details show per-connection counters; the collapsed summary shows connected
counts without repeating a single GPS's counters. **Last beacon (any output)**
does not establish which receiver heard it.

Removing the selected GPS offers **Remove GPS and pause beacons** inside the port
editor. This clears the GPS selection, chooses fixed position and turns beaconing
off. Review and confirm the fixed coordinates before enabling beaconing again.
Removal stays in the draft until Apply; Undo restores the original setup.
Background window resizing does not invalidate unrelated port edits.

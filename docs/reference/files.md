# Files, configuration, backup and updates

## Portable folder layout

| Path beside the EXE | Contents |
| --- | --- |
| `settings.toml` | Account/passcode, endpoints, presets, maps, features, objects and ports |
| `data/chats.sqlite` | Conversations and outgoing message state |
| `data/stations.sqlite` | Recorded station/track, weather and telemetry information |
| `data/` | Additional journals, imported boundary files and feature state |
| `cache/tiles.db` | Map engine's normal resource cache |
| `cache/offline/` | Explicitly downloaded areas, separated by provider |
| `exports/` | Requested track exports |
| `logs/` | Launch/packet/track diagnostics, according to enabled features |
| `app/<payload-id>/` | Extracted runtime and application dependencies |

Some files appear only after the corresponding feature runs. The launcher works from the EXE's folder even when a shortcut has another working directory.

## Edit settings.toml

Close the program first, back up the file, and edit it as UTF-8 plain text. Settings saved in the app can replace concurrent external edits; comments/formatting are not a persistent preference mechanism.

```toml
[aprs]
callsign = "N0CALL-13"  # replace with your own call
passcode = "-1"        # receive-only example
server = "rotate.aprs2.net"
port = 14580
connect_on_startup = true
```

This is a fragment, not a replacement for an existing complete file. Edit an existing table in place. A TOML table such as `[aprs]` must not be declared twice. Strings use quotes, booleans are lowercase `true`/`false`, and numbers are unquoted. Arrays use brackets; indentation is optional.

For a Windows path use a literal single-quoted string such as `'C:\Radio\ALL.TXT'`, or escape backslashes in a double-quoted string. Avoid curly “smart quotes.” Preserve complete server/port/object arrays when editing them. The [settings catalog](settings.md), [port fields](ports.md) and [object fields](objects.md) are searchable references.

## Credentials and backups

The passcode is readable in the settings file. Do not include it in a public issue, Git commit or shared diagnostic bundle. Logs and exported tracks can contain locations and message content.

Close the application and copy the **whole portable folder** for a straightforward backup. This avoids copying live SQLite files inconsistently. Copying just the EXE gives you the program, not its chats/settings.

## Update or run another instance

Choose **Help → Check for updates**, use the same action in **About**, or search Settings for **update**. Checking reads release information without downloading a package. When a newer stable version is available, choose **Install and restart** or **Cancel** in the information ribbon. Download progress, verification, errors and retry choices stay in that ribbon; **Cancel update** stops an active check or download. A stalled download reports an error and can be retried.

After confirmation, APRSERJX downloads the package, verifies GitHub's SHA-256 digest, prepares it in the profile's `.updates` directory, saves the current window/map layout and restarts automatically. Settings and user data stay in the same profile. If a verified update is already prepared or restart fails, **Restart now** retries it and **Later** uses it on the next application launch. Debian installations use the `.deb`; RPM installations use the `.rpm` and need `rpm2cpio` and `cpio`. The system package does not need to be replaced for an in-app update.

For a second simultaneous instance, use a separate folder and suitable account/SSID/device assignments. The launcher locks `data/running.lock` within one folder to protect its data; it does not globally prohibit multiple installations.

If settings fail to load, the program does not reset them automatically. Follow [settings recovery](../help/troubleshooting.md#settings-will-not-load).

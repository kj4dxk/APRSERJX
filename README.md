# APRSERJX for Linux

APRSERJX is a native Linux desktop APRS client for following stations, exchanging messages and running a local radio or weather station. It shares its APRS protocol engine with APRSERJ64, APRSERJa and [APRSERJi for Apple devices](https://github.com/jpwatters/APRSERJi).

**[Download the Linux release](https://github.com/kj4dxk/APRSERJX/releases/latest)** · [Operator manual](docs/index.md) · [Windows edition](https://github.com/kj4dxk/APRSERJ64)

## Install and start

Download the amd64 Debian package from Releases. Open a terminal in the folder containing the downloaded file (usually ~/Downloads). Check that the file is present before installing:

```sh
cd ~/Downloads
ls -l aprserjx_*.deb
sudo apt-get install ./aprserjx_*.deb
/opt/aprserjx/bin/aprserjx
```

You can also launch APRSERJX from the desktop applications menu. To explore with simulated stations, run `/opt/aprserjx/bin/aprserjx --demo`. The package includes its Java runtime. It targets x86-64 Linux. Accelerated displays use the Vulkan-to-OpenGL bridge. On a software-rendered desktop, APRSERJX renders MapLibre frames offscreen. If a driver reports acceleration but shows an empty map, start with `APRSERJX_SOFTWARE_MAP=1` to select the offscreen path. Both paths require a working Vulkan driver, which can be Mesa software Vulkan.

A writable, unpacked distribution keeps `settings.toml`, station data and offline tiles beside its executable in `bin/`. The Debian package creates a personal launcher beside your settings in `$XDG_DATA_HOME/aprserjx` (normally `~/.local/share/aprserjx`). Existing Debian profiles keep their location. You can override either location with `APRSERJX_HOME`. **Help → Version** shows the active settings path.

Choose **Help → Update from GitHub** to install a newer release for your account. APRSERJX verifies the Debian package against the release asset’s SHA-256 digest, installs it under `.updates` in your profile and restarts. The desktop menu and personal launcher both open the updated version.

On OpenSUSE, download the x86_64 RPM and install it with `sudo zypper install ./aprserjx-*.rpm cpio`. The package includes Java. The in-app updater needs rpm2cpio and cpio to unpack verified updates without root access.

If no package is downloaded yet, `python3 scripts/install-aprserjx.py` from a source checkout downloads the correct latest package, verifies its SHA-256 digest, and installs its exact filename. This avoids an unexpanded wildcard when the file is missing.

## Using the client

- Use **Configure → Station login** for APRS-IS and **Configure → Radio & GPS ports** for serial or TCP TNCs. Dire Wolf can supply a KISS TCP or raw AGWPE port.
- Use **Map → Download maps** to frame an area or select a radius preset. Downloads work outward from the center at each zoom.
- Use the **Messages** ribbon for station messages and ANSRVR chat. Use **Screen** for map labels and **View** to follow a station.
- The Linux release uses the same desktop workflows as APRSERJ64. Some screenshots and device instructions in the manual refer to Windows. Bluetooth LE KISS uses BlueZ: enable your Bluetooth adapter in system settings, pair devices requiring authentication there, then scan in the BLE port setup. Physical radio and GPS compatibility depends on device access and drivers; each hardware profile remains unverified until tested on that device. If an in-app update reports missing Bluetooth dependencies, install the current DEB/RPM with your package manager once; the rootless updater preserves your profile but does not install system dependencies.

## Build from source

On x86-64 Linux install JDK 25, JDK 17, fakeroot and the Debian packaging utilities. Set JAVA_HOME to the JDK 25 installation. Then run:

```sh
git clone --recurse-submodules https://github.com/kj4dxk/APRSERJX.git
cd APRSERJX
./gradlew :core:test test packageDeb
```

The package is written under `build/compose/binaries/main/deb/`. See [licensing](LICENSING.md) and [third-party notices](THIRD-PARTY.txt).



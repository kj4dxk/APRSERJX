# APRSERJX for Linux

APRSERJX is a native Linux desktop APRS client for following stations, exchanging messages and running a local radio or weather station. It shares its APRS protocol engine with APRSERJ64, APRSERJa and APRSERJi.

**[Download the Linux release](https://github.com/kj4dxk/APRSERJX/releases/latest)** · [Operator manual](docs/index.md) · [Windows edition](https://github.com/kj4dxk/APRSERJ64)

## Install and start

Download the amd64 Debian package from Releases. In the download directory run:

```sh
sudo apt install ./aprserjx_*.deb
/opt/aprserjx/bin/aprserjx
```

You can also launch APRSERJX from the desktop applications menu. To explore with simulated stations, run `/opt/aprserjx/bin/aprserjx --demo`. The package includes its Java runtime. It targets x86-64 Linux with a graphical desktop and a GPU supporting Vulkan-to-OpenGL texture sharing. In the Ubuntu virtual-display test the window opened and received demo stations, but a software-only Mesa display could not present the map.

Settings, station history, offline tiles and GPX recordings are stored under `$XDG_DATA_HOME/aprserjx` (normally `~/.local/share/aprserjx`). Set `APRSERJX_HOME` to choose another directory. Updating the package preserves that data.

## Using the client

- Use **Configure → Station login** for APRS-IS and **Configure → Radio & GPS ports** for serial or TCP TNCs. Dire Wolf can supply a KISS TCP or raw AGWPE port.
- Use **Map → Download maps** to frame an area or select a radius preset. Downloads work outward from the center at each zoom.
- Use the **Messages** ribbon for station messages and ANSRVR chat. Use **Screen** for map labels and **View** to follow a station.
- The Linux release inherits the desktop workflows described in the operator manual. Some screenshots and device instructions there refer to Windows. Direct Bluetooth LE KISS is unavailable in this first Linux release. Physical radio and GPS compatibility will depend on device access and drivers.

## Build from source

On x86-64 Linux install JDK 25, JDK 17, fakeroot and the Debian packaging utilities. Set JAVA_HOME to the JDK 25 installation. Then run:

```sh
git clone --recurse-submodules https://github.com/kj4dxk/APRSERJX.git
cd APRSERJX
./gradlew :core:test test packageDeb
```

The package is written under `build/compose/binaries/main/deb/`. See [licensing](LICENSING.md) and [third-party notices](THIRD-PARTY.txt).

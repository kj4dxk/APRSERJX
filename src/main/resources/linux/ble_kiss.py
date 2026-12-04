# SPDX-License-Identifier: AGPL-3.0-only
"""BlueZ GATT bridge. stdout is binary RX, stderr is READY/OK/ERROR status.

stdin: big-endian uint32 length followed by KISS bytes. No pairing changes or
adapter power changes are made. Pair devices requiring authentication in KDE.
API: https://bluez.readthedocs.io/en/latest/gatt-api/
"""
import os
import signal
import struct
import sys
import time

ADAPTER = 'org.bluez.Adapter1'
DEVICE = 'org.bluez.Device1'
SERVICE = 'org.bluez.GattService1'
CHAR = 'org.bluez.GattCharacteristic1'
PROPS = 'org.freedesktop.DBus.Properties'


def chunks(payload, size=20):
    # 20 fits the minimum ATT MTU (23), even before negotiation completes.
    return [payload[i:i + size] for i in range(0, len(payload), size)]


def read_exact(stream, length):
    result = bytearray()
    while len(result) < length:
        data = stream.read(length - len(result))
        if not data:
            raise EOFError('Bluetooth input closed')
        result.extend(data)
    return bytes(result)


def command(stream):
    length, = struct.unpack('>I', read_exact(stream, 4))
    if not 0 < length <= 65536:
        raise ValueError('Invalid Bluetooth write length')
    return read_exact(stream, length)


def select_profile(objects, device, profiles):
    for service_uuid, write_uuid, notify_uuid in profiles:
        for path, interfaces in objects.items():
            service = interfaces.get(SERVICE, {})
            if str(service.get('Device')) != device or str(service.get('UUID')).lower() != service_uuid.lower():
                continue
            chars = {str(i[CHAR].get('UUID')).lower(): (p, i[CHAR])
                     for p, i in objects.items() if CHAR in i and str(i[CHAR].get('Service')) == str(path)}
            if write_uuid.lower() in chars and notify_uuid.lower() in chars:
                return chars[write_uuid.lower()], chars[notify_uuid.lower()]
    raise RuntimeError('No supported BLE KISS service found on this device')


class Bluez:
    def __init__(self):
        import dbus
        from dbus.mainloop.glib import DBusGMainLoop
        from gi.repository import GLib
        DBusGMainLoop(set_as_default=True)
        self.dbus, self.glib = dbus, GLib
        self.bus = dbus.SystemBus()
        if not self.bus.name_has_owner('org.bluez'):
            raise RuntimeError('Bluetooth service is unavailable. Attach an adapter and enable Bluetooth in system settings.')
        self.manager = self.interface('/', 'org.freedesktop.DBus.ObjectManager')
        self.scanning = []
        self.device = None
        self.notify = None

    def interface(self, path, name):
        return self.dbus.Interface(self.bus.get_object('org.bluez', path), name)

    def objects(self):
        return self.manager.GetManagedObjects()

    def scan(self, services):
        adapters = [p for p, i in self.objects().items() if i.get(ADAPTER, {}).get('Powered')]
        if not adapters:
            raise RuntimeError('No powered Bluetooth adapter. Enable Bluetooth in system settings and attach an adapter.')
        for path in adapters:
            adapter = self.interface(path, ADAPTER)
            adapter.SetDiscoveryFilter({'Transport': 'le', 'UUIDs': self.dbus.Array(services, signature='s')})
            adapter.StartDiscovery()
            self.scanning.append(adapter)
        time.sleep(5)
        return self.objects()

    def stop_scan(self):
        for adapter in self.scanning:
            try:
                adapter.StopDiscovery()
            except Exception:
                pass
        self.scanning.clear()

    def connect(self, address, profiles):
        normalize = lambda value: str(value).replace(':', '').replace('-', '').upper()
        objects = self.objects()
        find = lambda: next((str(p) for p, i in objects.items()
                             if DEVICE in i and normalize(i[DEVICE].get('Address', '')) == normalize(address)), None)
        path = find()
        if path is None:
            objects = self.scan([p[0] for p in profiles])
            self.stop_scan()
            path = find()
        if path is None:
            raise RuntimeError('Bluetooth device not found. Turn it on and scan again.')
        self.device = self.interface(path, DEVICE)
        if not objects[path][DEVICE].get('Connected'):
            self.device.Connect(timeout=25)
        deadline = time.monotonic() + 10
        while time.monotonic() < deadline:
            objects = self.objects()
            if objects.get(path, {}).get(DEVICE, {}).get('ServicesResolved'):
                break
            time.sleep(.1)
        else:
            raise RuntimeError('Bluetooth service discovery timed out')
        (write_path, properties), (notify_path, _) = select_profile(objects, path, profiles)
        writer = self.interface(write_path, CHAR)
        write_type = 'command' if 'write-without-response' in properties.get('Flags', []) else 'request'
        self.notify = self.interface(notify_path, CHAR)
        loop = self.glib.MainLoop()
        pending = bytearray()
        errors = []

        def fail(error):
            errors.append(str(error))
            loop.quit()

        def changed(interface, values, invalidated, path=None):
            if interface == CHAR and str(path) == str(notify_path) and 'Value' in values:
                sys.stdout.buffer.write(bytes(values['Value']))
                sys.stdout.buffer.flush()
            elif interface == DEVICE and str(path) == device_path and 'Connected' in values and not values['Connected']:
                fail('Bluetooth device disconnected')

        device_path = path
        self.bus.add_signal_receiver(changed, signal_name='PropertiesChanged', dbus_interface=PROPS,
                                     bus_name='org.bluez', path_keyword='path')
        self.notify.StartNotify()

        def read_commands(channel, condition):
            try:
                incoming = os.read(sys.stdin.fileno(), 65536)
                if not incoming:
                    raise EOFError('Bluetooth input closed')
                pending.extend(incoming)
                while len(pending) >= 4:
                    length, = struct.unpack('>I', pending[:4])
                    if not 0 < length <= 65536:
                        raise ValueError('Invalid Bluetooth write length')
                    if len(pending) < length + 4:
                        break
                    payload = bytes(pending[4:length + 4])
                    del pending[:length + 4]
                    for part in chunks(payload):
                        writer.WriteValue(self.dbus.Array(part, signature='y'), {'type': write_type}, timeout=10)
                    print('OK', file=sys.stderr, flush=True)
            except Exception as error:
                fail(error)
                return False
            return True

        self.glib.io_add_watch(sys.stdin, self.glib.IO_IN | self.glib.IO_HUP, read_commands)
        # Wake periodically so Python signal handlers run even on older GLib
        # bindings without GLibUnix, and release notifications on port close.
        self.glib.timeout_add(250, lambda: True)
        for sig in (signal.SIGTERM, signal.SIGINT):
            signal.signal(sig, lambda *_: loop.quit())
        print('READY', file=sys.stderr, flush=True)
        loop.run()
        if errors:
            raise RuntimeError(errors[0])

    def close(self):
        self.stop_scan()
        if self.notify:
            try:
                self.notify.StopNotify()
            except Exception:
                pass
        if self.device:
            try:
                self.device.Disconnect(timeout=1)
            except Exception:
                pass


def main(args):
    bridge = None
    try:
        bridge = Bluez()
        if args[0] == 'discover':
            wanted = {s.lower() for s in args[1:]}
            objects = bridge.scan(args[1:])
            for interfaces in objects.values():
                device = interfaces.get(DEVICE, {})
                if wanted.intersection(str(s).lower() for s in device.get('UUIDs', [])):
                    name = str(device.get('Alias', device.get('Name', ''))).replace('\t', ' ').replace('\n', ' ')
                    print(str(device['Address']).replace(':', '').upper() + '\t' + name, flush=True)
        else:
            if len(args) < 4 or (len(args) - 1) % 3:
                raise ValueError('Invalid BLE KISS profiles')
            bridge.connect(args[0], list(zip(args[1::3], args[2::3], args[3::3])))
        return 0
    except ImportError:
        print('ERROR Install the Bluetooth dependencies: python3-dbus and python3-gi (PyGObject), and BlueZ.', file=sys.stderr, flush=True)
        return 1
    except Exception as error:
        print('ERROR ' + str(error).replace('\n', ' '), file=sys.stderr, flush=True)
        return 1
    finally:
        if bridge:
            bridge.close()


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))

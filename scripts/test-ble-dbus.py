# SPDX-License-Identifier: AGPL-3.0-only
"""Exercise the actual bridge against a private D-Bus BlueZ fixture.

Run with dbus-run-session -- python3 scripts/test-ble-dbus.py.
No Bluetooth adapter, pairing or RF transmission is involved.
"""
import dbus
import dbus.service
from dbus.mainloop.glib import DBusGMainLoop
from gi.repository import GLib
import os
import pathlib
import struct
import subprocess
import threading
import traceback

DBusGMainLoop(set_as_default=True)
bus = dbus.SessionBus()
owner = dbus.service.BusName('org.bluez', bus)
adapter = '/org/bluez/hci0'
device = adapter + '/dev_11_22_33_44_55_66'
service = device + '/service001'
write_path, notify_path = service + '/char001', service + '/char002'
PROPS = 'org.freedesktop.DBus.Properties'
SERVICE, WRITE, NOTIFY = ['0000000' + str(i) + '-0000-0000-0000-000000000000' for i in (1, 2, 3)]
written, scan_calls = [], []


class Object(dbus.service.Object):
    @dbus.service.signal(PROPS, signature='sa{sv}as')
    def PropertiesChanged(self, interface, values, invalidated):
        pass


class Manager(Object):
    @dbus.service.method('org.freedesktop.DBus.ObjectManager', out_signature='a{oa{sa{sv}}}')
    def GetManagedObjects(self):
        return {
            adapter: {'org.bluez.Adapter1': {'Powered': True}},
            device: {'org.bluez.Device1': {'Address': '11:22:33:44:55:66', 'Alias': 'Fixture TNC',
                                          'UUIDs': dbus.Array([SERVICE], signature='s'), 'Connected': True, 'ServicesResolved': True}},
            service: {'org.bluez.GattService1': {'Device': dbus.ObjectPath(device), 'UUID': SERVICE}},
            write_path: {'org.bluez.GattCharacteristic1': {'Service': dbus.ObjectPath(service), 'UUID': WRITE,
                                                          'Flags': dbus.Array(['write-without-response'], signature='s')}},
            notify_path: {'org.bluez.GattCharacteristic1': {'Service': dbus.ObjectPath(service), 'UUID': NOTIFY}},
        }


class Adapter(Object):
    @dbus.service.method('org.bluez.Adapter1', in_signature='a{sv}')
    def SetDiscoveryFilter(self, options):
        assert str(options['Transport']) == 'le'

    @dbus.service.method('org.bluez.Adapter1')
    def StartDiscovery(self):
        scan_calls.append('start')

    @dbus.service.method('org.bluez.Adapter1')
    def StopDiscovery(self):
        scan_calls.append('stop')


class Device(Object):
    @dbus.service.method('org.bluez.Device1')
    def Connect(self):
        pass

    @dbus.service.method('org.bluez.Device1')
    def Disconnect(self):
        self.PropertiesChanged('org.bluez.Device1', {'Connected': dbus.Boolean(False)}, [])


class Characteristic(Object):
    @dbus.service.method('org.bluez.GattCharacteristic1')
    def StartNotify(self):
        pass

    @dbus.service.method('org.bluez.GattCharacteristic1')
    def StopNotify(self):
        pass

    @dbus.service.method('org.bluez.GattCharacteristic1', in_signature='aya{sv}')
    def WriteValue(self, value, options):
        assert len(value) <= 20
        assert options['type'] == 'command'
        written.append(bytes(value))
        notify.PropertiesChanged('org.bluez.GattCharacteristic1', {'Value': dbus.ByteArray(value)}, [])


objects = [Manager(bus, '/'), Adapter(bus, adapter), Device(bus, device), Characteristic(bus, write_path)]
notify = Characteristic(bus, notify_path)
loop = GLib.MainLoop()
failed = []


def exercise():
    bridge = None
    try:
        script = str(pathlib.Path(__file__).parents[1] / 'src/main/resources/linux/ble_kiss.py')
        env = dict(os.environ, DBUS_SYSTEM_BUS_ADDRESS=os.environ['DBUS_SESSION_BUS_ADDRESS'])
        scan = subprocess.run(['python3', script, 'discover', SERVICE], env=env, capture_output=True, timeout=15)
        assert scan.returncode == 0, scan.stderr
        assert scan.stdout == b'112233445566\tFixture TNC\n', scan.stdout
        assert scan_calls == ['start', 'stop'], scan_calls
        bridge = subprocess.Popen(['python3', '-u', script, '112233445566', SERVICE, WRITE, NOTIFY], env=env,
                                  stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
        status = bridge.stderr.readline()
        assert status == b'READY\n', status
        payload = bytes(range(256)) * 2
        bridge.stdin.write(struct.pack('>I', len(payload)) + payload)
        bridge.stdin.flush()
        assert bridge.stderr.readline() == b'OK\n'
        assert bridge.stdout.read(len(payload)) == payload
        assert b''.join(written) == payload
        # An actual dbus.Boolean(False), not Python's False singleton.
        remote = dbus.bus.BusConnection(os.environ['DBUS_SESSION_BUS_ADDRESS'])
        dbus.Interface(remote.get_object('org.bluez', device), 'org.bluez.Device1').Disconnect()
        assert bridge.stderr.readline() == b'ERROR Bluetooth device disconnected\n'
        code = bridge.wait(timeout=5)
        assert code == 1, (code, bridge.stderr.read())
        print('PASS: discovery, scoped GATT profile, notification RX, 20-byte binary writes, disconnect and cleanup', flush=True)
    except Exception:
        failed.append(traceback.format_exc())
    finally:
        if bridge and bridge.poll() is None:
            bridge.kill()
            bridge.wait()
        GLib.idle_add(loop.quit)


threading.Thread(target=exercise, daemon=True).start()
GLib.timeout_add_seconds(35, lambda: (failed.append('Test timed out'), loop.quit(), False)[2])
loop.run()
assert not failed, '\n'.join(failed)

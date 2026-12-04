# SPDX-License-Identifier: AGPL-3.0-only
"""Hardware-free tests for the binary/BlueZ boundary (not radio validation)."""
import importlib.util
import io
import pathlib
import struct
import unittest

spec = importlib.util.spec_from_file_location('ble', pathlib.Path(__file__).parents[1] / 'src/main/resources/linux/ble_kiss.py')
ble = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ble)


class BridgeTests(unittest.TestCase):
    def test_fragmented_binary_commands_preserve_kiss_bytes(self):
        class Fragmented(io.BytesIO):
            def read(self, size=-1):
                return super().read(min(size, 3))
        payload = bytes(range(256)) * 2
        stream = Fragmented(struct.pack('>I', len(payload)) + payload)
        self.assertEqual(payload, ble.command(stream))
        self.assertEqual(payload, b''.join(ble.chunks(payload)))
        self.assertTrue(all(len(p) <= 20 for p in ble.chunks(payload)))

    def test_invalid_lengths_and_truncated_payload_fail(self):
        for data in (struct.pack('>I', 0), struct.pack('>I', 65537), struct.pack('>I', 4) + b'ab', b'ab'):
            with self.assertRaises((ValueError, EOFError)):
                ble.command(io.BytesIO(data))

    def test_characteristics_must_belong_to_selected_device_and_service(self):
        objects = {
            '/other/service': {ble.SERVICE: {'Device': '/other', 'UUID': 'SERVICE'}},
            '/other/write': {ble.CHAR: {'Service': '/other/service', 'UUID': 'WRITE'}},
            '/other/notify': {ble.CHAR: {'Service': '/other/service', 'UUID': 'NOTIFY'}},
            '/selected/service': {ble.SERVICE: {'Device': '/selected', 'UUID': 'SERVICE'}},
            '/selected/write': {ble.CHAR: {'Service': '/selected/service', 'UUID': 'WRITE'}},
            '/selected/notify': {ble.CHAR: {'Service': '/selected/service', 'UUID': 'NOTIFY'}},
        }
        write, notify = ble.select_profile(objects, '/selected', [('service', 'write', 'notify')])
        self.assertEqual('/selected/write', write[0])
        self.assertEqual('/selected/notify', notify[0])
        with self.assertRaises(RuntimeError):
            ble.select_profile(objects, '/missing', [('service', 'write', 'notify')])


if __name__ == '__main__':
    unittest.main()

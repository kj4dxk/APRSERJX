// SPDX-License-Identifier: AGPL-3.0-only
package org.aprserj64
import kotlin.test.*
class LinuxMapPresentationTest {
 @Test fun waylandUsesSafePresentationEvenWithAnOldNativePreference() {
  assertTrue(useSnapshotMap(false,"VULKAN","wayland",null,false))
  assertTrue(useSnapshotMap(false,"OPENGL","Wayland","wayland-0",false))
  assertTrue(useSnapshotMap(false,"VULKAN",null,"wayland-1",false))
 }
 @Test fun x11StillHonorsNativeChoiceAndSoftwareFallback() {
  assertFalse(useSnapshotMap(false,"VULKAN","x11",null,false))
  assertTrue(useSnapshotMap(true,"VULKAN","x11",null,false))
  assertTrue(useSnapshotMap(false,"SOFTWARE_FAST","x11",null,false))
  assertTrue(useSnapshotMap(false,"OPENGL","x11",null,true))
 }
}

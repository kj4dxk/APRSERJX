// SPDX-License-Identifier: AGPL-3.0-only
package org.aprserj64

/** Wayland/XWayland cannot safely embed the native map above Compose controls. */
internal fun useSnapshotMap(requested:Boolean,renderApi:String,sessionType:String?,waylandDisplay:String?,forced:Boolean):Boolean =
 requested || forced || renderApi.contains("SOFTWARE",ignoreCase=true) ||
 sessionType.equals("wayland",ignoreCase=true) || !waylandDisplay.isNullOrBlank()

internal fun mapModeLabel(basic:Boolean)=if(basic) "Map: Basic" else "Map: Full"
internal fun mapModeHelp(basic:Boolean)="Switch to ${if(basic) "Full" else "Basic"} map. Both modes use your selected map source. Full also draws map layers; Basic is a lightweight fallback."

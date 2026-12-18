// SPDX-License-Identifier: AGPL-3.0-only
package org.aprserj64

import androidx.compose.ui.graphics.toPixelMap
import org.aprsfoundation.core.AprsProtocol
import kotlin.test.*

class WeatherSymbolRenderingTest {
    @Test fun weatherAndEarthquakePacketsKeepTheirDistinctSymbols() {
        val weather=requireNotNull(AprsProtocol.parse("WXTEST>APRS:!2832.20N/08114.58W_180/005g010t034r000p000P000h50b10132",1))
        val quake=requireNotNull(AprsProtocol.parse("QUAKE>APRS:!2832.20N\\08114.58WQEarthquake",1))
        val overlaid=requireNotNull(AprsProtocol.parse("WXTEST>APRS:!2832.20N208114.58W_Weather",1))
        assertEquals('/' to '_',weather.symbolTable to weather.symbol)
        assertEquals('\\' to 'Q',quake.symbolTable to quake.symbol)
        assertEquals('2' to '_',overlaid.symbolTable to overlaid.symbol)
    }

    @Test fun weatherIconShowsTwoLegibleLettersAtMapSizes() {
        for(size in listOf(24,32,48)) {
            val pixels=StationSymbols.bitmap('/','_',size).toPixelMap()
            val white=mutableSetOf<Pair<Int,Int>>()
            var blue=0
            for(y in 0 until size)for(x in 0 until size) {
                val p=pixels[x,y]
                if(p.alpha>.7f && p.red>.8f && p.green>.8f && p.blue>.8f)white.add(x to y)
                if(p.alpha>.7f && p.blue>.5f && p.red<.2f && p.green<.2f)blue++
            }
            assertTrue(blue>size*size/4,"Weather should retain its blue background at $size px")
            val letters=mutableListOf<Set<Pair<Int,Int>>>()
            while(white.isNotEmpty()) {
                val component=mutableSetOf<Pair<Int,Int>>()
                val pending=ArrayDeque<Pair<Int,Int>>();pending.add(white.first())
                while(pending.isNotEmpty()) {
                    val p=pending.removeFirst()
                    if(!white.remove(p))continue
                    component.add(p)
                    for(dx in -1..1)for(dy in -1..1)pending.add((p.first+dx) to (p.second+dy))
                }
                if(component.size>=4)letters.add(component)
            }
            assertEquals(2,letters.size,"Weather must show separate W and X letters, not one waveform, at $size px")
            val ordered=letters.sortedBy {letter->letter.minOf {it.first}}
            assertTrue(ordered[0].maxOf {it.first}<ordered[1].minOf {it.first},"WX letters must remain separate")
            assertTrue(ordered.all {letter->letter.maxOf {it.second}-letter.minOf {it.second}>=size/4},"Both letters must be readable")
            val alternate=StationSymbols.bitmap('\\','Q',size).toPixelMap()
            assertNotEquals(pixels[size/2,size/3],alternate[size/2,size/3],"Earthquake artwork must stay distinct")
        }
    }
}

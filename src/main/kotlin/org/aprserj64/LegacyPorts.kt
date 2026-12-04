package org.aprserj64

import java.nio.file.Path
import java.util.Properties
import org.w3c.dom.Element
import org.aprsfoundation.core.AprsEndpoint

internal data class LegacyPorts(val ports:List<Properties>,val skipped:List<String>)

internal fun readLegacyPorts(path:Path):LegacyPorts {
    val root=readLegacyRoot(path)
    val nodes=root.getElementsByTagName("RFPort")
    require(nodes.length<=32){"The XML contains more than 32 radio ports"}
    val imported=mutableListOf<Properties>();val skipped=mutableListOf<String>()
    for(index in 0 until nodes.length) {
        val element=nodes.item(index) as Element
        if(element.parentNode!=root)continue
        val name=element.getAttribute("Name").take(64).ifBlank {"Imported port ${index+1}"}
        try {
            fun fields(tag:String):List<String> {
                val values=element.getElementsByTagName(tag)
                return (0 until values.length).map {values.item(it)}.filter {it.parentNode==element}.map {it.textContent.trim()}
            }
            fun field(tag:String)=fields(tag).firstOrNull()
            val protocol=field("Protocol").orEmpty()
            require(protocol in PortPreferences.protocols){"unsupported protocol"}
            val p=PortPreferences.defaults(protocol)
            p.setProperty("name",name)
            val device=field("Device").orEmpty()
            if(device.startsWith('@')) {
                val endpoint=device.removePrefix("@")
                AprsEndpoint.parse(endpoint)
                p.setProperty("transport","tcp");p.setProperty("endpoint",endpoint)
            } else {
                val serial=Regex("(COM[0-9]+|/dev/[^:]+):(\\d+),([NOEMS]),([5-8]),(1(?:\\.5)?|2)",RegexOption.IGNORE_CASE).matchEntire(device)
                requireNotNull(serial){"unsupported device format"}
                p.setProperty("transport","serial");p.setProperty("device",serial.groupValues[1])
                p.setProperty("baud",serial.groupValues[2]);p.setProperty("serial_data_bits",serial.groupValues[4]);p.setProperty("serial_stop_bits",serial.groupValues[5])
                p.setProperty("serial_parity",mapOf("N" to "none","O" to "odd","E" to "even","M" to "mark","S" to "space").getValue(serial.groupValues[3].uppercase()))
            }
            val flags=mapOf("Enabled" to "enabled","XmitEnabled" to "transmit","ProvidesNMEA" to "provides_nmea","RFtoISEnabled" to "rf_to_is","IStoRFEnabled" to "is_to_rf","NoGateME" to "no_gate_me","BeaconingEnabled" to "beacon","BulletinObjectEnabled" to "objects","MessagesEnabled" to "messages")
            for((xml,key) in flags)field(xml)?.let {
                require(it in listOf("0","1")){"invalid enable flag"};p.setProperty(key,(it=="1").toString())
            }
            for((xml,key) in mapOf("BeaconPath" to "beacon_path","MessagePath" to "message_path"))
                field(xml)?.takeIf {it.isNotBlank()}?.let {p.setProperty(key,it)}
            require(fields("DigiXform").isEmpty()){ "digipeater transforms need manual migration" }
            fun command(value:String):String {
                val parts=value.split('!',limit=4)
                val raw=parts[0];val noCr=raw.endsWith('~');val input=if(noCr)raw.dropLast(1)else raw
                val text=StringBuilder();var i=0
                while(i<input.length) {
                    if(input[i]=='^' && i+1<input.length) {
                        val next=input[i+1]
                        when {
                            next=='^'->{text.append('^');i+=2}
                            next.isLetter()->{text.append((next.uppercaseChar().code-'A'.code+1).toChar());i+=2}
                            i+3<input.length && input.substring(i+1,i+4).all {it.isDigit()}->{text.append(input.substring(i+1,i+4).toInt().toChar());i+=4}
                            else->error("unsupported command escape")
                        }
                    } else {text.append(input[i]);i++}
                }
                if(!noCr && raw.isNotEmpty())text.append('\r')
                require('|' !in text && text.all {it.code in 1..127}){"unsupported command bytes"}
                val response=parts.getOrElse(1){"cmd:"}
                require('|' !in response){"unsupported command response"}
                parts.getOrNull(2)?.toDoubleOrNull()?.let {seconds->
                    require(seconds.isFinite() && seconds in 0.0..60.0){"unsupported command timeout"}
                    p.setProperty("command_timeout_ms",maxOf(p.getProperty("command_timeout_ms").toInt(),(seconds*1000).toInt()).toString())
                }
                return text.toString()+if(response.isEmpty())"" else "|$response"
            }
            for((xml,key) in mapOf("OpenCmd" to "open_commands","CloseCmd" to "close_commands"))
                p.setProperty(key,encodedNames(fields(xml).filterNot {it.startsWith(';')||it.startsWith('@')}.map(::command)))
            p.setProperty("notes","Imported from APRSIS32. Review device paths and radio routing before Apply.")
            PortConfig(p)
            imported.add(p)
        } catch(_:Exception) {skipped.add(name)}
    }
    return LegacyPorts(imported,skipped)
}

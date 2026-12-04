package org.aprserj64
import java.nio.file.Files
import kotlin.test.*

class LegacyPortsTest {
 private fun parse(text:String):LegacyPorts {
  val file=Files.createTempFile("legacy-ports",".xml")
  return try {Files.writeString(file,text);readLegacyPorts(file)}finally{Files.deleteIfExists(file)}
 }
 @Test fun importsAgwTcpAndPreservesDisabledTransmission() {
  val result=parse("<APRSISCE><RFPort Name=\"Remote AGW\"><Protocol>AGW</Protocol><Device>@127.0.0.1:8000</Device><Enabled>1</Enabled><XmitEnabled>0</XmitEnabled><IStoRFEnabled>0</IStoRFEnabled></RFPort></APRSISCE>")
  assertTrue(result.skipped.isEmpty());val p=PortConfig(result.ports.single())
  assertEquals("AGW",p.protocol);assertEquals("127.0.0.1:8000",p.text("endpoint"))
  assertFalse(p.canTransmit);assertFalse(p.flag("is_to_rf"))
 }
 @Test fun serialCommandsAndUnsupportedPortsAreExplicit() {
  val result=parse("<APRSISCE><RFPort Name=\"Serial\"><Protocol>KISS</Protocol><Device>COM3:9600,N,8,1</Device><Enabled>0</Enabled><OpenCmd>^M~!cmd:!5</OpenCmd></RFPort><RFPort Name=\"Other\"><Protocol>unknown</Protocol></RFPort></APRSISCE>")
  val p=PortConfig(result.ports.single())
  assertEquals("COM3",p.text("device"));assertEquals("\r|cmd:",p.list("open_commands").single())
  assertEquals("5000",p.text("command_timeout_ms"));assertEquals(listOf("Other"),result.skipped)
 }
}

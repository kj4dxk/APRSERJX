package org.aprserj64
import java.nio.file.Files
import kotlin.test.*

class PosImportTest {
 @Test fun positionFileKeepsOverlayIconAndDescription() {
  val path=Files.createTempFile("weather-transmitters",".pos")
  try {
   Files.writeString(path,"KIH58!3329.10N408548.53WU Anniston 162.475 MHz\n")
   val p=MapImports.parse(path,100).waypoints.single()
   assertEquals("KIH58",p.name);assertEquals('4',p.symbolTable);assertEquals('U',p.symbol)
   assertTrue(p.comment.contains("162.475"))
  } finally {Files.deleteIfExists(path)}
 }
 @Test fun malformedRowIsReportedWhileValidOverlayRemains() {
  val path=Files.createTempFile("weather-transmitters",".pos")
  try {
   Files.writeString(path,"KIH58!3329.10N408548.53WU Valid\nKIH51!3321.23N408909.WU Missing digits\n")
   val imported=MapImports.parse(path,100)
   assertEquals("KIH58",imported.waypoints.single().name);assertEquals(1,imported.skipped)
   assertTrue(imported.problems.single().contains("line 2"))
  } finally {Files.deleteIfExists(path)}
 }
}

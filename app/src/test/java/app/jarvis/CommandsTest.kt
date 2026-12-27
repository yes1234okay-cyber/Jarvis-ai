package app.jarvis
import org.junit.Assert.assertEquals
import org.junit.Test
class CommandsTest {
  @Test fun commands() {
    assertEquals(Cmd.Alarm(19, 30, "JARVIS reminder"), parse("Set an alarm for 7:30 pm"))
    assertEquals(Cmd.Open("youtube"), parse("Hey JARVIS, open YouTube"))
    assertEquals(Cmd.Web("https://example.com"), parse("open example.com"))
    assertEquals(Cmd.Ask, parse("explain time zones"))
  }
}

package app.jarvis
import org.junit.Test
class AiTest {
  @Test(expected = IllegalArgumentException::class) fun refusesPlainHttp() { ask("http://example.com", "t", emptyList()) }
}

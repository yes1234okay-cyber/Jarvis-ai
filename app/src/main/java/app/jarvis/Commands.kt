package app.jarvis

sealed interface Cmd {
  data class Open(val app: String) : Cmd
  data class Web(val url: String) : Cmd
  data class Dial(val number: String) : Cmd
  data class Alarm(val hour: Int, val minute: Int, val label: String) : Cmd
  data object Settings : Cmd
  data object Time : Cmd
  data object Date : Cmd
  data object Battery : Cmd
  data object Ask : Cmd
}

fun parse(input: String): Cmd {
  val s = input.lowercase().trim().removePrefix("hey jarvis").trim(' ', ',', '.', '?', '!')
  Regex("""(?:set (?:an )?alarm|remind me)(?: for| at)? (\d{1,2})(?::(\d{2}))?\s*(a\.?m\.?|p\.?m\.?)?(?: to (.+))?""").matchEntire(s)?.let {
    val (h, m, half, label) = it.destructured
    var hour = h.toInt(); val minute = m.toIntOrNull() ?: 0
    if (half.startsWith("p") && hour < 12) hour += 12
    if (half.startsWith("a") && hour == 12) hour = 0
    if (hour < 24 && minute < 60) return Cmd.Alarm(hour, minute, label.ifEmpty { "JARVIS reminder" })
  }
  Regex("""(?:call|dial) (\+?[\d ()-]{3,})""").matchEntire(s)?.let { return Cmd.Dial(it.groupValues[1]) }
  if (s in listOf("open settings", "settings")) return Cmd.Settings
  if (s.startsWith("open ")) {
    val t = s.removePrefix("open ")
    return if (Regex("""[\w-]+(\.[\w-]+)+(/\S*)?""").matches(t)) Cmd.Web("https://$t") else Cmd.Open(t)
  }
  return when {
    Regex("""(what('s| is) the time|what time is it|time)""").matches(s) -> Cmd.Time
    Regex("""(what('s| is) (the date|today's date)|what day is it|date)""").matches(s) -> Cmd.Date
    Regex("""(battery|battery (level|status)|what('s| is) my battery( level)?)""").matches(s) -> Cmd.Battery
    else -> Cmd.Ask
  }
}

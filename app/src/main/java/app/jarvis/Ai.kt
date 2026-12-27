package app.jarvis
import java.net.HttpURLConnection
import java.net.URL
import org.json.*

fun ask(url: String, token: String, history: List<Msg>): String {
  require(url.startsWith("https://")) { "Add your https:// backend address in Settings." }
  val body = JSONObject().put("messages", JSONArray(history.map { JSONObject().put("mine", it.mine).put("text", it.text) }))
  val c = URL(url).openConnection() as HttpURLConnection
  try {
    c.connectTimeout = 15000; c.readTimeout = 45000; c.doOutput = true
    c.setRequestProperty("Content-Type", "application/json")
    c.setRequestProperty("Authorization", "Bearer $token")
    c.outputStream.use { it.write(body.toString().toByteArray()) }
    check(c.responseCode == 200) { "Server error ${c.responseCode}." }
    return JSONObject(c.inputStream.bufferedReader().readText()).getString("reply")
  } finally { c.disconnect() }
}

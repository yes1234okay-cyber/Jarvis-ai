package app.jarvis
import android.Manifest
import android.content.*
import android.net.*
import android.os.*
import android.provider.AlarmClock
import android.provider.Settings
import android.speech.*
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.*
import androidx.lifecycle.lifecycleScope
import androidx.room.Room
import java.text.DateFormat
import java.util.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

val Cyan = Color(0xFF22E4FF)
val URL_KEY = stringPreferencesKey("url"); val TOKEN = stringPreferencesKey("token"); val SEALED = stringPreferencesKey("token_enc")
val PITCH = floatPreferencesKey("pitch"); val RATE = floatPreferencesKey("rate")

class MainActivity : ComponentActivity() {
  private val dao by lazy { Room.databaseBuilder(applicationContext, Db::class.java, "jarvis.db").build().msgs() }
  private lateinit var tts: TextToSpeech
  private var ear: SpeechRecognizer? = null
  private var status by mutableStateOf("Ready")
  private var busy by mutableStateOf(false)

  override fun onCreate(b: Bundle?) {
    super.onCreate(b)
    tts = TextToSpeech(this) {}
    lifecycleScope.launch { prefs.edit { p -> p[TOKEN]?.let { old -> runCatching { Vault.seal(old) }.onSuccess { p[SEALED] = it; p.remove(TOKEN) } } } }
    setContent { MaterialTheme(darkColorScheme(primary = Cyan, background = Color(0xFF050B18), surface = Color(0xFF0B1628))) { Surface(Modifier.fillMaxSize()) { Ui() } } }
  }
  override fun onStop() { super.onStop(); ear?.cancel(); tts.stop(); if (!busy) status = "Ready" }
  override fun onDestroy() { ear?.destroy(); tts.shutdown(); super.onDestroy() }

  private fun online(): Boolean {
    val m = getSystemService(ConnectivityManager::class.java)
    return m.getNetworkCapabilities(m.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
  }
  private fun battery() = getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
  private fun go(i: Intent, ok: String) = try { startActivity(i); ok } catch (e: Exception) { "Android couldn't open that." }

  private fun run(cmd: Cmd): String? = when (cmd) {
    Cmd.Time -> "It's " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date())
    Cmd.Date -> "Today is " + DateFormat.getDateInstance(DateFormat.FULL).format(Date())
    Cmd.Battery -> "Battery is at ${battery()} percent. Android ${Build.VERSION.RELEASE}."
    Cmd.Settings -> go(Intent(Settings.ACTION_SETTINGS), "Opening settings.")
    is Cmd.Web -> go(Intent(Intent.ACTION_VIEW, Uri.parse(cmd.url)), "Opening the website.")
    is Cmd.Dial -> go(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", cmd.number, null)), "Opening the dialer.")
    is Cmd.Alarm -> go(Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, cmd.hour)
      .putExtra(AlarmClock.EXTRA_MINUTES, cmd.minute).putExtra(AlarmClock.EXTRA_MESSAGE, cmd.label), "Sending the alarm to your clock app.")
    is Cmd.Open -> {
      val apps = packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
      val hit = apps.firstOrNull { it.loadLabel(packageManager).toString().equals(cmd.app, true) }
      val i = hit?.let { packageManager.getLaunchIntentForPackage(it.activityInfo.packageName) }
      if (i == null) "I couldn't find an app called ${cmd.app}." else go(i, "Opening ${cmd.app}.")
    }
    Cmd.Ask -> null
  }

  private fun send(text: String) {
    if (text.isBlank() || busy) return
    busy = true; status = "Thinking"
    lifecycleScope.launch {
      try {
        dao.add(Msg(true, text))
        val p = prefs.data.first()
        val reply = run(parse(text)) ?: if (!online()) "AI is unavailable offline. I can still tell time, date and battery, open apps and set alarms."
          else try {
            val history = dao.recent().reversed()
            withContext(Dispatchers.IO) { ask(p[URL_KEY] ?: "", Vault.open(p[SEALED]), history) }
          } catch (e: Exception) { "I couldn't reach the AI. ${e.message}" }
        dao.add(Msg(false, reply))
        tts.setPitch(p[PITCH] ?: 0.7f); tts.setSpeechRate(p[RATE] ?: 0.95f)
        tts.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "r")
      } finally { busy = false; status = "Ready" }
    }
  }

  private fun listen() {
    if (!SpeechRecognizer.isRecognitionAvailable(this)) { status = "Speech recognition unavailable"; return }
    tts.stop(); ear?.destroy()
    ear = SpeechRecognizer.createSpeechRecognizer(this).apply {
      setRecognitionListener(object : RecognitionListener {
        override fun onResults(r: Bundle?) { status = "Ready"; send(r?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: "") }
        override fun onError(e: Int) { status = "Didn't catch that (code $e)" }
        override fun onReadyForSpeech(b: Bundle?) { status = "Listening" }
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(v: Float) {}
        override fun onBufferReceived(b: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onPartialResults(b: Bundle?) {}
        override fun onEvent(t: Int, b: Bundle?) {}
      })
      startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM))
    }
  }

  @Composable private fun Ui() {
    var settings by remember { mutableStateOf(false) }
    val msgs by remember { dao.all() }.collectAsState(emptyList())
    var text by remember { mutableStateOf("") }
    val mic = rememberLauncherForActivityResult(RequestPermission()) { if (it) listen() else status = "Microphone denied" }
    val list = rememberLazyListState()
    LaunchedEffect(msgs.size) { if (msgs.isNotEmpty()) list.scrollToItem(msgs.lastIndex) }
    var net by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { while (true) { net = (if (online()) "Online" else "Offline: AI unavailable") + " · Battery ${battery()}%"; delay(5000) } }
    Column(Modifier.safeDrawingPadding().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text("J.A.R.V.I.S", Modifier.weight(1f), color = Cyan, style = MaterialTheme.typography.titleLarge)
        TextButton({ settings = !settings }) { Text(if (settings) "Back" else "Settings") }
      }
      Text(net, style = MaterialTheme.typography.labelMedium)
      if (settings) { SettingsScreen(); return@Column }
      val spin by rememberInfiniteTransition(label = "core").animateFloat(0f, 360f, infiniteRepeatable(tween(if (status == "Ready") 8000 else 1500, easing = LinearEasing)), label = "spin")
      Canvas(Modifier.size(130.dp).padding(8.dp)) {
        drawCircle(Cyan.copy(alpha = .15f), size.minDimension * .25f)
        drawArc(Cyan, spin, 250f, false, style = Stroke(4.dp.toPx()))
        drawCircle(Cyan.copy(alpha = .5f), size.minDimension * .38f, style = Stroke(1.dp.toPx()))
      }
      Text(status, color = Cyan)
      LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list) {
        items(msgs, key = { it.id }) { Text((if (it.mine) "You: " else "JARVIS: ") + it.text, Modifier.padding(vertical = 6.dp), color = if (it.mine) Color.White else Cyan) }
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(text, { text = it }, Modifier.weight(1f), placeholder = { Text("Type a command") })
        TextButton({ if (!busy) { send(text); text = "" } }) { Text("Send") }
      }
      Button({ mic.launch(Manifest.permission.RECORD_AUDIO) }, Modifier.fillMaxWidth().padding(top = 8.dp).height(64.dp), enabled = !busy) { Text("🎙 TAP TO TALK") }
    }
  }

  @Composable private fun SettingsScreen() {
    var url by remember { mutableStateOf("") }; var token by remember { mutableStateOf("") }
    var pitch by remember { mutableFloatStateOf(0.7f) }; var rate by remember { mutableFloatStateOf(0.95f) }
    var note by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { val p = prefs.data.first(); url = p[URL_KEY] ?: ""; token = Vault.open(p[SEALED]); pitch = p[PITCH] ?: pitch; rate = p[RATE] ?: rate }
    Column {
      OutlinedTextField(url, { url = it }, Modifier.fillMaxWidth(), label = { Text("Backend URL") })
      OutlinedTextField(token, { token = it }, Modifier.fillMaxWidth(), label = { Text("Your app password") }, visualTransformation = PasswordVisualTransformation())
      Text("Voice pitch"); Slider(pitch, { pitch = it }, valueRange = 0.5f..1.5f)
      Text("Speaking speed"); Slider(rate, { rate = it }, valueRange = 0.5f..1.5f)
      Button({ lifecycleScope.launch { note = try {
        val sealed = Vault.seal(token.trim())
        prefs.edit { it[URL_KEY] = url.trim(); it[SEALED] = sealed; it.remove(TOKEN); it[PITCH] = pitch; it[RATE] = rate }; "Saved"
      } catch (e: Exception) { "Couldn't save securely" } } }) { Text("Save") }
      TextButton({ go(Intent("com.android.settings.TTS_SETTINGS"), "") }) { Text("Choose a male voice (phone voice settings)") }
      TextButton({ lifecycleScope.launch { dao.clear(); note = "History cleared" } }) { Text("Clear chat history") }
      Text("The mic is used only after you tap to talk. Your phone's speech service may process audio online.")
      Text(note, color = Cyan)
    }
  }
}

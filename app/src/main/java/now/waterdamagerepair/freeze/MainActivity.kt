package now.waterdamagerepair.freeze

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var opened by mutableIntStateOf(0)
    private var resume by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as App
        if (savedInstanceState == null) app.select(intent.getStringExtra(OPEN_HOME))
        setContent { Frame(app, opened, resume) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        (application as App).select(intent.getStringExtra(OPEN_HOME))
        opened++
    }

    override fun onResume() {
        super.onResume()
        resume++
        (application as App).schedule()
    }
}

class Words(val locale: Locale) {
    val es = locale.language == "es"
    operator fun invoke(en: String, spanish: String) = if (es) spanish else en
    fun date(pattern: String): DateTimeFormatter = DateTimeFormatter.ofPattern(pattern, locale)
}

@Composable
fun Heading(title: String) {
    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.semantics { heading() })
}

@Composable
fun Detail(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun CardBody(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
fun Frame(app: App, opened: Int, resume: Int) {
    val w = Words(LocalConfiguration.current.locales[0])
    val colors = if (isSystemInDarkTheme()) darkColorScheme(primary = Color(0xFF91CDFF),
        surface = Color(0xFF101113), background = Color(0xFF101113), onSurface = Color.White,
        onSurfaceVariant = Color(0xFFCACDD2), outlineVariant = Color(0xFF43474C),
        secondaryContainer = Color(0xFF30343A), onSecondaryContainer = Color.White)
    else lightColorScheme(primary = Color(0xFF076EB3), background = Color.White,
        surface = Color.White, onSurface = Color(0xFF161A1F), onBackground = Color(0xFF161A1F),
        onSurfaceVariant = Color(0xFF545961), outlineVariant = Color(0xFFDCE0E4),
        secondaryContainer = Color(0xFFE6EAED), onSecondaryContainer = Color(0xFF161A1F))
    var tab by rememberSaveable(opened) { mutableIntStateOf(0) }
    var adding by rememberSaveable(opened) { mutableStateOf(false) }
    var info by rememberSaveable(opened) { mutableStateOf(false) }
    var now by remember { mutableStateOf(Instant.now()) }
    val h = app.current
    LaunchedEffect(resume, h?.id) {
        now = Instant.now()
        if (h != null && (h.week == null || h.week.issued < now.minusSeconds(3 * 3600))) app.refresh(h.id)
        while (true) { delay(60000); now = Instant.now() }
    }
    BackHandler(info || adding || tab != 0) {
        when { info -> info = false; adding -> adding = false; else -> tab = 0 }
    }
    MaterialTheme(colorScheme = colors) {
        val pages = listOf(Icons.Rounded.AcUnit to w("Forecast", "Pronóstico"),
            Icons.Rounded.Checklist to w("Prepare", "Preparar"),
            Icons.Rounded.WaterDrop to w("Pipe burst", "Rotura"))
        Scaffold(modifier = Modifier.imePadding(), bottomBar = {
            NavigationBar(containerColor = colors.surface, tonalElevation = 0.dp) {
                pages.forEachIndexed { index, (symbol, label) ->
                    NavigationBarItem(selected = tab == index && !info,
                        onClick = { tab = index; adding = false; info = false },
                        icon = { Icon(symbol, null) }, label = { Text(label) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = colors.secondaryContainer,
                            selectedIconColor = colors.onSurface, selectedTextColor = colors.onSurface))
                }
            }
        }) { pad ->
            Box(Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad), contentAlignment = Alignment.TopCenter) {
                key(tab, h?.id, adding, info, opened) {
                    Column(Modifier.widthIn(max = 590.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp).padding(bottom = 26.dp),
                        verticalArrangement = Arrangement.spacedBy(15.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AcUnit, null, Modifier.size(26.dp))
                            Spacer(Modifier.width(9.dp))
                            Text(stringResource(R.string.app_name), Modifier.weight(1f), fontSize = 21.sp,
                                fontWeight = FontWeight.Bold)
                            IconButton(onClick = { info = !info }) {
                                Icon(if (info) Icons.Rounded.Close else Icons.Rounded.Info,
                                    if (info) w("Close", "Cerrar") else w("About and privacy", "Información y privacidad"))
                            }
                        }
                        if (info) {
                            About(w)
                        } else {
                            if (h != null && !adding) {
                                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    app.homes.forEach { saved ->
                                        FilterChip(selected = saved.id == h.id, onClick = { app.select(saved.id) },
                                            label = { Text(saved.place.zip) })
                                    }
                                    if (app.homes.size < MAX_HOMES) IconButton(onClick = { adding = true; tab = 0 }) {
                                        Icon(Icons.Rounded.Add, w("Add ZIP code", "Añadir código postal"))
                                    }
                                }
                            }
                            when {
                                tab == 1 -> Prepare(app, h, w)
                                tab == 2 -> Burst(h, w)
                                h == null || adding -> AddHome(app, w, { adding = false }, { tab = 2; adding = false })
                                else -> Outlook(app, h, w, now, resume, { tab = 1 })
                            }
                        }
                    }
                }
            }
        }
    }
}

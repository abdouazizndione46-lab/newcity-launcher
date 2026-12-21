package com.newcityrp.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Call
import androidx.compose.foundation.border
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder

// ====== A MODIFIER ======
const val SERVER_NAME = "New City RP"
const val DEFAULT_SERVER = "51.83.49.125:20060"
const val DISCORD_URL = "https://discord.gg/JryXZvRwZ"
const val WEBSITE_URL = "https://stunning-crumble-c2df7e.netlify.app"
const val WHATSAPP_URL = "https://chat.whatsapp.com/Ko2Hv86vTz533Gh5eQp41K"
const val GAME_PACKAGE = "com.rockstargames.gtasa" // package du client SA-MP mobile installé
// ========================

val Crimson = Color(0xFF0D0D0D)
val Pink = Color(0xFFFFC400)
val Green = Color(0xFFFFC400)

data class Info(val name: String, val mode: String, val players: Int, val max: Int, val lang: String = "")

/** État des serveurs interrogés : null = hors ligne (ou pas encore de réponse) */
val serverInfos = mutableStateMapOf<String, Info?>()
/** true pendant qu'un serveur est en cours de vérification */
val serverLoading = mutableStateMapOf<String, Boolean>()

/** Vérifie tous les serveurs donnés en même temps (favoris et Host, en ligne ou non). */
suspend fun checkServers(list: List<String>) {
    list.forEach { serverLoading[it] = true }
    coroutineScope {
        list.map { srv ->
            async {
                val h = srv.substringBefore(":")
                val p = srv.substringAfter(":", "7777").toIntOrNull() ?: 7777
                var result: Info? = null
                var finished = false
                try {
                    result = queryServer(h, p)
                    finished = true
                } finally {
                    if (finished) serverInfos[srv] = result   // pas de résultat si la vérification a été annulée
                    serverLoading[srv] = false
                }
                Unit
            }
        }.forEach { it.await() }
    }
}

/** 2 essais de 0,5 seconde : vérification en 1 seconde au plus, avec une seconde chance si un paquet est perdu. */
suspend fun queryServer(host: String, port: Int): Info? {
    repeat(2) {
        val r = queryOnce(host, port)
        if (r != null) return r
    }
    return null
}

suspend fun queryOnce(host: String, port: Int): Info? = withContext(Dispatchers.IO) {
    try {
        val addr = InetAddress.getByName(host)
        val pkt = ByteArray(11)
        "SAMP".toByteArray().copyInto(pkt)
        addr.address.copyInto(pkt, 4)
        pkt[8] = (port and 0xFF).toByte(); pkt[9] = ((port shr 8) and 0xFF).toByte(); pkt[10] = 'i'.code.toByte()
        DatagramSocket().use { s ->
            s.soTimeout = 500
            s.send(DatagramPacket(pkt, pkt.size, addr, port))
            val buf = ByteArray(1024); val r = DatagramPacket(buf, buf.size); s.receive(r)
            val b = ByteBuffer.wrap(buf, 11, r.length - 11).order(ByteOrder.LITTLE_ENDIAN)
            b.get()
            val p = b.short.toInt() and 0xFFFF; val m = b.short.toInt() and 0xFFFF
            val hb = ByteArray(b.int); b.get(hb)
            val gb = ByteArray(b.int); b.get(gb)
            val lang = try { if (b.remaining() >= 4) { val lb = ByteArray(b.int); b.get(lb); String(lb) } else "" } catch (e: Exception) { "" }
            Info(String(hb), String(gb), p, m, lang)
        }
    } catch (e: Exception) { null }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { App() }
    }

    override fun onStart() {
        super.onStart()
        MusicPlayer.start(this)
    }

    override fun onStop() {
        super.onStop()
        if (!MusicPlayer.keepForPlay) MusicPlayer.stop()
    }
}

@Composable
fun MainApp() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("nc", Context.MODE_PRIVATE) }
    var tab by remember { mutableStateOf(0) } // 0 accueil, 1 serveurs, 2 réglages
    var servers by remember {
        mutableStateOf(prefs.getStringSet("servers", setOf(DEFAULT_SERVER))!!.toList().sorted())
    }
    var favs by remember { mutableStateOf<Set<String>>(prefs.getStringSet("favs", null)?.toSet() ?: servers.toSet()) }
    var selected by remember { mutableStateOf(DEFAULT_SERVER) }

    fun play() {
        if (!isOnline(ctx)) {
            Toast.makeText(ctx, "Pas de connexion Internet : reconnexion en cours...", Toast.LENGTH_LONG).show()
            return
        }
        if ((prefs.getString("nick", "") ?: "").isBlank()) {
            Toast.makeText(ctx, "Écris d’abord ton nom : appuie sur un serveur, puis Nickname.", Toast.LENGTH_LONG).show()
            return
        }
        if (serverInfos[selected] == null) {
            Toast.makeText(ctx, "Serveur hors ligne : connexion impossible.", Toast.LENGTH_LONG).show()
            return
        }
        val pm = ctx.packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val exact = try { pm.getPackageInfo("com.newgamersrp.game", 0); true } catch (e: Exception) { false }
        val app = if (exact) pm.queryIntentActivities(main, 0).firstOrNull { it.activityInfo.packageName == "com.newgamersrp.game" }
        else pm.queryIntentActivities(main, 0).firstOrNull {
            val l = it.loadLabel(pm).toString()
            it.activityInfo.packageName != ctx.packageName &&
                (l.startsWith("SCH", true) || l.contains("SCH SA-MP", true) || l.contains("SCH Community", true))
        }
        if (app == null) {
            Toast.makeText(ctx, "Installe d'abord le SCH SA-MP Launcher", Toast.LENGTH_LONG).show()
            return
        }
        if (!android.provider.Settings.canDrawOverlays(ctx)) {
            Toast.makeText(ctx, "Autorise « Afficher par-dessus les autres applications », puis rappuie sur Play", Toast.LENGTH_LONG).show()
            ctx.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
            return
        }
        MusicPlayer.keepForPlay = true
        try { ctx.startService(Intent(ctx, OverlayService::class.java)) } catch (e: Exception) { MusicPlayer.stop() }
        val pkg = app.activityInfo.packageName
        // 1) connexion directe au serveur (lien samp://) si le launcher le gère
        try {
            val direct = Intent(Intent.ACTION_VIEW, Uri.parse("samp://$selected")).setPackage(pkg)
            ctx.startActivity(direct)
            return
        } catch (e: Exception) { }
        // 2) sinon, ouvre simplement le launcher
        pm.getLaunchIntentForPackage(pkg)?.let {
            it.putExtra("host", selected.substringBefore(":"))
            it.putExtra("port", selected.substringAfter(":", "7777").toIntOrNull() ?: 7777)
            ctx.startActivity(it)
        }
    }

    MaterialTheme {
        Box(Modifier.fillMaxSize()) {
        Image(painterResource(R.drawable.bg), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    0 -> Home(ctx)
                    1 -> ServerList(
                        servers, selected, { selected = it },
                        { new ->
                            servers = (servers + new).distinct().sorted()
                            prefs.edit().putStringSet("servers", servers.toSet()).apply()
                            favs = favs + new
                            prefs.edit().putStringSet("favs", favs).apply()
                        },
                        { rem ->
                            servers = servers - rem
                            prefs.edit().putStringSet("servers", servers.toSet()).apply()
                            favs = favs - rem
                            prefs.edit().putStringSet("favs", favs).apply()
                            if (selected == rem) selected = servers.firstOrNull() ?: DEFAULT_SERVER
                        },
                        { srv, _ -> selected = srv; play() },
                        favs,
                        { st ->
                            favs = if (st in favs) favs - st else favs + st
                            prefs.edit().putStringSet("favs", favs).apply()
                        }
                    )
                    else -> SettingsScreen(prefs)
                }
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(Crimson).border(1.dp, Pink, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton({ tab = 0 }) { Icon(Icons.Filled.Home, null, tint = Pink) }
                Box(Modifier.size(56.dp).clip(CircleShape).background(Brush.verticalGradient(listOf(Color(0xFFFFE066), Color(0xFFFFB800)))).clickable { if (tab != 1) tab = 1 else play() }, Alignment.Center) {
                    Icon(Icons.Filled.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(32.dp))
                }
                IconButton({ tab = 2 }) { Icon(Icons.Filled.Settings, null, tint = Pink) }
            }
        }
        if (tab != 1) Header(Modifier.align(Alignment.TopEnd))
        }
    }
}

@Composable
fun PinkButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(
        Modifier.width(250.dp).padding(vertical = 6.dp).height(54.dp).clip(RoundedCornerShape(27.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFFFE066), Color(0xFFFFB800))))
            .clickable { onClick() },
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Color.Black, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 18.sp)
    }
}

@Composable
fun Home(ctx: Context) {
    fun open(u: String) = ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)))
    val shape = RoundedCornerShape(16.dp)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(16.dp))
        Image(
            painterResource(R.drawable.icon), null, contentScale = ContentScale.Fit,
            modifier = Modifier.size(170.dp).clip(RoundedCornerShape(26.dp))
        )
        Spacer(Modifier.height(8.dp))
        Text("NEW CITY", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 28.sp)
        Text("RolePlay", color = Pink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(40.dp))
        Text("Links", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
        Divider(Modifier.width(250.dp).padding(top = 6.dp, bottom = 10.dp), color = Pink, thickness = 3.dp)
        PinkButton("DISCORD", Icons.Filled.Face) { open(DISCORD_URL) }
        PinkButton("WEBSITE", Icons.Filled.Star) { open(WEBSITE_URL) }
        PinkButton("WHATSAPP", Icons.Filled.Call) { open(WHATSAPP_URL) }
        Spacer(Modifier.height(8.dp))
    }
}

@OptIn(androidx.compose.material.ExperimentalMaterialApi::class)
@Composable
fun ServerList(servers: List<String>, selected: String, onSelect: (String) -> Unit, onAdd: (String) -> Unit, onDelete: (String) -> Unit, onConnect: (String, String) -> Unit, favs: Set<String>, onToggleFav: (String) -> Unit) {
    val ctxL = LocalContext.current
    val prefsL = remember { ctxL.getSharedPreferences("nc", Context.MODE_PRIVATE) }
    var detail by remember { mutableStateOf<String?>(null) }
    val infos = serverInfos
    val loading = serverLoading
    var nick by remember { mutableStateOf(prefsL.getString("nick", "") ?: "") }
    var refreshKey by remember { mutableStateOf(0) }
    var refreshing by remember { mutableStateOf(false) }
    val scopeR = rememberCoroutineScope()
    val pullState = rememberPullRefreshState(refreshing, {
        refreshing = true
        refreshKey++
        scopeR.launch { kotlinx.coroutines.delay(1000); refreshing = false }
    })
    LaunchedEffect(refreshKey) { checkServers(servers) }          // à l'ouverture et à chaque actualisation : tous les serveurs
    LaunchedEffect(servers) {                                     // serveur ajouté : on le vérifie
        val fresh = servers.filter { !infos.containsKey(it) && loading[it] != true }
        if (fresh.isNotEmpty()) checkServers(fresh)
    }
    var toDelete by remember { mutableStateOf<String?>(null) }
    val base = LocalViewConfiguration.current
    val longPress2s = remember(base) {
        object : ViewConfiguration by base {
            override val longPressTimeoutMillis: Long = 1000L
        }
    }
    var search by remember { mutableStateOf("") }
    var favTab by remember { mutableStateOf(true) }
    var showAdd by remember { mutableStateOf(false) }
    var addText by remember { mutableStateOf("") }
    var addError by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(Modifier.align(Alignment.CenterHorizontally)) {
            listOf("Favo..." to true, "Host..." to false).forEach { (t, f) ->
                Text(t, color = Color.White, modifier = Modifier.clip(RoundedCornerShape(8.dp))
                    .background(if (favTab == f) Color(0xFF444444) else Color(0xFF1A1A1A))
                    .clickable { favTab = f }.padding(horizontal = 18.dp, vertical = 6.dp))
            }
        }
        OutlinedTextField(search, { search = it }, placeholder = { Text("Search", color = Color.Gray) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).background(Color(0xDD000000), RoundedCornerShape(8.dp)),
            colors = TextFieldDefaults.outlinedTextFieldColors(textColor = Color.White, focusedBorderColor = Pink, unfocusedBorderColor = Color(0x99FFC400)))
        CompositionLocalProvider(LocalViewConfiguration provides longPress2s) {
        Box(Modifier.weight(1f).fillMaxWidth().pullRefresh(pullState)) {
        LazyColumn(Modifier.fillMaxSize()) {
            items(servers.filter { (it.contains(search.trim(), true) || (infos[it]?.name?.contains(search.trim(), true) == true)) && (it in favs) == favTab }, key = { it }) { s ->
                val (h, p) = s.split(":").let { it[0] to it.getOrElse(1) { "7777" } }
                val isLoading = loading[s] == true || !infos.containsKey(s)
                val info = if (isLoading) null else infos[s]
                val done = !isLoading
                val shape = RoundedCornerShape(12.dp)
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(shape)
                    .background(Color(0xDD000000))
                    .border(if (s == selected) 2.dp else 1.dp, if (s == selected) Pink else Color(0x66FFC400), shape)
                    .pointerInput(s) { detectTapGestures(onTap = { onSelect(s); detail = s }, onLongPress = { toDelete = s }) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Padlock(
                        open = info != null,
                        color = when {
                            info != null -> Color(0xFF39FF14)   // en ligne : ouvert, vert
                            done -> Color(0xFFFF3B30)           // hors ligne : fermé, rouge
                            else -> Color(0xFF9E9E9E)           // vérification en cours : fermé, gris
                        },
                        modifier = Modifier.size(30.dp).padding(end = 8.dp)
                    )
                    Column(Modifier.weight(1f)) {
                    Text(info?.name ?: if (done) "Hors ligne (serveur éteint ou injoignable)" else "Loading...", color = Green, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Address: $s", color = Green, fontSize = 11.sp)
                    Text("Gamemode: ${info?.mode ?: "Mobile / PC"}", color = Green, fontSize = 11.sp)
                    Text("Players: ${info?.players ?: 0} / ${info?.max ?: 0}", color = Green, fontSize = 11.sp)
                    }
                    Icon(
                        Icons.Filled.Star, null,
                        tint = if (s in favs) Pink else Color(0xFF777777),
                        modifier = Modifier.size(34.dp).clip(CircleShape).clickable { onToggleFav(s) }.padding(4.dp)
                    )
                }
            }
        }
        PullRefreshIndicator(refreshing, pullState, Modifier.align(Alignment.TopCenter), backgroundColor = Color(0xFF101010), contentColor = Pink)
        }
        }
        Button({ showAdd = true }, colors = ButtonDefaults.buttonColors(backgroundColor = Pink),
            modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("+ Add Server", color = Color.Black) }
    }
    detail?.let { srv ->
        val inf = infos[srv]
        val lang = inf?.lang?.takeIf { it.isNotBlank() } ?: "English"
        androidx.compose.ui.window.Dialog(onDismissRequest = { detail = null }) {
            val cardShape = RoundedCornerShape(14.dp)
            Column(
                Modifier.fillMaxWidth().clip(cardShape).background(Color(0xF2101010)).border(2.dp, Pink, cardShape).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(inf?.name ?: "Hors ligne", color = Pink, fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Center)
                Divider(Modifier.padding(vertical = 8.dp), color = Pink)
                Text("Address: $srv", color = Color.White, fontSize = 13.sp)
                Text("Players: ${inf?.players ?: 0} / ${inf?.max ?: 0}", color = Color.White, fontSize = 13.sp)
                Text("Gamemode: ${inf?.mode ?: "Mobile / PC"}", color = Color.White, fontSize = 13.sp)
                Text("Language: $lang", color = Color.White, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    nick, { nick = it; prefsL.edit().putString("nick", it).apply() },
                    placeholder = { Text("Nickname...", color = Color.LightGray) }, singleLine = true,
                    colors = TextFieldDefaults.outlinedTextFieldColors(textColor = Color.White, focusedBorderColor = Pink, unfocusedBorderColor = Color(0x99FFC400))
                )
                Spacer(Modifier.height(12.dp))
                if (inf == null) {
                    Text(
                        if (infos.containsKey(srv)) "Serveur hors ligne : connexion impossible." else "Vérification du serveur...",
                        color = Pink, fontSize = 13.sp, textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                }
                if (inf != null && nick.isBlank()) {
                    Text("Écris d’abord ton nom pour pouvoir te connecter.", color = Pink, fontSize = 13.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Button({ toDelete = srv; detail = null }, colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFF333333))) {
                        Text("Delete", color = Color.White)
                    }
                    Button({ detail = null; onConnect(srv, nick) }, enabled = inf != null && nick.isNotBlank(), colors = ButtonDefaults.buttonColors(backgroundColor = Pink, disabledBackgroundColor = Color(0xFF555555))) {
                        Text("Connect", color = Color.Black)
                    }
                }
            }
        }
    }
    toDelete?.let { srv ->
        AlertDialog(
            onDismissRequest = { toDelete = null }, backgroundColor = Crimson,
            title = { Text("Supprimer ce serveur ?", color = Color.White) },
            text = { Text(srv, color = Pink) },
            confirmButton = {
                Button({ onDelete(srv); toDelete = null }, colors = ButtonDefaults.buttonColors(backgroundColor = Pink)) {
                    Text("Supprimer", color = Color.Black)
                }
            },
            dismissButton = {
                Button({ toDelete = null }, colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFF333333))) {
                    Text("Laisser", color = Color.White)
                }
            }
        )
    }
    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false; addError = false }, backgroundColor = Crimson,
            title = { Text("Add Server", color = Color.White) },
            text = {
                Column {
                    OutlinedTextField(
                        addText, { addText = it; addError = false },
                        placeholder = { Text("51.83.49.125:20060", color = Color.LightGray) },
                        singleLine = true,
                        colors = TextFieldDefaults.outlinedTextFieldColors(textColor = Color.White)
                    )
                    if (addError) {
                        Spacer(Modifier.height(8.dp))
                        Text("Votre code n\u2019est pas compl\u00e9t\u00e9. Ziza vous souhaite une bienvenue.\nFormat : adresse IP (ou nom de domaine), puis : et le port. Ex. 51.83.49.125:20060", color = Pink, fontSize = 13.sp)
                    }
                }
            },
            confirmButton = {
                Button({
                    val t = addText.trim()
                    val oct = """(25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)"""
                    val portRx = """([1-9]\d{0,3}|[1-5]\d{4}|6[0-4]\d{3}|65[0-4]\d{2}|655[0-2]\d|6553[0-5])"""
                    val ipRx = Regex("^" + oct + "\\." + oct + "\\." + oct + "\\." + oct + ":" + portRx + "$")
                    val hostRx = Regex("""^([A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?\.)+[A-Za-z]{2,}:""" + portRx + "$")
                    if (ipRx.matches(t) || hostRx.matches(t)) {
                        onAdd(t); addText = ""; addError = false; showAdd = false
                    } else {
                        addError = true
                    }
                }, colors = ButtonDefaults.buttonColors(backgroundColor = Pink)) { Text("+ Add Server", color = Color.Black) }
            }
        )
    }
}

@Composable
fun SettingsScreen(prefs: android.content.SharedPreferences) {
    val toggles = listOf(
        "System Keyboard", "Voice Chat", "Display FPS", "Chat Timestamp", "Full Screen Mode",
        "CLEO Scripts", "AML Scripts", "MonetLoader Scripts", "ModLoader", "Modify Game Files"
    )
    var full by remember { mutableStateOf(prefs.getBoolean("full", true)) }
    var strings by remember { mutableStateOf(prefs.getInt("chatStrings", 5)) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Settings", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        Divider(Modifier.padding(vertical = 8.dp), color = Color(0xFFFFC400))
        var vol by remember { mutableStateOf(prefs.getInt("volume", 100)) }
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Volume de la musique", color = Color.White, fontSize = 13.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button({
                    vol = (vol - 10).coerceAtLeast(0)
                    prefs.edit().putInt("volume", vol).apply(); MusicPlayer.changeLevel(vol / 100f)
                }) { Text("−") }
                Text("  $vol %  ", color = Color.White)
                Button({
                    vol = (vol + 10).coerceAtMost(100)
                    prefs.edit().putInt("volume", vol).apply(); MusicPlayer.changeLevel(vol / 100f)
                }) { Text("+") }
            }
        }
        toggles.forEachIndexed { i, label ->
            var on by remember { mutableStateOf(prefs.getBoolean("t$i", i < 2)) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = Color.White, fontSize = 13.sp)
                Switch(on, { on = it; prefs.edit().putBoolean("t$i", it).apply() },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFD070F0)))
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Game Files Type", color = Color.White, fontSize = 13.sp)
            Row {
                listOf("FULL" to true, "LITE" to false).forEach { (t, f) ->
                    Text(t, color = Color.White, modifier = Modifier.clip(RoundedCornerShape(8.dp))
                        .background(if (full == f) Crimson else Color(0xFF333333))
                        .clickable { full = f; prefs.edit().putBoolean("full", f).apply() }
                        .padding(horizontal = 14.dp, vertical = 6.dp))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Chat Strings", color = Color.White, fontSize = 13.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button({ if (strings > 1) strings--; prefs.edit().putInt("chatStrings", strings).apply() }) { Text("-") }
                Text("  $strings  ", color = Color.White)
                Button({ strings++; prefs.edit().putInt("chatStrings", strings).apply() }) { Text("+") }
            }
        }
        listOf("Chat Pos" to ("100" to "10"), "Chat Size" to ("400" to "150")).forEach { (label, d) ->
            var a by remember { mutableStateOf(prefs.getString(label + "a", d.first)!!) }
            var b by remember { mutableStateOf(prefs.getString(label + "b", d.second)!!) }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = Color.White, fontSize = 13.sp)
                Row {
                    OutlinedTextField(a, { a = it; prefs.edit().putString(label + "a", it).apply() }, singleLine = true,
                        modifier = Modifier.width(80.dp), colors = TextFieldDefaults.outlinedTextFieldColors(textColor = Color.White))
                    Spacer(Modifier.width(6.dp))
                    OutlinedTextField(b, { b = it; prefs.edit().putString(label + "b", it).apply() }, singleLine = true,
                        modifier = Modifier.width(80.dp), colors = TextFieldDefaults.outlinedTextFieldColors(textColor = Color.White))
                }
            }
        }
    }
}


@Composable
fun App() {
    val appCtx = LocalContext.current
    var ready by rememberSaveable { mutableStateOf(false) }
    var welcomeOk by rememberSaveable { mutableStateOf(false) }
    var offline by remember { mutableStateOf(false) }
    // Surveille Internet : 2 contrôles de suite (1 s d'écart) évitent de réagir à une micro-coupure
    LaunchedEffect(Unit) {
        var bad = 0
        var good = 0
        while (true) {
            if (isOnline(appCtx)) { good++; bad = 0 } else { bad++; good = 0 }
            if (bad >= 2) offline = true
            if (good >= 2) offline = false
            kotlinx.coroutines.delay(1000)
        }
    }
    MaterialTheme {
        Box(Modifier.fillMaxSize()) {
            if (!ready) Splash { ready = true } else if (!welcomeOk) WelcomeDialog { welcomeOk = true } else MainApp()
            // Plus d'Internet : écran d'attente par-dessus l'application, qui disparaît quand la connexion revient
            if (ready && welcomeOk && offline) NoInternetScreen()
        }
    }
}

/** Texte en haut à droite, à la place de « SCH: Underground Launcher / Copyright Alyn_SAMPMOBILE ». */
@Composable
fun Header(modifier: Modifier) {
    Column(modifier.padding(top = 4.dp, end = 8.dp), horizontalAlignment = Alignment.End) {
        Text("New City: Launcher", color = Color(0xCCFFFFFF), fontSize = 8.sp)
        Text("Copyright \u00a9 @Ziza_Ndione", color = Color(0xCCFFFFFF), fontSize = 8.sp)
    }
}

fun isOnline(ctx: Context): Boolean {
    return try {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } catch (e: Exception) { false }
}

/** Écran de démarrage : reste bloqué tant qu'il n'y a pas de connexion Internet, comme le SCH Launcher. */
@Composable
fun Splash(onReady: () -> Unit) {
    val ctx = LocalContext.current
    var online by remember { mutableStateOf(true) }
    var waitedMs by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            val ok = isOnline(ctx)
            online = ok
            if (ok) waitedMs += 500
            if (ok && waitedMs >= 3000) { onReady(); break }
            kotlinx.coroutines.delay(500)
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Image(painterResource(R.drawable.bg), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Color(0x99000000)))
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painterResource(R.drawable.newcity_logo), null, contentScale = ContentScale.Fit,
                modifier = Modifier.size(150.dp).clip(RoundedCornerShape(22.dp))
            )
            Spacer(Modifier.height(10.dp))
            Text("New City Community", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("Mobile", color = Color(0xAAFFFFFF), fontSize = 10.sp)
            Spacer(Modifier.height(40.dp))
            Text(
                if (online) "V\u00c9RIFICATION EN COURS, PATIENTE..." else "PAS DE CONNEXION INTERNET, PATIENTE...",
                color = if (online) Color(0xCCFFFFFF) else Color(0xFFFF6B60), fontSize = 11.sp
            )
            Spacer(Modifier.height(14.dp))
            val barModifier = Modifier.width(220.dp).height(6.dp).clip(RoundedCornerShape(3.dp))
            if (online) {
                // connecté : la barre se remplit en doré
                val prog by animateFloatAsState(minOf(waitedMs / 3000f, 1f), tween(500), label = "splash")
                LinearProgressIndicator(progress = prog, color = Pink, backgroundColor = Color(0x44FFFFFF), modifier = barModifier)
            } else {
                // bloqué sans Internet : barre rouge qui attend
                LinearProgressIndicator(color = Color(0xFFFF3B30), backgroundColor = Color(0x44FFFFFF), modifier = barModifier)
            }
        }
        Text(
            "New City Launcher v1.0.0", color = Color.White, fontSize = 12.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp)
                .clip(RoundedCornerShape(16.dp)).background(Color(0x995A6080)).padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}


/** Fenêtre affichée avant l'accueil : on appuie sur OK pour y accéder. */
@Composable
fun WelcomeDialog(onOk: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Image(painterResource(R.drawable.bg), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Color(0x99000000)))
        Column(
            Modifier.align(Alignment.Center).padding(horizontal = 22.dp).fillMaxWidth()
                .clip(shape).background(Color(0xF2101010)).border(2.dp, Pink, shape).padding(18.dp)
        ) {
            Text("Attention", color = Pink, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Spacer(Modifier.height(12.dp))
            Text(
                "Remerciements sp\u00e9ciaux aux personnes suivantes :\n" +
                    "- Alyn SA-MP Mobile\n- RevTer\n- zkaaa\n\n" +
                    "*Si vous volez ce client, vous br\u00fblerez en enfer sans limite de temps.\n\n" +
                    "Ziza vous souhaite la bienvenue sur New City.",
                color = Color.White, fontSize = 14.sp, lineHeight = 20.sp
            )
            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                Button(onOk, colors = ButtonDefaults.buttonColors(backgroundColor = Pink), shape = RoundedCornerShape(20.dp)) {
                    Text("OK", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}


/** Cadenas dessiné : ouvert quand le serveur est en ligne, fermé quand il est hors ligne. */
@Composable
fun Padlock(open: Boolean, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.13f
        val lift = if (open) h * 0.16f else 0f
        // corps
        drawRoundRect(
            color, topLeft = Offset(w * 0.12f, h * 0.46f),
            size = Size(w * 0.76f, h * 0.48f), cornerRadius = CornerRadius(w * 0.1f)
        )
        // anse
        drawArc(
            color, startAngle = 180f, sweepAngle = 180f, useCenter = false,
            topLeft = Offset(w * 0.27f, h * 0.06f - lift), size = Size(w * 0.46f, h * 0.5f),
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
        drawLine(color, Offset(w * 0.27f, h * 0.31f - lift), Offset(w * 0.27f, h * 0.46f), strokeWidth = sw, cap = StrokeCap.Round)
        if (!open) {
            drawLine(color, Offset(w * 0.73f, h * 0.31f), Offset(w * 0.73f, h * 0.46f), strokeWidth = sw, cap = StrokeCap.Round)
        } else {
            drawLine(color, Offset(w * 0.73f, h * 0.31f - lift), Offset(w * 0.73f, h * 0.36f - lift), strokeWidth = sw, cap = StrokeCap.Round)
        }
    }
}


/** Écran affiché quand la connexion Internet est perdue : il attend, puis l'application reprend là où elle était. */
@Composable
fun NoInternetScreen() {
    Box(Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) { detectTapGestures { } }) {
        Image(painterResource(R.drawable.bg), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Color(0x99000000)))
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painterResource(R.drawable.newcity_logo), null, contentScale = ContentScale.Fit,
                modifier = Modifier.size(150.dp).clip(RoundedCornerShape(22.dp))
            )
            Spacer(Modifier.height(10.dp))
            Text("New City Community", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("Mobile", color = Color(0xAAFFFFFF), fontSize = 10.sp)
            Spacer(Modifier.height(40.dp))
            Text("PAS DE CONNEXION INTERNET, PATIENTE...", color = Color(0xFFFF6B60), fontSize = 11.sp)
            Spacer(Modifier.height(14.dp))
            LinearProgressIndicator(
                color = Color(0xFFFF3B30), backgroundColor = Color(0x44FFFFFF),
                modifier = Modifier.width(220.dp).height(6.dp).clip(RoundedCornerShape(3.dp))
            )
            Spacer(Modifier.height(12.dp))
            Text("L\u2019application reprend d\u00e8s que le r\u00e9seau revient.", color = Color(0xAAFFFFFF), fontSize = 10.sp)
        }
        Text(
            "New City Launcher v1.0.0", color = Color.White, fontSize = 12.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp)
                .clip(RoundedCornerShape(16.dp)).background(Color(0x995A6080)).padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

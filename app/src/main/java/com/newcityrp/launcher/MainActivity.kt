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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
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

data class Info(val name: String, val mode: String, val players: Int, val max: Int)

suspend fun queryServer(host: String, port: Int): Info? = withContext(Dispatchers.IO) {
    try {
        val addr = InetAddress.getByName(host)
        val pkt = ByteArray(11)
        "SAMP".toByteArray().copyInto(pkt)
        addr.address.copyInto(pkt, 4)
        pkt[8] = (port and 0xFF).toByte(); pkt[9] = ((port shr 8) and 0xFF).toByte(); pkt[10] = 'i'.code.toByte()
        DatagramSocket().use { s ->
            s.soTimeout = 2500
            s.send(DatagramPacket(pkt, pkt.size, addr, port))
            val buf = ByteArray(1024); val r = DatagramPacket(buf, buf.size); s.receive(r)
            val b = ByteBuffer.wrap(buf, 11, r.length - 11).order(ByteOrder.LITTLE_ENDIAN)
            b.get()
            val p = b.short.toInt() and 0xFFFF; val m = b.short.toInt() and 0xFFFF
            val hb = ByteArray(b.int); b.get(hb)
            val gb = ByteArray(b.int); b.get(gb)
            Info(String(hb), String(gb), p, m)
        }
    } catch (e: Exception) { null }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { App() }
    }
}

@Composable
fun App() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("nc", Context.MODE_PRIVATE) }
    var tab by remember { mutableStateOf(0) } // 0 accueil, 1 serveurs, 2 réglages
    var servers by remember {
        mutableStateOf(prefs.getStringSet("servers", setOf(DEFAULT_SERVER))!!.toList().sorted())
    }
    var selected by remember { mutableStateOf(DEFAULT_SERVER) }

    fun play() {
        val i = ctx.packageManager.getLaunchIntentForPackage(GAME_PACKAGE)
        if (i == null) {
            Toast.makeText(ctx, "Client SA-MP introuvable", Toast.LENGTH_LONG).show()
        } else {
            val (h, p) = selected.split(":").let { it[0] to it.getOrElse(1) { "7777" } }
            i.putExtra("host", h); i.putExtra("port", p.toInt())
            ctx.startActivity(i)
        }
    }

    MaterialTheme {
        Box(Modifier.fillMaxSize()) {
        Image(painterResource(R.drawable.bg), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    0 -> Home(ctx)
                    1 -> ServerList(servers, selected, { selected = it }) { new ->
                        servers = (servers + new).distinct().sorted()
                        prefs.edit().putStringSet("servers", servers.toSet()).apply()
                    }
                    else -> SettingsScreen(prefs)
                }
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(Crimson).border(1.dp, Pink, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton({ tab = if (tab == 1) 0 else 1 }) { Icon(Icons.Filled.Home, null, tint = Pink) }
                Box(Modifier.size(56.dp).clip(CircleShape).background(Brush.verticalGradient(listOf(Color(0xFFFFE066), Color(0xFFFFB800)))).clickable { play() }, Alignment.Center) {
                    Icon(Icons.Filled.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(32.dp))
                }
                IconButton({ tab = 2 }) { Icon(Icons.Filled.Settings, null, tint = Pink) }
            }
        }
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(40.dp))
        Image(
            painterResource(R.drawable.icon), null, contentScale = ContentScale.Fit,
            modifier = Modifier.size(170.dp).clip(RoundedCornerShape(26.dp))
        )
        Spacer(Modifier.height(14.dp))
        Text("NEW CITY", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 28.sp)
        Text("RolePlay", color = Pink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Spacer(Modifier.height(60.dp))
        Text("Links", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
        Divider(Modifier.width(250.dp).padding(top = 6.dp, bottom = 10.dp), color = Pink, thickness = 3.dp)
        PinkButton("DISCORD", Icons.Filled.Face) { open(DISCORD_URL) }
        PinkButton("WEBSITE", Icons.Filled.Star) { open(WEBSITE_URL) }
        PinkButton("WHATSAPP", Icons.Filled.Call) { open(WHATSAPP_URL) }
    }
}

@Composable
fun ServerList(servers: List<String>, selected: String, onSelect: (String) -> Unit, onAdd: (String) -> Unit) {
    var search by remember { mutableStateOf("") }
    var favTab by remember { mutableStateOf(true) }
    var showAdd by remember { mutableStateOf(false) }
    var addText by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(Modifier.align(Alignment.CenterHorizontally)) {
            listOf("Favs..." to true, "Host..." to false).forEach { (t, f) ->
                Text(t, color = Color.White, modifier = Modifier.clip(RoundedCornerShape(8.dp))
                    .background(if (favTab == f) Color(0xFF444444) else Color(0xFF1A1A1A))
                    .clickable { favTab = f }.padding(horizontal = 18.dp, vertical = 6.dp))
            }
        }
        OutlinedTextField(search, { search = it }, placeholder = { Text("Search", color = Color.Gray) },
            singleLine = true, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            colors = TextFieldDefaults.outlinedTextFieldColors(textColor = Color.White))
        LazyColumn(Modifier.weight(1f)) {
            items(servers.filter { it.contains(search, true) }) { s ->
                val (h, p) = s.split(":").let { it[0] to it.getOrElse(1) { "7777" } }
                var info by remember { mutableStateOf<Info?>(null) }
                var done by remember { mutableStateOf(false) }
                LaunchedEffect(s) { info = queryServer(h, p.toInt()); done = true }
                Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)
                    .background(if (s == selected) Color(0x44FFFFFF) else Color.Transparent)
                    .clickable { onSelect(s) }.padding(6.dp)) {
                    Text(info?.name ?: if (done) "Hors ligne" else "Loading...", color = Green, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Address: $s", color = Green, fontSize = 11.sp)
                    Text("Gamemode: ${info?.mode ?: "Mobile / PC"}", color = Green, fontSize = 11.sp)
                    Text("Players: ${info?.players ?: 0} / ${info?.max ?: 0}", color = Green, fontSize = 11.sp)
                }
            }
        }
        Button({ showAdd = true }, colors = ButtonDefaults.buttonColors(backgroundColor = Pink),
            modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("+ Add Server", color = Color.Black) }
    }
    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false }, backgroundColor = Crimson,
            title = { Text("Add Server", color = Color.White) },
            text = { OutlinedTextField(addText, { addText = it }, placeholder = { Text("HOST:PORT...", color = Color.LightGray) },
                singleLine = true, colors = TextFieldDefaults.outlinedTextFieldColors(textColor = Color.White)) },
            confirmButton = {
                Button({
                    val t = addText.trim()
                    if (t.isNotEmpty()) onAdd(if (t.contains(":")) t else "$t:7777")
                    addText = ""; showAdd = false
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

package com.picxy.dialer

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.app.role.RoleManager
import android.os.Bundle
import android.provider.CallLog
import android.provider.ContactsContract
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.picxy.dialer.ui.theme.PicxyColors
import com.picxy.dialer.ui.theme.PicxyDialerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class DialerTab { KEYPAD, RECENTS, CONTACTS }

data class CallItem(val number: String, val date: Long, val duration: Long, val type: Int)
data class ContactItem(val name: String, val number: String)

private fun hasPerm(context: Context, p: String) =
    ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

private fun loadCalls(context: Context): List<CallItem> {
    val out = mutableListOf<CallItem>()
    context.contentResolver.query(
        CallLog.Calls.CONTENT_URI,
        arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.DATE, CallLog.Calls.DURATION, CallLog.Calls.TYPE),
        null, null, "${CallLog.Calls.DATE} DESC LIMIT 100"
    )?.use { c ->
        val n = c.getColumnIndex(CallLog.Calls.NUMBER)
        val d = c.getColumnIndex(CallLog.Calls.DATE)
        val u = c.getColumnIndex(CallLog.Calls.DURATION)
        val t = c.getColumnIndex(CallLog.Calls.TYPE)
        while (c.moveToNext()) {
            out += CallItem(
                number = c.getString(n) ?: "?",
                date = c.getLong(d),
                duration = c.getLong(u),
                type = c.getInt(t)
            )
        }
    }
    return out
}

private fun loadContacts(context: Context): List<ContactItem> {
    val out = mutableListOf<ContactItem>()
    context.contentResolver.query(
        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
        arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        ),
        null, null,
        "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} COLLATE NOCASE ASC"
    )?.use { c ->
        val n = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
        val num = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
        while (c.moveToNext()) {
            out += ContactItem(c.getString(n) ?: "?", c.getString(num) ?: "?")
        }
    }
    return out
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            PicxyDialerTheme {
                DialerApp()
            }
        }
    }
}

@Composable
fun DialerApp() {
    val context = LocalContext.current
    var tab by remember { mutableStateOf(DialerTab.KEYPAD) }
    var number by remember { mutableStateOf("") }
    var granted by remember {
        mutableStateOf(
            hasPerm(context, Manifest.permission.READ_CONTACTS) &&
                hasPerm(context, Manifest.permission.READ_CALL_LOG) &&
                hasPerm(context, Manifest.permission.CALL_PHONE)
        )
    }
    var pendingCall by remember { mutableStateOf<String?>(null) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = hasPerm(context, Manifest.permission.READ_CONTACTS) &&
            hasPerm(context, Manifest.permission.READ_CALL_LOG) &&
            hasPerm(context, Manifest.permission.CALL_PHONE)
        val pending = pendingCall
        if (hasPerm(context, Manifest.permission.CALL_PHONE) && pending != null) {
            pendingCall = null
            runCatching {
                context.startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:${pending.trim()}")))
            }
        }
    }

    LaunchedEffect(Unit) {
        // Contacts + call-log are requested up front; CALL_PHONE is requested
        // only when the user actually places a call (rationale first).
        if (!hasPerm(context, Manifest.permission.READ_CONTACTS) || !hasPerm(context, Manifest.permission.READ_CALL_LOG)) {
            permLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.READ_CALL_LOG))
        }
    }

    var showRationale by remember { mutableStateOf(false) }
    val prefs = remember { context.getSharedPreferences("dialer_state", Context.MODE_PRIVATE) }
    var favs by remember { mutableStateOf(prefs.getStringSet("favorites", emptySet()) ?: emptySet()) }
    val roleManager = remember(context) {
        if (Build.VERSION.SDK_INT >= 29) context.getSystemService(RoleManager::class.java) else null
    }
    var isDefaultDialer by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= 29) roleManager?.isRoleHeld(RoleManager.ROLE_DIALER) == true
            else true
        )
    }
    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (Build.VERSION.SDK_INT >= 29) {
            isDefaultDialer = roleManager?.isRoleHeld(RoleManager.ROLE_DIALER) == true
        }
    }

    fun call(target: String) {
        if (target.isBlank()) return
        if (!hasPerm(context, Manifest.permission.CALL_PHONE)) {
            pendingCall = target
            showRationale = true
            return
        }
        runCatching {
            context.startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:${target.trim()}")))
        }
    }

    val glassBackdrop = rememberLayerBackdrop {
        drawRect(PicxyColors.PureBlack)
        drawContent()
    }

    Box(modifier = Modifier.fillMaxSize().background(PicxyColors.PureBlack)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(glassBackdrop)
                .background(PicxyColors.PureBlack)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = 78.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("PICXY DIALER", style = MaterialTheme.typography.labelMedium, color = PicxyColors.TextSecondary)
                if (Build.VERSION.SDK_INT >= 29 && roleManager != null && !isDefaultDialer) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(PicxyColors.SurfaceElevated)
                            .clickable {
                                runCatching { roleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER)) }
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text("Set as default", style = MaterialTheme.typography.labelSmall, color = PicxyColors.PureWhite)
                    }
                }
            }
            Box(modifier = Modifier.fillMaxSize()) {
                when (tab) {
                    DialerTab.KEYPAD -> Dialpad(
                        number = number,
                        onKey = { number += it },
                        onBackspace = { number = number.dropLast(1) },
                        onCall = { call(number) }
                    )
                    DialerTab.RECENTS -> Recents(onCall = { call(it) })
                    DialerTab.CONTACTS -> ContactsList(
                        favs = favs,
                        onToggleFav = { n ->
                            val next = if (favs.contains(n)) favs - n else favs + n
                            favs = next
                            prefs.edit().putStringSet("favorites", next).apply()
                        },
                        onCall = { call(it) }
                    )
                }
            }
        }

        if (showRationale) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PicxyColors.PureBlack.copy(alpha = 0.6f))
                    .clickable { showRationale = false },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 32.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(PicxyColors.SurfaceDark)
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Why we ask", style = MaterialTheme.typography.titleMedium, color = PicxyColors.PureWhite)
                    Text(
                        "PICXY Dialer needs the phone permission to place calls. Contacts and call history are read-only and stay on this device \u2014 nothing is ever uploaded.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PicxyColors.TextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(PicxyColors.PureWhite)
                                .clickable {
                                    showRationale = false
                                    permLauncher.launch(arrayOf(Manifest.permission.CALL_PHONE))
                                }
                                .padding(horizontal = 16.dp, vertical = 9.dp)
                        ) {
                            Text("Continue", style = MaterialTheme.typography.labelMedium, color = PicxyColors.PureBlack)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(PicxyColors.SurfaceElevated)
                                .clickable {
                                    showRationale = false
                                    pendingCall = null
                                }
                                .padding(horizontal = 16.dp, vertical = 9.dp)
                        ) {
                            Text("Not now", style = MaterialTheme.typography.labelMedium, color = PicxyColors.TextSecondary)
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .drawBackdrop(
                    backdrop = glassBackdrop,
                    shape = { RoundedCornerShape(26.dp) },
                    effects = {
                        vibrancy()
                        blur(6f.dp.toPx())
                        lens(14f.dp.toPx(), 26f.dp.toPx())
                    },
                    onDrawSurface = { drawRect(PicxyColors.SurfaceElevated.copy(alpha = 0.55f)) }
                ),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TabItem("Keypad", tab == DialerTab.KEYPAD, R.drawable.ic_tabler_phone) { tab = DialerTab.KEYPAD }
            TabItem("Recents", tab == DialerTab.RECENTS, R.drawable.ic_tabler_clock) { tab = DialerTab.RECENTS }
            TabItem("Contacts", tab == DialerTab.CONTACTS, R.drawable.ic_tabler_users) { tab = DialerTab.CONTACTS }
        }
    }
}

@Composable
private fun TabItem(label: String, active: Boolean, iconRes: Int, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (active) PicxyColors.PureWhite.copy(alpha = 0.14f) else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(iconRes),
                contentDescription = label,
                modifier = Modifier.size(18.dp),
                colorFilter = ColorFilter.tint(if (active) PicxyColors.PureWhite else PicxyColors.TextMuted)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) PicxyColors.PureWhite else PicxyColors.TextMuted)
    }
}

@Composable
private fun Dialpad(number: String, onKey: (String) -> Unit, onBackspace: () -> Unit, onCall: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(top = 18.dp), contentAlignment = Alignment.Center) {
            Text(
                if (number.isEmpty()) " " else DialerFormat.formatNumber(number),
                style = MaterialTheme.typography.headlineLarge,
                color = PicxyColors.PureWhite
            )
        }

        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("*", "0", "#")
        )
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                row.forEach { key ->
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(PicxyColors.SurfaceDark)
                            .clickable { onKey(key) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(key, style = MaterialTheme.typography.headlineSmall, color = PicxyColors.PureWhite)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(PicxyColors.SurfaceElevated)
                    .clickable { onBackspace() },
                contentAlignment = Alignment.Center
            ) {
                Text("⌫", style = MaterialTheme.typography.titleLarge, color = PicxyColors.PureWhite)
            }
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(PicxyColors.PureWhite)
                    .clickable { onCall() },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_tabler_phone),
                    contentDescription = "Call",
                    modifier = Modifier.size(26.dp),
                    colorFilter = ColorFilter.tint(PicxyColors.PureBlack)
                )
            }
            Box(modifier = Modifier.size(64.dp))
        }
    }
}

@Composable
private fun Recents(onCall: (String) -> Unit) {
    val context = LocalContext.current
    var calls by remember { mutableStateOf<List<CallItem>>(emptyList()) }
    LaunchedEffect(Unit) {
        calls = withContext(Dispatchers.IO) {
            if (hasPerm(context, Manifest.permission.READ_CALL_LOG)) loadCalls(context) else emptyList()
        }
    }
    if (calls.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No recent calls", color = PicxyColors.TextMuted, style = MaterialTheme.typography.bodyLarge)
        }
    } else {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(calls) { call ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCall(call.number) }
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(40.dp).clip(CircleShape).background(PicxyColors.SurfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            when (call.type) {
                                CallLog.Calls.OUTGOING_TYPE -> "↗"
                                CallLog.Calls.INCOMING_TYPE -> "↙"
                                CallLog.Calls.MISSED_TYPE -> "✕"
                                else -> "•"
                            },
                            color = if (call.type == CallLog.Calls.MISSED_TYPE) PicxyColors.OffWhite else PicxyColors.TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(DialerFormat.formatNumber(call.number), style = MaterialTheme.typography.titleMedium, color = PicxyColors.PureWhite, maxLines = 1)
                        val date = remember(call.date) {
                            SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(call.date))
                        }
                        Text(date, style = MaterialTheme.typography.labelSmall, color = PicxyColors.TextSecondary)
                    }
                    if (call.duration > 0) {
                        Text(
                            DialerLogic.formatCallDuration(call.duration),
                            style = MaterialTheme.typography.labelSmall,
                            color = PicxyColors.TextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactsList(
    favs: Set<String> = emptySet(),
    onToggleFav: (String) -> Unit = {},
    onCall: (String) -> Unit
) {
    val context = LocalContext.current
    var contacts by remember { mutableStateOf<List<ContactItem>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var favOnly by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        contacts = withContext(Dispatchers.IO) {
            if (hasPerm(context, Manifest.permission.READ_CONTACTS)) loadContacts(context) else emptyList()
        }
    }
    val filtered = remember(contacts, query, favOnly, favs) {
        val base = if (favOnly) contacts.filter { favs.contains(it.number) } else contacts
        base.filter { DialerLogic.matchesQuery(query, it.name, it.number) }
    }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(false to "All", true to "Favorites").forEach { (flag, label) ->
                val active = favOnly == flag
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) PicxyColors.PureWhite else PicxyColors.SurfaceElevated)
                        .clickable { favOnly = flag }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = if (active) PicxyColors.PureBlack else PicxyColors.TextSecondary)
                }
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = { Text("Search contacts", color = PicxyColors.TextMuted) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = PicxyColors.PureWhite,
                unfocusedTextColor = PicxyColors.PureWhite,
                focusedBorderColor = PicxyColors.OffWhite,
                unfocusedBorderColor = PicxyColors.Hairline,
                cursorColor = PicxyColors.PureWhite,
                focusedContainerColor = PicxyColors.SurfaceDark,
                unfocusedContainerColor = PicxyColors.SurfaceDark
            )
        )
        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (contacts.isEmpty()) "No contacts" else "No matches",
                    color = PicxyColors.TextMuted,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        } else {
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(filtered) { c ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCall(c.number) }
                        .padding(horizontal = 24.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(40.dp).clip(CircleShape).background(PicxyColors.SurfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            DialerLogic.initials(c.name),
                            style = MaterialTheme.typography.titleMedium,
                            color = PicxyColors.PureWhite
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(c.name, style = MaterialTheme.typography.titleMedium, color = PicxyColors.PureWhite, maxLines = 1)
                        Text(c.number, style = MaterialTheme.typography.labelSmall, color = PicxyColors.TextSecondary, maxLines = 1)
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onToggleFav(c.number) }
                            .padding(6.dp)
                    ) {
                        Text(
                            if (favs.contains(c.number)) "\u2605" else "\u2606",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (favs.contains(c.number)) PicxyColors.PureWhite else PicxyColors.TextMuted
                        )
                    }
                }
            }
        }
        }
    }
}

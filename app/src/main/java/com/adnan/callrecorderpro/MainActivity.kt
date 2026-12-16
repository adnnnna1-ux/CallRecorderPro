package com.adnan.callrecorderpro

import android.app.role.RoleManager
import android.content.Context
import android.os.Bundle
import android.provider.CallLog
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import android.Manifest
import android.content.Intent
import android.net.Uri

data class RecentCall(val number: String, val type: String, val date: String)

class MainActivity : ComponentActivity() {
    private val requestRole = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { }
    private val requestPermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestPermissions.launch(arrayOf(Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CONTACTS))
        setContent { CallRecorderApp(
            onDefaultDialer = { requestDefaultDialer() },
            onCall = { number -> startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))) },
            calls = loadRecentCalls(this)
        ) }
    }

    private fun requestDefaultDialer() {
        val rm = getSystemService(RoleManager::class.java)
        if (rm.isRoleAvailable(RoleManager.ROLE_DIALER) && !rm.isRoleHeld(RoleManager.ROLE_DIALER)) {
            requestRole.launch(rm.createRequestRoleIntent(RoleManager.ROLE_DIALER))
        }
    }
}

@Composable
private fun CallRecorderApp(onDefaultDialer: () -> Unit, onCall: (String) -> Unit, calls: List<RecentCall>) {
    var dark by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    val colors = if (dark) darkColorScheme() else lightColorScheme(primary = androidx.compose.ui.graphics.Color(0xFF176B55))
    MaterialTheme(colorScheme = colors) {
        Scaffold(
            topBar = {
                TopAppBarCompat(
                    dark = dark,
                    onTheme = { dark = !dark }
                )
            },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = { Icon(Icons.Default.Call, null) }, label = { Text("المكالمات") })
                    NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = { Icon(Icons.Default.Phone, null) }, label = { Text("الاتصال") })
                    NavigationBarItem(selected = tab == 2, onClick = { tab = 2 }, icon = { Icon(Icons.Default.Settings, null) }, label = { Text("الإعدادات") })
                }
            }
        ) { padding ->
            when (tab) {
                0 -> CallsScreen(calls, Modifier.padding(padding))
                1 -> DialScreen(onCall, Modifier.padding(padding))
                else -> SettingsScreen(onDefaultDialer, Modifier.padding(padding))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopAppBarCompat(dark: Boolean, onTheme: () -> Unit) {
    CenterAlignedTopAppBar(
        title = { Text("Call Recorder Pro", style = MaterialTheme.typography.titleLarge) },
        actions = { IconButton(onClick = onTheme) { Icon(Icons.Default.DarkMode, "تبديل المظهر") } }
    )
}

@Composable
private fun CallsScreen(calls: List<RecentCall>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(16.dp)) {
        Text("سجل المكالمات", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))
        if (calls.isEmpty()) {
            Text("لا توجد مكالمات لعرضها حالياً", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(calls) { c ->
                ElevatedCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Call, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column { Text(c.number); Text(c.type + " • " + c.date, style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DialScreen(onCall: (String) -> Unit, modifier: Modifier = Modifier) {
    var number by remember { mutableStateOf("") }
    Column(modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        OutlinedTextField(value = number, onValueChange = { number = it.filter { ch -> ch.isDigit() || ch == '+' } }, label = { Text("رقم الهاتف") }, singleLine = true)
        Spacer(Modifier.height(18.dp))
        Button(onClick = { if (number.isNotBlank()) onCall(number) }, enabled = number.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Call, null); Spacer(Modifier.width(8.dp)); Text("اتصال")
        }
    }
}

@Composable
private fun SettingsScreen(onDefaultDialer: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("الإعدادات", style = MaterialTheme.typography.headlineSmall)
        ElevatedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("تطبيق الهاتف الافتراضي", style = MaterialTheme.typography.titleMedium)
                Text("يسمح للتطبيق بإدارة واجهة المكالمات الواردة والصادرة عبر واجهات أندرويد الرسمية.")
                Spacer(Modifier.height(12.dp))
                Button(onClick = onDefaultDialer, modifier = Modifier.fillMaxWidth()) { Text("تعيين كتطبيق الاتصال الافتراضي") }
            }
        }
        Text("تسجيل المكالمات غير مفعّل حالياً. دعم تسجيل صوت الطرفين يعتمد على قيود إصدار أندرويد والجهاز وسياسات المتجر.", color = MaterialTheme.colorScheme.error)
    }
}

private fun loadRecentCalls(context: Context): List<RecentCall> {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) return emptyList()
    val result = mutableListOf<RecentCall>()
    try {
        context.contentResolver.query(CallLog.Calls.CONTENT_URI, arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.TYPE, CallLog.Calls.DATE), null, null, CallLog.Calls.DATE + " DESC")?.use { cursor ->
            val ni = cursor.getColumnIndex(CallLog.Calls.NUMBER)
            val ti = cursor.getColumnIndex(CallLog.Calls.TYPE)
            val di = cursor.getColumnIndex(CallLog.Calls.DATE)
            while (cursor.moveToNext() && result.size < 40) {
                val type = when (cursor.getInt(ti)) {
                    CallLog.Calls.INCOMING_TYPE -> "واردة"
                    CallLog.Calls.OUTGOING_TYPE -> "صادرة"
                    CallLog.Calls.MISSED_TYPE -> "فائتة"
                    else -> "مكالمة"
                }
                result.add(RecentCall(cursor.getString(ni) ?: "غير معروف", type, java.text.DateFormat.getDateTimeInstance().format(java.util.Date(cursor.getLong(di)))))
            }
        }
    } catch (_: SecurityException) { }
    return result
}

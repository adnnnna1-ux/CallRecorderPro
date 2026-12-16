package com.adnan.callrecorderpro

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.CallLog
import android.provider.ContactsContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

data class RecentCall(val number: String, val type: String, val date: String)
data class PhoneContact(val name: String, val number: String)

class MainActivity : ComponentActivity() {
    private val requestRole = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { }
    private val requestPermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refreshData() }
    private var calls by mutableStateOf<List<RecentCall>>(emptyList())
    private var contacts by mutableStateOf<List<PhoneContact>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        refreshData()
        val missing = arrayOf(Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CONTACTS)
            .filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) requestPermissions.launch(missing.toTypedArray())
        setContent {
            CallRecorderApp(calls, contacts,
                onCall = { number -> startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))) },
                onDefaultDialer = { requestDefaultDialer() })
        }
    }

    override fun onResume() { super.onResume(); refreshData() }

    private fun refreshData() {
        calls = loadRecentCalls(this)
        contacts = loadContacts(this)
    }

    private fun requestDefaultDialer() {
        val rm = getSystemService(RoleManager::class.java)
        if (rm.isRoleAvailable(RoleManager.ROLE_DIALER) && !rm.isRoleHeld(RoleManager.ROLE_DIALER))
            requestRole.launch(rm.createRequestRoleIntent(RoleManager.ROLE_DIALER))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CallRecorderApp(calls: List<RecentCall>, contacts: List<PhoneContact>, onCall: (String) -> Unit, onDefaultDialer: () -> Unit) {
    var dark by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    val colors = if (dark) darkColorScheme() else lightColorScheme(primary = androidx.compose.ui.graphics.Color(0xFF176B55))
    MaterialTheme(colorScheme = colors) {
        Scaffold(
            topBar = { CenterAlignedTopAppBar(title = { Text("Call Recorder Pro") }, actions = {
                IconButton(onClick = { dark = !dark }) { Icon(Icons.Default.DarkMode, "تبديل المظهر") }
            }) },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(tab == 0, { tab = 0 }, { Icon(Icons.Default.Call, null) }, label = { Text("السجل") })
                    NavigationBarItem(tab == 1, { tab = 1 }, { Icon(Icons.Default.Phone, null) }, label = { Text("اتصال") })
                    NavigationBarItem(tab == 2, { tab = 2 }, { Icon(Icons.Default.Person, null) }, label = { Text("جهات الاتصال") })
                    NavigationBarItem(tab == 3, { tab = 3 }, { Icon(Icons.Default.Settings, null) }, label = { Text("الإعدادات") })
                }
            }
        ) { padding ->
            when (tab) {
                0 -> CallsScreen(calls, Modifier.padding(padding))
                1 -> DialScreen(onCall, Modifier.padding(padding))
                2 -> ContactsScreen(contacts, onCall, Modifier.padding(padding))
                else -> SettingsScreen(onDefaultDialer, Modifier.padding(padding))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CallsScreen(calls: List<RecentCall>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(16.dp)) {
        Text("سجل المكالمات", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))
        if (calls.isEmpty()) Text("لا توجد مكالمات لعرضها حالياً", color = MaterialTheme.colorScheme.onSurfaceVariant)
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(calls) { c -> ElevatedCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Call, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column { Text(c.number); Text(c.type + " • " + c.date, style = MaterialTheme.typography.bodySmall) }
                }
            } }
        }
    }
}

@Composable
private fun DialScreen(onCall: (String) -> Unit, modifier: Modifier = Modifier) {
    var number by remember { mutableStateOf("") }
    Column(modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("لوحة الاتصال", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(value = number, onValueChange = { number = it.filter { ch -> ch.isDigit() || ch == '+' || ch == '*' || ch == '#' } },
            label = { Text("رقم الهاتف") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
        Spacer(Modifier.height(18.dp))
        Button(onClick = { if (number.isNotBlank()) onCall(number) }, enabled = number.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Call, null); Spacer(Modifier.width(8.dp)); Text("متابعة الاتصال")
        }
    }
}

@Composable
private fun ContactsScreen(contacts: List<PhoneContact>, onCall: (String) -> Unit, modifier: Modifier = Modifier) {
    var query by remember { mutableStateOf("") }
    val filtered = contacts.filter { it.name.contains(query, true) || it.number.contains(query) }
    Column(modifier.fillMaxSize().padding(16.dp)) {
        Text("جهات الاتصال", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("بحث بالاسم أو الرقم") }, singleLine = true)
        Spacer(Modifier.height(10.dp))
        if (contacts.isEmpty()) Text("لا توجد جهات اتصال ظاهرة. تأكد من منح إذن جهات الاتصال.")
        else if (filtered.isEmpty()) Text("لم نعثر على جهة اتصال مطابقة.")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filtered) { contact ->
                ElevatedCard(Modifier.fillMaxWidth().clickable { onCall(contact.number) }) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Person, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) { Text(contact.name); Text(contact.number, style = MaterialTheme.typography.bodySmall) }
                        IconButton(onClick = { onCall(contact.number) }) { Icon(Icons.Default.Call, "اتصال") }
                    }
                }
            }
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
                Text("يتيح دور تطبيق الهاتف الافتراضي استقبال أحداث المكالمات وإدارة واجهتها عبر واجهات أندرويد الرسمية.")
                Spacer(Modifier.height(12.dp))
                Button(onClick = onDefaultDialer, modifier = Modifier.fillMaxWidth()) { Text("تعيين كتطبيق الاتصال الافتراضي") }
            }
        }
        Text("تسجيل المكالمات غير مفعّل. تعيين التطبيق افتراضياً لا يمنح صلاحية تسجيل صوت الطرفين؛ ذلك يعتمد على الجهاز وإصدار أندرويد والسياسات والقانون.", color = MaterialTheme.colorScheme.error)
    }
}

private fun loadRecentCalls(context: Context): List<RecentCall> {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) return emptyList()
    val result = mutableListOf<RecentCall>()
    try {
        context.contentResolver.query(CallLog.Calls.CONTENT_URI, arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.TYPE, CallLog.Calls.DATE), null, null, CallLog.Calls.DATE + " DESC")?.use { cursor ->
            while (cursor.moveToNext() && result.size < 50) {
                val number = cursor.getString(cursor.getColumnIndexOrThrow(CallLog.Calls.NUMBER)) ?: "غير معروف"
                val type = when (cursor.getInt(cursor.getColumnIndexOrThrow(CallLog.Calls.TYPE))) {
                    CallLog.Calls.INCOMING_TYPE -> "واردة"
                    CallLog.Calls.OUTGOING_TYPE -> "صادرة"
                    CallLog.Calls.MISSED_TYPE -> "فائتة"
                    else -> "مكالمة"
                }
                val date = java.text.DateFormat.getDateTimeInstance().format(java.util.Date(cursor.getLong(cursor.getColumnIndexOrThrow(CallLog.Calls.DATE))))
                result.add(RecentCall(number, type, date))
            }
        }
    } catch (_: SecurityException) { }
    return result
}

private fun loadContacts(context: Context): List<PhoneContact> {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return emptyList()
    val result = linkedMapOf<String, PhoneContact>()
    try {
        context.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
            null, null, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " COLLATE LOCALIZED ASC")?.use { cursor ->
            val nameIndex = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numberIndex = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (cursor.moveToNext() && result.size < 500) {
                val name = cursor.getString(nameIndex) ?: "بدون اسم"
                val number = cursor.getString(numberIndex) ?: continue
                result[number] = PhoneContact(name, number)
            }
        }
    } catch (_: SecurityException) { }
    return result.values.toList()
}

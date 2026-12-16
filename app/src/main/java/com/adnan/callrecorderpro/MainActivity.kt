package com.adnan.callrecorderpro

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.CallLog
import android.telecom.TelecomManager
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

private val Ink = Color(0xFF142B35)
private val Teal = Color(0xFF087F72)
private val Mint = Color(0xFF25C6A5)
private val Pale = Color(0xFFEAF5F2)
private val Muted = Color(0xFF71858A)

data class RecentCall(val number: String, val type: String, val date: String)
data class PhoneContact(val name: String, val number: String)

class MainActivity : ComponentActivity() {
    private val requestRole = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            Toast.makeText(this, "تم تعيين التطبيق كتطبيق الهاتف الافتراضي", Toast.LENGTH_LONG).show()
            requestContactsPermissionIfNeeded()
        } else {
            Toast.makeText(this, "لم يتم تعيين التطبيق كتطبيق الهاتف الافتراضي", Toast.LENGTH_LONG).show()
        }
        refreshData()
    }
    private val requestPermissions = registerForActivityResult(ActivityResultContracts.RequestPermission()) { refreshData() }
    private var calls by mutableStateOf<List<RecentCall>>(emptyList())
    private var contacts by mutableStateOf<List<PhoneContact>>(emptyList())
    private var initialDialNumber by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        initialDialNumber = dialNumberFromIntent(intent)
        refreshData()
        setContent {
            CallRecorderApp(calls, contacts, initialDialNumber,
                onInitialNumberConsumed = { initialDialNumber = "" },
                onCall = { number -> placePhoneCall(number) },
                onDefaultDialer = { requestDefaultDialer() })
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        initialDialNumber = dialNumberFromIntent(intent)
    }

    private fun dialNumberFromIntent(intent: Intent?): String {
        if (intent?.action != Intent.ACTION_DIAL && intent?.action != Intent.ACTION_VIEW) return ""
        return intent.data?.schemeSpecificPart?.filter { it.isDigit() || it == '+' || it == '*' || it == '#' } ?: ""
    }

    private fun placePhoneCall(number: String) {
        if (number.isBlank()) return
        val uri = Uri.fromParts("tel", number, null)
        try {
            getSystemService(TelecomManager::class.java).placeCall(uri, Bundle())
        } catch (_: SecurityException) {
            startActivity(Intent(Intent.ACTION_DIAL, uri))
        } catch (_: Exception) {
            Toast.makeText(this, "تعذر بدء الاتصال، جرّب تطبيق الهاتف الافتراضي", Toast.LENGTH_LONG).show()
        }
    }

    override fun onResume() { super.onResume(); refreshData() }

    private fun refreshData() {
        calls = loadRecentCalls(this)
        contacts = loadContacts(this)
    }

    private fun requestDefaultDialer() {
        val rm = getSystemService(RoleManager::class.java)
        val telecom = getSystemService(TelecomManager::class.java)

        // Diagnose the exact manifest components Android uses to qualify a dialer.
        val dialIntent = Intent(Intent.ACTION_DIAL).setPackage(packageName)
        val dialActivity = packageManager.resolveActivity(dialIntent, PackageManager.MATCH_DEFAULT_ONLY)
        val serviceInfo = runCatching {
            packageManager.getServiceInfo(
                android.content.ComponentName(this, PhoneCallService::class.java),
                PackageManager.GET_META_DATA
            )
        }.getOrNull()
        val serviceValid = serviceInfo != null &&
            serviceInfo.exported &&
            serviceInfo.permission == "android.permission.BIND_INCALL_SERVICE" &&
            serviceInfo.metaData?.getBoolean("android.telecom.IN_CALL_SERVICE_UI", false) == true
        val dialValid = dialActivity?.activityInfo?.packageName == packageName
        val diagnostic = "فحص توافق تطبيق الهاتف:\n" +
            "ACTION_DIAL: " + (if (dialValid) "سليم" else "غير مكتشف") + "\n" +
            "InCallService: " + (if (serviceValid) "سليم" else "غير مكتمل") + "\n" +
            "Role متاح: " + rm.isRoleAvailable(RoleManager.ROLE_DIALER) + "\n" +
            "Role مملوك: " + rm.isRoleHeld(RoleManager.ROLE_DIALER) + "\n" +
            "تطبيق الهاتف الحالي: " + (telecom.defaultDialerPackage ?: "غير محدد")

        if (!rm.isRoleAvailable(RoleManager.ROLE_DIALER)) {
            Toast.makeText(this, "النظام لا يتيح دور تطبيق الهاتف.\\n$diagnostic", Toast.LENGTH_LONG).show()
        } else if (rm.isRoleHeld(RoleManager.ROLE_DIALER)) {
            Toast.makeText(this, "التطبيق هو الافتراضي بالفعل.\\n$diagnostic", Toast.LENGTH_LONG).show()
            requestContactsPermissionIfNeeded()
        } else if (!dialValid || !serviceValid) {
            Toast.makeText(this, "اكتشف الفحص سبباً في مكونات التطبيق.\\n$diagnostic", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(this, diagnostic, Toast.LENGTH_LONG).show()
            requestRole.launch(rm.createRequestRoleIntent(RoleManager.ROLE_DIALER))
        }
    }

    private fun requestContactsPermissionIfNeeded() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions.launch(Manifest.permission.READ_CONTACTS)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CallRecorderApp(
    calls: List<RecentCall>,
    contacts: List<PhoneContact>,
    initialNumber: String,
    onInitialNumberConsumed: () -> Unit,
    onCall: (String) -> Unit,
    onDefaultDialer: () -> Unit
) {
    var dark by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(1) }
    val scheme = if (dark) darkColorScheme(primary = Mint, secondary = Teal, background = Color(0xFF101C22), surface = Color(0xFF1B2B32))
        else lightColorScheme(primary = Teal, secondary = Mint, background = Color(0xFFF4F8F7), surface = Color.White)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = scheme) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("CALL RECORDER", fontSize = 11.sp, letterSpacing = 2.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                Text("Pro", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        },
                        navigationIcon = {
                            Box(Modifier.padding(start = 14.dp).size(42.dp).clip(RoundedCornerShape(14.dp)).background(Pale), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.GraphicEq, null, tint = Teal)
                            }
                        },
                        actions = {
                            IconButton(onClick = { dark = !dark }) {
                                Icon(if (dark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode, "تبديل المظهر")
                            }
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                    )
                },
                bottomBar = {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 8.dp) {
                        val tabs = listOf(Triple("السجل", Icons.Rounded.History, 0), Triple("اتصال", Icons.Rounded.Dialpad, 1), Triple("الأسماء", Icons.Rounded.Contacts, 2), Triple("الإعدادات", Icons.Rounded.Settings, 3))
                        tabs.forEach { (label, icon, index) ->
                            NavigationBarItem(selected = tab == index, onClick = { tab = index }, icon = { Icon(icon, null) }, label = { Text(label, fontSize = 11.sp) })
                        }
                    }
                }
            ) { padding ->
                when (tab) {
                    0 -> CallsScreen(calls, Modifier.padding(padding))
                    1 -> DialScreen(onCall, initialNumber, onInitialNumberConsumed, Modifier.padding(padding))
                    2 -> ContactsScreen(contacts, onCall, Modifier.padding(padding))
                    else -> SettingsScreen(onDefaultDialer, Modifier.padding(padding))
                }
            }
        }
    }
}

@Composable
private fun ScreenHeading(kicker: String, title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(bottom = 18.dp)) {
        Text(kicker.uppercase(), color = Teal, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun CallsScreen(calls: List<RecentCall>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Spacer(Modifier.height(16.dp))
        ScreenHeading("اتصالاتك", "سجل المكالمات", "كل مكالماتك الأخيرة بمكان واحد")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryTile("إجمالي السجل", calls.size.toString(), Icons.Rounded.Call, Modifier.weight(1f))
            SummaryTile("آخر نشاط", if (calls.isEmpty()) "—" else "حديث", Icons.Rounded.Schedule, Modifier.weight(1f))
        }
        Spacer(Modifier.height(18.dp))
        Text("الأحدث", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        if (calls.isEmpty()) EmptyState(Icons.Rounded.History, "لا توجد مكالمات بعد", "ستظهر مكالماتك الأخيرة هنا بعد منح إذن سجل المكالمات.")
        else LazyColumn(contentPadding = PaddingValues(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            items(calls) { c ->
                ElevatedCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        val missed = c.type == "فائتة"
                        Box(Modifier.size(44.dp).clip(CircleShape).background(if (missed) Color(0xFFFFEEEE) else Pale), contentAlignment = Alignment.Center) {
                            Icon(if (missed) Icons.Rounded.CallMissed else if (c.type == "واردة") Icons.Rounded.CallReceived else Icons.Rounded.CallMade, null, tint = if (missed) Color(0xFFE35D68) else Teal)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.number, fontWeight = FontWeight.Bold)
                            Text(c.type, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        }
                        Text(c.date, color = Muted, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryTile(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Teal)
            Spacer(Modifier.width(9.dp))
            Column {
                Text(value, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                Text(label, color = Muted, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun DialScreen(
    onCall: (String) -> Unit,
    initialNumber: String,
    onInitialNumberConsumed: () -> Unit,
    modifier: Modifier = Modifier
) {
    var number by remember { mutableStateOf(initialNumber) }
    LaunchedEffect(initialNumber) {
        if (initialNumber.isNotBlank()) {
            number = initialNumber
            onInitialNumberConsumed()
        }
    }
    val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "0", "#")
    Column(modifier.fillMaxSize().padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(18.dp))
        ScreenHeading("اتصال سريع", "لوحة الأرقام", "اكتب الرقم أو استخدم لوحة الاتصال")
        OutlinedTextField(
            value = number, onValueChange = { number = it.filter { ch -> ch.isDigit() || ch == '+' || ch == '*' || ch == '#' } },
            modifier = Modifier.fillMaxWidth(), placeholder = { Text("أدخل رقم الهاتف") }, singleLine = true,
            textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            trailingIcon = { if (number.isNotEmpty()) IconButton(onClick = { number = number.dropLast(1) }) { Icon(Icons.Rounded.Backspace, "مسح") } },
            shape = RoundedCornerShape(18.dp)
        )
        Spacer(Modifier.height(18.dp))
        keys.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { key ->
                    Box(Modifier.weight(1f).padding(vertical = 5.dp).height(58.dp).clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surface).clickable { number += key }, contentAlignment = Alignment.Center) {
                        Text(key, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.size(66.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Mint, Teal))).clickable { if (number.isNotBlank()) onCall(number) }, contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Call, "اتصال", tint = Color.White, modifier = Modifier.size(29.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text("اتصال", color = Teal, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ContactsScreen(contacts: List<PhoneContact>, onCall: (String) -> Unit, modifier: Modifier = Modifier) {
    var query by remember { mutableStateOf("") }
    val filtered = contacts.filter { it.name.contains(query, true) || it.number.contains(query) }
    Column(modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Spacer(Modifier.height(16.dp))
        ScreenHeading("دليل الهاتف", "جهات الاتصال", "ابحث بسرعة وتواصل مع الأشخاص")
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = { Text("ابحث بالاسم أو الرقم") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) }, singleLine = true, shape = RoundedCornerShape(16.dp))
        Spacer(Modifier.height(12.dp))
        if (contacts.isEmpty()) EmptyState(Icons.Rounded.Contacts, "قائمة الأسماء فارغة", "اسمح للتطبيق بالوصول إلى جهات الاتصال لعرضها هنا.")
        else if (filtered.isEmpty()) Text("ما لقينا نتيجة مطابقة.", color = Muted)
        LazyColumn(contentPadding = PaddingValues(bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filtered) { contact ->
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(17.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(Modifier.fillMaxWidth().clickable { onCall(contact.number) }.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(42.dp).clip(CircleShape).background(Pale), contentAlignment = Alignment.Center) {
                            Text(contact.name.take(1).uppercase(), color = Teal, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) { Text(contact.name, fontWeight = FontWeight.Bold); Text(contact.number, color = Muted, fontSize = 12.sp) }
                        IconButton(onClick = { onCall(contact.number) }) { Icon(Icons.Rounded.Call, "اتصال", tint = Teal) }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyState(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, message: String) {
    Column(Modifier.fillMaxWidth().padding(top = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(76.dp).clip(CircleShape).background(Pale), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Teal, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(5.dp))
        Text(message, color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun SettingsScreen(onDefaultDialer: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Spacer(Modifier.height(8.dp))
        ScreenHeading("تحكم وخصوصية", "الإعدادات", "خصص تجربة استخدام التطبيق")
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(Pale), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.PhoneAndroid, null, tint = Teal)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("تطبيق الهاتف الافتراضي", fontWeight = FontWeight.Bold)
                        Text("إدارة واجهة المكالمات عبر أندرويد", color = Muted, fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Button(onClick = onDefaultDialer, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Rounded.CheckCircle, null); Spacer(Modifier.width(8.dp)); Text("تعيين كتطبيق الاتصال الافتراضي")
                }
            }
        }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Security, null, tint = Teal)
                    Spacer(Modifier.width(9.dp))
                    Text("الخصوصية والتسجيل", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                Text("ميزة تسجيل صوت المكالمات غير مفعّلة في هذه النسخة. تعيين التطبيق افتراضياً لا يضمن تسجيل صوت الطرفين؛ ذلك يعتمد على دعم الجهاز وإصدار أندرويد والسياسات والقانون.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
        }
        Text("CALL RECORDER PRO  •  الإصدار 1.0.0", color = Muted, fontSize = 10.sp)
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

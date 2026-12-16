package com.adnan.callrecorderpro

import android.os.Bundle
import android.telecom.Call
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class InCallActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        setContent {
            MaterialTheme {
                val call = PhoneCallService.activeCall
                var state by remember { mutableIntStateOf(call?.state ?: Call.STATE_DISCONNECTED) }
                DisposableEffect(call) {
                    val cb = object : Call.Callback() {
                        override fun onStateChanged(c: Call, s: Int) { state = s }
                    }
                    call?.registerCallback(cb)
                    onDispose { call?.unregisterCallback(cb) }
                }
                val details = call?.details
                val number = details?.handle?.schemeSpecificPart ?: "رقم غير معروف"
                val incoming = state == Call.STATE_RINGING
                val status = when (state) {
                    Call.STATE_RINGING -> "مكالمة واردة"
                    Call.STATE_DIALING -> "جارٍ الاتصال..."
                    Call.STATE_CONNECTING -> "جارٍ الربط..."
                    Call.STATE_ACTIVE -> "المكالمة جارية"
                    Call.STATE_HOLDING -> "المكالمة قيد الانتظار"
                    Call.STATE_DISCONNECTED -> "انتهت المكالمة"
                    else -> "حالة المكالمة"
                }
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text("Call Recorder Pro", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(36.dp))
                        Text(number, style = MaterialTheme.typography.headlineMedium)
                        Text(status, style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(44.dp))
                        if (incoming) {
                            Button(onClick = { call?.answer(android.telecom.VideoProfile.STATE_AUDIO_ONLY) }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.Call, null); Spacer(Modifier.width(8.dp)); Text("رد على المكالمة")
                            }
                        }
                        if (!incoming && state != Call.STATE_DISCONNECTED) {
                            OutlinedButton(onClick = { call?.hold() }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.Pause, null); Spacer(Modifier.width(8.dp)); Text("انتظار")
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { call?.disconnect(); finish() }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error), modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.CallEnd, null); Spacer(Modifier.width(8.dp)); Text(if (incoming) "رفض المكالمة" else "إنهاء المكالمة")
                        }
                        Spacer(Modifier.height(20.dp))
                        Text("لا يتضمن هذا الإصدار تسجيل صوت المكالمة.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

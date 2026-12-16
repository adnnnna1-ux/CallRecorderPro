package com.adnan.callrecorderpro

import android.os.Bundle
import android.telecom.Call
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val CallNavy = Color(0xFF102A36)
private val CallTeal = Color(0xFF12A98F)
private val CallMint = Color(0xFF7BE0C7)

class InCallActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = CallMint,
                background = CallNavy,
                surface = Color(0xFF193A46)
            )) {
                val call = PhoneCallService.activeCall
                var state by remember(call) { mutableIntStateOf(call?.state ?: Call.STATE_DISCONNECTED) }
                var muted by remember { mutableStateOf(false) }
                var speaker by remember { mutableStateOf(false) }

                DisposableEffect(call) {
                    val cb = object : Call.Callback() {
                        override fun onStateChanged(c: Call, s: Int) { state = s }
                    }
                    call?.registerCallback(cb)
                    onDispose { call?.unregisterCallback(cb) }
                }

                val number = call?.details?.handle?.schemeSpecificPart ?: "رقم غير معروف"
                val incoming = state == Call.STATE_RINGING
                val connected = state == Call.STATE_ACTIVE || state == Call.STATE_HOLDING
                val holding = state == Call.STATE_HOLDING
                val status = when (state) {
                    Call.STATE_RINGING -> "مكالمة واردة"
                    Call.STATE_DIALING -> "جارٍ الاتصال"
                    Call.STATE_CONNECTING -> "جارٍ الربط"
                    Call.STATE_ACTIVE -> "المكالمة جارية"
                    Call.STATE_HOLDING -> "المكالمة قيد الانتظار"
                    Call.STATE_DISCONNECTED -> "انتهت المكالمة"
                    else -> "جارٍ تجهيز المكالمة"
                }

                Surface(Modifier.fillMaxSize(), color = CallNavy) {
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(listOf(Color(0xFF173F4B), CallNavy, Color(0xFF081820)))
                        )
                    ) {
                        Column(
                            Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 34.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("CALL RECORDER PRO", color = CallMint, fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(42.dp))
                                Box(
                                    Modifier.size(112.dp).clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(CallMint, CallTeal))),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(number.takeLast(2), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.height(24.dp))
                                Text(number, color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(8.dp))
                                Text(status, color = CallMint, fontSize = 15.sp)
                                if (state == Call.STATE_DISCONNECTED) {
                                    Spacer(Modifier.height(8.dp))
                                    Text("يمكنك إغلاق هذه الشاشة", color = Color.LightGray, fontSize = 12.sp)
                                }
                            }

                            if (connected) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    CallControl(
                                        icon = if (muted) Icons.Default.MicOff else Icons.Default.Mic,
                                        label = if (muted) "إلغاء الكتم" else "كتم",
                                        selected = muted,
                                        onClick = { muted = !muted; PhoneCallService.setMuted(muted) }
                                    )
                                    CallControl(
                                        icon = Icons.Default.VolumeUp,
                                        label = if (speaker) "السماعة الخارجية" else "مكبر الصوت",
                                        selected = speaker,
                                        onClick = { speaker = !speaker; PhoneCallService.setSpeaker(speaker) }
                                    )
                                    CallControl(
                                        icon = if (holding) Icons.Default.PlayArrow else Icons.Default.Pause,
                                        label = if (holding) "استئناف" else "انتظار",
                                        selected = holding,
                                        onClick = { PhoneCallService.toggleHold(call) }
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                if (incoming) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                        Button(
                                            onClick = { PhoneCallService.reject(call); finish() },
                                            modifier = Modifier.weight(1f).height(58.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB83C4A)),
                                            shape = RoundedCornerShape(18.dp)
                                        ) {
                                            Icon(Icons.Default.CallEnd, null)
                                            Spacer(Modifier.width(8.dp))
                                            Text("رفض")
                                        }
                                        Button(
                                            onClick = { PhoneCallService.answer(call) },
                                            modifier = Modifier.weight(1f).height(58.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = CallTeal),
                                            shape = RoundedCornerShape(18.dp)
                                        ) {
                                            Icon(Icons.Default.Call, null)
                                            Spacer(Modifier.width(8.dp))
                                            Text("رد")
                                        }
                                    }
                                } else if (state != Call.STATE_DISCONNECTED) {
                                    Button(
                                        onClick = { PhoneCallService.disconnect(call); finish() },
                                        modifier = Modifier.fillMaxWidth().height(62.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB83C4A)),
                                        shape = RoundedCornerShape(20.dp)
                                    ) {
                                        Icon(Icons.Default.CallEnd, null)
                                        Spacer(Modifier.width(10.dp))
                                        Text("إنهاء المكالمة", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    OutlinedButton(onClick = { finish() }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                                        Text("إغلاق")
                                    }
                                }
                                Spacer(Modifier.height(18.dp))
                                Text(
                                    "التسجيل الصوتي غير مفعّل في هذا الإصدار",
                                    color = Color(0xFFB8C9CD),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CallControl(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilledTonalIconButton(
            onClick = onClick,
            modifier = Modifier.size(62.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = if (selected) CallTeal else Color(0xFF31515B),
                contentColor = Color.White
            )
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(25.dp))
        }
        Spacer(Modifier.height(7.dp))
        Text(label, color = Color.White, fontSize = 11.sp)
    }
}

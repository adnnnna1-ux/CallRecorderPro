package com.adnan.callrecorderpro

import android.content.Intent
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.telecom.VideoProfile

/**
 * Telecom-owned call controller. The service must remain bindable by the system;
 * the app UI is only a client of the active Call objects.
 */
class PhoneCallService : InCallService() {
    companion object {
        @Volatile var activeCall: Call? = null
            private set
        @Volatile private var serviceInstance: PhoneCallService? = null

        fun answer(call: Call?) {
            call?.answer(VideoProfile.STATE_AUDIO_ONLY)
        }

        fun reject(call: Call?) {
            call?.reject(false, null)
        }

        fun disconnect(call: Call?) {
            call?.disconnect()
        }

        fun toggleHold(call: Call?) {
            when (call?.state) {
                Call.STATE_HOLDING -> call.unhold()
                Call.STATE_ACTIVE -> call.hold()
            }
        }

        fun setMuted(muted: Boolean) {
            serviceInstance?.setMuted(muted)
        }

        fun setSpeaker(enabled: Boolean) {
            serviceInstance?.setAudioRoute(
                if (enabled) CallAudioState.ROUTE_SPEAKER else CallAudioState.ROUTE_EARPIECE
            )
        }
    }

    private val callback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            if (state == Call.STATE_DISCONNECTED && activeCall === call) {
                activeCall = null
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        serviceInstance = this
    }

    override fun onDestroy() {
        if (serviceInstance === this) serviceInstance = null
        super.onDestroy()
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        activeCall = call
        call.registerCallback(callback)

        // The default dialer owns the in-call UI. Launch it for both ringing
        // and outgoing calls; the Telecom service remains alive independently.
        val screen = Intent(this, InCallActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        runCatching { startActivity(screen) }
    }

    override fun onCallRemoved(call: Call) {
        call.unregisterCallback(callback)
        if (activeCall === call) activeCall = null
        super.onCallRemoved(call)
    }
}

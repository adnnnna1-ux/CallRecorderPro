package com.adnan.callrecorderpro

import android.content.Intent
import android.telecom.Call
import android.telecom.InCallService

class PhoneCallService : InCallService() {
    companion object {
        @Volatile var activeCall: Call? = null
            private set
    }

    private val callback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            if (state == Call.STATE_DISCONNECTED) activeCall = null
        }
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        activeCall = call
        call.registerCallback(callback)
        val screen = Intent(this, InCallActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(screen)
    }

    override fun onCallRemoved(call: Call) {
        call.unregisterCallback(callback)
        if (activeCall === call) activeCall = null
        super.onCallRemoved(call)
    }
}

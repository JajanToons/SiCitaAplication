package com.example.sicita.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class AlarmStopReceiver : BroadcastReceiver() {
    companion object {
        private const val TAG = "AlarmStopReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        Log.d(TAG, "Broadcast diterima. Meneruskan perintah STOP ke AlarmSoundService.")
        val serviceIntent = Intent(context, AlarmSoundService::class.java).apply {
            action = AlarmSoundService.ACTION_STOP
        }
        context.startService(serviceIntent)
    }
}
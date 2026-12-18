package com.pixelexperience.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.pixelexperience.ui.common.ServiceController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                ServiceController.restore(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }
}

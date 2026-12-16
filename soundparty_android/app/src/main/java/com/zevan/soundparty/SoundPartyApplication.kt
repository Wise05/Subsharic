package com.zevan.soundparty

import android.app.Application
import com.zevan.soundparty.sync.SyncBrokerClient
import com.zevan.soundparty.settings.BluetoothLatencyPreferences

class SoundPartyApplication : Application() {
    val syncBrokerClient: SyncBrokerClient by lazy { SyncBrokerClient(BuildConfig.SYNC_BROKER_URL, this) }
    val bluetoothLatencyPreferences: BluetoothLatencyPreferences by lazy { BluetoothLatencyPreferences(this) }

    override fun onCreate() {
        super.onCreate()
    }
}

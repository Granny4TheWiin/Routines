package app.routines

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlin.concurrent.thread

/** System events that can start or stop routines. */
class EventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        thread {
            try {
                when (intent.action) {
                    Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_LOCKED_BOOT_COMPLETED ->
                        Store.update(context) { it.copy(connectedBluetooth = emptySet()) }
                    BluetoothDevice.ACTION_ACL_CONNECTED, BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                        val device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        val address = device?.address
                        if (address != null) {
                            val connected = intent.action == BluetoothDevice.ACTION_ACL_CONNECTED
                            Store.update(context) {
                                it.copy(
                                    connectedBluetooth = if (connected) it.connectedBluetooth + address
                                    else it.connectedBluetooth - address,
                                )
                            }
                        }
                    }
                }
                Engine.evaluate(context)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_CHECK = "app.routines.CHECK"
    }
}

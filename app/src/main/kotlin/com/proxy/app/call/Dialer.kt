package com.proxy.app.call

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import com.proxy.core.DialNumber
import com.proxy.core.EmergencyNumbers

/** Places [number]. Returns a message for the user when it could not. */
fun Context.placeCall(number: DialNumber): String? {
    val uri = Uri.fromParts("tel", number.value, null)
    val telecom = getSystemService(TelecomManager::class.java)
    if (isEmergency(number)) return openSystemDialer(uri, telecom)
    return try {
        telecom.placeCall(uri, null)
        null
    } catch (_: SecurityException) {
        "Proxy needs the phone permission. Open Setup."
    }
}

private fun Context.openSystemDialer(uri: Uri, telecom: TelecomManager): String? = try {
    startActivity(Intent(Intent.ACTION_DIAL, uri).setPackage(telecom.systemDialerPackage))
    null
} catch (_: ActivityNotFoundException) {
    "Proxy does not place emergency calls. Open your phone's own dialer."
}

private fun Context.isEmergency(number: DialNumber): Boolean =
    EmergencyNumbers.contains(number) || try {
        getSystemService(TelephonyManager::class.java).isEmergencyNumber(number.value)
    } catch (_: IllegalStateException) {
        false
    } catch (_: UnsupportedOperationException) {
        false
    }

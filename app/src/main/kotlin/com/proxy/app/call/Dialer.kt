package com.proxy.app.call

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import androidx.annotation.StringRes
import com.proxy.app.R
import com.proxy.core.DialNumber
import com.proxy.core.EmergencyNumbers

/** Places [number]. Returns a message for the user when it could not. */
@StringRes
fun Context.placeCall(number: DialNumber): Int? {
    val uri = Uri.fromParts("tel", number.value, null)
    val telecom = getSystemService(TelecomManager::class.java)
    if (isEmergency(number)) return openSystemDialer(uri, telecom)
    return try {
        telecom.placeCall(uri, null)
        null
    } catch (_: SecurityException) {
        R.string.error_phone
    }
}

private fun Context.openSystemDialer(uri: Uri, telecom: TelecomManager): Int? = try {
    startActivity(Intent(Intent.ACTION_DIAL, uri).setPackage(telecom.systemDialerPackage))
    null
} catch (_: ActivityNotFoundException) {
    R.string.error_emergency
}

fun Context.isEmergency(number: DialNumber): Boolean =
    EmergencyNumbers.contains(number) || try {
        getSystemService(TelephonyManager::class.java).isEmergencyNumber(number.value)
    } catch (_: IllegalStateException) {
        false
    } catch (_: UnsupportedOperationException) {
        false
    }

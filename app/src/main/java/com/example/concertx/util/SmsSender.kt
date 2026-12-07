package com.example.concertx.util

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.telephony.SmsManager
import androidx.core.content.ContextCompat

object SmsSender {

    const val ACTION_SMS_SENT = "com.example.concertx.action.OTP_SMS_SENT"

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) ==
            PackageManager.PERMISSION_GRANTED

    fun send(context: Context, phoneNumber: String, message: String): Boolean {
        val smsManager = context.getSystemService(SmsManager::class.java) ?: return false
        val sentIntent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(ACTION_SMS_SENT).setPackage(context.packageName),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return try {
            smsManager.sendTextMessage(phoneNumber, null, message, sentIntent, null)
            true
        } catch (_: RuntimeException) {
            false
        }
    }
}

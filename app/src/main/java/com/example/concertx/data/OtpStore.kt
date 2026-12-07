package com.example.concertx.data

import android.content.Context
import androidx.core.content.edit

class OtpStore(context: Context) {

    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    val code: String?
        get() = preferences.getString(KEY_CODE, null)

    val sentAt: Long
        get() = preferences.getLong(KEY_SENT_AT, 0L)

    val resendCount: Int
        get() = preferences.getInt(KEY_RESEND_COUNT, 0)

    val lastResendAt: Long
        get() = preferences.getLong(KEY_LAST_RESEND_AT, 0L)

    fun startNew(code: String, sentAt: Long) {
        preferences.edit {
            putString(KEY_CODE, code)
            putLong(KEY_SENT_AT, sentAt)
            putInt(KEY_RESEND_COUNT, 0)
            remove(KEY_LAST_RESEND_AT)
        }
    }

    fun recordResend(code: String, sentAt: Long) {
        preferences.edit {
            putString(KEY_CODE, code)
            putLong(KEY_SENT_AT, sentAt)
            putInt(KEY_RESEND_COUNT, resendCount + 1)
            putLong(KEY_LAST_RESEND_AT, sentAt)
        }
    }

    fun clear() {
        preferences.edit { clear() }
    }

    private companion object {
        const val PREFERENCES_NAME = "otp"
        const val KEY_CODE = "code"
        const val KEY_SENT_AT = "sent_at"
        const val KEY_RESEND_COUNT = "resend_count"
        const val KEY_LAST_RESEND_AT = "last_resend_at"
    }
}

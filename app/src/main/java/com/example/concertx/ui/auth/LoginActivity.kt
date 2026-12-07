package com.example.concertx.ui.auth

import android.Manifest
import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.example.concertx.R
import com.example.concertx.data.DatabaseHelper
import com.example.concertx.data.OtpStore
import com.example.concertx.data.SessionManager
import com.example.concertx.data.User
import com.example.concertx.databinding.ActivityLoginBinding
import com.example.concertx.ui.home.HomeActivity
import com.example.concertx.util.OtpGenerator
import com.example.concertx.util.SmsSender
import com.example.concertx.util.applySystemBarsPadding
import com.example.concertx.util.showToast
import com.example.concertx.util.trimmedText

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var databaseHelper: DatabaseHelper
    private var pendingUserId = SessionManager.NO_USER

    private val smsPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                databaseHelper.getUser(pendingUserId)?.let(::sendOtp)
            } else {
                showToast(R.string.error_sms_permission_denied)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (SessionManager(this).isLoggedIn) {
            startActivity(Intent(this, HomeActivity::class.java))
            finish()
            return
        }
        enableEdgeToEdge()
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()

        databaseHelper = DatabaseHelper.getInstance(this)
        pendingUserId = savedInstanceState?.getLong(STATE_PENDING_USER_ID, SessionManager.NO_USER)
            ?: SessionManager.NO_USER

        binding.buttonLogin.setOnClickListener { attemptLogin() }
        binding.buttonQuickLogin.setOnClickListener { quickLogin() }
        binding.textRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun quickLogin() {
        val user = databaseHelper.findUserByCredentials(
            getString(R.string.demo_username),
            getString(R.string.demo_password)
        )
        if (user == null) {
            showToast(R.string.error_invalid_credentials)
            return
        }
        SessionManager(this).saveUser(user.id)
        startActivity(
            Intent(this, HomeActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        finish()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(STATE_PENDING_USER_ID, pendingUserId)
    }

    private fun attemptLogin() {
        val username = binding.editUsername.trimmedText()
        val password = binding.editPassword.trimmedText()
        when {
            username.isEmpty() -> showToast(R.string.error_username_required)
            password.isEmpty() -> showToast(R.string.error_password_required)
            else -> {
                val user = databaseHelper.findUserByCredentials(username, password)
                if (user == null) {
                    showToast(R.string.error_invalid_credentials)
                    return
                }
                pendingUserId = user.id
                if (SmsSender.hasPermission(this)) {
                    sendOtp(user)
                } else {
                    smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
                }
            }
        }
    }

    private fun sendOtp(user: User) {
        OtpStore(this).startNew(OtpGenerator.generate(), System.currentTimeMillis())
        startActivity(OtpActivity.newIntent(this, user.id))
    }

    private companion object {
        const val STATE_PENDING_USER_ID = "state_pending_user_id"
    }
}

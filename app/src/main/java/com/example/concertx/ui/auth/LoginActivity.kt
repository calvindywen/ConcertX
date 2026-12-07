package com.example.concertx.ui.auth

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.animation.OvershootInterpolator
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
import com.example.concertx.util.Motion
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
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, R.anim.slide_up_in, R.anim.fade_out)
        }
        if (savedInstanceState == null) {
            val fromLogout = intent.getBooleanExtra(EXTRA_FROM_LOGOUT, false)
            Motion.staggerIn(binding.content, fromTop = fromLogout)
            spinLogo()
            if (fromLogout) showToast(R.string.logout_done)
        }
    }

    private fun spinLogo() {
        binding.imageLogo.rotation = LOGO_SPIN_FROM
        binding.imageLogo.animate().rotation(0f).setDuration(LOGO_SPIN_MILLIS)
            .setInterpolator(OvershootInterpolator()).start()
    }

    private fun rejectLogin(messageRes: Int) {
        showToast(messageRes)
        Motion.shake(binding.content)
        binding.content.performHapticFeedback(HapticFeedbackConstants.REJECT)
    }

    private fun enterHome(user: User) {
        SessionManager(this).saveUser(user.id)
        binding.buttonLogin.isEnabled = false
        binding.buttonQuickLogin.isEnabled = false
        binding.imageLogo.animate().rotation(LOGO_EXIT_SPIN).scaleX(LOGO_EXIT_SCALE).scaleY(LOGO_EXIT_SCALE)
            .setDuration(LOGO_SPIN_MILLIS).start()
        Motion.exitUp(binding.content) {
            showToast(getString(R.string.login_welcome_back, user.username))
            startActivity(
                Intent(this, HomeActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            )
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, R.anim.slide_up_in, R.anim.fade_out)
            finish()
        }
    }

    private fun quickLogin() {
        val user = databaseHelper.findUserByCredentials(
            getString(R.string.demo_username),
            getString(R.string.demo_password)
        )
        if (user == null) {
            rejectLogin(R.string.error_invalid_credentials)
            return
        }
        enterHome(user)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(STATE_PENDING_USER_ID, pendingUserId)
    }

    private fun attemptLogin() {
        val username = binding.editUsername.trimmedText()
        val password = binding.editPassword.trimmedText()
        when {
            username.isEmpty() -> rejectLogin(R.string.error_username_required)
            password.isEmpty() -> rejectLogin(R.string.error_password_required)
            else -> {
                val user = databaseHelper.findUserByCredentials(username, password)
                if (user == null) {
                    rejectLogin(R.string.error_invalid_credentials)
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

    companion object {
        const val EXTRA_FROM_LOGOUT = "extra_from_logout"
        private const val STATE_PENDING_USER_ID = "state_pending_user_id"
        private const val LOGO_SPIN_FROM = -180f
        private const val LOGO_SPIN_MILLIS = 650L
        private const val LOGO_EXIT_SPIN = 200f
        private const val LOGO_EXIT_SCALE = 1.3f
    }
}

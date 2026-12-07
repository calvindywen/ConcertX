package com.example.concertx.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.util.Patterns
import androidx.activity.enableEdgeToEdge
import androidx.core.widget.doAfterTextChanged
import androidx.appcompat.app.AppCompatActivity
import com.example.concertx.R
import com.example.concertx.data.DatabaseHelper
import com.example.concertx.databinding.ActivityRegisterBinding
import com.example.concertx.util.Motion
import com.example.concertx.util.PhoneNumber
import com.example.concertx.util.applySystemBarsPadding
import com.example.concertx.util.showToast
import com.example.concertx.util.trimmedText

class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private lateinit var databaseHelper: DatabaseHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()

        databaseHelper = DatabaseHelper.getInstance(this)

        binding.editPhone.doAfterTextChanged { updatePhoneState() }
        updatePhoneState()
        binding.buttonRegister.setOnClickListener { attemptRegister() }
        binding.textLogin.setOnClickListener { openLogin() }
        if (savedInstanceState == null) Motion.staggerIn(binding.content)
    }

    private fun reject(messageRes: Int) {
        showToast(messageRes)
        Motion.shake(binding.content)
        binding.content.performHapticFeedback(HapticFeedbackConstants.REJECT)
    }

    private fun attemptRegister() {
        val username = binding.editUsername.trimmedText()
        val password = binding.editPassword.trimmedText()
        val email = binding.editEmail.trimmedText()
        val phone = binding.editPhone.trimmedText()
        val parsedPhone = PhoneNumber.parse(phone)
        when {
            listOf(username, password, email, phone).any { it.isEmpty() } ->
                reject(R.string.error_fields_required)
            databaseHelper.isUsernameTaken(username) -> reject(R.string.error_username_taken)
            password.length < MIN_PASSWORD_LENGTH -> reject(R.string.error_password_short)
            !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> reject(R.string.error_email_invalid)
            parsedPhone == null -> {
                binding.layoutPhone.error = getString(R.string.error_phone_invalid)
                reject(R.string.error_phone_invalid)
            }
            databaseHelper.insertUser(username, password, email, parsedPhone.normalized) == -1L ->
                reject(R.string.error_register_failed)
            else -> {
                binding.buttonRegister.isEnabled = false
                binding.imageLogo.animate().rotationBy(FULL_TURN).setDuration(SUCCESS_SPIN_MILLIS).start()
                Motion.exitUp(binding.content) {
                    showToast(R.string.register_success)
                    openLogin()
                }
            }
        }
    }

    private fun updatePhoneState() {
        val input = binding.editPhone.trimmedText()
        val parsed = PhoneNumber.parse(input)
        binding.layoutPhone.error = null
        binding.layoutPhone.helperText = when {
            input.isEmpty() -> getString(R.string.phone_helper_default)
            parsed == null -> getString(R.string.phone_helper_unrecognized)
            parsed.format == PhoneNumber.Format.LOCAL ->
                getString(R.string.phone_helper_local, parsed.normalized)
            else -> getString(R.string.phone_helper_international, parsed.normalized)
        }
    }

    private fun openLogin() {
        startActivity(
            Intent(this, LoginActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        )
        overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, R.anim.fade_in, R.anim.slide_down_out)
        finish()
    }

    private companion object {
        const val MIN_PASSWORD_LENGTH = 5
        const val FULL_TURN = 360f
        const val SUCCESS_SPIN_MILLIS = 500L
    }
}

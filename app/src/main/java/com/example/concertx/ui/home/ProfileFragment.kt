package com.example.concertx.ui.home

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import androidx.fragment.app.Fragment
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import com.example.concertx.R
import com.example.concertx.data.DatabaseHelper
import com.example.concertx.data.SessionManager
import com.example.concertx.databinding.FragmentProfileBinding
import com.example.concertx.ui.auth.LoginActivity
import com.example.concertx.ui.gate.GateScannerActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private lateinit var sessionManager: SessionManager

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        sessionManager = SessionManager(requireContext())
        DatabaseHelper.getInstance(requireContext()).getUser(sessionManager.userId)?.let { user ->
            binding.textUsername.text = user.username
            binding.textEmail.text = user.email
            binding.textPhone.text = user.phoneNumber
            binding.textAvatar.text = user.username.take(1).uppercase()
        }
        binding.cardGate.setOnClickListener {
            startActivity(Intent(requireContext(), GateScannerActivity::class.java))
        }
        binding.buttonLogout.setOnClickListener { confirmLogout() }
        playEntrance()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun confirmLogout() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.logout_dialog_title)
            .setMessage(R.string.logout_dialog_message)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_logout) { _, _ -> logout() }
            .show()
    }

    private fun playEntrance() {
        val content = binding.content
        for (index in 0 until content.childCount) {
            val child = content.getChildAt(index)
            child.alpha = 0f
            child.translationY = ENTRANCE_SLIDE_DP * resources.displayMetrics.density
            child.animate().alpha(1f).translationY(0f)
                .setStartDelay(index * ENTRANCE_STAGGER_MILLIS)
                .setDuration(ENTRANCE_DURATION_MILLIS)
                .setInterpolator(FastOutSlowInInterpolator())
                .start()
        }
        binding.textAvatar.scaleX = 0f
        binding.textAvatar.scaleY = 0f
        binding.textAvatar.animate().scaleX(1f).scaleY(1f).setStartDelay(AVATAR_DELAY_MILLIS)
            .setDuration(AVATAR_DURATION_MILLIS).setInterpolator(OvershootInterpolator()).start()
    }

    private fun logout() {
        binding.buttonLogout.isEnabled = false
        binding.content.animate()
            .alpha(0f)
            .scaleX(LOGOUT_SCALE)
            .scaleY(LOGOUT_SCALE)
            .setDuration(LOGOUT_DURATION_MILLIS)
            .setInterpolator(FastOutSlowInInterpolator())
            .withEndAction {
                sessionManager.clear()
                val activity = activity ?: return@withEndAction
                activity.startActivity(
                    Intent(activity, LoginActivity::class.java)
                        .putExtra(LoginActivity.EXTRA_FROM_LOGOUT, true)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                )
                activity.overrideActivityTransition(
                    Activity.OVERRIDE_TRANSITION_OPEN,
                    R.anim.fade_in,
                    R.anim.fade_out
                )
            }
            .start()
    }

    private companion object {
        const val ENTRANCE_SLIDE_DP = 24f
        const val ENTRANCE_STAGGER_MILLIS = 70L
        const val ENTRANCE_DURATION_MILLIS = 380L
        const val AVATAR_DELAY_MILLIS = 200L
        const val AVATAR_DURATION_MILLIS = 450L
        const val LOGOUT_SCALE = 0.92f
        const val LOGOUT_DURATION_MILLIS = 320L
    }
}

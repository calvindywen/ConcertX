package com.example.concertx.ui.intro

import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.animation.AnticipateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import com.example.concertx.R
import com.example.concertx.data.SessionManager
import com.example.concertx.databinding.ActivityIntroBinding
import com.example.concertx.ui.auth.LoginActivity
import com.example.concertx.ui.home.HomeActivity

class IntroActivity : AppCompatActivity() {

    private lateinit var binding: ActivityIntroBinding
    private var lightsAnimator: ValueAnimator? = null
    private var hasNavigated = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        binding = ActivityIntroBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.setOnClickListener { goNext() }
        play()
    }

    override fun onDestroy() {
        lightsAnimator?.cancel()
        super.onDestroy()
    }

    private fun play() {
        val density = resources.displayMetrics.density
        binding.imageLogo.apply {
            scaleX = LOGO_START_SCALE
            scaleY = LOGO_START_SCALE
            rotation = LOGO_START_ROTATION
            alpha = 0f
            animate().scaleX(1f).scaleY(1f).rotation(0f).alpha(1f)
                .setDuration(LOGO_MILLIS)
                .setInterpolator(OvershootInterpolator(LOGO_OVERSHOOT))
                .start()
        }
        listOf(binding.textBrand, binding.textTagline, binding.equalizer).forEachIndexed { index, view ->
            view.alpha = 0f
            view.translationY = TEXT_SLIDE_DP * density
            view.animate().alpha(1f).translationY(0f)
                .setStartDelay(TEXT_DELAY_MILLIS + index * TEXT_STAGGER_MILLIS)
                .setDuration(TEXT_MILLIS)
                .setInterpolator(FastOutSlowInInterpolator())
                .start()
        }
        lightsAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            startDelay = LIGHTS_DELAY_MILLIS
            duration = LIGHTS_MILLIS
            interpolator = FastOutSlowInInterpolator()
            addUpdateListener { binding.lights.intensity = it.animatedValue as Float }
            start()
        }
        binding.root.postDelayed({ goNext() }, HOLD_MILLIS)
    }

    private fun goNext() {
        if (hasNavigated || isFinishing) return
        hasNavigated = true
        binding.imageLogo.animate().scaleX(EXIT_SCALE).scaleY(EXIT_SCALE).alpha(0f)
            .setStartDelay(0)
            .setDuration(EXIT_MILLIS)
            .setInterpolator(AnticipateInterpolator())
            .start()
        binding.root.animate().alpha(0f).setDuration(EXIT_MILLIS).withEndAction {
            val target = if (SessionManager(this).isLoggedIn) HomeActivity::class.java else LoginActivity::class.java
            startActivity(Intent(this, target))
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, R.anim.fade_in, R.anim.fade_out)
            finish()
        }.start()
    }

    private companion object {
        const val LOGO_START_SCALE = 0.2f
        const val LOGO_START_ROTATION = -60f
        const val LOGO_MILLIS = 700L
        const val LOGO_OVERSHOOT = 2.2f
        const val TEXT_SLIDE_DP = 18f
        const val TEXT_DELAY_MILLIS = 380L
        const val TEXT_STAGGER_MILLIS = 120L
        const val TEXT_MILLIS = 450L
        const val LIGHTS_DELAY_MILLIS = 200L
        const val LIGHTS_MILLIS = 900L
        const val HOLD_MILLIS = 2100L
        const val EXIT_SCALE = 1.6f
        const val EXIT_MILLIS = 320L
    }
}

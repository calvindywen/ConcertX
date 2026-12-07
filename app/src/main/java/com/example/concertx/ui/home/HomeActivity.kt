package com.example.concertx.ui.home

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.concertx.R
import com.example.concertx.databinding.ActivityHomeBinding

class HomeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHomeBinding
    private var currentIndex = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyInsets()

        binding.bottomNav.setOnItemSelectedListener { item ->
            showSection(item.itemId)
            true
        }
        binding.bottomNav.setOnItemReselectedListener { }
        currentIndex = indexOf(binding.bottomNav.selectedItemId)
        if (savedInstanceState == null) {
            showSection(binding.bottomNav.selectedItemId)
        }
    }

    private fun showSection(itemId: Int) {
        val fragment = when (itemId) {
            R.id.nav_transaction -> TransactionFragment()
            R.id.nav_profile -> ProfileFragment()
            else -> HomeFragment()
        }
        val target = indexOf(itemId)
        val transaction = supportFragmentManager.beginTransaction()
        if (supportFragmentManager.findFragmentById(R.id.fragment_container) != null) {
            if (target > currentIndex) {
                transaction.setCustomAnimations(R.anim.tab_enter_from_end, R.anim.tab_exit_to_start)
            } else {
                transaction.setCustomAnimations(R.anim.tab_enter_from_start, R.anim.tab_exit_to_end)
            }
        }
        currentIndex = target
        transaction.replace(R.id.fragment_container, fragment).commit()
    }

    private fun indexOf(itemId: Int): Int = when (itemId) {
        R.id.nav_transaction -> 1
        R.id.nav_profile -> 2
        else -> 0
    }

    private fun applyInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.setPadding(bars.left, bars.top, bars.right, maxOf(ime.bottom - bars.bottom, 0))
            insets
        }
    }
}

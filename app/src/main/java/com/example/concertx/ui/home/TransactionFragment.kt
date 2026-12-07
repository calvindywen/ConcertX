package com.example.concertx.ui.home

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.example.concertx.R
import com.example.concertx.data.DatabaseHelper
import com.example.concertx.data.SessionManager
import com.example.concertx.databinding.FragmentTransactionBinding
import com.example.concertx.ui.adapter.TransactionAdapter
import com.example.concertx.ui.ticket.TicketActivity

class TransactionFragment : Fragment() {

    private var _binding: FragmentTransactionBinding? = null
    private val binding get() = _binding!!
    private lateinit var databaseHelper: DatabaseHelper
    private lateinit var sessionManager: SessionManager
    private lateinit var transactionAdapter: TransactionAdapter
    private var emptyAnimator: ObjectAnimator? = null
    private var hasPlayedLayoutAnimation = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTransactionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        databaseHelper = DatabaseHelper.getInstance(requireContext())
        sessionManager = SessionManager(requireContext())
        transactionAdapter = TransactionAdapter { item ->
            startActivity(TicketActivity.newIntent(requireContext(), item.transactionId))
        }
        binding.recyclerTransactions.adapter = transactionAdapter
        binding.recyclerTransactions.layoutAnimation =
            AnimationUtils.loadLayoutAnimation(requireContext(), R.anim.layout_fall_down)
        binding.chipGroupFilter.setOnCheckedStateChangeListener { _, _ ->
            hasPlayedLayoutAnimation = false
            loadTransactions()
        }
    }

    override fun onResume() {
        super.onResume()
        loadTransactions()
    }

    override fun onDestroyView() {
        emptyAnimator?.cancel()
        emptyAnimator = null
        _binding = null
        super.onDestroyView()
    }

    private fun loadTransactions() {
        val currentBinding = _binding ?: return
        val showActive = currentBinding.chipGroupFilter.checkedChipId != R.id.chip_history
        val transactions = databaseHelper.getTransactions(sessionManager.userId)
            .filter { it.status.isActive == showActive }
        transactionAdapter.submitList(transactions) {
            if (!hasPlayedLayoutAnimation && transactions.isNotEmpty()) {
                hasPlayedLayoutAnimation = true
                currentBinding.recyclerTransactions.scheduleLayoutAnimation()
            }
        }
        currentBinding.textEmpty.setText(
            if (showActive) R.string.transaction_empty else R.string.transaction_history_empty
        )
        currentBinding.layoutEmpty.isVisible = transactions.isEmpty()
        currentBinding.recyclerTransactions.isVisible = transactions.isNotEmpty()
        updateEmptyAnimation(transactions.isEmpty())
    }

    private fun updateEmptyAnimation(show: Boolean) {
        val currentBinding = _binding ?: return
        if (!show) {
            emptyAnimator?.cancel()
            emptyAnimator = null
            return
        }
        if (emptyAnimator?.isRunning == true) return
        emptyAnimator = ObjectAnimator.ofFloat(
            currentBinding.imageEmpty,
            View.TRANSLATION_Y,
            0f,
            -EMPTY_BOB_DP * resources.displayMetrics.density
        ).apply {
            duration = EMPTY_BOB_MILLIS
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            start()
        }
    }

    private companion object {
        const val EMPTY_BOB_DP = 10f
        const val EMPTY_BOB_MILLIS = 900L
    }
}

package com.example.concertx.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.example.concertx.R
import com.example.concertx.data.DatabaseHelper
import com.example.concertx.data.SessionManager
import com.example.concertx.data.TransactionItem
import com.example.concertx.databinding.FragmentTransactionBinding
import com.example.concertx.ui.adapter.TransactionAdapter
import com.example.concertx.util.showToast
import com.example.concertx.util.trimmedText
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class TransactionFragment : Fragment() {

    private var _binding: FragmentTransactionBinding? = null
    private val binding get() = _binding!!
    private lateinit var databaseHelper: DatabaseHelper
    private lateinit var sessionManager: SessionManager
    private lateinit var transactionAdapter: TransactionAdapter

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
        transactionAdapter = TransactionAdapter(
            onUpdate = ::updateQuantity,
            onDelete = ::confirmDelete
        )
        binding.recyclerTransactions.adapter = transactionAdapter
    }

    override fun onResume() {
        super.onResume()
        loadTransactions()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun loadTransactions() {
        val currentBinding = _binding ?: return
        val transactions = databaseHelper.getTransactions(sessionManager.userId)
        transactionAdapter.submitList(transactions)
        currentBinding.textEmpty.isVisible = transactions.isEmpty()
        currentBinding.recyclerTransactions.isVisible = transactions.isNotEmpty()
    }

    private fun updateQuantity(item: TransactionItem, input: EditText) {
        val rawQuantity = input.trimmedText()
        val quantity = rawQuantity.toIntOrNull()
        when {
            rawQuantity.isEmpty() -> showInputError(input, R.string.error_quantity_required)
            quantity == null -> showInputError(input, R.string.error_quantity_not_number)
            quantity <= 0 -> showInputError(input, R.string.error_quantity_not_positive)
            databaseHelper.updateTransactionQuantity(item.transactionId, quantity) -> {
                input.text?.clear()
                input.error = null
                loadTransactions()
                requireContext().showToast(R.string.transaction_updated)
            }
            else -> requireContext().showToast(R.string.transaction_update_failed)
        }
    }

    private fun showInputError(input: EditText, @StringRes messageRes: Int) {
        input.error = getString(messageRes)
        input.requestFocus()
    }

    private fun confirmDelete(item: TransactionItem) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.delete_dialog_title)
            .setMessage(getString(R.string.delete_dialog_message, item.title))
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_delete) { _, _ ->
                if (databaseHelper.deleteTransaction(item.transactionId)) {
                    requireContext().showToast(R.string.transaction_deleted)
                }
                loadTransactions()
            }
            .show()
    }
}

package com.example.concertx.ui.search

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.example.concertx.data.DatabaseHelper
import com.example.concertx.databinding.ActivitySearchBinding
import com.example.concertx.ui.adapter.ConcertAdapter
import com.example.concertx.ui.detail.ConcertDetailActivity
import com.example.concertx.util.applySystemBarsPadding

class SearchActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySearchBinding
    private lateinit var databaseHelper: DatabaseHelper
    private lateinit var concertAdapter: ConcertAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivitySearchBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()

        databaseHelper = DatabaseHelper.getInstance(this)
        concertAdapter = ConcertAdapter { concert ->
            startActivity(ConcertDetailActivity.newIntent(this, concert.id))
        }
        binding.recyclerResults.adapter = concertAdapter
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.editKeyword.doAfterTextChanged { text -> search(text?.toString().orEmpty()) }
        search(binding.editKeyword.text?.toString().orEmpty())
    }

    private fun search(keyword: String) {
        val results = databaseHelper.searchConcerts(keyword)
        concertAdapter.submitList(results)
        binding.textEmpty.isVisible = results.isEmpty()
        binding.recyclerResults.isVisible = results.isNotEmpty()
    }
}

package com.example.concertx.ui.home

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.android.volley.Request
import com.android.volley.toolbox.JsonArrayRequest
import com.example.concertx.R
import com.example.concertx.data.Concert
import com.example.concertx.data.DatabaseHelper
import com.example.concertx.databinding.FragmentHomeBinding
import com.example.concertx.network.VolleyClient
import com.example.concertx.ui.adapter.ConcertAdapter
import com.example.concertx.ui.detail.ConcertDetailActivity
import com.example.concertx.ui.search.SearchActivity
import com.example.concertx.util.showToast
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var databaseHelper: DatabaseHelper
    private lateinit var concertAdapter: ConcertAdapter
    private var skeletonAnimator: ObjectAnimator? = null
    private var titleTapCount = 0
    private var lastTitleTapAt = 0L

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        databaseHelper = DatabaseHelper.getInstance(requireContext())
        concertAdapter = ConcertAdapter { concert ->
            startActivity(ConcertDetailActivity.newIntent(requireContext(), concert.id))
        }
        binding.recyclerConcerts.adapter = concertAdapter
        binding.imageSearch.setOnClickListener {
            startActivity(Intent(requireContext(), SearchActivity::class.java))
        }
        binding.textHomeTitle.setOnClickListener { onTitleTapped() }
        fetchConcerts()
    }

    override fun onDestroyView() {
        VolleyClient.getRequestQueue(requireContext()).cancelAll(REQUEST_TAG)
        skeletonAnimator?.cancel()
        skeletonAnimator = null
        _binding = null
        super.onDestroyView()
    }

    private fun fetchConcerts() {
        showLoading(true)
        val request = JsonArrayRequest(
            Request.Method.GET,
            getString(R.string.concert_api_url),
            null,
            { response ->
                databaseHelper.insertConcerts(Concert.listFromJson(response))
                showLoading(false)
                showStoredConcerts()
            },
            {
                requireContext().showToast(R.string.error_network)
                showLoading(false)
                showStoredConcerts()
            }
        )
        request.tag = REQUEST_TAG
        VolleyClient.getRequestQueue(requireContext()).add(request)
    }

    private fun showLoading(loading: Boolean) {
        binding.progressHome.visibility = if (loading) View.VISIBLE else View.INVISIBLE
        binding.layoutSkeleton.isVisible = loading
        binding.recyclerConcerts.isVisible = !loading
        binding.textEmpty.isVisible = false
        skeletonAnimator?.cancel()
        skeletonAnimator = null
        binding.layoutSkeleton.alpha = 1f
        if (loading) {
            skeletonAnimator = ObjectAnimator.ofFloat(
                binding.layoutSkeleton,
                View.ALPHA,
                1f,
                SKELETON_MIN_ALPHA
            ).apply {
                duration = SKELETON_PULSE_MILLIS
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                start()
            }
        }
    }

    private fun showStoredConcerts() {
        val concerts = databaseHelper.getAllConcerts()
        concertAdapter.submitList(concerts)
        binding.textEmpty.isVisible = concerts.isEmpty()
    }

    private fun onTitleTapped() {
        val now = SystemClock.elapsedRealtime()
        titleTapCount = if (now - lastTitleTapAt > TAP_WINDOW_MILLIS) 1 else titleTapCount + 1
        lastTitleTapAt = now
        if (titleTapCount >= EASTER_EGG_TAPS) {
            titleTapCount = 0
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.easter_egg_title)
                .setMessage(R.string.easter_egg_message)
                .setPositiveButton(R.string.easter_egg_dismiss, null)
                .show()
        }
    }

    private companion object {
        const val REQUEST_TAG = "home_concerts"
        const val SKELETON_MIN_ALPHA = 0.35f
        const val SKELETON_PULSE_MILLIS = 700L
        const val EASTER_EGG_TAPS = 7
        const val TAP_WINDOW_MILLIS = 1500L
    }
}

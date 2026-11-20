package com.ksu.swe483.vitrine.ui.orders

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.snackbar.Snackbar
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.databinding.ActivityOrdersBinding
import com.ksu.swe483.vitrine.util.ErrorHandler
import com.ksu.swe483.vitrine.util.applySystemBarsPadding

/**
 * My Orders (FR9): order history. Tap an order to see its items and track its status.
 * Opened from MainActivity's overflow menu ("My Orders"):
 *     startActivity(Intent(this, OrdersActivity::class.java))
 */
class OrdersActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOrdersBinding
    private val viewModel: OrdersViewModel by viewModels()

    private lateinit var orderAdapter: OrderAdapter

    /**
     * Opens the details screen and reloads the list when the user comes back, because the
     * details screen may have picked up a newer status (Lecture 3 p.8-9).
     */
    private val detailLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        viewModel.loadOrders()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityOrdersBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)   // back arrow

        orderAdapter = OrderAdapter { order ->
            // Lecture 6 p.11-13: list -> detail with an explicit Intent and an extra.
            val orderId = order.orderId
            if (orderId != null) {
                val intent = Intent(this, OrderDetailActivity::class.java)
                intent.putExtra(OrderDetailActivity.EXTRA_ORDER_ID, orderId)
                detailLauncher.launch(intent)
            }
        }
        binding.rvOrders.layoutManager = LinearLayoutManager(this)
        binding.rvOrders.adapter = orderAdapter

        binding.swipeRefresh.setOnRefreshListener {
            viewModel.loadOrders()
            render()   // stops the spinner if no request was made
        }
        binding.errorView.btnRetry.setOnClickListener { viewModel.loadOrders() }
        binding.emptyView.ivEmptyIcon.setImageResource(R.drawable.ic_receipt)
        binding.emptyView.tvEmptyMessage.text = getString(R.string.orders_empty)

        observeViewModel()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun observeViewModel() {
        viewModel.orders.observe(this) { orders ->
            orderAdapter.submitList(orders.orEmpty())
            render()
        }
        viewModel.isLoading.observe(this) { render() }
        viewModel.error.observe(this) { render() }

        viewModel.message.observe(this) { message ->
            if (message != null) {
                Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
                viewModel.onMessageShown()   // so it isn't shown again after rotation
            }
            render()   // stops the pull-to-refresh spinner when no request was made (offline)
        }

        viewModel.sessionExpired.observe(this) { expired ->
            if (expired) ErrorHandler.forceLogout(this)
        }
    }

    /** Sets every visibility from the current ViewModel values. */
    private fun render() {
        val loading = viewModel.isLoading.value == true
        val error = viewModel.error.value
        val orders = viewModel.orders.value

        // Refreshing over an existing list: the small pull-to-refresh spinner.
        binding.swipeRefresh.isRefreshing = loading && orders != null
        // Nothing to show yet: the big centred spinner.
        binding.loadingView.root.isVisible = loading && orders == null
        binding.errorView.root.isVisible = !loading && orders == null && error != null
        binding.errorView.tvErrorMessage.text = error
        // Loaded, but the user has never ordered ([] from the API, not an error).
        binding.emptyView.root.isVisible = orders != null && orders.isEmpty()
    }
}

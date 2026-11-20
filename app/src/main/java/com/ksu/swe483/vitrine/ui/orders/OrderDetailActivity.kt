package com.ksu.swe483.vitrine.ui.orders

import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.snackbar.Snackbar
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.data.model.Order
import com.ksu.swe483.vitrine.databinding.ActivityOrderDetailBinding
import com.ksu.swe483.vitrine.databinding.ViewOrderStepBinding
import com.ksu.swe483.vitrine.util.DateUtils
import com.ksu.swe483.vitrine.util.ErrorHandler
import com.ksu.swe483.vitrine.util.applySystemBarsPadding
import com.ksu.swe483.vitrine.util.toast

/**
 * Order details + status tracking (FR9): number, date, status, the four-step tracker,
 * the items and the total. Pull down to check for a newer status.
 *
 * Open it with an explicit Intent (Lecture 3 / Lecture 6 p.11-13):
 *     val intent = Intent(this, OrderDetailActivity::class.java)
 *     intent.putExtra(OrderDetailActivity.EXTRA_ORDER_ID, order.orderId)
 *     startActivity(intent)
 */
class OrderDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOrderDetailBinding
    private val viewModel: OrderDetailViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val orderId = intent.getStringExtra(EXTRA_ORDER_ID) ?: ""
        if (orderId.isBlank()) {
            // Programming mistake (opened without an id): nothing we can show.
            toast(getString(R.string.error_unexpected))
            finish()
            return
        }

        enableEdgeToEdge()
        binding = ActivityOrderDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)   // back arrow

        binding.rvOrderLines.layoutManager = LinearLayoutManager(this)
        binding.rvOrderLines.isNestedScrollingEnabled = false   // the page scrolls, not the list

        binding.swipeRefresh.setOnRefreshListener {
            viewModel.loadOrder()
            render()   // stops the spinner if no request was made
        }
        binding.errorView.btnRetry.setOnClickListener { viewModel.loadOrder() }
        binding.emptyView.ivEmptyIcon.setImageResource(R.drawable.ic_receipt)
        binding.emptyView.tvEmptyMessage.text = getString(R.string.order_not_found)

        observeViewModel()
        viewModel.start(orderId)   // does nothing after rotation (already started)
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun observeViewModel() {
        viewModel.order.observe(this) { order ->
            if (order != null) showOrder(order)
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

    /** Shows exactly one of: content, loading, error, empty. */
    private fun render() {
        val loading = viewModel.isLoading.value == true
        val error = viewModel.error.value
        val order = viewModel.order.value
        // isInitialized is true once a load has succeeded (even if no order was found).
        val loaded = viewModel.order.isInitialized

        binding.contentLayout.isVisible = order != null
        // Refreshing over the order: the small pull-to-refresh spinner.
        binding.swipeRefresh.isRefreshing = loading && order != null
        // Nothing to show yet: the big centred spinner.
        binding.loadingView.root.isVisible = loading && order == null
        binding.errorView.root.isVisible = !loading && order == null && error != null
        binding.errorView.tvErrorMessage.text = error
        // The API returned [] for this id.
        binding.emptyView.root.isVisible = !loading && order == null && error == null && loaded
    }

    private fun showOrder(order: Order) {
        val number = order.displayNumber
        binding.tvOrderNumber.text = if (number != null) {
            getString(R.string.order_number, number)
        } else {
            getString(R.string.order_number_unknown)
        }

        val date = DateUtils.formatDateTime(order.createdAt)
        binding.tvDate.isVisible = date != null
        binding.tvDate.text = if (date != null) getString(R.string.order_placed_on, date) else ""

        OrderStatus.bindChip(binding.chipStatus, order.status)
        renderSteps(order.status)

        binding.rvOrderLines.adapter = OrderLineAdapter(order.lineItems)
        binding.tvTotal.text = getString(R.string.price_format, order.totalAmount)
    }

    /**
     * The tracker: every step up to the current status gets a filled check in the status colour,
     * the current step's title is bold, later steps are grey. Once the order is Completed
     * there is nothing left to wait for, so the "pull down" hint is hidden.
     */
    private fun renderSteps(status: String?) {
        val current = OrderStatus.stepIndex(status)   // -1 if unknown: every step stays grey
        val steps = listOf(binding.stepPending, binding.stepAccepted, binding.stepReady, binding.stepCompleted)
        val titles = listOf(
            R.string.order_status_pending, R.string.order_status_accepted,
            R.string.order_status_ready, R.string.order_status_completed
        )
        val descriptions = listOf(
            R.string.order_step_pending, R.string.order_step_accepted,
            R.string.order_step_ready, R.string.order_step_completed
        )

        for (i in steps.indices) {
            bindStep(steps[i], titles[i], descriptions[i], reached = i <= current, isCurrent = i == current, status)
        }
        binding.tvStatusHint.isVisible = current != OrderStatus.STEPS.lastIndex
    }

    private fun bindStep(
        step: ViewOrderStepBinding,
        titleRes: Int,
        descriptionRes: Int,
        reached: Boolean,
        isCurrent: Boolean,
        status: String?
    ) {
        step.tvStepTitle.text = getString(titleRes)
        step.tvStepDescription.text = getString(descriptionRes)
        step.tvStepTitle.setTypeface(null, if (isCurrent) Typeface.BOLD else Typeface.NORMAL)

        val color = if (reached) OrderStatus.colorRes(status) else R.color.status_inactive
        step.ivStepIcon.setImageResource(if (reached) R.drawable.ic_check_circle else R.drawable.ic_circle_outline)
        step.ivStepIcon.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(this, color))

        // Steps not reached yet are faded.
        step.root.alpha = if (reached) 1f else 0.5f
    }

    companion object {
        const val EXTRA_ORDER_ID = "EXTRA_ORDER_ID"
    }
}

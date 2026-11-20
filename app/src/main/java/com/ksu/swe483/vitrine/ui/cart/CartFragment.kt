package com.ksu.swe483.vitrine.ui.cart

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.view.MenuProvider
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.snackbar.Snackbar
import com.ksu.swe483.vitrine.MainActivity
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.data.model.Order
import com.ksu.swe483.vitrine.databinding.FragmentCartBinding
import com.ksu.swe483.vitrine.ui.orders.OrderDetailActivity
import com.ksu.swe483.vitrine.ui.product.ProductDetailActivity
import com.ksu.swe483.vitrine.util.ErrorHandler

/**
 * Fourth bottom-nav tab (FR7): the user's cart.
 *   - "+" / "-" change the quantity, the trash icon removes an item (with UNDO)
 *   - "Clear cart" in the toolbar empties the cart after a confirmation dialog
 *   - tap a row to open the product details
 *   - "Place order" turns the cart into an order after a confirmation dialog (FR8)
 * Same structure as VitrineFragment: observers -> render().
 */
class CartFragment : Fragment() {

    private var _binding: FragmentCartBinding? = null
    private val binding get() = _binding!!

    private val viewModel: CartViewModel by viewModels()

    private lateinit var cartAdapter: CartAdapter

    /** The "Order placed" dialog while it is open (closed in [onDestroyView] on rotation). */
    private var orderPlacedDialog: AlertDialog? = null

    /**
     * Opens the details screen and reloads the cart when the user comes back, because they
     * may have tapped "Add to cart" there (Lecture 3 p.8-9: registerForActivityResult).
     */
    private val detailLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        viewModel.loadCart()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCartBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        cartAdapter = CartAdapter(
            onItemClick = { item ->
                // productId can be null in the JSON; then there is no product page to open.
                if (item.productId != null) {
                    val intent = Intent(requireContext(), ProductDetailActivity::class.java)
                    intent.putExtra(ProductDetailActivity.EXTRA_PRODUCT_ID, item.productId)
                    detailLauncher.launch(intent)
                }
            },
            onIncrease = { item -> viewModel.increaseQuantity(item) },
            onDecrease = { item -> viewModel.decreaseQuantity(item) },
            onRemove = { item -> viewModel.removeItem(item) }
        )
        binding.rvCart.layoutManager = LinearLayoutManager(requireContext())
        binding.rvCart.adapter = cartAdapter

        binding.swipeRefresh.setOnRefreshListener {
            viewModel.loadCart()
            render()   // stops the spinner if the refresh was skipped (a change is running)
        }
        binding.errorView.btnRetry.setOnClickListener { viewModel.loadCart() }
        binding.btnPlaceOrder.setOnClickListener { confirmPlaceOrder() }
        binding.emptyView.ivEmptyIcon.setImageResource(R.drawable.ic_cart)
        binding.emptyView.tvEmptyMessage.text = getString(R.string.cart_empty)

        setUpMenu()
        observeViewModel()
    }

    /**
     * Adds "Clear cart" to MainActivity's toolbar while this tab is on screen.
     * The fragment's MenuProvider is the fragment version of onCreateOptionsMenu /
     * onOptionsItemSelected (Lecture 2 p.13-14). It is removed automatically when the tab closes.
     */
    private fun setUpMenu() {
        requireActivity().addMenuProvider(object : MenuProvider {
            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
                menuInflater.inflate(R.menu.menu_cart, menu)
            }

            override fun onPrepareMenu(menu: Menu) {
                // Only offer "Clear cart" when there is something to clear.
                val hasItems = viewModel.cart.value?.lineItems?.isNotEmpty() == true
                menu.findItem(R.id.action_clear_cart)?.isVisible = hasItems
            }

            override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
                return when (menuItem.itemId) {
                    R.id.action_clear_cart -> {
                        confirmClearCart()
                        true
                    }
                    else -> false
                }
            }
        }, viewLifecycleOwner, Lifecycle.State.RESUMED)
    }

    /** Destructive action, so ask first (Lecture 6 p.10). */
    private fun confirmClearCart() {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.cart_clear_title)
            .setMessage(R.string.cart_clear_message)
            .setPositiveButton(R.string.cart_clear_confirm) { dialog, _ ->
                dialog.dismiss()
                viewModel.clearCart()
            }
            .setNegativeButton(R.string.cancel) { dialog, _ -> dialog.dismiss() }
            .show()
    }

    /** Placing an order can't be undone, so show what will be ordered and ask first (FR8). */
    private fun confirmPlaceOrder() {
        val cart = viewModel.cart.value ?: return
        val count = cart.lineItems.sumOf { it.quantity }
        val itemsText = resources.getQuantityString(R.plurals.cart_items_count, count, count)
        val totalText = getString(R.string.price_format, cart.totalPrice)

        AlertDialog.Builder(requireContext())
            .setTitle(R.string.order_confirm_title)
            .setMessage(getString(R.string.order_confirm_message, itemsText, totalText))
            .setPositiveButton(R.string.order_confirm) { dialog, _ ->
                dialog.dismiss()
                viewModel.submitOrder()
            }
            .setNegativeButton(R.string.cancel) { dialog, _ -> dialog.dismiss() }
            .show()
    }

    /** "Order placed" confirmation with the order number, the total and the status. */
    private fun showOrderPlaced(order: Order) {
        val totalText = getString(R.string.price_format, order.totalAmount)
        val number = order.displayNumber
        val text = if (number != null) {
            getString(R.string.order_placed_message, number, totalText)
        } else {
            getString(R.string.order_placed_message_no_number, totalText)
        }

        val builder = AlertDialog.Builder(requireContext())
            .setTitle(R.string.order_placed_title)
            .setMessage(text)
            .setPositiveButton(R.string.ok) { dialog, _ -> dialog.dismiss() }

        // "Track order" opens the new order's details and status (FR9).
        val orderId = order.orderId
        if (orderId != null) {
            builder.setNeutralButton(R.string.order_track) { dialog, _ ->
                dialog.dismiss()
                val intent = Intent(requireContext(), OrderDetailActivity::class.java)
                intent.putExtra(OrderDetailActivity.EXTRA_ORDER_ID, orderId)
                startActivity(intent)
            }
        }
        // The event is cleared only when the user closes the dialog (OK, Track order, Back or a
        // tap outside), not right after show(), so after rotation it is shown again.
        builder.setOnDismissListener {
            orderPlacedDialog = null
            viewModel.onOrderShown()
        }
        orderPlacedDialog = builder.show()
    }

    private fun observeViewModel() {
        viewModel.cart.observe(viewLifecycleOwner) { cart ->
            cartAdapter.submitList(cart?.lineItems.orEmpty())
            requireActivity().invalidateOptionsMenu()   // show / hide "Clear cart"
            render()
        }
        viewModel.isLoading.observe(viewLifecycleOwner) { render() }
        viewModel.isUpdating.observe(viewLifecycleOwner) { render() }
        viewModel.isSubmitting.observe(viewLifecycleOwner) { render() }
        viewModel.error.observe(viewLifecycleOwner) { render() }

        // The order went through (one-off event, reset so rotation doesn't show it twice).
        viewModel.placedOrder.observe(viewLifecycleOwner) { order ->
            if (order != null && orderPlacedDialog == null) showOrderPlaced(order)
        }

        viewModel.message.observe(viewLifecycleOwner) { message ->
            if (message != null) {
                showSnackbar(Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG))
                viewModel.onMessageShown()   // so it isn't shown again after rotation
            }
            render()   // stops the pull-to-refresh spinner when no request was made (offline)
        }

        // "Removed" Snackbar with UNDO (Lecture 6 p.9).
        viewModel.removedItem.observe(viewLifecycleOwner) { item ->
            if (item != null) {
                val snackbar = Snackbar.make(binding.root, R.string.cart_item_removed, Snackbar.LENGTH_LONG)
                    .setAction(R.string.undo) { viewModel.undoRemove(item) }
                showSnackbar(snackbar)
                viewModel.onRemovedShown()
            }
        }

        viewModel.sessionExpired.observe(viewLifecycleOwner) { expired ->
            if (expired) ErrorHandler.forceLogout(requireContext())
        }
    }

    /** Shows the Snackbar above the summary bar (when it is visible) so it doesn't cover the total. */
    private fun showSnackbar(snackbar: Snackbar) {
        if (binding.cardSummary.isVisible) snackbar.setAnchorView(binding.cardSummary)
        snackbar.show()
    }

    /** Sets every visibility from the current ViewModel values. */
    private fun render() {
        val loading = viewModel.isLoading.value == true
        val updating = viewModel.isUpdating.value == true
        val submitting = viewModel.isSubmitting.value == true
        val error = viewModel.error.value
        val cart = viewModel.cart.value
        val items = cart?.lineItems.orEmpty()

        // Refreshing over an existing cart: the small pull-to-refresh spinner.
        binding.swipeRefresh.isRefreshing = loading && cart != null
        // Nothing to show yet: the big centred spinner.
        binding.loadingView.root.isVisible = loading && cart == null
        binding.errorView.root.isVisible = !loading && cart == null && error != null
        binding.errorView.tvErrorMessage.text = error
        // Loaded, but there is nothing in the cart.
        binding.emptyView.root.isVisible = cart != null && items.isEmpty()

        // A quantity change / remove / clear / place order is running.
        binding.progressUpdate.isVisible = updating || submitting

        // No tab switching while the order is sent, or its confirmation would be lost.
        // (Known gap: pressing Back still closes the app; the order is then placed without a dialog.)
        (activity as? MainActivity)?.setTabsEnabled(!submitting)

        // Place order: disabled while any request runs, so the order can't be sent twice.
        binding.btnPlaceOrder.isEnabled = !updating && !submitting && !loading
        binding.btnPlaceOrder.text = getString(if (submitting) R.string.order_placing else R.string.order_place)

        // Summary bar: only when there are items.
        binding.cardSummary.isVisible = items.isNotEmpty()
        if (cart != null) {
            val count = items.sumOf { it.quantity }   // total pieces, e.g. 2 lattes + 1 cake = 3
            binding.tvTotalItems.text = resources.getQuantityString(R.plurals.cart_items_count, count, count)
            binding.tvTotalPrice.text = getString(R.string.price_format, cart.totalPrice)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        // Rotation: close the dialog without telling the ViewModel, so the new view shows it again.
        orderPlacedDialog?.setOnDismissListener(null)
        orderPlacedDialog?.dismiss()
        orderPlacedDialog = null
        (activity as? MainActivity)?.setTabsEnabled(true)
        _binding = null
    }
}

package com.ksu.swe483.vitrine.ui.orders

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.data.model.Order
import com.ksu.swe483.vitrine.databinding.ItemOrderBinding
import com.ksu.swe483.vitrine.util.DateUtils

/**
 * Rows of My Orders. ListAdapter + DiffUtil (Lecture 5 p.11) because pull-to-refresh can change
 * a status, and DiffUtil then only redraws that row.
 *
 * @param onItemClick row tapped -> open the order details
 */
class OrderAdapter(
    private val onItemClick: (Order) -> Unit
) : ListAdapter<Order, OrderAdapter.OrderViewHolder>(OrderDiffCallback) {

    class OrderViewHolder(val binding: ItemOrderBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OrderViewHolder {
        val binding = ItemOrderBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return OrderViewHolder(binding)
    }

    override fun onBindViewHolder(holder: OrderViewHolder, position: Int) {
        val order = getItem(position)
        val context = holder.itemView.context
        val b = holder.binding

        val number = order.displayNumber
        b.tvOrderNumber.text = if (number != null) {
            context.getString(R.string.order_number, number)
        } else {
            context.getString(R.string.order_number_unknown)
        }

        // Unreadable date -> show nothing rather than the raw server text.
        b.tvDate.text = DateUtils.formatDateTime(order.createdAt).orEmpty()

        // "3 items · 58.50 SAR" (pieces, e.g. 2 lattes + 1 cake = 3)
        val count = order.lineItems.sumOf { it.quantity }
        val itemsText = context.resources.getQuantityString(R.plurals.cart_items_count, count, count)
        val totalText = context.getString(R.string.price_format, order.totalAmount)
        b.tvSummary.text = context.getString(R.string.order_summary, itemsText, totalText)

        OrderStatus.bindChip(b.chipStatus, order.status)

        holder.itemView.setOnClickListener { onItemClick(order) }
    }
}

/** Tells DiffUtil how to compare two orders (used by OrderAdapter). */
private object OrderDiffCallback : DiffUtil.ItemCallback<Order>() {
    override fun areItemsTheSame(oldItem: Order, newItem: Order) = oldItem.orderId == newItem.orderId
    override fun areContentsTheSame(oldItem: Order, newItem: Order) = oldItem == newItem
}

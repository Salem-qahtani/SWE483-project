package com.ksu.swe483.vitrine.ui.cart

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ksu.swe483.vitrine.R
import com.ksu.swe483.vitrine.data.model.CartItem
import com.ksu.swe483.vitrine.databinding.ItemCartBinding
import com.ksu.swe483.vitrine.util.loadImage

/**
 * Rows of the Cart tab. ListAdapter + DiffUtil (Lecture 5 p.11) because the cart changes
 * often (quantity, remove, UNDO) and DiffUtil only redraws the rows that changed.
 *
 * @param onItemClick row tapped -> open the product details
 * @param onIncrease  "+" tapped
 * @param onDecrease  "-" tapped (disabled at quantity 1: use the trash icon to remove)
 * @param onRemove    trash icon tapped
 */
class CartAdapter(
    private val onItemClick: (CartItem) -> Unit,
    private val onIncrease: (CartItem) -> Unit,
    private val onDecrease: (CartItem) -> Unit,
    private val onRemove: (CartItem) -> Unit
) : ListAdapter<CartItem, CartAdapter.CartViewHolder>(CartDiffCallback) {

    class CartViewHolder(val binding: ItemCartBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CartViewHolder {
        val binding = ItemCartBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return CartViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CartViewHolder, position: Int) {
        val item = getItem(position)
        val context = holder.itemView.context
        val b = holder.binding

        b.ivProduct.loadImage(item.imageUrl)
        b.tvName.text = item.name.orEmpty()
        b.tvUnitPrice.text = context.getString(R.string.cart_unit_price, item.price)
        b.tvQuantity.text = context.getString(R.string.cart_quantity, item.quantity)
        b.tvSubtotal.text = context.getString(R.string.price_format, item.subtotal)

        // The product may have gone out of stock after it was added to the cart.
        b.tvAvailability.isVisible = !item.isAvailable
        b.ivProduct.alpha = if (item.isAvailable) 1f else 0.5f

        // "-" stops at 1 (removing is the trash icon's job). "+" is off for out-of-stock items.
        val canDecrease = item.quantity > 1
        val canIncrease = item.isAvailable
        b.btnDecrease.isEnabled = canDecrease
        b.btnDecrease.alpha = if (canDecrease) 1f else 0.38f
        b.btnIncrease.isEnabled = canIncrease
        b.btnIncrease.alpha = if (canIncrease) 1f else 0.38f

        holder.itemView.setOnClickListener { onItemClick(item) }
        b.btnIncrease.setOnClickListener { onIncrease(item) }
        b.btnDecrease.setOnClickListener { onDecrease(item) }
        b.btnRemove.setOnClickListener { onRemove(item) }
    }
}

/** Tells DiffUtil how to compare two cart rows (used by CartAdapter). */
private object CartDiffCallback : DiffUtil.ItemCallback<CartItem>() {
    override fun areItemsTheSame(oldItem: CartItem, newItem: CartItem) = oldItem.itemId == newItem.itemId
    override fun areContentsTheSame(oldItem: CartItem, newItem: CartItem) = oldItem == newItem
}

package com.lcmm.sysbar.android.components

import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.LinearLayoutCompat
import androidx.core.content.withStyledAttributes
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.lcmm.sysbar.android.R
import com.lcmm.sysbar.android.models.Order
import com.lcmm.sysbar.android.models.OrderItem
import com.lcmm.sysbar.android.utils.StringUtils
import com.lcmm.sysbar.android.utils.ViewUtils
import com.lcmm.sysbar.android.viewModel.OrderSummaryViewModel
import java.math.BigDecimal

class OrderSummaryView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val confirmButton: MaterialButton
    private val cancelButton: MaterialButton
    private val titleText: TextView
    private val totalText: TextView
    private val recyclerView: RecyclerView
    private val orderFooter: LinearLayoutCompat
    private val orderSummary: LinearLayoutCompat

    private var summaryActionsListener: OrderSummaryActionsListener? = null
    private val orderItemAdapter: OrderItemAdapter
    private var viewModel: OrderSummaryViewModel? = null
    private var order: Order? = null
    private var isReadOnly = false

    init {
        LayoutInflater.from(context).inflate(R.layout.order_summary_view, this, true)

        confirmButton = findViewById(R.id.confirmButton)
        cancelButton = findViewById(R.id.cancelButton)
        titleText = findViewById(R.id.titleText)
        totalText = findViewById(R.id.summaryTotalText)
        recyclerView = findViewById(R.id.orderItemsList)
        orderFooter = findViewById(R.id.orderFooter)
        orderSummary = findViewById(R.id.orderSummary)

        context.withStyledAttributes(attrs, R.styleable.OrderSummaryView, defStyleAttr, 0) {
            isReadOnly = getBoolean(R.styleable.OrderSummaryView_isReadOnly, false)
        }

        if (isReadOnly) {
            orderFooter.visibility = GONE
        }

        recyclerView.layoutManager = LinearLayoutManager(context)
        recyclerView.addItemDecoration(DividerItemDecoration(context, DividerItemDecoration.VERTICAL))

        orderItemAdapter = OrderItemAdapter(mutableListOf()) { position ->
            orderItemAdapter.removeAt(position)
            updateSummaryState()
        }
        recyclerView.adapter = orderItemAdapter

        initListeners()
        initViewModel()
    }

    private fun initViewModel() {
        val activity = context as? AppCompatActivity ?: return
        val vm = ViewModelProvider(activity)[OrderSummaryViewModel::class.java]
        viewModel = vm
        vm.orderSummary.observe(activity) {
            updateSummaryState()
        }
    }

    private fun initListeners() {
        confirmButton.setOnClickListener {
            summaryActionsListener?.onConfirmButtonClick()
        }

        cancelButton.setOnClickListener {
            summaryActionsListener?.onCancelButtonClick()
        }
    }

    fun setOrderSummaryActionsListener(listener: OrderSummaryActionsListener) {
        this.summaryActionsListener = listener
    }

    fun setOrder(order: Order) {
        this.order = order
        titleText.text = order.table.name
        val items = order.items?.toMutableList() ?: mutableListOf()
        orderItemAdapter.submitItems(items)
        updateSummaryState()
    }

    fun addItem(item: OrderItem) {
        val currentItems = orderItemAdapter.getItems()
        val existingIndex = currentItems.indexOfFirst {
            it.itemId == null && it.productId == item.productId && it.comment.isEmpty()
        }

        if (existingIndex >= 0) {
            currentItems[existingIndex].quantity += item.quantity
            orderItemAdapter.notifyItemChanged(existingIndex)
            recyclerView.post { recyclerView.scrollToPosition(existingIndex) }
        } else {
            orderItemAdapter.addItem(item)
            val targetIndex = orderItemAdapter.itemCount - 1
            if (targetIndex >= 0) {
                recyclerView.post { recyclerView.scrollToPosition(targetIndex) }
            }
        }

        updateSummaryState()
    }

    fun removeNewItems() {
        val removed = orderItemAdapter.removeNewItems()
        if (removed) {
            updateSummaryState()
        }
    }

    fun getNewItems(): List<OrderItem> {
        return orderItemAdapter.getItems().filter { it.itemId == null }
    }

    private fun getAllItems(): List<OrderItem> {
        return orderItemAdapter.getItems()
    }

    private fun getTotalFromItems(items: List<OrderItem>): String {
        var total = BigDecimal.ZERO
        for (item in items) {
            total = total.add(item.getTotal())
        }
        return StringUtils.decimalToCurrencyFormat(total)
    }

    private fun updateSummaryState() {
        totalText.text = getTotalFromItems(getAllItems())
        val hasNewItems = getNewItems().any { it.quantity > 0 }
        ViewUtils.toggleButton(context, confirmButton, hasNewItems, R.color.success)
        ViewUtils.toggleButton(context, cancelButton, hasNewItems, R.color.warning)
    }
}

class OrderItemAdapter(
    private val items: MutableList<OrderItem>,
    private val onItemDelete: (Int) -> Unit
) : RecyclerView.Adapter<OrderItemAdapter.OrderItemViewHolder>() {

    class OrderItemViewHolder(val orderItemView: OrderItemView) : RecyclerView.ViewHolder(orderItemView)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OrderItemViewHolder {
        val itemView = OrderItemView(parent.context)
        itemView.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        return OrderItemViewHolder(itemView)
    }

    override fun onBindViewHolder(holder: OrderItemViewHolder, position: Int) {
        val item = items[position]
        holder.orderItemView.bindData(item)
        holder.orderItemView.setDeleteClickListener {
            val currentPos = holder.bindingAdapterPosition
            if (currentPos != RecyclerView.NO_POSITION) {
                onItemDelete(currentPos)
            }
        }
    }

    override fun getItemCount(): Int = items.size

    @SuppressLint("NotifyDataSetChanged")
    fun submitItems(newItems: List<OrderItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    fun addItem(item: OrderItem) {
        items.add(item)
        notifyItemInserted(items.lastIndex)
    }

    fun removeAt(position: Int) {
        if (position in items.indices) {
            items.removeAt(position)
            notifyItemRemoved(position)
        }
    }

    @SuppressLint("NotifyDataSetChanged")
    fun removeNewItems(): Boolean {
        val changed = items.removeAll { it.itemId == null }
        if (changed) {
            notifyDataSetChanged()
        }
        return changed
    }

    fun getItems(): MutableList<OrderItem> = items
}

interface OrderSummaryActionsListener {
    fun onConfirmButtonClick()
    fun onCancelButtonClick()
}
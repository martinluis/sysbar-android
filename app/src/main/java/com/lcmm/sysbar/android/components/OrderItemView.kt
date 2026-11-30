package com.lcmm.sysbar.android.components

import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.LinearLayoutCompat
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.lifecycle.ViewModelProvider
import com.lcmm.sysbar.android.R
import com.lcmm.sysbar.android.models.OrderItem
import com.lcmm.sysbar.android.utils.StringUtils
import com.lcmm.sysbar.android.viewModel.OrderSummaryViewModel

class OrderItemView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayoutCompat(context, attrs, defStyleAttr) {

    private val quantityText: TextView
    private val productText: TextView
    private val totalText: TextView
    private val commentText: TextView

    private val addButton: ImageButton
    private val subtractButton: ImageButton
    private val deleteButton: ImageButton
    private val editButton: ImageButton

    private val statusBar: View
    private val actionsContainer: ConstraintLayout

    private lateinit var orderItem: OrderItem
    private var viewModel: OrderSummaryViewModel? = null

    init {
        LayoutInflater.from(context).inflate(R.layout.order_item_view, this, true)

        quantityText = findViewById(R.id.quantityText)
        productText = findViewById(R.id.productText)
        totalText = findViewById(R.id.totalText)
        commentText = findViewById(R.id.commentText)
        addButton = findViewById(R.id.addButton)
        subtractButton = findViewById(R.id.subtractButton)
        deleteButton = findViewById(R.id.deleteButton)
        editButton = findViewById(R.id.editButton)
        statusBar = findViewById(R.id.statusBar)
        actionsContainer = findViewById(R.id.actionsContainer)

        val args = context.obtainStyledAttributes(attrs, R.styleable.OrderItemView, defStyleAttr, 0)
        args.recycle()

        initView()
        initViewModel()
    }

    @SuppressLint("SetTextI18n")
    private fun initView() {
        addButton.setOnClickListener {
            if (!::orderItem.isInitialized) return@setOnClickListener
            orderItem.quantity++
            refreshItemTexts()
            viewModel?.updateOrderSummary("")
        }

        subtractButton.setOnClickListener {
            if (!::orderItem.isInitialized) return@setOnClickListener
            orderItem.quantity--
            if (orderItem.quantity < 0) {
                orderItem.quantity = 0
            }
            refreshItemTexts()
            viewModel?.updateOrderSummary("")
        }

        editButton.setOnClickListener {
            if (!::orderItem.isInitialized) return@setOnClickListener
            showEditPopup()
        }
    }

    @SuppressLint("SetTextI18n")
    private fun refreshItemTexts() {
        quantityText.text = orderItem.quantity.toString()
        totalText.text = StringUtils.decimalToCurrencyFormat(orderItem.getTotal())
        commentText.text = orderItem.comment
        commentText.visibility = if (orderItem.comment.isEmpty()) View.GONE else View.VISIBLE
    }

    fun bindData(orderItem: OrderItem) {
        this.orderItem = orderItem
        productText.text = orderItem.productName
        refreshItemTexts()

        val itemId = orderItem.itemId
        if (itemId != null && itemId != 0L) {
            setupConfirmedItems()
        } else {
            setupUnconfirmedItems()
        }
    }

    private fun setupConfirmedItems() {
        actionsContainer.visibility = View.GONE
        quantityText.setTextColor(context.getColor(R.color.black))
        statusBar.setBackgroundColor(context.getColor(R.color.success))
    }

    private fun setupUnconfirmedItems() {
        actionsContainer.visibility = View.VISIBLE
        quantityText.setTextColor(context.getColor(R.color.success))
        statusBar.setBackgroundColor(context.getColor(R.color.alert))
    }

    private fun initViewModel() {
        val activity = context as? AppCompatActivity ?: return
        viewModel = ViewModelProvider(activity)[OrderSummaryViewModel::class.java]
    }

    fun setDeleteClickListener(listener: OnClickListener) {
        deleteButton.setOnClickListener(listener)
    }

    @SuppressLint("InflateParams")
    private fun showEditPopup() {
        val customPopup = OrderItemEditPopup(context, orderItem)

        customPopup.setOnConfirmClickListener {
            bindData(customPopup.getOrderItem())
            customPopup.dismiss()
            viewModel?.updateOrderSummary("")
        }

        customPopup.showPopup(editButton)
    }
}
package com.lcmm.sysbar.android.components

import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.RadioGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.LinearLayoutCompat
import androidx.core.widget.addTextChangedListener
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.RecyclerView
import com.google.android.flexbox.FlexWrap
import com.google.android.flexbox.FlexboxLayoutManager
import com.lcmm.sysbar.android.R
import com.lcmm.sysbar.android.enums.ProductType
import com.lcmm.sysbar.android.models.Product
import com.lcmm.sysbar.android.viewModel.ProductViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SearchProductView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayoutCompat(context, attrs, defStyleAttr) {

    private lateinit var recyclerView: RecyclerView
    private lateinit var filterEditText: EditText
    private lateinit var filterRadioGroup: RadioGroup
    private lateinit var productViewModel: ProductViewModel

    private val productItemAdapter = ProductItemAdapter(emptyList()) { product ->
        productViewModel.addProductToOrder(product)
    }

    init {
        LayoutInflater.from(context).inflate(R.layout.product_search_view, this, true)
        initView()
        initListeners()
        initViewModels()
    }

    private fun initView() {
        recyclerView = findViewById(R.id.recyclerView)
        filterEditText = findViewById(R.id.filterEditText)
        filterRadioGroup = findViewById(R.id.filterRadioGroup)

        val flexboxLayoutManager = FlexboxLayoutManager(context).apply {
            flexWrap = FlexWrap.WRAP
        }
        recyclerView.layoutManager = flexboxLayoutManager
        recyclerView.adapter = productItemAdapter
    }

    private fun initListeners() {
        filterEditText.addTextChangedListener { editable ->
            val query = editable?.toString().orEmpty()
            productItemAdapter.filter(query, filterRadioGroup.checkedRadioButtonId, debounceMs = 250L)
        }

        filterEditText.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                val query = filterEditText.text?.toString().orEmpty()
                productItemAdapter.filter(query, filterRadioGroup.checkedRadioButtonId, debounceMs = 0L)
                true
            } else {
                false
            }
        }

        filterRadioGroup.setOnCheckedChangeListener { _, checkedId ->
            val query = filterEditText.text?.toString().orEmpty()
            productItemAdapter.filter(query, checkedId, debounceMs = 0L)
        }
    }

    private fun initViewModels() {
        val activity = context as? AppCompatActivity ?: return
        productViewModel = ViewModelProvider(activity)[ProductViewModel::class.java]
        productViewModel.productsLiveData.observe(activity) { products ->
            handleProductsResponse(products)
        }
        productViewModel.fetchProducts()
    }

    private fun handleProductsResponse(products: List<Product>) {
        productItemAdapter.submitProducts(products)
        val query = filterEditText.text?.toString().orEmpty()
        productItemAdapter.filter(query, filterRadioGroup.checkedRadioButtonId, debounceMs = 0L)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        productItemAdapter.clear()
    }
}

class ProductItemAdapter(
    private var items: List<Product>,
    private val onClickListener: (Product) -> Unit
) : RecyclerView.Adapter<ProductItemAdapter.ProductItemViewHolder>() {

    private var filteredItems: List<Product> = items
    private val adapterScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var filterJob: Job? = null

    class ProductItemViewHolder(val productItemView: ProductItemView) : RecyclerView.ViewHolder(productItemView)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProductItemViewHolder {
        val itemView = ProductItemView(parent.context)

        val layoutParams = FlexboxLayoutManager.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        val scale = parent.resources.displayMetrics.density
        val marginPx = (5.0f * scale + 0.5f).toInt()
        layoutParams.setMargins(marginPx, marginPx, marginPx, marginPx)
        itemView.layoutParams = layoutParams

        return ProductItemViewHolder(itemView)
    }

    override fun onBindViewHolder(holder: ProductItemViewHolder, position: Int) {
        val item = filteredItems[position]
        holder.productItemView.bindData(item)
        holder.productItemView.setClickListener {
            onClickListener(item)
        }
    }

    override fun getItemCount(): Int = filteredItems.size

    @SuppressLint("NotifyDataSetChanged")
    fun submitProducts(newItems: List<Product>) {
        items = newItems
        filteredItems = newItems
        notifyDataSetChanged()
    }

    @SuppressLint("NotifyDataSetChanged")
    fun filter(query: String, option: Int, debounceMs: Long = 250L) {
        filterJob?.cancel()
        val snapshotItems = items
        val previousFiltered = filteredItems
        val trimmedQuery = query.trim()

        filterJob = adapterScope.launch {
            if (debounceMs > 0L && trimmedQuery.isNotEmpty()) {
                delay(debounceMs)
            }

            val result = withContext(Dispatchers.Default) {
                val byType = when (option) {
                    R.id.drinkRadioButton -> snapshotItems.filter { it.type == ProductType.DRINK }
                    R.id.foodRadioButton -> snapshotItems.filter { it.type == ProductType.FOOD }
                    else -> snapshotItems
                }

                if (trimmedQuery.isNotEmpty()) {
                    byType.filter { it.name.contains(trimmedQuery, ignoreCase = true) }
                } else {
                    byType
                }
            }

            if (result != previousFiltered) {
                filteredItems = result
                notifyDataSetChanged()
            }
        }
    }

    fun clear() {
        filterJob?.cancel()
        adapterScope.cancel()
    }
}
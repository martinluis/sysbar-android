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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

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
            val delayMs = if (query.isEmpty()) 0L else 150L
            productItemAdapter.filter(query, filterRadioGroup.checkedRadioButtonId, debounceMs = delayMs)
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
        productViewModel.fetchProducts(20)
    }

    private fun handleProductsResponse(products: List<Product>) {
        val query = filterEditText.text?.toString().orEmpty()
        productItemAdapter.setProductsAndFilter(
            newItems = products,
            query = query,
            option = filterRadioGroup.checkedRadioButtonId
        )
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        productItemAdapter.cancelPendingFilter()
    }
}

class ProductItemAdapter(
    private var items: List<Product>,
    private val onClickListener: (Product) -> Unit
) : RecyclerView.Adapter<ProductItemAdapter.ProductItemViewHolder>() {

    private var filteredItems: List<Product> = items
    private val adapterJob = SupervisorJob()
    private val adapterScope = CoroutineScope(adapterJob + Dispatchers.Main.immediate)
    private var filterJob: Job? = null
    private var itemMarginPx: Int? = null

    class ProductItemViewHolder(val productItemView: ProductItemView) : RecyclerView.ViewHolder(productItemView)

    private fun resolveMarginPx(parent: ViewGroup): Int {
        itemMarginPx?.let { return it }
        val scale = parent.resources.displayMetrics.density
        val computed = (5.0f * scale + 0.5f).toInt()
        itemMarginPx = computed
        return computed
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProductItemViewHolder {
        val itemView = ProductItemView(parent.context)
        val marginPx = resolveMarginPx(parent)

        val layoutParams = FlexboxLayoutManager.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            setMargins(marginPx, marginPx, marginPx, marginPx)
        }
        itemView.layoutParams = layoutParams

        val holder = ProductItemViewHolder(itemView)
        itemView.setClickListener {
            val pos = holder.bindingAdapterPosition
            if (pos != RecyclerView.NO_POSITION && pos in filteredItems.indices) {
                onClickListener(filteredItems[pos])
            }
        }
        return holder
    }

    override fun onBindViewHolder(holder: ProductItemViewHolder, position: Int) {
        holder.productItemView.bindData(filteredItems[position])
    }

    override fun getItemCount(): Int = filteredItems.size

    private data class FilterResult(
        val items: List<Product>,
        val hasChanged: Boolean,
        val isAppend: Boolean,
        val previousSize: Int
    )

    private fun applyFilterResult(result: FilterResult) {
        if (!result.hasChanged) return
        val previousSize = result.previousSize
        filteredItems = result.items

        if (result.isAppend) {
            notifyItemRangeInserted(previousSize, result.items.size - previousSize)
        } else {
            @SuppressLint("NotifyDataSetChanged")
            notifyDataSetChanged()
        }
    }

    fun setProductsAndFilter(newItems: List<Product>, query: String, option: Int) {
        filterJob?.cancel()
        items = newItems
        val currentFiltered = filteredItems
        val normalizedQuery = query.trim().lowercase()

        filterJob = adapterScope.launch {
            val result = withContext(Dispatchers.Default) {
                evaluateFilter(newItems, currentFiltered, normalizedQuery, option)
            }
            applyFilterResult(result)
        }
    }

    fun filter(query: String, option: Int, debounceMs: Long = 120L) {
        filterJob?.cancel()
        val snapshotItems = items
        val currentFiltered = filteredItems
        val normalizedQuery = query.trim().lowercase()

        filterJob = adapterScope.launch {
            if (debounceMs > 0L) {
                delay(debounceMs.milliseconds)
            }

            val result = withContext(Dispatchers.Default) {
                evaluateFilter(snapshotItems, currentFiltered, normalizedQuery, option)
            }
            applyFilterResult(result)
        }
    }

    private fun evaluateFilter(
        source: List<Product>,
        previousFiltered: List<Product>,
        normalizedQuery: String,
        option: Int
    ): FilterResult {
        val targetType = when (option) {
            R.id.drinkRadioButton -> ProductType.DRINK
            R.id.foodRadioButton -> ProductType.FOOD
            else -> null
        }

        val nextItems = if (targetType == null && normalizedQuery.isEmpty()) {
            source
        } else {
            source.filter { product ->
                val matchesType = targetType == null || product.type == targetType
                val matchesQuery = normalizedQuery.isEmpty() ||
                        product.name.lowercase().contains(normalizedQuery)
                matchesType && matchesQuery
            }
        }

        val hasChanged = nextItems != previousFiltered
        val isAppend = hasChanged &&
                nextItems.size > previousFiltered.size &&
                previousFiltered.indices.all { idx -> nextItems[idx].id == previousFiltered[idx].id }

        return FilterResult(
            items = nextItems,
            hasChanged = hasChanged,
            isAppend = isAppend,
            previousSize = previousFiltered.size
        )
    }

    fun cancelPendingFilter() {
        filterJob?.cancel()
    }
}
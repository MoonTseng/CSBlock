package com.github.moontseng.csblock.sample.block.demo

import android.view.LayoutInflater
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.github.moontseng.csblock.base.BaseUIBlock
import com.github.moontseng.csblock.sample.data.DocumentData
import com.github.moontseng.csblock.sample.data.SimpleUIData
import com.github.moontseng.csblock.sample.databinding.*
import com.github.moontseng.csblock.sample.service.IAnalyticsService
import com.github.moontseng.csblock.ui.DefaultUIEvent

/**
 * 文档列表Block - 演示列表展示
 */
class DocumentListUIBlock : BaseUIBlock<SimpleUIData, BlockDocumentListBinding>() {
    
    private var documents = listOf<DocumentData>()
    
    override fun createViewBinding(): BlockDocumentListBinding {
        return BlockDocumentListBinding.inflate(LayoutInflater.from(rootView?.context))
    }
    
    override suspend fun onBindData(data: SimpleUIData) {
        // 根据数据更新列表
    }
    
    override suspend fun onBlockCreated() {
        super.onBlockCreated()
        setupRecyclerView()
        setupRefresh()
    }
    
    private fun setupRecyclerView() {
        binding.recyclerView.layoutManager = LinearLayoutManager(binding.root.context)
        // 这里可以设置适配器
        binding.recyclerView.adapter = DocumentAdapter { document ->
            onDocumentClick(document)
        }
    }
    
    private fun setupRefresh() {
        binding.swipeRefresh.setOnRefreshListener {
            sendUIEvent(DefaultUIEvent("refresh_requested", ""))
        }
    }
    
    private fun onDocumentClick(document: DocumentData) {
        runSafely {
            // 记录点击事件
            if (hasBlockService(IAnalyticsService::class)) {
                getBlockService(IAnalyticsService::class)
                    .trackUserAction("document_click", document.id)
            }
            
            sendUIEvent(DefaultUIEvent("item_selected", document.id))
        }
    }
    
    /**
     * 更新文档列表
     */
    fun updateDocuments(documents: List<DocumentData>) {
        this.documents = documents
        runOnUIThread {
            (binding.recyclerView.adapter as? DocumentAdapter)?.updateDocuments(documents)
            binding.swipeRefresh.isRefreshing = false
        }
    }
    
    /**
     * 简单的文档适配器实现
     */
    private class DocumentAdapter(
        private val onItemClick: (DocumentData) -> Unit
    ) : RecyclerView.Adapter<DocumentAdapter.ViewHolder>() {
        
        private var documents = listOf<DocumentData>()
        
        fun updateDocuments(newDocuments: List<DocumentData>) {
            documents = newDocuments
            notifyDataSetChanged()
        }
        
        override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): ViewHolder {
            val binding = ItemSimpleDocumentBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false
            )
            return ViewHolder(binding)
        }
        
        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.bind(documents[position], onItemClick)
        }
        
        override fun getItemCount() = documents.size
        
        class ViewHolder(private val binding: ItemSimpleDocumentBinding) : 
            RecyclerView.ViewHolder(binding.root) {
            
            fun bind(document: DocumentData, onItemClick: (DocumentData) -> Unit) {
                binding.tvTitle.text = document.title
                binding.tvDescription.text = document.description
                binding.tvPageCount.text = "${document.pageCount}页"
                
                binding.root.setOnClickListener {
                    onItemClick(document)
                }
            }
        }
    }
}

/**
 * 过滤Block - 演示过滤和排序功能
 */
class FilterUIBlock : BaseUIBlock<SimpleUIData, BlockFilterBinding>() {
    
    override fun createViewBinding(): BlockFilterBinding {
        return BlockFilterBinding.inflate(LayoutInflater.from(rootView?.context))
    }
    
    override suspend fun onBindData(data: SimpleUIData) {
        // 根据数据更新过滤器状态
    }
    
    override suspend fun onBlockCreated() {
        super.onBlockCreated()
        setupFilters()
    }
    
    private fun setupFilters() {
        // 过滤按钮
        binding.btnAll.setOnClickListener {
            sendUIEvent(DefaultUIEvent("filter_changed", "all"))
            updateFilterButtons("all")
        }
        
        binding.btnLocked.setOnClickListener {
            sendUIEvent(DefaultUIEvent("filter_changed", "locked"))
            updateFilterButtons("locked")
        }
        
        binding.btnUnlocked.setOnClickListener {
            sendUIEvent(DefaultUIEvent("filter_changed", "unlocked"))
            updateFilterButtons("unlocked")
        }
        
        // 排序选项
        binding.spinnerSort.setOnItemSelectedListener(object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                val sortOptions = arrayOf("title", "date", "size")
                sendUIEvent(DefaultUIEvent("sort_changed", sortOptions[position]))
            }
            
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
        })
        
        // 设置默认状态
        updateFilterButtons("all")
    }
    
    private fun updateFilterButtons(activeFilter: String) {
        binding.btnAll.isSelected = activeFilter == "all"
        binding.btnLocked.isSelected = activeFilter == "locked"
        binding.btnUnlocked.isSelected = activeFilter == "unlocked"
    }
}

/**
 * 状态Block - 演示状态展示
 */
class StatusUIBlock : BaseUIBlock<SimpleUIData, BlockStatusBinding>() {
    
    override fun createViewBinding(): BlockStatusBinding {
        return BlockStatusBinding.inflate(LayoutInflater.from(rootView?.context))
    }
    
    override suspend fun onBindData(data: SimpleUIData) {
        binding.tvStatus.text = data.content
    }
    
    override suspend fun onBlockCreated() {
        super.onBlockCreated()
        binding.tvStatus.text = "就绪"
    }
    
    /**
     * 更新状态文本
     */
    fun updateStatus(status: String) {
        runOnUIThread {
            binding.tvStatus.text = status
        }
    }
}
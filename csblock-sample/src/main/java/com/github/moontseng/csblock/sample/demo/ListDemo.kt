package com.github.moontseng.csblock.sample.demo

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.github.moontseng.csblock.base.BaseUIBlock
import com.github.moontseng.csblock.sample.data.DocumentData
import com.github.moontseng.csblock.sample.data.SimpleUIData
import com.github.moontseng.csblock.sample.databinding.ItemDocumentListBinding
import com.github.moontseng.csblock.sample.databinding.ViewBlockListDemoBinding
import com.github.moontseng.csblock.sample.service.*
import com.github.moontseng.csblock.service.BlockServiceRegistry
import com.github.moontseng.csblock.ui.DefaultUIEvent
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

/**
 * 列表场景Demo - 展示Block在RecyclerView中的使用
 * 
 * 特点：
 * - 不依赖BRVAH，使用原生RecyclerView
 * - 每个列表项使用独立的Block
 * - Block复用和池化
 * - 性能优化
 * 
 * @author MoonTseng
 * @since 1.0.0
 */
class ListDemoView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : androidx.constraintlayout.widget.ConstraintLayout(context, attrs, defStyleAttr) {
    
    private val binding = ViewBlockListDemoBinding.inflate(
        LayoutInflater.from(context), this, true
    )
    
    private lateinit var adapter: DocumentBlockAdapter
    private var lifecycleOwner: LifecycleOwner? = null
    
    init {
        setupRecyclerView()
        setupServices()
    }
    
    private fun setupServices() {
        // 确保服务已注册
        if (!BlockServiceRegistry.hasService(IDocumentService::class)) {
            BlockServiceRegistry.registerService(
                IDocumentService::class,
                DocumentServiceImpl()
            )
        }
        
        if (!BlockServiceRegistry.hasService(IImageService::class)) {
            BlockServiceRegistry.registerService(
                IImageService::class,
                ImageServiceImpl()
            )
        }
        
        if (!BlockServiceRegistry.hasService(IAnalyticsService::class)) {
            BlockServiceRegistry.registerService(
                IAnalyticsService::class,
                AnalyticsServiceImpl()
            )
        }
    }
    
    private fun setupRecyclerView() {
        binding.recyclerView.layoutManager = LinearLayoutManager(context)
    }
    
    /**
     * 设置生命周期拥有者
     */
    fun setLifecycleOwner(owner: LifecycleOwner) {
        this.lifecycleOwner = owner
        adapter = DocumentBlockAdapter(owner) { document ->
            handleDocumentClick(document)
        }
        binding.recyclerView.adapter = adapter
    }
    
    /**
     * 更新文档列表
     */
    fun updateDocuments(documents: List<DocumentData>) {
        if (::adapter.isInitialized) {
            adapter.updateDocuments(documents)
        }
    }
    
    /**
     * 显示加载状态
     */
    fun showLoading(show: Boolean) {
        binding.progressBar.visibility = if (show) 
            android.view.View.VISIBLE else android.view.View.GONE
    }
    
    private fun handleDocumentClick(document: DocumentData) {
        // 处理文档点击事件
        if (BlockServiceRegistry.hasService(IAnalyticsService::class)) {
            val analytics = BlockServiceRegistry.getBlockService(IAnalyticsService::class)
            lifecycleOwner?.let { owner ->
                if (owner is androidx.lifecycle.LifecycleOwner) {
                    (owner as androidx.lifecycle.LifecycleOwner).lifecycleScope.launch {
                        analytics.trackUserAction("list_item_click", document.id)
                    }
                }
            }
        }
    }
}

/**
 * 文档Block适配器 - 不依赖BRVAH
 */
class DocumentBlockAdapter(
    private val lifecycleOwner: LifecycleOwner,
    private val onItemClick: (DocumentData) -> Unit
) : RecyclerView.Adapter<DocumentBlockAdapter.BlockViewHolder>() {
    
    private var documents = listOf<DocumentData>()
    private val blockPool = mutableListOf<DocumentItemBlock>()
    
    fun updateDocuments(newDocuments: List<DocumentData>) {
        documents = newDocuments
        notifyDataSetChanged()
    }
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BlockViewHolder {
        // 尝试从池中获取Block，否则创建新的
        val block = blockPool.removeFirstOrNull() ?: DocumentItemBlock()
        
        // 初始化Block
        lifecycleOwner.lifecycleScope.launch {
            block.onCreate()
        }
        
        return BlockViewHolder(block, onItemClick)
    }
    
    override fun onBindViewHolder(holder: BlockViewHolder, position: Int) {
        holder.bind(documents[position])
    }
    
    override fun onViewRecycled(holder: BlockViewHolder) {
        super.onViewRecycled(holder)
        
        // 将Block放回池中复用
        holder.block.reset()
        if (blockPool.size < 10) { // 限制池大小
            blockPool.add(holder.block)
        } else {
            // 销毁多余的Block
            lifecycleOwner.lifecycleScope.launch {
                holder.block.onDestroy()
            }
        }
    }
    
    override fun getItemCount() = documents.size
    
    class BlockViewHolder(
        val block: DocumentItemBlock,
        private val onItemClick: (DocumentData) -> Unit
    ) : RecyclerView.ViewHolder(block.rootView!!) {
        
        fun bind(document: DocumentData) {
            lifecycleOwner.lifecycleScope.launch {
                block.bindData(SimpleUIData(document.title))
                block.setDocument(document)
                block.setOnClickListener { onItemClick(document) }
            }
        }
        
        private val lifecycleOwner: LifecycleOwner 
            get() = itemView.context as LifecycleOwner
    }
}

/**
 * 文档项Block - 用于列表项展示
 */
class DocumentItemBlock : BaseUIBlock<SimpleUIData, ItemDocumentListBinding>() {
    
    private var currentDocument: DocumentData? = null
    private val dateFormat = SimpleDateFormat("yyyy/MM/dd", Locale.getDefault())
    private var clickListener: (() -> Unit)? = null
    
    override fun createViewBinding(): ItemDocumentListBinding {
        return ItemDocumentListBinding.inflate(LayoutInflater.from(rootView?.context))
    }
    
    override suspend fun onBindData(data: SimpleUIData) {
        // 基础数据绑定在setDocument中处理
    }
    
    override suspend fun onBlockCreated() {
        super.onBlockCreated()
        setupClickListener()
    }
    
    private fun setupClickListener() {
        binding.root.setOnClickListener {
            clickListener?.invoke()
            
            // 发送点击事件
            currentDocument?.let { document ->
                sendUIEvent(DefaultUIEvent("item_click", document.id))
            }
        }
        
        binding.btnMore.setOnClickListener {
            currentDocument?.let { document ->
                sendUIEvent(DefaultUIEvent("item_more_click", document.id))
            }
        }
    }
    
    /**
     * 设置文档数据
     */
    fun setDocument(document: DocumentData) {
        currentDocument = document
        
        runOnUIThread {
            with(binding) {
                tvTitle.text = document.title
                tvDescription.text = document.description
                tvPageCount.text = "${document.pageCount}页"
                tvCreateTime.text = dateFormat.format(Date(document.createTime))
                tvFileSize.text = formatFileSize(document.size)
                
                // 设置锁定状态
                ivLock.visibility = if (document.isLocked) 
                    android.view.View.VISIBLE else android.view.View.GONE
                
                // 设置选中状态
                root.isSelected = document.isSelected
            }
            
            loadThumbnail(document.thumbnailUrl)
        }
    }
    
    /**
     * 设置点击监听器
     */
    fun setOnClickListener(listener: () -> Unit) {
        clickListener = listener
    }
    
    /**
     * 重置Block状态（用于复用）
     */
    fun reset() {
        currentDocument = null
        clickListener = null
        runOnUIThread {
            binding.ivThumbnail.setImageDrawable(null)
        }
    }
    
    private fun loadThumbnail(url: String) {
        runSafely {
            if (hasBlockService(IImageService::class)) {
                getBlockService(IImageService::class)
                    .loadImage(url, binding.ivThumbnail)
            }
        }
    }
    
    private fun formatFileSize(bytes: Long): String {
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        
        return when {
            mb >= 1 -> String.format("%.1f MB", mb)
            kb >= 1 -> String.format("%.1f KB", kb)
            else -> "${bytes}B"
        }
    }
}
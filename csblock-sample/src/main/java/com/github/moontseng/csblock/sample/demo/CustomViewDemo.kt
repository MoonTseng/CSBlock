package com.github.moontseng.csblock.sample.demo

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.github.moontseng.csblock.base.BaseBusinessBlock
import com.github.moontseng.csblock.base.BaseUIBlock
import com.github.moontseng.csblock.business.BlockService
import com.github.moontseng.csblock.sample.data.DocumentData
import com.github.moontseng.csblock.sample.data.SimpleUIData
import com.github.moontseng.csblock.sample.databinding.ViewDocumentCardDemoBinding
import com.github.moontseng.csblock.sample.service.*
import com.github.moontseng.csblock.service.BlockServiceRegistry
import com.github.moontseng.csblock.ui.DefaultUIEvent
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import kotlin.reflect.KClass

/**
 * 自定义View场景Demo - 展示Block在自定义View中的复合使用
 * 
 * 特点：
 * - 组合多个Block形成复杂自定义View
 * - 内部Block通信
 * - 封装成可复用组件
 * - 支持外部事件监听
 * 
 * @author MoonTseng
 * @since 1.0.0
 */
class DocumentCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {
    
    private val binding = ViewDocumentCardDemoBinding.inflate(
        LayoutInflater.from(context), this, true
    )
    
    // 组合的Block
    private val thumbnailBlock = ThumbnailUIBlock()
    private val infoBlock = DocumentInfoUIBlock()
    private val actionBlock = DocumentActionUIBlock()
    
    // 业务Block
    private val cardBusinessBlock = DocumentCardBusinessBlock()
    
    // 外部监听器
    private var onDocumentClickListener: ((DocumentData) -> Unit)? = null
    private var onActionClickListener: ((String, DocumentData) -> Unit)? = null
    
    private var lifecycleOwner: LifecycleOwner? = null
    private var currentDocument: DocumentData? = null
    
    init {
        setupServices()
    }
    
    private fun setupServices() {
        // 确保基础服务已注册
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
    
    /**
     * 设置生命周期拥有者
     */
    fun setLifecycleOwner(owner: LifecycleOwner) {
        this.lifecycleOwner = owner
        initializeBlocks()
    }
    
    private fun initializeBlocks() {
        lifecycleOwner?.lifecycleScope?.launch {
            // 初始化所有Block
            thumbnailBlock.onCreate()
            infoBlock.onCreate()
            actionBlock.onCreate()
            cardBusinessBlock.onCreate()
            
            // 绑定到容器
            thumbnailBlock.attachTo(binding.thumbnailContainer)
            infoBlock.attachTo(binding.infoContainer)
            actionBlock.attachTo(binding.actionContainer)
            
            setupBlockCommunication()
        }
    }
    
    private fun setupBlockCommunication() {
        lifecycleOwner?.lifecycleScope?.launch {
            // 监听缩略图Block事件
            thumbnailBlock.uiEvents.collect { event ->
                when (event.eventType) {
                    "thumbnail_click" -> {
                        currentDocument?.let { document ->
                            cardBusinessBlock.handleThumbnailClick(document)
                            onDocumentClickListener?.invoke(document)
                        }
                    }
                }
            }
        }
        
        lifecycleOwner?.lifecycleScope?.launch {
            // 监听信息Block事件
            infoBlock.uiEvents.collect { event ->
                when (event.eventType) {
                    "info_click" -> {
                        currentDocument?.let { document ->
                            onDocumentClickListener?.invoke(document)
                        }
                    }
                }
            }
        }
        
        lifecycleOwner?.lifecycleScope?.launch {
            // 监听操作Block事件
            actionBlock.uiEvents.collect { event ->
                when (event.eventType) {
                    "action_click" -> {
                        val action = event.data as String
                        currentDocument?.let { document ->
                            cardBusinessBlock.handleAction(action, document)
                            onActionClickListener?.invoke(action, document)
                        }
                    }
                }
            }
        }
    }
    
    /**
     * 设置文档数据
     */
    fun setDocument(document: DocumentData) {
        currentDocument = document
        
        lifecycleOwner?.lifecycleScope?.launch {
            // 更新各个Block的数据
            thumbnailBlock.bindData(SimpleUIData(document.thumbnailUrl))
            infoBlock.setDocumentInfo(document)
            actionBlock.setDocument(document)
        }
    }
    
    /**
     * 设置文档点击监听器
     */
    fun setOnDocumentClickListener(listener: (DocumentData) -> Unit) {
        onDocumentClickListener = listener
    }
    
    /**
     * 设置操作点击监听器
     */
    fun setOnActionClickListener(listener: (String, DocumentData) -> Unit) {
        onActionClickListener = listener
    }
    
    /**
     * 销毁资源
     */
    fun destroy() {
        lifecycleOwner?.lifecycleScope?.launch {
            thumbnailBlock.onDestroy()
            infoBlock.onDestroy()
            actionBlock.onDestroy()
            cardBusinessBlock.onDestroy()
        }
    }
}

/**
 * 缩略图Block
 */
class ThumbnailUIBlock : BaseUIBlock<SimpleUIData, com.github.moontseng.csblock.sample.databinding.BlockThumbnailBinding>() {
    
    override fun createViewBinding() = com.github.moontseng.csblock.sample.databinding.BlockThumbnailBinding.inflate(
        LayoutInflater.from(rootView?.context)
    )
    
    override suspend fun onBindData(data: SimpleUIData) {
        val imageUrl = data.content
        loadImage(imageUrl)
    }
    
    override suspend fun onBlockCreated() {
        super.onBlockCreated()
        
        binding.root.setOnClickListener {
            sendUIEvent(DefaultUIEvent("thumbnail_click", ""))
        }
    }
    
    private fun loadImage(url: String) {
        runSafely {
            if (hasBlockService(IImageService::class)) {
                getBlockService(IImageService::class)
                    .loadImage(url, binding.ivThumbnail)
            }
        }
    }
}

/**
 * 文档信息Block
 */
class DocumentInfoUIBlock : BaseUIBlock<SimpleUIData, com.github.moontseng.csblock.sample.databinding.BlockDocumentInfoBinding>() {
    
    private val dateFormat = SimpleDateFormat("yyyy/MM/dd", Locale.getDefault())
    
    override fun createViewBinding() = com.github.moontseng.csblock.sample.databinding.BlockDocumentInfoBinding.inflate(
        LayoutInflater.from(rootView?.context)
    )
    
    override suspend fun onBindData(data: SimpleUIData) {
        // 基础数据绑定在setDocumentInfo中处理
    }
    
    override suspend fun onBlockCreated() {
        super.onBlockCreated()
        
        binding.root.setOnClickListener {
            sendUIEvent(DefaultUIEvent("info_click", ""))
        }
    }
    
    /**
     * 设置文档信息
     */
    fun setDocumentInfo(document: DocumentData) {
        runOnUIThread {
            with(binding) {
                tvTitle.text = document.title
                tvDescription.text = document.description
                tvPageCount.text = "${document.pageCount}页"
                tvCreateTime.text = dateFormat.format(Date(document.createTime))
                
                // 设置锁定状态
                ivLock.visibility = if (document.isLocked) 
                    android.view.View.VISIBLE else android.view.View.GONE
            }
        }
    }
}

/**
 * 文档操作Block
 */
class DocumentActionUIBlock : BaseUIBlock<SimpleUIData, com.github.moontseng.csblock.sample.databinding.BlockDocumentActionBinding>() {
    
    private var currentDocument: DocumentData? = null
    
    override fun createViewBinding() = com.github.moontseng.csblock.sample.databinding.BlockDocumentActionBinding.inflate(
        LayoutInflater.from(rootView?.context)
    )
    
    override suspend fun onBindData(data: SimpleUIData) {
        // 操作状态在setDocument中处理
    }
    
    override suspend fun onBlockCreated() {
        super.onBlockCreated()
        setupActions()
    }
    
    private fun setupActions() {
        binding.btnShare.setOnClickListener {
            sendUIEvent(DefaultUIEvent("action_click", "share"))
        }
        
        binding.btnDownload.setOnClickListener {
            sendUIEvent(DefaultUIEvent("action_click", "download"))
        }
        
        binding.btnDelete.setOnClickListener {
            sendUIEvent(DefaultUIEvent("action_click", "delete"))
        }
        
        binding.btnFavorite.setOnClickListener {
            currentDocument?.let { document ->
                val action = if (document.isSelected) "unfavorite" else "favorite"
                sendUIEvent(DefaultUIEvent("action_click", action))
            }
        }
    }
    
    /**
     * 设置文档数据
     */
    fun setDocument(document: DocumentData) {
        currentDocument = document
        
        runOnUIThread {
            // 更新收藏按钮状态
            binding.btnFavorite.isSelected = document.isSelected
            
            // 根据锁定状态调整操作可用性
            val isEnabled = !document.isLocked
            binding.btnShare.isEnabled = isEnabled
            binding.btnDownload.isEnabled = isEnabled
            binding.btnDelete.isEnabled = isEnabled
        }
    }
}

/**
 * 文档卡片业务Block
 */
class DocumentCardBusinessBlock : BaseBusinessBlock() {
    
    override fun defineServices(): Map<KClass<out BlockService>, BlockService> {
        return mapOf(
            IDocumentCardService::class to DocumentCardServiceImpl()
        )
    }
    
    suspend fun handleThumbnailClick(document: DocumentData) {
        runSafely {
            getBlockService(IAnalyticsService::class)
                .trackUserAction("card_thumbnail_click", document.id)
        }
    }
    
    suspend fun handleAction(action: String, document: DocumentData) {
        runSafely {
            getBlockService(IAnalyticsService::class)
                .trackUserAction("card_action_$action", document.id)
            
            // 处理具体操作
            when (action) {
                "share" -> shareDocument(document)
                "download" -> downloadDocument(document)
                "delete" -> deleteDocument(document)
                "favorite", "unfavorite" -> toggleFavorite(document)
            }
        }
    }
    
    private suspend fun shareDocument(document: DocumentData) {
        // 分享逻辑
    }
    
    private suspend fun downloadDocument(document: DocumentData) {
        // 下载逻辑
    }
    
    private suspend fun deleteDocument(document: DocumentData) {
        // 删除逻辑
    }
    
    private suspend fun toggleFavorite(document: DocumentData) {
        // 收藏/取消收藏逻辑
    }
}

/**
 * 文档卡片服务接口
 */
interface IDocumentCardService : BlockService {
    override val serviceType: String get() = "DocumentCardService"
    
    suspend fun performCardAction(action: String, documentId: String): Boolean
}

/**
 * 文档卡片服务实现
 */
class DocumentCardServiceImpl : IDocumentCardService {
    
    override suspend fun performCardAction(action: String, documentId: String): Boolean {
        // 模拟操作处理
        kotlinx.coroutines.delay(100)
        println("DocumentCard: Performing $action on document $documentId")
        return true
    }
}
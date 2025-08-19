package com.github.moontseng.csblock.sample.migration

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.lifecycle.LifecycleOwner
import com.github.moontseng.csblock.base.BaseUIBlock
import com.github.moontseng.csblock.brvah.cymchad.CSBlockItemProvider
import com.github.moontseng.csblock.business.BlockService
import com.github.moontseng.csblock.message.BlockEvent
import com.github.moontseng.csblock.ui.UIAction
import com.github.moontseng.csblock.ui.UIState
import com.intsig.camscanner.R
import com.intsig.camscanner.databinding.ItemMaindocListModeDocTypeUpgradeBinding
import com.intsig.camscanner.datastruct.DocItem
import com.intsig.log.LogUtils
import kotlin.reflect.KClass

/**
 * DocItemProviderNew迁移到CSBlock的示例
 * 展示如何将现有的BaseItemProvider迁移到CSBlock架构
 * 
 * @author MoonTseng
 * @since 1.0.0
 */
class DocumentCSBlockProvider(
    lifecycleOwner: LifecycleOwner,
    private val onItemClick: ((DocItem) -> Unit)? = null,
    private val onItemLongClick: ((DocItem) -> Unit)? = null,
    private val onMoreClick: ((DocItem) -> Unit)? = null
) : CSBlockItemProvider<DocItem>(lifecycleOwner) {
    
    override val itemViewType: Int = DOC_ITEM_TYPE
    override val layoutId: Int = R.layout.item_maindoc_list_mode_doc_type_upgrade
    
    override fun createBlock(parent: ViewGroup): DocumentBlock {
        return DocumentBlock(
            parent = parent,
            onItemClick = onItemClick,
            onItemLongClick = onItemLongClick,
            onMoreClick = onMoreClick
        )
    }
    
    companion object {
        const val DOC_ITEM_TYPE = 100
    }
}

/**
 * 文档UI Block
 * 负责文档的UI展示和交互逻辑
 */
class DocumentBlock(
    private val parent: ViewGroup,
    private val onItemClick: ((DocItem) -> Unit)? = null,
    private val onItemLongClick: ((DocItem) -> Unit)? = null,
    private val onMoreClick: ((DocItem) -> Unit)? = null
) : BaseUIBlock<DocItem, ItemMaindocListModeDocTypeUpgradeBinding>() {
    
    companion object {
        private const val TAG = "DocumentBlock"
    }
    
    private var currentDocItem: DocItem? = null
    private val thumbnailService by lazy { DocumentThumbnailService() }
    private val lockStateService by lazy { DocumentLockStateService() }
    private val timeFormatService by lazy { DocumentTimeFormatService() }
    
    override fun createViewBinding(): ItemMaindocListModeDocTypeUpgradeBinding {
        return ItemMaindocListModeDocTypeUpgradeBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
    }
    
    override fun onViewCreated() {
        super.onViewCreated()
        setupClickListeners()
    }
    
    private fun setupClickListeners() {
        // 整个item点击
        binding.root.setOnClickListener {
            currentDocItem?.let { docItem ->
                onItemClick?.invoke(docItem)
            }
        }
        
        // 长按
        binding.root.setOnLongClickListener {
            currentDocItem?.let { docItem ->
                onItemLongClick?.invoke(docItem)
            }
            true
        }
        
        // 更多按钮点击
        binding.ivMoreIcon?.setOnClickListener {
            currentDocItem?.let { docItem ->
                onMoreClick?.invoke(docItem)
            }
        }
    }
    
    override fun onBindData(data: DocItem) {
        currentDocItem = data
        
        with(binding) {
            // 基础信息绑定
            bindBasicInfo(data)
            
            // 缩略图加载
            bindThumbnail(data)
            
            // 锁定状态
            bindLockState(data)
            
            // 同步状态
            bindSyncState(data)
            
            // 时间信息
            bindTimeInfo(data)
            
            // 页数信息
            bindPageInfo(data)
            
            // 标签信息
            bindTags(data)
            
            // 选择状态
            bindSelectState(data)
        }
    }
    
    private fun bindBasicInfo(docItem: DocItem) {
        binding.tvDocName.text = docItem.title
    }
    
    private fun bindThumbnail(docItem: DocItem) {
        // 使用缩略图服务加载图片
        thumbnailService.loadThumbnail(
            docItem = docItem,
            imageView = binding.ivThumb,
            onLoaded = { success ->
                LogUtils.LOGD(TAG, "Thumbnail loaded: $success")
            }
        )
    }
    
    private fun bindLockState(docItem: DocItem) {
        val lockState = lockStateService.getLockState(docItem)
        binding.ivLockState.visibility = if (lockState.isLocked) View.VISIBLE else View.GONE
        
        if (lockState.isLocked) {
            binding.ivLockState.setImageResource(lockState.iconRes)
        }
    }
    
    private fun bindSyncState(docItem: DocItem) {
        // 处理同步状态逻辑
        val syncIconRes = when (docItem.syncState) {
            1 -> R.drawable.ic_syncing_12_v665
            2 -> R.drawable.ic_sync_fail_v665
            else -> 0
        }
        
        if (syncIconRes != 0) {
            binding.ivSyncState.visibility = View.VISIBLE
            binding.ivSyncState.setImageResource(syncIconRes)
        } else {
            binding.ivSyncState.visibility = View.GONE
        }
    }
    
    private fun bindTimeInfo(docItem: DocItem) {
        val formattedTime = timeFormatService.formatTime(docItem.modifiedTime)
        binding.tvDocTimestamp.text = formattedTime
    }
    
    private fun bindPageInfo(docItem: DocItem) {
        binding.tvDocNum.text = docItem.pageNum.toString()
    }
    
    private fun bindTags(docItem: DocItem) {
        // 处理标签显示逻辑
        if (!docItem.tagName.isNullOrEmpty()) {
            binding.flTagContainer.visibility = View.VISIBLE
            // 更新标签内容的逻辑
        } else {
            binding.flTagContainer.visibility = View.GONE
        }
    }
    
    private fun bindSelectState(docItem: DocItem) {
        // 处理选择状态
        binding.ivTurnSelect.isSelected = docItem.isSelected
        binding.clSelect.visibility = if (docItem.showSelectBox) View.VISIBLE else View.GONE
    }
    
    override fun onUpdateState(state: UIState) {
        super.onUpdateState(state)
        
        // 更新选中状态背景
        if (state.isSelected) {
            binding.llDocContainer.setBackgroundResource(R.drawable.bg_1a19bcaa_round_corner_4)
        } else {
            binding.llDocContainer.background = null
        }
    }
    
    override fun onHandleUIAction(action: UIAction) {
        when (action.actionType) {
            "refresh_thumbnail" -> {
                currentDocItem?.let { bindThumbnail(it) }
            }
            "update_select_state" -> {
                val isSelected = action.params["selected"] as? Boolean ?: false
                binding.ivTurnSelect.isSelected = isSelected
            }
        }
    }
    
    override fun onHandleEvent(event: BlockEvent): Boolean {
        return when (event.eventType) {
            "document_select_changed" -> {
                val documentId = event.data as? String
                if (documentId == currentDocItem?.id.toString()) {
                    // 刷新选择状态
                    currentDocItem?.let { bindSelectState(it) }
                    true
                } else false
            }
            "thumbnail_cache_cleared" -> {
                // 缩略图缓存被清理，重新加载
                currentDocItem?.let { bindThumbnail(it) }
                true
            }
            else -> false
        }
    }
    
    override fun <T : BlockService> onDefineService(serviceClass: KClass<T>): T? {
        return when (serviceClass) {
            DocumentThumbnailService::class -> thumbnailService as? T
            DocumentLockStateService::class -> lockStateService as? T
            DocumentTimeFormatService::class -> timeFormatService as? T
            else -> null
        }
    }
    
    override fun onVisibilityChanged(isVisible: Boolean) {
        if (isVisible) {
            // 可见时执行懒加载
            currentDocItem?.let { docItem ->
                if (binding.ivThumb.drawable == null) {
                    bindThumbnail(docItem)
                }
            }
        }
    }
}

/**
 * 文档缩略图服务
 */
class DocumentThumbnailService : BlockService {
    override val serviceType: String = "document_thumbnail"
    
    fun loadThumbnail(
        docItem: DocItem,
        imageView: android.widget.ImageView,
        onLoaded: (Boolean) -> Unit = {}
    ) {
        // 实现缩略图加载逻辑
        // 这里可以复用原有的缩略图加载代码
    }
    
    override fun invoke(method: String, params: Map<String, Any>): Any? {
        return when (method) {
            "loadThumbnail" -> {
                val docItem = params["docItem"] as? DocItem
                val imageView = params["imageView"] as? android.widget.ImageView
                if (docItem != null && imageView != null) {
                    loadThumbnail(docItem, imageView)
                    true
                } else false
            }
            else -> null
        }
    }
}

/**
 * 文档锁定状态服务
 */
class DocumentLockStateService : BlockService {
    override val serviceType: String = "document_lock_state"
    
    data class LockState(
        val isLocked: Boolean,
        val iconRes: Int = 0
    )
    
    fun getLockState(docItem: DocItem): LockState {
        // 实现锁定状态判断逻辑
        // 复用原有的锁定状态检查代码
        return LockState(
            isLocked = !docItem.pwd.isNullOrEmpty(),
            iconRes = R.drawable.ic_lock_24_v665
        )
    }
    
    override fun invoke(method: String, params: Map<String, Any>): Any? {
        return when (method) {
            "getLockState" -> {
                val docItem = params["docItem"] as? DocItem
                docItem?.let { getLockState(it) }
            }
            else -> null
        }
    }
}

/**
 * 文档时间格式化服务
 */
class DocumentTimeFormatService : BlockService {
    override val serviceType: String = "document_time_format"
    
    fun formatTime(timestamp: Long): String {
        // 实现时间格式化逻辑
        // 复用原有的时间格式化代码
        return java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale.getDefault())
            .format(java.util.Date(timestamp))
    }
    
    override fun invoke(method: String, params: Map<String, Any>): Any? {
        return when (method) {
            "formatTime" -> {
                val timestamp = params["timestamp"] as? Long
                timestamp?.let { formatTime(it) }
            }
            else -> null
        }
    }
}
package com.github.moontseng.csblock.sample.block

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.viewbinding.ViewBinding
import com.github.moontseng.csblock.base.BaseUIBlock
import com.github.moontseng.csblock.sample.data.DocumentData
import com.github.moontseng.csblock.sample.databinding.ItemDocumentBinding
import com.github.moontseng.csblock.ui.DefaultUIAction
import com.github.moontseng.csblock.ui.UIAction
import com.github.moontseng.csblock.ui.UIState
import java.text.SimpleDateFormat
import java.util.*

/**
 * 文档Block实现
 * 负责显示文档信息，包括缩略图、标题、描述等
 * 
 * @author MoonTseng
 * @since 1.0.0
 */
class DocumentBlock(
    private val parent: ViewGroup,
    private val onItemClick: ((DocumentData) -> Unit)? = null,
    private val onItemLongClick: ((DocumentData) -> Unit)? = null
) : BaseUIBlock<DocumentData, ItemDocumentBinding>() {
    
    private var currentData: DocumentData? = null
    private val dateFormat = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault())
    
    override fun createViewBinding(): ItemDocumentBinding {
        return ItemDocumentBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    }
    
    override fun onViewCreated() {
        super.onViewCreated()
        
        // 设置点击监听
        binding.root.setOnClickListener {
            currentData?.let { data ->
                onItemClick?.invoke(data)
                
                // 发送点击消息
                val action = DefaultUIAction(
                    actionType = "item_click",
                    params = mapOf("documentId" to data.id)
                )
                handleUIAction(action)
            }
        }
        
        // 设置长按监听
        binding.root.setOnLongClickListener {
            currentData?.let { data ->
                onItemLongClick?.invoke(data)
                
                // 发送长按消息
                val action = DefaultUIAction(
                    actionType = "item_long_click",
                    params = mapOf("documentId" to data.id)
                )
                handleUIAction(action)
            }
            true
        }
    }
    
    override fun onBindData(data: DocumentData) {
        currentData = data
        
        with(binding) {
            // 设置标题
            tvTitle.text = data.title
            
            // 设置描述
            tvDescription.text = data.description
            
            // 设置页数信息
            tvPageCount.text = "${data.pageCount}页"
            
            // 设置时间
            tvCreateTime.text = dateFormat.format(Date(data.createTime))
            
            // 设置文件大小
            tvFileSize.text = formatFileSize(data.size)
            
            // 设置锁定状态
            ivLock.visibility = if (data.isLocked) 
                android.view.View.VISIBLE else android.view.View.GONE
            
            // 设置选中状态
            root.isSelected = data.isSelected
            
            // 加载缩略图（这里使用简单的占位符）
            loadThumbnail(data.thumbnailUrl)
        }
    }
    
    override fun onUpdateState(state: UIState) {
        super.onUpdateState(state)
        
        // 更新选中状态
        binding.root.isSelected = state.isSelected
    }
    
    override fun onHandleUIAction(action: UIAction) {
        when (action.actionType) {
            "item_click" -> {
                // 处理点击事件
                val documentId = action.params["documentId"] as? String
                // 可以在这里发送消息给其他Block
            }
            "item_long_click" -> {
                // 处理长按事件
                val documentId = action.params["documentId"] as? String
                // 可以在这里触发选择模式
            }
        }
    }
    
    override fun onVisibilityChanged(isVisible: Boolean) {
        // 实现懒加载优化
        if (isVisible) {
            currentData?.let { data ->
                if (binding.ivThumbnail.drawable == null) {
                    loadThumbnail(data.thumbnailUrl)
                }
            }
        }
    }
    
    /**
     * 加载缩略图
     */
    private fun loadThumbnail(url: String) {
        // 这里简化处理，实际项目中可以使用Glide等图片加载库
        runInBackground {
            // 模拟加载过程
            kotlinx.coroutines.delay(100)
            
            runOnUIThread {
                binding.ivThumbnail.setImageResource(
                    com.github.moontseng.csblock.sample.R.drawable.ic_document_placeholder
                )
            }
        }
    }
    
    /**
     * 格式化文件大小
     */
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
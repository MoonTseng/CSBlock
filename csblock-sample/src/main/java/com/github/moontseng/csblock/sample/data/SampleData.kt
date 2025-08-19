package com.github.moontseng.csblock.sample.data

import com.github.moontseng.csblock.ui.UIData

/**
 * 示例文档数据
 * 
 * @author MoonTseng
 * @since 1.0.0
 */
data class DocumentData(
    val id: String,
    val title: String,
    val description: String,
    val thumbnailUrl: String,
    val pageCount: Int,
    val size: Long,
    val createTime: Long,
    val isLocked: Boolean = false,
    val isSelected: Boolean = false
) : UIData {
    
    override fun <T> getDataForBlock(blockClass: Class<T>): T? {
        @Suppress("UNCHECKED_CAST")
        return when {
            blockClass.isInstance(this) -> this as T
            else -> null
        }
    }
    
    override fun validate(): Boolean {
        return id.isNotEmpty() && title.isNotEmpty()
    }
}

/**
 * 示例历史记录数据
 */
data class HistoryData(
    val id: String,
    val originalFile: String,
    val outputFile: String,
    val actionType: String,
    val createTime: Long,
    val status: String
) : UIData {
    
    override fun <T> getDataForBlock(blockClass: Class<T>): T? {
        @Suppress("UNCHECKED_CAST")
        return when {
            blockClass.isInstance(this) -> this as T
            else -> null
        }
    }
    
    override fun validate(): Boolean {
        return id.isNotEmpty() && originalFile.isNotEmpty()
    }
}

/**
 * 示例加载状态数据
 */
data class LoadingData(
    val message: String = "加载中...",
    val progress: Int = -1
) : UIData {
    
    override fun <T> getDataForBlock(blockClass: Class<T>): T? {
        @Suppress("UNCHECKED_CAST")
        return when {
            blockClass.isInstance(this) -> this as T
            else -> null
        }
    }
    
    override fun validate(): Boolean = true
}
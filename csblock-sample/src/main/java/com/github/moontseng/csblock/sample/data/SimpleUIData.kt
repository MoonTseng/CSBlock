package com.github.moontseng.csblock.sample.data

import com.github.moontseng.csblock.ui.UIData

/**
 * 简单的UI数据实现
 */
data class SimpleUIData(
    val content: String,
    override val timestamp: Long = System.currentTimeMillis()
) : UIData {
    
    override fun validate(): Boolean = content.isNotEmpty()
    
    override fun getType(): String = "SimpleUIData"
}
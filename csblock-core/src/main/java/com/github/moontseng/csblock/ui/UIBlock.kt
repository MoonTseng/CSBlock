package com.github.moontseng.csblock.ui

import android.view.View
import android.view.ViewGroup
import androidx.viewbinding.ViewBinding
import com.github.moontseng.csblock.core.Block
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * UI Block接口 - 专注UI展示和用户交互，支持现代Android开发范式
 * 
 * @param T UI数据类型
 * @author MoonTseng
 * @since 1.0.0
 */
interface UIBlock<T : UIData> : Block {
    /**
     * 根视图
     */
    val rootView: View?
    
    /**
     * 是否已经创建视图
     */
    val isViewCreated: Boolean
    
    /**
     * UI事件流
     */
    val uiEvents: Flow<UIEvent>
    
    /**
     * 绑定数据到UI
     * 
     * @param data UI数据
     */
    suspend fun bindData(data: T)
    
    /**
     * 更新UI状态
     * 
     * @param state UI状态
     */
    suspend fun updateState(state: UIState)
    
    /**
     * 附加到父容器
     * 
     * @param parent 父容器
     */
    fun attachTo(parent: ViewGroup)
    
    /**
     * 从父容器分离
     */
    fun detachFromParent()
    
    /**
     * 设置可见性
     * 
     * @param visible 是否可见
     */
    fun setVisible(visible: Boolean)
    
    /**
     * 处理用户交互
     * 
     * @param action UI动作
     */
    suspend fun handleUIAction(action: UIAction)
    
    /**
     * 可见性感知（用于懒加载优化）
     * 
     * @param isVisible 是否可见
     */
    fun setVisibilityAware(isVisible: Boolean) {}
}

/**
 * UI数据基础接口
 */
interface UIData {
    /**
     * 获取指定Block类型的数据
     * 
     * @param blockClass Block类型
     * @return 对应的数据，可能为null
     */
    fun <T> getDataForBlock(blockClass: Class<T>): T?
    
    /**
     * 验证数据有效性
     * 
     * @return 数据是否有效
     */
    fun validate(): Boolean = true
}

/**
 * UI状态接口
 */
interface UIState {
    val isVisible: Boolean get() = true
    val isEnabled: Boolean get() = true
    val isSelected: Boolean get() = false
    val isLoading: Boolean get() = false
    val alpha: Float get() = 1.0f
}

/**
 * UI事件接口
 */
interface UIEvent {
    val eventType: String
    val timestamp: Long get() = System.currentTimeMillis()
    val data: Any? get() = null
}

/**
 * UI动作接口
 */
interface UIAction {
    val actionType: String
    val params: Map<String, Any> get() = emptyMap()
    val timestamp: Long get() = System.currentTimeMillis()
}

/**
 * 默认UI状态实现
 */
data class DefaultUIState(
    override val isVisible: Boolean = true,
    override val isEnabled: Boolean = true,
    override val isSelected: Boolean = false,
    override val isLoading: Boolean = false,
    override val alpha: Float = 1.0f
) : UIState

/**
 * 默认UI事件实现
 */
data class DefaultUIEvent(
    override val eventType: String,
    override val data: Any? = null,
    override val timestamp: Long = System.currentTimeMillis()
) : UIEvent

/**
 * 默认UI动作实现
 */
data class DefaultUIAction(
    override val actionType: String,
    override val params: Map<String, Any> = emptyMap(),
    override val timestamp: Long = System.currentTimeMillis()
) : UIAction
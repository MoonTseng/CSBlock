package com.github.moontseng.csblock.base

import android.view.View
import android.view.ViewGroup
import androidx.viewbinding.ViewBinding
import com.github.moontseng.csblock.core.Block
import com.github.moontseng.csblock.core.BlockState
import com.github.moontseng.csblock.core.BlockLifecycleCallback
import com.github.moontseng.csblock.business.BlockService
import com.github.moontseng.csblock.message.BlockEvent
import com.github.moontseng.csblock.message.BlockMessage
import com.github.moontseng.csblock.message.BlockMessageCenter
import com.github.moontseng.csblock.service.BlockServiceRegistry
import com.github.moontseng.csblock.ui.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import java.util.*
import kotlin.reflect.KClass

/**
 * 支持ViewBinding和服务接口的UIBlock基类
 * 
 * 设计理念：
 * - 保持ViewBinding的便利性
 * - 支持服务接口调用模式：getBlockService(IServiceClass::class).doXxx()
 * - 轻量化，专注于UI展示和用户交互
 * - 通过服务接口与业务层解耦
 * 
 * @param T UI数据类型
 * @param VB ViewBinding类型
 * @author MoonTseng
 * @since 1.0.0
 */
abstract class BaseUIBlock<T : UIData, VB : ViewBinding>(
    override val blockId: String = UUID.randomUUID().toString()
) : UIBlock<T> {
    
    private val _state = MutableStateFlow(BlockState.CREATED)
    override val state: Flow<BlockState> = _state.asStateFlow()
    
    private var _binding: VB? = null
    private var _isViewCreated = false
    private var currentData: T? = null
    
    override val blockScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    override val isViewCreated get() = _isViewCreated
    override val rootView: View? get() = _binding?.root
    
    private val _uiEvents = Channel<UIEvent>(Channel.UNLIMITED)
    override val uiEvents = _uiEvents.receiveAsFlow()
    
    private val lifecycleCallbacks = mutableListOf<BlockLifecycleCallback>()
    
    /**
     * ViewBinding实例
     */
    protected val binding: VB 
        get() = _binding ?: throw IllegalStateException("ViewBinding not initialized. Call ensureViewCreated() first.")
    
    /**
     * 当前绑定的数据
     */
    protected val data: T? get() = currentData
    
    /**
     * 创建ViewBinding - 子类实现
     */
    protected abstract fun createViewBinding(): VB
    
    /**
     * 绑定数据到具体的视图 - 子类实现
     */
    protected abstract suspend fun onBindData(data: T)
    
    /**
     * Block创建完成回调 - 子类可重写进行初始化
     */
    protected open suspend fun onBlockCreated() {
        // 子类可以重写此方法进行初始化
    }
    
    /**
     * Block激活回调 - 子类可重写
     */
    protected open suspend fun onBlockActivated() {
        // 子类实现激活逻辑
    }
    
    /**
     * Block停用回调 - 子类可重写
     */
    protected open suspend fun onBlockDeactivated() {
        // 子类实现停用逻辑
    }
    
    /**
     * Block销毁回调 - 子类可重写进行清理
     */
    protected open suspend fun onBlockDestroyed() {
        // 子类可以重写此方法进行清理
    }
    
    /**
     * 处理UI状态更新 - 子类可重写
     */
    protected open suspend fun onUpdateState(state: UIState) {
        withContext(Dispatchers.Main) {
            binding.root.apply {
                visibility = if (state.isVisible) View.VISIBLE else View.GONE
                isEnabled = state.isEnabled
                isSelected = state.isSelected
                alpha = state.alpha
            }
        }
    }
    
    /**
     * 处理UI动作 - 子类可重写
     */
    protected open suspend fun onHandleUIAction(action: UIAction) {
        // 子类实现具体的UI动作处理
    }
    
    /**
     * 处理来自其他Block的事件 - 子类可重写
     */
    protected open suspend fun onBlockEvent(event: BlockEvent): Boolean {
        return false
    }
    
    /**
     * 处理来自其他Block的消息 - 子类可重写
     */
    protected open suspend fun onBlockMessage(message: BlockMessage): Boolean {
        return false
    }
    
    /**
     * 定义Block提供的服务 - 子类可重写
     */
    protected open fun defineServices(): Map<KClass<out BlockService>, BlockService> {
        return emptyMap()
    }
    
    /**
     * 可见性变化回调 - 子类可重写
     */
    protected open suspend fun onVisibilityChanged(isVisible: Boolean) {
        // 子类可以重写此方法实现懒加载等优化
    }
    
    override suspend fun onCreate() {
        updateState(BlockState.CREATED)
        ensureViewCreated()
        
        // 注册服务
        defineServices().forEach { (serviceClass, service) ->
            BlockServiceRegistry.registerService(serviceClass, service)
        }
        
        onBlockCreated()
        updateState(BlockState.ACTIVE)
    }
    
    override suspend fun onActivate() {
        if (_state.value == BlockState.INACTIVE) {
            updateState(BlockState.ACTIVE)
            onBlockActivated()
        }
    }
    
    override suspend fun onDeactivate() {
        if (_state.value == BlockState.ACTIVE) {
            updateState(BlockState.INACTIVE)
            onBlockDeactivated()
        }
    }
    
    override suspend fun onDestroy() {
        updateState(BlockState.DESTROYED)
        onBlockDestroyed()
        detachFromParent()
        
        // 注销服务
        defineServices().forEach { (serviceClass, _) ->
            BlockServiceRegistry.unregisterService(serviceClass)
        }
        
        _binding = null
        _isViewCreated = false
        _uiEvents.close()
        blockScope.cancel()
        lifecycleCallbacks.clear()
    }
    
    override suspend fun bindData(data: T) {
        if (_state.value !in listOf(BlockState.ACTIVE, BlockState.INACTIVE)) return
        
        ensureViewCreated()
        currentData = data
        onBindData(data)
    }
    
    override suspend fun updateState(state: UIState) {
        if (_state.value !in listOf(BlockState.ACTIVE, BlockState.INACTIVE)) return
        
        ensureViewCreated()
        onUpdateState(state)
    }
    
    override fun attachTo(parent: ViewGroup) {
        ensureViewCreated()
        binding.root.let { view ->
            if (view.parent != parent) {
                (view.parent as? ViewGroup)?.removeView(view)
                parent.addView(view)
            }
        }
    }
    
    override fun detachFromParent() {
        binding.root.let { view ->
            (view.parent as? ViewGroup)?.removeView(view)
        }
    }
    
    override fun setVisible(visible: Boolean) {
        if (_isViewCreated) {
            binding.root.visibility = if (visible) View.VISIBLE else View.GONE
        }
    }
    
    override suspend fun handleUIAction(action: UIAction) {
        if (_state.value != BlockState.ACTIVE) return
        onHandleUIAction(action)
    }
    
    override suspend fun handleMessage(message: BlockMessage): Boolean {
        return if (_state.value == BlockState.ACTIVE) {
            onBlockMessage(message)
        } else {
            false
        }
    }
    
    override suspend fun onEvent(event: BlockEvent): Boolean {
        return when (event.eventType) {
            "ui_state_change" -> {
                (event.data as? UIState)?.let { uiState ->
                    updateState(uiState)
                    true
                } ?: false
            }
            "visibility_change" -> {
                (event.data as? Boolean)?.let { isVisible ->
                    setVisibilityAware(isVisible)
                    true
                } ?: false
            }
            else -> onBlockEvent(event)
        }
    }
    
    override fun <T : BlockService> defineService(serviceClass: KClass<T>): T? {
        return defineServices()[serviceClass] as? T
    }
    
    override fun setVisibilityAware(isVisible: Boolean) {
        blockScope.launch {
            onVisibilityChanged(isVisible)
        }
    }
    
    /**
     * 获取Block服务 - 主要调用方式
     * 用法：getBlockService(IDataService::class).loadData()
     */
    protected fun <T : BlockService> getBlockService(serviceClass: KClass<T>): T {
        return BlockServiceRegistry.getBlockService(serviceClass)
    }
    
    /**
     * 检查服务是否可用
     */
    protected fun hasBlockService(serviceClass: KClass<out BlockService>): Boolean {
        return BlockServiceRegistry.hasService(serviceClass)
    }
    
    /**
     * 确保视图已创建
     */
    private fun ensureViewCreated() {
        if (!_isViewCreated) {
            _binding = createViewBinding()
            _isViewCreated = true
        }
    }
    
    /**
     * 更新Block状态
     */
    private suspend fun updateState(newState: BlockState) {
        val oldState = _state.value
        _state.value = newState
        
        // 通知生命周期回调
        lifecycleCallbacks.forEach { callback ->
            try {
                callback.onStateChanged(blockId, oldState, newState)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
    
    /**
     * 添加生命周期回调
     */
    fun addLifecycleCallback(callback: BlockLifecycleCallback) {
        lifecycleCallbacks.add(callback)
    }
    
    /**
     * 移除生命周期回调
     */
    fun removeLifecycleCallback(callback: BlockLifecycleCallback) {
        lifecycleCallbacks.remove(callback)
    }
    
    /**
     * 发送UI事件
     */
    protected fun sendUIEvent(event: UIEvent) {
        _uiEvents.trySend(event)
    }
    
    /**
     * 发送消息到消息中心
     */
    protected fun sendMessage(message: BlockMessage) {
        BlockMessageCenter.sendMessage(message)
    }
    
    /**
     * 发送事件到事件总线
     */
    protected fun sendEvent(event: BlockEvent) {
        blockScope.launch {
            BlockMessageCenter.sendEvent(event)
        }
    }
    
    /**
     * 订阅消息
     */
    protected fun subscribeMessage(messageType: String, callback: (BlockMessage) -> Unit) {
        BlockMessageCenter.subscribeMessage(messageType, blockId, callback)
    }
    
    /**
     * 取消订阅消息
     */
    protected fun unsubscribeMessage(messageType: String) {
        BlockMessageCenter.unsubscribeMessage(messageType, blockId)
    }
    
    /**
     * 在UI线程执行
     */
    protected fun runOnUIThread(block: suspend CoroutineScope.() -> Unit): Job {
        return blockScope.launch(Dispatchers.Main) {
            block()
        }
    }
    
    /**
     * 在后台线程执行
     */
    protected fun runInBackground(block: suspend CoroutineScope.() -> Unit): Job {
        return blockScope.launch(Dispatchers.IO) {
            block()
        }
    }
    
    /**
     * 在指定时间后执行
     */
    protected fun runDelayed(delayMillis: Long, block: suspend CoroutineScope.() -> Unit): Job {
        return blockScope.launch {
            delay(delayMillis)
            block()
        }
    }
    
    /**
     * 安全执行，捕获异常
     */
    protected fun runSafely(
        onError: ((Throwable) -> Unit)? = null,
        block: suspend CoroutineScope.() -> Unit
    ): Job {
        return blockScope.launch {
            try {
                block()
            } catch (e: Exception) {
                onError?.invoke(e) ?: e.printStackTrace()
            }
        }
    }
}
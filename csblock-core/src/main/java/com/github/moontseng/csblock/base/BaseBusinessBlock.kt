package com.github.moontseng.csblock.base

import com.github.moontseng.csblock.business.*
import com.github.moontseng.csblock.core.Block
import com.github.moontseng.csblock.core.BlockState
import com.github.moontseng.csblock.core.BlockLifecycleCallback
import com.github.moontseng.csblock.message.BlockEvent
import com.github.moontseng.csblock.message.BlockMessage
import com.github.moontseng.csblock.message.BlockMessageCenter
import com.github.moontseng.csblock.service.BlockServiceRegistry
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.*
import kotlin.reflect.KClass

/**
 * 简化的BusinessBlock基类 - 专注于业务逻辑和服务调用
 * 
 * 设计理念：
 * - 轻量化，不包含固定的数据处理方法
 * - 专注于业务逻辑处理和Block间通信
 * - 提供协程环境和生命周期管理
 * - 支持服务接口调用模式：getBlockService(IServiceClass::class).doXxx()
 * 
 * @author MoonTseng
 * @since 1.0.0
 */
abstract class BaseBusinessBlock(
    override val blockId: String = UUID.randomUUID().toString()
) : BusinessBlock {
    
    private val _state = MutableStateFlow(BlockState.CREATED)
    override val state: Flow<BlockState> = _state.asStateFlow()
    
    override val blockScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    
    private val lifecycleCallbacks = mutableListOf<BlockLifecycleCallback>()
    
    /**
     * Block创建完成回调 - 子类可重写进行初始化
     */
    protected open suspend fun onBlockCreated() {
        // 子类实现初始化逻辑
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
        // 子类实现清理逻辑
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
    
    override suspend fun onCreate() {
        updateState(BlockState.CREATED)
        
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
        
        // 注销服务
        defineServices().forEach { (serviceClass, _) ->
            BlockServiceRegistry.unregisterService(serviceClass)
        }
        
        blockScope.cancel()
        lifecycleCallbacks.clear()
    }
    
    override suspend fun handleMessage(message: BlockMessage): Boolean {
        return if (_state.value == BlockState.ACTIVE) {
            onBlockMessage(message)
        } else {
            false
        }
    }
    
    override suspend fun onEvent(event: BlockEvent): Boolean {
        return if (_state.value == BlockState.ACTIVE) {
            onBlockEvent(event)
        } else {
            false
        }
    }
    
    override fun <T : BlockService> defineService(serviceClass: KClass<T>): T? {
        return defineServices()[serviceClass] as? T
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
     * 在业务线程执行
     */
    protected fun runInBusinessThread(block: suspend CoroutineScope.() -> Unit): Job {
        return blockScope.launch(Dispatchers.Default) {
            block()
        }
    }
    
    /**
     * 在主线程执行
     */
    protected fun runOnMainThread(block: suspend CoroutineScope.() -> Unit): Job {
        return blockScope.launch(Dispatchers.Main) {
            block()
        }
    }
    
    /**
     * 在IO线程执行（适合网络请求、文件操作）
     */
    protected fun runInIOThread(block: suspend CoroutineScope.() -> Unit): Job {
        return blockScope.launch(Dispatchers.IO) {
            block()
        }
    }
    
    /**
     * 延迟执行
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
}
package com.github.moontseng.csblock.manager

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.github.moontseng.csblock.core.Block
import com.github.moontseng.csblock.core.BlockState
import com.github.moontseng.csblock.core.BlockLifecycleCallback
import com.github.moontseng.csblock.message.BlockEvent
import com.github.moontseng.csblock.message.BlockMessage
import com.github.moontseng.csblock.message.BlockMessageCenter
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.concurrent.ConcurrentHashMap

/**
 * 现代化Block管理器 - 支持协程和生命周期管理
 * 
 * @author MoonTseng
 * @since 1.0.0
 */
class BlockManager {
    
    private val blocks = ConcurrentHashMap<String, Block>()
    private val blockStates = ConcurrentHashMap<String, StateFlow<BlockState>>()
    private val managementScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val lifecycleCallbacks = mutableListOf<BlockLifecycleCallback>()
    
    private var lifecycleOwner: LifecycleOwner? = null
    private var isActive = false
    
    /**
     * 所有Block的状态流
     */
    val allBlockStates: Flow<Map<String, BlockState>> = 
        combine(blockStates.values.toList()) { states ->
            blocks.keys.zip(states).toMap()
        }.catch { emit(emptyMap()) }
    
    /**
     * 初始化管理器
     */
    fun initialize(lifecycleOwner: LifecycleOwner) {
        this.lifecycleOwner = lifecycleOwner
        bindToLifecycle(lifecycleOwner.lifecycle)
    }
    
    /**
     * 注册Block
     */
    suspend fun registerBlock(block: Block) {
        blocks[block.blockId] = block
        blockStates[block.blockId] = block.state
        
        // 监听Block状态变化
        block.state
            .onEach { state -> onBlockStateChanged(block.blockId, state) }
            .launchIn(managementScope)
        
        // 如果管理器已激活，立即创建Block
        if (isActive) {
            block.onCreate()
        }
    }
    
    /**
     * 批量注册Block
     */
    suspend fun registerBlocks(vararg blocks: Block) {
        blocks.forEach { registerBlock(it) }
    }
    
    /**
     * 取消注册Block
     */
    suspend fun unregisterBlock(blockId: String) {
        val block = blocks[blockId] ?: return
        
        block.onDestroy()
        blocks.remove(blockId)
        blockStates.remove(blockId)
        BlockMessageCenter.clearSubscriptions(blockId)
    }
    
    /**
     * 获取Block
     */
    fun getBlock(blockId: String): Block? = blocks[blockId]
    
    /**
     * 获取指定类型的Block
     */
    fun <T : Block> getBlock(blockClass: Class<T>): T? {
        return blocks.values.find { blockClass.isInstance(it) } as? T
    }
    
    /**
     * 获取所有Block
     */
    fun getAllBlocks(): List<Block> = blocks.values.toList()
    
    /**
     * 获取Block状态
     */
    fun getBlockState(blockId: String): Flow<BlockState>? = blockStates[blockId]
    
    /**
     * 激活所有Block
     */
    suspend fun activateAllBlocks() {
        isActive = true
        blocks.values.forEach { block ->
            try {
                block.onActivate()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
    
    /**
     * 停用所有Block
     */
    suspend fun deactivateAllBlocks() {
        isActive = false
        blocks.values.forEach { block ->
            try {
                block.onDeactivate()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
    
    /**
     * 激活指定Block
     */
    suspend fun activateBlock(blockId: String) {
        blocks[blockId]?.onActivate()
    }
    
    /**
     * 停用指定Block
     */
    suspend fun deactivateBlock(blockId: String) {
        blocks[blockId]?.onDeactivate()
    }
    
    /**
     * 向指定Block发送消息
     */
    suspend fun sendMessageToBlock(blockId: String, message: BlockMessage) {
        blocks[blockId]?.let { block ->
            try {
                block.handleMessage(message)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
    
    /**
     * 广播消息给所有活跃的Block
     */
    suspend fun broadcastMessage(message: BlockMessage) {
        blocks.values.forEach { block ->
            managementScope.launch {
                try {
                    block.handleMessage(message)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }
    
    /**
     * 向所有Block发送事件
     */
    suspend fun broadcastEvent(event: BlockEvent) {
        blocks.values.forEach { block ->
            managementScope.launch {
                try {
                    block.onEvent(event)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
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
     * 清理所有Block
     */
    suspend fun clear() {
        blocks.values.forEach { block ->
            try {
                block.onDestroy()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        blocks.clear()
        blockStates.clear()
    }
    
    /**
     * 销毁管理器
     */
    suspend fun destroy() {
        clear()
        lifecycleCallbacks.clear()
        managementScope.cancel()
    }
    
    /**
     * 绑定到生命周期
     */
    private fun bindToLifecycle(lifecycle: Lifecycle) {
        lifecycleOwner?.lifecycleScope?.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.CREATED) {
                // 创建所有Block
                blocks.values.forEach { it.onCreate() }
            }
        }
        
        lifecycleOwner?.lifecycleScope?.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                // 激活所有Block
                activateAllBlocks()
            }
        }
        
        lifecycleOwner?.lifecycleScope?.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                // Block进入完全活跃状态
                isActive = true
            }
        }
    }
    
    /**
     * Block状态变化回调
     */
    private suspend fun onBlockStateChanged(blockId: String, state: BlockState) {
        lifecycleCallbacks.forEach { callback ->
            try {
                // 这里需要提供oldState，暂时用CREATED作为占位
                callback.onStateChanged(blockId, BlockState.CREATED, state)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
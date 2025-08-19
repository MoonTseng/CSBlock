package com.github.moontseng.csblock.core

import com.github.moontseng.csblock.business.BlockService
import com.github.moontseng.csblock.message.BlockEvent
import com.github.moontseng.csblock.message.BlockMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlin.reflect.KClass

/**
 * Block基础接口 - 支持协程和现代Android开发范式
 * 
 * @author MoonTseng
 * @since 1.0.0
 */
interface Block {
    /**
     * Block唯一标识
     */
    val blockId: String
    
    /**
     * Block当前状态
     */
    val state: Flow<BlockState>
    
    /**
     * Block协程作用域
     */
    val blockScope: CoroutineScope
    
    /**
     * Block创建时调用
     */
    suspend fun onCreate()
    
    /**
     * Block激活时调用
     */
    suspend fun onActivate()
    
    /**
     * Block停用时调用
     */
    suspend fun onDeactivate()
    
    /**
     * Block销毁时调用
     */
    suspend fun onDestroy()
    
    /**
     * 处理Block间消息
     * 
     * @param message 消息对象
     * @return 是否处理了该消息
     */
    suspend fun handleMessage(message: BlockMessage): Boolean
    
    /**
     * 处理Block事件
     * 
     * @param event 事件对象
     * @return 是否处理了该事件
     */
    suspend fun onEvent(event: BlockEvent): Boolean {
        // 默认实现，子类可以重写
        return false
    }
    
    /**
     * 定义Block对外暴露的服务能力
     * 
     * @param serviceClass 服务类型
     * @return Block服务实例，可能为null
     */
    fun <T : BlockService> defineService(serviceClass: KClass<T>): T? {
        // 默认实现，子类可以重写
        return null
    }
}

/**
 * Block状态枚举
 */
enum class BlockState {
    CREATED,    // 已创建
    ACTIVE,     // 活跃状态
    INACTIVE,   // 非活跃状态
    DESTROYED   // 已销毁
}

/**
 * Block生命周期回调接口
 */
interface BlockLifecycleCallback {
    suspend fun onStateChanged(blockId: String, oldState: BlockState, newState: BlockState)
}
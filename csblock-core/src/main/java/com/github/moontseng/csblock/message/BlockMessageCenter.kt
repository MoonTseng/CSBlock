package com.github.moontseng.csblock.message

import com.github.moontseng.csblock.business.BlockService
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Block消息中心
 * 负责Block间的通信和服务注册
 * 
 * @author MoonTseng
 * @since 1.0.0
 */
object BlockMessageCenter {
    
    private val messageSubscribers = ConcurrentHashMap<String, CopyOnWriteArrayList<MessageSubscriber>>()
    private val serviceRegistry = ConcurrentHashMap<String, BlockService>()
    private val eventSubscribers = ConcurrentHashMap<String, CopyOnWriteArrayList<EventSubscriber>>()
    
    /**
     * 发送消息
     * 
     * @param message 消息对象
     */
    fun sendMessage(message: BlockMessage) {
        val subscribers = messageSubscribers[message.type] ?: return
        
        subscribers.forEach { subscriber ->
            if (message.targetBlockId == null || message.targetBlockId == subscriber.blockId) {
                try {
                    subscriber.onMessage(message)
                } catch (e: Exception) {
                    // 记录异常但不影响其他订阅者
                    e.printStackTrace()
                }
            }
        }
    }
    
    /**
     * 订阅消息
     * 
     * @param messageType 消息类型
     * @param blockId Block ID
     * @param callback 回调函数
     */
    fun subscribeMessage(messageType: String, blockId: String, callback: (BlockMessage) -> Unit) {
        val subscribers = messageSubscribers.getOrPut(messageType) { CopyOnWriteArrayList() }
        subscribers.add(MessageSubscriber(blockId, callback))
    }
    
    /**
     * 取消订阅消息
     * 
     * @param messageType 消息类型
     * @param blockId Block ID
     */
    fun unsubscribeMessage(messageType: String, blockId: String) {
        messageSubscribers[messageType]?.removeAll { it.blockId == blockId }
    }
    
    /**
     * 注册服务
     * 
     * @param service Block服务
     */
    fun registerService(service: BlockService) {
        serviceRegistry[service.serviceType] = service
    }
    
    /**
     * 获取服务
     * 
     * @param serviceType 服务类型
     * @return Block服务，可能为null
     */
    fun getService(serviceType: String): BlockService? {
        return serviceRegistry[serviceType]
    }
    
    /**
     * 获取指定类型的服务
     * 
     * @param serviceClass 服务类型
     * @return 服务实例，可能为null
     */
    fun <T : BlockService> getService(serviceClass: Class<T>): T? {
        return serviceRegistry.values.find { serviceClass.isInstance(it) } as? T
    }
    
    /**
     * 发送事件
     * 
     * @param event Block事件
     */
    fun sendEvent(event: BlockEvent) {
        val subscribers = eventSubscribers[event.eventType] ?: return
        
        subscribers.forEach { subscriber ->
            try {
                subscriber.onEvent(event)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
    
    /**
     * 订阅事件
     * 
     * @param eventType 事件类型
     * @param blockId Block ID
     * @param callback 回调函数
     */
    fun subscribeEvent(eventType: String, blockId: String, callback: (BlockEvent) -> Unit) {
        val subscribers = eventSubscribers.getOrPut(eventType) { CopyOnWriteArrayList() }
        subscribers.add(EventSubscriber(blockId, callback))
    }
    
    /**
     * 取消订阅事件
     * 
     * @param eventType 事件类型
     * @param blockId Block ID
     */
    fun unsubscribeEvent(eventType: String, blockId: String) {
        eventSubscribers[eventType]?.removeAll { it.blockId == blockId }
    }
    
    /**
     * 清理指定Block的所有订阅
     * 
     * @param blockId Block ID
     */
    fun clearSubscriptions(blockId: String) {
        messageSubscribers.values.forEach { subscribers ->
            subscribers.removeAll { it.blockId == blockId }
        }
        eventSubscribers.values.forEach { subscribers ->
            subscribers.removeAll { it.blockId == blockId }
        }
    }
    
    /**
     * 消息订阅者
     */
    private data class MessageSubscriber(
        val blockId: String,
        val onMessage: (BlockMessage) -> Unit
    )
    
    /**
     * 事件订阅者
     */
    private data class EventSubscriber(
        val blockId: String,
        val onEvent: (BlockEvent) -> Unit
    )
}

/**
 * Block消息
 */
data class BlockMessage(
    val type: String,
    val payload: Any?,
    val targetBlockId: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Block事件
 */
data class BlockEvent(
    val eventType: String,
    val data: Any? = null,
    val source: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)
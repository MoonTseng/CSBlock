package com.github.moontseng.csblock.performance

import android.view.View
import android.view.ViewGroup
import androidx.lifecycle.LifecycleOwner
import com.github.moontseng.csblock.core.Block
import com.github.moontseng.csblock.ui.UIBlock
import com.github.moontseng.csblock.ui.UIData
import com.github.moontseng.csblock.business.BusinessBlock
import com.github.moontseng.csblock.business.BusinessData
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.reflect.KClass

/**
 * Block对象池管理器 - 提升Block创建和销毁性能
 * 
 * @author MoonTseng
 * @since 1.0.0
 */
object BlockObjectPool {
    
    private val uiBlockPools = ConcurrentHashMap<KClass<out UIBlock<*>>, BlockPool<UIBlock<*>>>()
    private val businessBlockPools = ConcurrentHashMap<KClass<out BusinessBlock<*, *>>, BlockPool<BusinessBlock<*, *>>>()
    
    /**
     * 获取UIBlock实例
     */
    @Suppress("UNCHECKED_CAST")
    fun <T : UIData> acquireUIBlock(blockClass: KClass<out UIBlock<T>>): UIBlock<T>? {
        val pool = uiBlockPools.getOrPut(blockClass as KClass<out UIBlock<*>>) {
            BlockPool(blockClass, maxSize = 10)
        }
        return pool.acquire() as? UIBlock<T>
    }
    
    /**
     * 回收UIBlock实例
     */
    fun <T : UIData> recycleUIBlock(block: UIBlock<T>) {
        val blockClass = block::class as KClass<out UIBlock<*>>
        uiBlockPools[blockClass]?.recycle(block)
    }
    
    /**
     * 获取BusinessBlock实例
     */
    @Suppress("UNCHECKED_CAST")
    fun <T : BusinessData, R : UIData> acquireBusinessBlock(
        blockClass: KClass<out BusinessBlock<T, R>>
    ): BusinessBlock<T, R>? {
        val pool = businessBlockPools.getOrPut(blockClass as KClass<out BusinessBlock<*, *>>) {
            BlockPool(blockClass, maxSize = 5)
        }
        return pool.acquire() as? BusinessBlock<T, R>
    }
    
    /**
     * 回收BusinessBlock实例
     */
    fun <T : BusinessData, R : UIData> recycleBusinessBlock(block: BusinessBlock<T, R>) {
        val blockClass = block::class as KClass<out BusinessBlock<*, *>>
        businessBlockPools[blockClass]?.recycle(block)
    }
    
    /**
     * 预热对象池
     */
    fun <T : Block> warmUpPool(blockClass: KClass<out T>, count: Int) {
        when {
            UIBlock::class.java.isAssignableFrom(blockClass.java) -> {
                val pool = uiBlockPools.getOrPut(blockClass as KClass<out UIBlock<*>>) {
                    BlockPool(blockClass, maxSize = count)
                }
                pool.warmUp(count)
            }
            BusinessBlock::class.java.isAssignableFrom(blockClass.java) -> {
                val pool = businessBlockPools.getOrPut(blockClass as KClass<out BusinessBlock<*, *>>) {
                    BlockPool(blockClass, maxSize = count)
                }
                pool.warmUp(count)
            }
        }
    }
    
    /**
     * 清理对象池
     */
    fun clearPools() {
        uiBlockPools.values.forEach { it.clear() }
        businessBlockPools.values.forEach { it.clear() }
        uiBlockPools.clear()
        businessBlockPools.clear()
    }
    
    /**
     * 获取对象池统计信息
     */
    fun getPoolStatistics(): PoolStatistics {
        val uiPoolStats = uiBlockPools.mapValues { it.value.getStatistics() }
        val businessPoolStats = businessBlockPools.mapValues { it.value.getStatistics() }
        
        return PoolStatistics(uiPoolStats, businessPoolStats)
    }
}

/**
 * Block对象池实现
 */
private class BlockPool<T : Block>(
    private val blockClass: KClass<out T>,
    private val maxSize: Int = 10
) {
    private val pool = ConcurrentLinkedQueue<T>()
    private val createdCount = AtomicInteger(0)
    private val acquiredCount = AtomicLong(0)
    private val recycledCount = AtomicLong(0)
    
    /**
     * 获取Block实例
     */
    fun acquire(): T? {
        acquiredCount.incrementAndGet()
        return pool.poll() ?: createNewInstance()
    }
    
    /**
     * 回收Block实例
     */
    fun recycle(block: T) {
        if (pool.size < maxSize && isRecyclable(block)) {
            // 重置Block状态
            GlobalScope.launch {
                try {
                    block.onDeactivate()
                    // 清理内部状态但不完全销毁
                    resetBlockState(block)
                    pool.offer(block)
                    recycledCount.incrementAndGet()
                } catch (e: Exception) {
                    // 如果重置失败，直接销毁
                    block.onDestroy()
                }
            }
        } else {
            // 超出池容量，直接销毁
            GlobalScope.launch {
                block.onDestroy()
            }
        }
    }
    
    /**
     * 预热对象池
     */
    fun warmUp(count: Int) {
        repeat(count.coerceAtMost(maxSize)) {
            createNewInstance()?.let { block ->
                pool.offer(block)
            }
        }
    }
    
    /**
     * 清理对象池
     */
    fun clear() {
        while (pool.isNotEmpty()) {
            pool.poll()?.let { block ->
                GlobalScope.launch {
                    block.onDestroy()
                }
            }
        }
    }
    
    /**
     * 获取统计信息
     */
    fun getStatistics(): BlockPoolStatistics {
        return BlockPoolStatistics(
            blockClass = blockClass.simpleName ?: "Unknown",
            maxSize = maxSize,
            currentSize = pool.size,
            createdCount = createdCount.get(),
            acquiredCount = acquiredCount.get(),
            recycledCount = recycledCount.get()
        )
    }
    
    private fun createNewInstance(): T? {
        return try {
            val constructor = blockClass.constructors.firstOrNull()
            val instance = constructor?.call() as? T
            createdCount.incrementAndGet()
            instance
        } catch (e: Exception) {
            null
        }
    }
    
    private fun isRecyclable(block: T): Boolean {
        // 检查Block是否可以安全回收
        return try {
            block.blockScope.isActive
        } catch (e: Exception) {
            false
        }
    }
    
    private suspend fun resetBlockState(block: T) {
        // 重置Block的内部状态，为下次使用做准备
        // 这里可以根据具体的Block类型进行状态重置
    }
}

/**
 * 性能监控器
 */
class BlockPerformanceMonitor {
    
    private val blockMetrics = ConcurrentHashMap<String, BlockMetrics>()
    private val performanceListeners = mutableListOf<PerformanceListener>()
    
    /**
     * 记录Block创建时间
     */
    fun recordBlockCreation(blockId: String, creationTime: Long) {
        val metrics = blockMetrics.getOrPut(blockId) { BlockMetrics(blockId) }
        metrics.recordCreation(creationTime)
        notifyListeners(blockId, "creation", creationTime)
    }
    
    /**
     * 记录Block激活时间
     */
    fun recordBlockActivation(blockId: String, activationTime: Long) {
        blockMetrics[blockId]?.recordActivation(activationTime)
        notifyListeners(blockId, "activation", activationTime)
    }
    
    /**
     * 记录Block停用时间
     */
    fun recordBlockDeactivation(blockId: String, deactivationTime: Long) {
        blockMetrics[blockId]?.recordDeactivation(deactivationTime)
        notifyListeners(blockId, "deactivation", deactivationTime)
    }
    
    /**
     * 记录Block销毁时间
     */
    fun recordBlockDestruction(blockId: String, destructionTime: Long) {
        blockMetrics[blockId]?.recordDestruction(destructionTime)
        notifyListeners(blockId, "destruction", destructionTime)
    }
    
    /**
     * 记录内存使用情况
     */
    fun recordMemoryUsage(blockId: String, memoryBytes: Long) {
        blockMetrics[blockId]?.recordMemoryUsage(memoryBytes)
        notifyListeners(blockId, "memory", memoryBytes)
    }
    
    /**
     * 获取Block性能指标
     */
    fun getBlockMetrics(blockId: String): BlockMetrics? = blockMetrics[blockId]
    
    /**
     * 获取所有性能指标
     */
    fun getAllMetrics(): Map<String, BlockMetrics> = blockMetrics.toMap()
    
    /**
     * 生成性能报告
     */
    fun generatePerformanceReport(): PerformanceReport {
        val totalBlocks = blockMetrics.size
        val avgCreationTime = blockMetrics.values.mapNotNull { it.creationTime }.average()
        val avgMemoryUsage = blockMetrics.values.mapNotNull { it.memoryUsage }.average()
        val mostUsedBlocks = blockMetrics.values
            .sortedByDescending { it.activationCount }
            .take(10)
            .map { it.blockId to it.activationCount }
        
        return PerformanceReport(
            totalBlocks = totalBlocks,
            averageCreationTime = avgCreationTime,
            averageMemoryUsage = avgMemoryUsage,
            mostUsedBlocks = mostUsedBlocks,
            timestamp = System.currentTimeMillis()
        )
    }
    
    /**
     * 添加性能监听器
     */
    fun addPerformanceListener(listener: PerformanceListener) {
        performanceListeners.add(listener)
    }
    
    /**
     * 移除性能监听器
     */
    fun removePerformanceListener(listener: PerformanceListener) {
        performanceListeners.remove(listener)
    }
    
    /**
     * 清理监控数据
     */
    fun clearMetrics() {
        blockMetrics.clear()
    }
    
    private fun notifyListeners(blockId: String, eventType: String, value: Long) {
        performanceListeners.forEach { listener ->
            try {
                listener.onPerformanceEvent(blockId, eventType, value)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}

/**
 * Block性能指标
 */
data class BlockMetrics(
    val blockId: String,
    var creationTime: Long? = null,
    var destructionTime: Long? = null,
    var memoryUsage: Long? = null,
    var activationCount: Int = 0,
    var deactivationCount: Int = 0,
    private val activationTimes: MutableList<Long> = mutableListOf(),
    private val deactivationTimes: MutableList<Long> = mutableListOf()
) {
    
    fun recordCreation(time: Long) {
        creationTime = time
    }
    
    fun recordDestruction(time: Long) {
        destructionTime = time
    }
    
    fun recordActivation(time: Long) {
        activationCount++
        activationTimes.add(time)
    }
    
    fun recordDeactivation(time: Long) {
        deactivationCount++
        deactivationTimes.add(time)
    }
    
    fun recordMemoryUsage(bytes: Long) {
        memoryUsage = bytes
    }
    
    val averageActivationTime: Double
        get() = activationTimes.average()
    
    val averageDeactivationTime: Double
        get() = deactivationTimes.average()
    
    val lifetimeMs: Long?
        get() = if (creationTime != null && destructionTime != null) {
            destructionTime!! - creationTime!!
        } else null
}

/**
 * 对象池统计信息
 */
data class PoolStatistics(
    val uiBlockPools: Map<KClass<out UIBlock<*>>, BlockPoolStatistics>,
    val businessBlockPools: Map<KClass<out BusinessBlock<*, *>>, BlockPoolStatistics>
)

/**
 * Block对象池统计信息
 */
data class BlockPoolStatistics(
    val blockClass: String,
    val maxSize: Int,
    val currentSize: Int,
    val createdCount: Int,
    val acquiredCount: Long,
    val recycledCount: Long
) {
    val hitRate: Double
        get() = if (acquiredCount > 0) recycledCount.toDouble() / acquiredCount else 0.0
}

/**
 * 性能报告
 */
data class PerformanceReport(
    val totalBlocks: Int,
    val averageCreationTime: Double,
    val averageMemoryUsage: Double,
    val mostUsedBlocks: List<Pair<String, Int>>,
    val timestamp: Long
)

/**
 * 性能监听器接口
 */
interface PerformanceListener {
    fun onPerformanceEvent(blockId: String, eventType: String, value: Long)
}

/**
 * 内存优化工具
 */
object BlockMemoryOptimizer {
    
    private val memoryThreshold = 50 * 1024 * 1024 // 50MB
    private val performanceMonitor = BlockPerformanceMonitor()
    
    /**
     * 检查内存使用情况
     */
    fun checkMemoryUsage(): MemoryStatus {
        val runtime = Runtime.getRuntime()
        val usedMemory = runtime.totalMemory() - runtime.freeMemory()
        val maxMemory = runtime.maxMemory()
        val freeMemory = maxMemory - usedMemory
        
        return MemoryStatus(
            usedMemory = usedMemory,
            freeMemory = freeMemory,
            maxMemory = maxMemory,
            isLowMemory = freeMemory < memoryThreshold
        )
    }
    
    /**
     * 执行内存清理
     */
    fun performMemoryCleanup() {
        // 清理对象池
        BlockObjectPool.clearPools()
        
        // 建议JVM执行垃圾回收
        System.gc()
        
        // 清理性能监控数据
        performanceMonitor.clearMetrics()
    }
    
    /**
     * 获取内存建议
     */
    fun getMemoryRecommendations(): List<MemoryRecommendation> {
        val memoryStatus = checkMemoryUsage()
        val recommendations = mutableListOf<MemoryRecommendation>()
        
        if (memoryStatus.isLowMemory) {
            recommendations.add(
                MemoryRecommendation(
                    type = "LOW_MEMORY",
                    description = "内存不足，建议执行清理操作",
                    priority = MemoryRecommendation.Priority.HIGH
                )
            )
        }
        
        val poolStats = BlockObjectPool.getPoolStatistics()
        poolStats.uiBlockPools.values.forEach { stats ->
            if (stats.hitRate < 0.5) {
                recommendations.add(
                    MemoryRecommendation(
                        type = "LOW_POOL_EFFICIENCY",
                        description = "对象池 ${stats.blockClass} 命中率低 (${stats.hitRate})",
                        priority = MemoryRecommendation.Priority.MEDIUM
                    )
                )
            }
        }
        
        return recommendations
    }
}

/**
 * 内存状态
 */
data class MemoryStatus(
    val usedMemory: Long,
    val freeMemory: Long,
    val maxMemory: Long,
    val isLowMemory: Boolean
) {
    val usagePercentage: Double
        get() = (usedMemory.toDouble() / maxMemory) * 100
}

/**
 * 内存建议
 */
data class MemoryRecommendation(
    val type: String,
    val description: String,
    val priority: Priority
) {
    enum class Priority { LOW, MEDIUM, HIGH }
}

/**
 * Block生命周期优化器
 */
class BlockLifecycleOptimizer(
    private val lifecycleOwner: LifecycleOwner
) {
    
    private val lazyBlockFactories = mutableMapOf<String, () -> Block>()
    private val preloadedBlocks = mutableMapOf<String, Block>()
    
    /**
     * 注册延迟加载的Block工厂
     */
    fun registerLazyBlock(blockId: String, factory: () -> Block) {
        lazyBlockFactories[blockId] = factory
    }
    
    /**
     * 预加载关键Block
     */
    suspend fun preloadCriticalBlocks(blockIds: List<String>) {
        blockIds.forEach { blockId ->
            lazyBlockFactories[blockId]?.let { factory ->
                val block = withContext(Dispatchers.Default) {
                    factory()
                }
                preloadedBlocks[blockId] = block
            }
        }
    }
    
    /**
     * 获取或创建Block
     */
    suspend fun getOrCreateBlock(blockId: String): Block? {
        return preloadedBlocks[blockId] ?: lazyBlockFactories[blockId]?.let { factory ->
            withContext(Dispatchers.Default) {
                factory()
            }
        }
    }
    
    /**
     * 清理优化器
     */
    suspend fun cleanup() {
        preloadedBlocks.values.forEach { block ->
            block.onDestroy()
        }
        preloadedBlocks.clear()
        lazyBlockFactories.clear()
    }
}
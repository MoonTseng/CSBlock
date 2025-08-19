package com.github.moontseng.csblock.pool

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.viewbinding.ViewBinding
import com.github.moontseng.csblock.ui.UIBlock
import com.github.moontseng.csblock.ui.UIData
import kotlinx.coroutines.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Block对象池
 * 用于复用Block实例，减少创建和销毁的开销
 * 
 * @author MoonTseng
 * @since 1.0.0
 */
object BlockPool {
    
    private const val DEFAULT_POOL_SIZE = 10
    private const val MAX_POOL_SIZE = 50
    
    private val blockPools = ConcurrentHashMap<String, ConcurrentLinkedQueue<UIBlock<out UIData>>>()
    private val poolSizes = ConcurrentHashMap<String, Int>()
    private val poolScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    
    /**
     * 从对象池获取Block
     * 
     * @param blockType Block类型标识
     * @param factory Block创建工厂
     * @return Block实例
     */
    fun <T : UIBlock<out UIData>> getBlock(
        blockType: String,
        factory: () -> T
    ): T {
        val pool = blockPools.getOrPut(blockType) { ConcurrentLinkedQueue() }
        
        // 尝试从池中获取
        @Suppress("UNCHECKED_CAST")
        val pooledBlock = pool.poll() as? T
        
        return pooledBlock ?: factory()
    }
    
    /**
     * 将Block回收到对象池
     * 
     * @param blockType Block类型标识
     * @param block Block实例
     */
    fun recycleBlock(blockType: String, block: UIBlock<out UIData>) {
        val pool = blockPools.getOrPut(blockType) { ConcurrentLinkedQueue() }
        val maxSize = poolSizes[blockType] ?: DEFAULT_POOL_SIZE
        
        if (pool.size < maxSize) {
            // 重置Block状态
            resetBlock(block)
            pool.offer(block)
        } else {
            // 池已满，直接销毁
            block.onDestroy()
        }
    }
    
    /**
     * 设置指定类型的池大小
     * 
     * @param blockType Block类型标识
     * @param size 池大小
     */
    fun setPoolSize(blockType: String, size: Int) {
        val actualSize = size.coerceIn(1, MAX_POOL_SIZE)
        poolSizes[blockType] = actualSize
    }
    
    /**
     * 预热对象池
     * 
     * @param blockType Block类型标识
     * @param factory Block创建工厂
     * @param count 预创建数量
     */
    fun warmupPool(
        blockType: String,
        factory: () -> UIBlock<out UIData>,
        count: Int = DEFAULT_POOL_SIZE
    ) {
        poolScope.launch {
            val pool = blockPools.getOrPut(blockType) { ConcurrentLinkedQueue() }
            val needCreate = count - pool.size
            
            repeat(needCreate.coerceAtLeast(0)) {
                val block = factory()
                pool.offer(block)
            }
        }
    }
    
    /**
     * 清空指定类型的对象池
     * 
     * @param blockType Block类型标识
     */
    fun clearPool(blockType: String) {
        poolScope.launch {
            blockPools[blockType]?.let { pool ->
                while (pool.isNotEmpty()) {
                    pool.poll()?.onDestroy()
                }
            }
            blockPools.remove(blockType)
        }
    }
    
    /**
     * 清空所有对象池
     */
    fun clearAllPools() {
        poolScope.launch {
            blockPools.forEach { (_, pool) ->
                while (pool.isNotEmpty()) {
                    pool.poll()?.onDestroy()
                }
            }
            blockPools.clear()
        }
    }
    
    /**
     * 获取池状态信息
     * 
     * @return 池状态映射
     */
    fun getPoolStatus(): Map<String, PoolStatus> {
        return blockPools.mapValues { (blockType, pool) ->
            PoolStatus(
                blockType = blockType,
                currentSize = pool.size,
                maxSize = poolSizes[blockType] ?: DEFAULT_POOL_SIZE
            )
        }
    }
    
    /**
     * 重置Block状态
     * 
     * @param block Block实例
     */
    private fun resetBlock(block: UIBlock<out UIData>) {
        try {
            // 清理可能的监听器或状态
            block.rootView?.let { view ->
                // 清理点击监听器
                view.setOnClickListener(null)
                view.setOnLongClickListener(null)
                
                // 重置visibility
                view.visibility = View.VISIBLE
                view.alpha = 1.0f
                view.isEnabled = true
                view.isSelected = false
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
    
    /**
     * 销毁对象池
     */
    fun destroy() {
        clearAllPools()
        poolScope.cancel()
    }
}

/**
 * 池状态信息
 */
data class PoolStatus(
    val blockType: String,
    val currentSize: Int,
    val maxSize: Int
) {
    val usageRate: Float get() = if (maxSize > 0) currentSize.toFloat() / maxSize else 0f
}

/**
 * View异步膨胀器
 * 用于在后台线程预先膨胀View
 */
object AsyncViewInflater {
    
    private val inflateScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val viewCache = ConcurrentHashMap<String, ConcurrentLinkedQueue<View>>()
    
    /**
     * 预膨胀View
     * 
     * @param layoutRes 布局资源ID
     * @param parent 父容器
     * @param count 预膨胀数量
     */
    fun preInflateViews(
        layoutRes: Int,
        parent: ViewGroup,
        count: Int = 5
    ) {
        val cacheKey = "layout_$layoutRes"
        
        inflateScope.launch {
            val cache = viewCache.getOrPut(cacheKey) { ConcurrentLinkedQueue() }
            
            repeat(count) {
                try {
                    val view = withContext(Dispatchers.Main) {
                        LayoutInflater.from(parent.context).inflate(layoutRes, parent, false)
                    }
                    cache.offer(view)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }
    
    /**
     * 获取预膨胀的View
     * 
     * @param layoutRes 布局资源ID
     * @param parent 父容器
     * @return View实例，可能为null
     */
    fun getPreInflatedView(layoutRes: Int, parent: ViewGroup): View? {
        val cacheKey = "layout_$layoutRes"
        return viewCache[cacheKey]?.poll()
    }
    
    /**
     * 清理View缓存
     */
    fun clearViewCache() {
        viewCache.clear()
    }
    
    /**
     * 销毁异步膨胀器
     */
    fun destroy() {
        clearViewCache()
        inflateScope.cancel()
    }
}
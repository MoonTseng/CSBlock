package com.github.moontseng.csblock.util

import android.content.Context
import android.util.Log
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.github.moontseng.csblock.manager.BlockManager
import com.github.moontseng.csblock.manager.DelegateManager
import com.github.moontseng.csblock.pool.AsyncViewInflater
import com.github.moontseng.csblock.pool.BlockPool
import kotlinx.coroutines.*

/**
 * CSBlock框架工具类
 * 提供框架级别的配置和工具方法
 * 
 * @author MoonTseng
 * @since 1.0.0
 */
object CSBlockUtils {
    
    private const val TAG = "CSBlockUtils"
    
    private var isDebugMode = false
    private var defaultBlockPoolSize = 10
    private var enablePerformanceMonitor = false
    
    /**
     * 初始化CSBlock框架
     * 
     * @param context 应用上下文
     * @param config 配置对象
     */
    fun initialize(context: Context, config: CSBlockConfig = CSBlockConfig()) {
        isDebugMode = config.debugMode
        defaultBlockPoolSize = config.defaultBlockPoolSize
        enablePerformanceMonitor = config.enablePerformanceMonitor
        
        logDebug("CSBlock framework initialized with config: $config")
        
        if (enablePerformanceMonitor) {
            PerformanceMonitor.start()
        }
    }
    
    /**
     * 创建BlockManager并绑定生命周期
     * 
     * @param lifecycleOwner 生命周期拥有者
     * @return BlockManager实例
     */
    fun createBlockManager(lifecycleOwner: LifecycleOwner): BlockManager {
        val blockManager = BlockManager()
        
        lifecycleOwner.lifecycle.addObserver(object : LifecycleEventObserver {
            override fun onStateChanged(source: LifecycleOwner, event: Lifecycle.Event) {
                when (event) {
                    Lifecycle.Event.ON_DESTROY -> {
                        blockManager.destroy()
                        source.lifecycle.removeObserver(this)
                    }
                    else -> {}
                }
            }
        })
        
        return blockManager
    }
    
    /**
     * 创建DelegateManager并绑定生命周期
     * 
     * @param lifecycleOwner 生命周期拥有者
     * @return DelegateManager实例
     */
    fun createDelegateManager(lifecycleOwner: LifecycleOwner): DelegateManager {
        val delegateManager = DelegateManager()
        
        lifecycleOwner.lifecycle.addObserver(object : LifecycleEventObserver {
            override fun onStateChanged(source: LifecycleOwner, event: Lifecycle.Event) {
                when (event) {
                    Lifecycle.Event.ON_DESTROY -> {
                        delegateManager.destroy()
                        source.lifecycle.removeObserver(this)
                    }
                    else -> {}
                }
            }
        })
        
        return delegateManager
    }
    
    /**
     * 获取默认的Block池大小
     */
    fun getDefaultBlockPoolSize(): Int = defaultBlockPoolSize
    
    /**
     * 是否为调试模式
     */
    fun isDebugMode(): Boolean = isDebugMode
    
    /**
     * 是否启用性能监控
     */
    fun isPerformanceMonitorEnabled(): Boolean = enablePerformanceMonitor
    
    /**
     * 打印调试日志
     */
    fun logDebug(message: String) {
        if (isDebugMode) {
            Log.d(TAG, message)
        }
    }
    
    /**
     * 打印错误日志
     */
    fun logError(message: String, throwable: Throwable? = null) {
        if (throwable != null) {
            Log.e(TAG, message, throwable)
        } else {
            Log.e(TAG, message)
        }
    }
    
    /**
     * 测量代码执行时间
     */
    inline fun <T> measureTime(tag: String, block: () -> T): T {
        val start = System.currentTimeMillis()
        val result = block()
        val end = System.currentTimeMillis()
        
        if (enablePerformanceMonitor) {
            logDebug("$tag executed in ${end - start}ms")
        }
        
        return result
    }
    
    /**
     * 清理框架资源
     */
    fun cleanup() {
        BlockPool.destroy()
        AsyncViewInflater.destroy()
        PerformanceMonitor.stop()
        logDebug("CSBlock framework cleaned up")
    }
}

/**
 * CSBlock框架配置
 */
data class CSBlockConfig(
    /**
     * 是否启用调试模式
     */
    val debugMode: Boolean = false,
    
    /**
     * 默认Block池大小
     */
    val defaultBlockPoolSize: Int = 10,
    
    /**
     * 是否启用性能监控
     */
    val enablePerformanceMonitor: Boolean = false,
    
    /**
     * Block创建超时时间（毫秒）
     */
    val blockCreationTimeout: Long = 5000L,
    
    /**
     * 消息处理超时时间（毫秒）
     */
    val messageHandlingTimeout: Long = 3000L
)

/**
 * 性能监控器
 */
object PerformanceMonitor {
    
    private const val TAG = "CSBlockPerformance"
    private var isStarted = false
    private val performanceScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    
    private val blockCreationTimes = mutableMapOf<String, Long>()
    private val messageHandlingTimes = mutableMapOf<String, Long>()
    
    /**
     * 启动性能监控
     */
    fun start() {
        if (isStarted) return
        
        isStarted = true
        CSBlockUtils.logDebug("Performance monitor started")
        
        // 定期输出性能报告
        performanceScope.launch {
            while (isStarted) {
                delay(30000) // 30秒输出一次
                generatePerformanceReport()
            }
        }
    }
    
    /**
     * 停止性能监控
     */
    fun stop() {
        if (!isStarted) return
        
        isStarted = false
        performanceScope.cancel()
        CSBlockUtils.logDebug("Performance monitor stopped")
    }
    
    /**
     * 记录Block创建时间
     */
    fun recordBlockCreation(blockId: String, time: Long) {
        if (!isStarted) return
        blockCreationTimes[blockId] = time
    }
    
    /**
     * 记录消息处理时间
     */
    fun recordMessageHandling(messageType: String, time: Long) {
        if (!isStarted) return
        messageHandlingTimes[messageType] = time
    }
    
    /**
     * 生成性能报告
     */
    private fun generatePerformanceReport() {
        if (!isStarted) return
        
        val avgBlockCreationTime = blockCreationTimes.values.average()
        val avgMessageHandlingTime = messageHandlingTimes.values.average()
        
        val report = buildString {
            appendLine("=== CSBlock Performance Report ===")
            appendLine("Block Creation - Count: ${blockCreationTimes.size}, Avg: ${avgBlockCreationTime.format()}ms")
            appendLine("Message Handling - Count: ${messageHandlingTimes.size}, Avg: ${avgMessageHandlingTime.format()}ms")
            appendLine("Pool Status: ${BlockPool.getPoolStatus()}")
            appendLine("===============================")
        }
        
        Log.i(TAG, report)
        
        // 清理旧数据，避免内存泄漏
        if (blockCreationTimes.size > 1000) {
            blockCreationTimes.clear()
        }
        if (messageHandlingTimes.size > 1000) {
            messageHandlingTimes.clear()
        }
    }
    
    private fun Double.format(): String = "%.2f".format(this)
}
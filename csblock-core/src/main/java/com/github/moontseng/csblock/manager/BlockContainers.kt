package com.github.moontseng.csblock.manager

import android.view.ViewGroup
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.github.moontseng.csblock.core.Block
import com.github.moontseng.csblock.core.BlockState
import com.github.moontseng.csblock.business.BusinessBlock
import com.github.moontseng.csblock.ui.UIBlock
import com.github.moontseng.csblock.ui.UIData
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

/**
 * 页面级Block容器管理器 - 支持复杂页面的Block组装
 * 
 * @author MoonTseng
 * @since 1.0.0
 */
class PageBlockContainer {
    
    private val uiBlocks = mutableMapOf<String, UIBlock<*>>()
    private val businessBlocks = mutableMapOf<String, BusinessBlock<*, *>>()
    private val blockConnections = mutableListOf<BlockConnection>()
    private var lifecycleOwner: LifecycleOwner? = null
    private val containerScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    
    /**
     * 初始化容器
     */
    fun initialize(lifecycleOwner: LifecycleOwner) {
        this.lifecycleOwner = lifecycleOwner
        setupLifecycleObserver()
    }
    
    /**
     * 添加UIBlock
     */
    suspend fun <T : UIData> addBlock(
        id: String, 
        block: UIBlock<T>, 
        setup: suspend UIBlock<T>.() -> Unit = {}
    ) {
        uiBlocks[id] = block
        block.setup()
        block.onCreate()
    }
    
    /**
     * 添加UIBlock并附加到容器
     */
    suspend fun <T : UIData> addBlock(
        id: String, 
        block: UIBlock<T>, 
        container: ViewGroup,
        setup: suspend UIBlock<T>.() -> Unit = {}
    ) {
        uiBlocks[id] = block
        block.attachTo(container)
        block.setup()
        block.onCreate()
    }
    
    /**
     * 添加BusinessBlock
     */
    suspend fun <T : com.github.moontseng.csblock.business.BusinessData, R : UIData> addBusinessBlock(
        id: String, 
        block: BusinessBlock<T, R>
    ) {
        businessBlocks[id] = block
        block.onCreate()
    }
    
    /**
     * 连接Block之间的通信
     */
    fun <T> connectBlocks(
        sourceId: String, 
        targetId: String, 
        connection: BlockConnection
    ) {
        blockConnections.add(connection)
        setupConnection(sourceId, targetId, connection)
    }
    
    /**
     * 获取UIBlock
     */
    @Suppress("UNCHECKED_CAST")
    fun <T : UIData> getUIBlock(id: String): UIBlock<T>? {
        return uiBlocks[id] as? UIBlock<T>
    }
    
    /**
     * 获取BusinessBlock
     */
    @Suppress("UNCHECKED_CAST")
    fun <T : com.github.moontseng.csblock.business.BusinessData, R : UIData> getBusinessBlock(id: String): BusinessBlock<T, R>? {
        return businessBlocks[id] as? BusinessBlock<T, R>
    }
    
    /**
     * 激活所有Block
     */
    suspend fun activateAll() {
        uiBlocks.values.forEach { it.onActivate() }
        businessBlocks.values.forEach { it.onActivate() }
    }
    
    /**
     * 停用所有Block
     */
    suspend fun deactivateAll() {
        uiBlocks.values.forEach { it.onDeactivate() }
        businessBlocks.values.forEach { it.onDeactivate() }
    }
    
    /**
     * 清理容器
     */
    suspend fun cleanup() {
        uiBlocks.values.forEach { it.onDestroy() }
        businessBlocks.values.forEach { it.onDestroy() }
        uiBlocks.clear()
        businessBlocks.clear()
        blockConnections.clear()
        containerScope.cancel()
    }
    
    /**
     * 设置Block连接
     */
    private fun setupConnection(sourceId: String, targetId: String, connection: BlockConnection) {
        val sourceBlock = uiBlocks[sourceId] ?: businessBlocks[sourceId]
        val targetBlock = uiBlocks[targetId] ?: businessBlocks[targetId]
        
        if (sourceBlock != null && targetBlock != null) {
            containerScope.launch {
                connection.connect(sourceBlock, targetBlock)
            }
        }
    }
    
    /**
     * 设置生命周期观察者
     */
    private fun setupLifecycleObserver() {
        lifecycleOwner?.lifecycleScope?.launch {
            // 在生命周期结束时清理
            try {
                awaitCancellation()
            } finally {
                cleanup()
            }
        }
    }
}

/**
 * Fragment级Block管理器
 */
class FragmentBlockManager {
    
    private val blockRegistry = mutableMapOf<String, Block>()
    private val managementScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    
    /**
     * 初始化管理器
     */
    fun initialize(lifecycleOwner: LifecycleOwner) {
        lifecycleOwner.lifecycleScope.launch {
            try {
                awaitCancellation()
            } finally {
                cleanup()
            }
        }
    }
    
    /**
     * 注册UIBlock
     */
    suspend fun <T : UIData> register(
        id: String, 
        block: UIBlock<T>, 
        container: ViewGroup
    ) {
        blockRegistry[id] = block
        block.attachTo(container)
        block.onCreate()
    }
    
    /**
     * 注册BusinessBlock
     */
    suspend fun <T : com.github.moontseng.csblock.business.BusinessData, R : UIData> registerBusiness(
        id: String, 
        block: BusinessBlock<T, R>
    ) {
        blockRegistry[id] = block
        block.onCreate()
    }
    
    /**
     * 获取Block
     */
    @Suppress("UNCHECKED_CAST")
    fun <T : Block> getBlock(id: String): T? {
        return blockRegistry[id] as? T
    }
    
    /**
     * 清理管理器
     */
    suspend fun cleanup() {
        blockRegistry.values.forEach { it.onDestroy() }
        blockRegistry.clear()
        managementScope.cancel()
    }
}

/**
 * 自定义View的Block管理器
 */
class ViewBlockManager(private val context: android.content.Context) {
    
    private val blocks = mutableMapOf<String, Block>()
    private var isAttached = false
    private val managementScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    
    /**
     * 注册UIBlock
     */
    suspend fun <T : UIData> register(
        id: String, 
        block: UIBlock<T>, 
        container: ViewGroup
    ) {
        blocks[id] = block
        block.attachTo(container)
        if (isAttached) {
            block.onCreate()
        }
    }
    
    /**
     * 注册BusinessBlock
     */
    suspend fun <T : com.github.moontseng.csblock.business.BusinessData, R : UIData> registerBusiness(
        id: String, 
        block: BusinessBlock<T, R>
    ) {
        blocks[id] = block
        if (isAttached) {
            block.onCreate()
        }
    }
    
    /**
     * 绑定到View生命周期
     */
    fun bindToViewLifecycle(view: android.view.View) {
        // 监听View的attach/detach状态
    }
    
    /**
     * View附加时调用
     */
    suspend fun onAttached() {
        isAttached = true
        blocks.values.forEach { it.onCreate() }
    }
    
    /**
     * View分离时调用
     */
    suspend fun onDetached() {
        isAttached = false
        blocks.values.forEach { it.onDestroy() }
        managementScope.cancel()
    }
    
    /**
     * View可见时调用
     */
    suspend fun onViewVisible() {
        if (isAttached) {
            blocks.values.forEach { it.onActivate() }
        }
    }
    
    /**
     * View不可见时调用
     */
    suspend fun onViewInvisible() {
        blocks.values.forEach { it.onDeactivate() }
    }
}

/**
 * Activity级Block生命周期管理器
 */
class ActivityBlockLifecycleManager {
    
    private val managedBlocks = mutableListOf<Block>()
    private var isActivityActive = false
    
    /**
     * 绑定到Activity
     */
    fun bindToActivity(activity: androidx.appcompat.app.AppCompatActivity) {
        activity.lifecycle.addObserver(object : androidx.lifecycle.DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) {
                owner.lifecycleScope.launch {
                    managedBlocks.forEach { it.onCreate() }
                }
            }
            
            override fun onStart(owner: LifecycleOwner) {
                isActivityActive = true
                owner.lifecycleScope.launch {
                    activateAllBlocks()
                }
            }
            
            override fun onStop(owner: LifecycleOwner) {
                isActivityActive = false
                owner.lifecycleScope.launch {
                    deactivateAllBlocks()
                }
            }
            
            override fun onDestroy(owner: LifecycleOwner) {
                owner.lifecycleScope.launch {
                    destroyAllBlocks()
                }
            }
        })
    }
    
    /**
     * 添加Block
     */
    suspend fun addBlock(block: Block) {
        managedBlocks.add(block)
        if (isActivityActive) {
            block.onActivate()
        }
    }
    
    /**
     * 激活所有Block
     */
    suspend fun activateAllBlocks() {
        managedBlocks.forEach { it.onActivate() }
    }
    
    /**
     * 停用所有Block
     */
    suspend fun deactivateAllBlocks() {
        managedBlocks.forEach { it.onDeactivate() }
    }
    
    /**
     * 销毁所有Block
     */
    suspend fun destroyAllBlocks() {
        managedBlocks.forEach { it.onDestroy() }
        managedBlocks.clear()
    }
}

/**
 * Block连接接口
 */
interface BlockConnection {
    suspend fun connect(sourceBlock: Block, targetBlock: Block)
}

/**
 * 默认Block连接实现
 */
class DefaultBlockConnection(
    private val connectionType: String,
    private val dataTransformer: suspend (Any) -> Any = { it }
) : BlockConnection {
    
    override suspend fun connect(sourceBlock: Block, targetBlock: Block) {
        when (connectionType) {
            "ui_to_business" -> {
                if (sourceBlock is UIBlock<*> && targetBlock is BusinessBlock<*, *>) {
                    // 连接UI事件到业务处理
                    sourceBlock.uiEvents
                        .onEach { event ->
                            val transformedData = dataTransformer(event)
                            // 发送到业务Block
                        }
                        .launchIn(sourceBlock.blockScope)
                }
            }
            "business_to_ui" -> {
                if (sourceBlock is BusinessBlock<*, *> && targetBlock is UIBlock<*>) {
                    // 连接业务状态到UI更新
                    sourceBlock.businessState
                        .onEach { state ->
                            val transformedData = dataTransformer(state)
                            // 更新UI Block
                        }
                        .launchIn(sourceBlock.blockScope)
                }
            }
        }
    }
}
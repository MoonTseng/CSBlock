package com.github.moontseng.csblock.migration

import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter.base.BaseQuickAdapter
import com.chad.library.adapter.base.provider.BaseItemProvider
import com.chad.library.adapter.base.viewholder.BaseViewHolder
import com.github.moontseng.csblock.core.Block
import com.github.moontseng.csblock.core.BlockState
import com.github.moontseng.csblock.business.BusinessBlock
import com.github.moontseng.csblock.business.BusinessData
import com.github.moontseng.csblock.ui.UIBlock
import com.github.moontseng.csblock.ui.UIData
import com.github.moontseng.csblock.message.BlockEvent
import com.github.moontseng.csblock.message.BlockMessage
import com.github.moontseng.csblock.business.BlockService
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.*
import kotlin.reflect.KClass

/**
 * Provider到Block的迁移包装器 - 实现渐进式迁移
 * 
 * @author MoonTseng
 * @since 1.0.0
 */
class ProviderBlockWrapper<T : Any, VH : BaseViewHolder>(
    private val originalProvider: BaseItemProvider<T, VH>,
    override val blockId: String = "provider_${originalProvider.itemViewType}_${UUID.randomUUID()}"
) : UIBlock<ProviderUIData<T>> {

    private val _state = MutableStateFlow(BlockState.CREATED)
    override val state: Flow<BlockState> = _state.asStateFlow()
    
    override val blockScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    
    private val _uiEvents = MutableSharedFlow<UIEvent>()
    override val uiEvents: SharedFlow<UIEvent> = _uiEvents.asSharedFlow()
    
    private var currentData: ProviderUIData<T>? = null
    private var currentViewHolder: VH? = null

    override suspend fun onCreate() {
        _state.value = BlockState.CREATED
        setupProviderIntegration()
        _state.value = BlockState.ACTIVE
    }

    override suspend fun onActivate() {
        if (_state.value == BlockState.INACTIVE) {
            _state.value = BlockState.ACTIVE
        }
    }

    override suspend fun onDeactivate() {
        if (_state.value == BlockState.ACTIVE) {
            _state.value = BlockState.INACTIVE
        }
    }

    override suspend fun onDestroy() {
        _state.value = BlockState.DESTROYED
        blockScope.cancel()
    }

    override suspend fun bindData(data: ProviderUIData<T>) {
        currentData = data
        currentViewHolder?.let { vh ->
            withContext(Dispatchers.Main) {
                originalProvider.convert(vh, data.providerData)
            }
        }
    }

    override suspend fun attachTo(parent: ViewGroup) {
        // Provider会通过Adapter管理View的创建和绑定
        // 这里主要是为了保持接口一致性
    }

    override suspend fun detachFromParent() {
        currentViewHolder = null
    }

    override suspend fun setVisible(visible: Boolean) {
        currentViewHolder?.itemView?.visibility = if (visible) {
            android.view.View.VISIBLE
        } else {
            android.view.View.GONE
        }
    }

    override suspend fun handleMessage(message: BlockMessage): Boolean {
        // 可以扩展处理自定义消息
        return false
    }

    override suspend fun onEvent(event: BlockEvent): Boolean {
        return when (event.eventType) {
            "provider_click" -> {
                _uiEvents.emit(UIEvent("item_click", event.data))
                true
            }
            "provider_long_click" -> {
                _uiEvents.emit(UIEvent("item_long_click", event.data))
                true
            }
            else -> false
        }
    }

    override fun <T : BlockService> defineService(serviceClass: KClass<T>): T? = null

    /**
     * 绑定ViewHolder到Block
     */
    fun bindViewHolder(viewHolder: VH) {
        currentViewHolder = viewHolder
        
        // 设置点击监听
        viewHolder.itemView.setOnClickListener {
            blockScope.launch {
                _uiEvents.emit(UIEvent("item_click", currentData))
            }
        }
        
        viewHolder.itemView.setOnLongClickListener {
            blockScope.launch {
                _uiEvents.emit(UIEvent("item_long_click", currentData))
            }
            true
        }
    }

    /**
     * 获取原始Provider
     */
    fun getOriginalProvider(): BaseItemProvider<T, VH> = originalProvider

    private fun setupProviderIntegration() {
        // 可以在这里设置Provider的回调和监听器
        // 将Provider的事件转换为Block事件
    }
}

/**
 * Provider UI数据包装类
 */
data class ProviderUIData<T : Any>(
    val providerData: T,
    override val id: String = UUID.randomUUID().toString(),
    override val timestamp: Long = System.currentTimeMillis()
) : UIData {
    override fun getType(): String = "provider_data"
}

/**
 * 迁移适配器 - 支持Block和Provider混合使用
 */
class MigrationAdapter<T : Any> : BaseQuickAdapter<T, BaseViewHolder>(0) {
    
    private val blockProviders = mutableMapOf<Int, ProviderBlockWrapper<T, BaseViewHolder>>()
    private val migrationRules = mutableListOf<MigrationRule<T>>()
    
    /**
     * 注册Block化的Provider
     */
    fun registerBlockProvider(viewType: Int, wrapper: ProviderBlockWrapper<T, BaseViewHolder>) {
        blockProviders[viewType] = wrapper
    }
    
    /**
     * 添加迁移规则
     */
    fun addMigrationRule(rule: MigrationRule<T>) {
        migrationRules.add(rule)
    }
    
    override fun getDefItemViewType(position: Int): Int {
        val item = getItem(position)
        
        // 检查是否有适用的迁移规则
        migrationRules.forEach { rule ->
            if (rule.shouldMigrate(item, position)) {
                return rule.getTargetViewType(item, position)
            }
        }
        
        return super.getDefItemViewType(position)
    }
    
    override fun onCreateDefViewHolder(parent: ViewGroup, viewType: Int): BaseViewHolder {
        val blockProvider = blockProviders[viewType]
        return if (blockProvider != null) {
            val originalProvider = blockProvider.getOriginalProvider()
            val viewHolder = originalProvider.onCreateViewHolder(parent, viewType)
            blockProvider.bindViewHolder(viewHolder)
            viewHolder
        } else {
            super.onCreateDefViewHolder(parent, viewType)
        }
    }
    
    override fun convert(holder: BaseViewHolder, item: T) {
        val viewType = getItemViewType(holder.adapterPosition)
        val blockProvider = blockProviders[viewType]
        
        if (blockProvider != null) {
            // 使用Block方式处理数据绑定
            val providerData = ProviderUIData(item)
            holder.itemView.context.let { context ->
                if (context is kotlinx.coroutines.CoroutineScope) {
                    context.launch {
                        blockProvider.bindData(providerData)
                    }
                } else {
                    GlobalScope.launch {
                        blockProvider.bindData(providerData)
                    }
                }
            }
        } else {
            super.convert(holder, item)
        }
    }
}

/**
 * 迁移规则接口
 */
interface MigrationRule<T> {
    /**
     * 是否应该迁移该项目
     */
    fun shouldMigrate(item: T, position: Int): Boolean
    
    /**
     * 获取目标ViewType
     */
    fun getTargetViewType(item: T, position: Int): Int
    
    /**
     * 迁移优先级，数值越大优先级越高
     */
    val priority: Int get() = 0
}

/**
 * 基于数据类型的迁移规则
 */
class DataTypeMigrationRule<T>(
    private val targetClass: Class<*>,
    private val targetViewType: Int,
    override val priority: Int = 0
) : MigrationRule<T> {
    
    override fun shouldMigrate(item: T, position: Int): Boolean {
        return targetClass.isInstance(item)
    }
    
    override fun getTargetViewType(item: T, position: Int): Int = targetViewType
}

/**
 * 基于位置的迁移规则
 */
class PositionMigrationRule<T>(
    private val positions: Set<Int>,
    private val targetViewType: Int,
    override val priority: Int = 0
) : MigrationRule<T> {
    
    override fun shouldMigrate(item: T, position: Int): Boolean {
        return position in positions
    }
    
    override fun getTargetViewType(item: T, position: Int): Int = targetViewType
}

/**
 * 基于条件的迁移规则
 */
class ConditionalMigrationRule<T>(
    private val condition: (T, Int) -> Boolean,
    private val targetViewType: Int,
    override val priority: Int = 0
) : MigrationRule<T> {
    
    override fun shouldMigrate(item: T, position: Int): Boolean {
        return condition(item, position)
    }
    
    override fun getTargetViewType(item: T, position: Int): Int = targetViewType
}

/**
 * 迁移助手类
 */
class MigrationHelper {
    
    /**
     * 创建简单的Provider包装器
     */
    fun <T : Any, VH : BaseViewHolder> wrapProvider(
        provider: BaseItemProvider<T, VH>
    ): ProviderBlockWrapper<T, VH> {
        return ProviderBlockWrapper(provider)
    }
    
    /**
     * 创建迁移适配器
     */
    fun <T : Any> createMigrationAdapter(): MigrationAdapter<T> {
        return MigrationAdapter()
    }
    
    /**
     * 批量迁移Provider
     */
    fun <T : Any> migrateProviders(
        adapter: BaseQuickAdapter<T, BaseViewHolder>,
        vararg providers: BaseItemProvider<T, BaseViewHolder>
    ): MigrationAdapter<T> {
        val migrationAdapter = createMigrationAdapter<T>()
        
        providers.forEach { provider ->
            val wrapper = wrapProvider(provider)
            migrationAdapter.registerBlockProvider(provider.itemViewType, wrapper)
        }
        
        return migrationAdapter
    }
}

/**
 * 迁移状态跟踪器
 */
class MigrationTracker {
    
    private val migrationStatus = mutableMapOf<String, MigrationStatus>()
    private val migrationCallbacks = mutableListOf<MigrationCallback>()
    
    /**
     * 记录迁移状态
     */
    fun recordMigration(componentId: String, status: MigrationStatus) {
        val oldStatus = migrationStatus[componentId]
        migrationStatus[componentId] = status
        
        // 通知回调
        migrationCallbacks.forEach { callback ->
            callback.onMigrationStatusChanged(componentId, oldStatus, status)
        }
    }
    
    /**
     * 获取迁移进度
     */
    fun getMigrationProgress(): MigrationProgress {
        val total = migrationStatus.size
        val completed = migrationStatus.values.count { it == MigrationStatus.COMPLETED }
        val inProgress = migrationStatus.values.count { it == MigrationStatus.IN_PROGRESS }
        val failed = migrationStatus.values.count { it == MigrationStatus.FAILED }
        
        return MigrationProgress(total, completed, inProgress, failed)
    }
    
    /**
     * 添加迁移回调
     */
    fun addMigrationCallback(callback: MigrationCallback) {
        migrationCallbacks.add(callback)
    }
    
    /**
     * 移除迁移回调
     */
    fun removeMigrationCallback(callback: MigrationCallback) {
        migrationCallbacks.remove(callback)
    }
}

/**
 * 迁移状态枚举
 */
enum class MigrationStatus {
    NOT_STARTED,    // 未开始
    IN_PROGRESS,    // 进行中
    COMPLETED,      // 已完成
    FAILED          // 失败
}

/**
 * 迁移进度数据类
 */
data class MigrationProgress(
    val total: Int,
    val completed: Int,
    val inProgress: Int,
    val failed: Int
) {
    val completionRate: Float get() = if (total > 0) completed.toFloat() / total else 0f
}

/**
 * 迁移回调接口
 */
interface MigrationCallback {
    fun onMigrationStatusChanged(componentId: String, oldStatus: MigrationStatus?, newStatus: MigrationStatus)
    fun onMigrationCompleted(componentId: String) {}
    fun onMigrationFailed(componentId: String, error: Throwable) {}
}

/**
 * UI事件数据类
 */
data class UIEvent(
    val eventType: String,
    val data: Any? = null,
    val timestamp: Long = System.currentTimeMillis()
)
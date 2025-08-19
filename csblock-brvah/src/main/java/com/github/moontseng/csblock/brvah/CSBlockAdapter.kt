package com.github.moontseng.csblock.brvah

import android.view.ViewGroup
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import com.chad.library.adapter4.BaseViewHolder
import com.github.moontseng.csblock.manager.DelegateManager
import com.github.moontseng.csblock.ui.UIBlock
import com.github.moontseng.csblock.ui.UIData
import com.github.moontseng.csblock.util.CSBlockUtils

/**
 * CSBlock与BRVAH的适配器
 * 将Block模式集成到BaseRecyclerViewAdapterHelper中
 * 
 * @param T 数据类型，必须实现UIData接口
 * @author MoonTseng
 * @since 1.0.0
 */
abstract class CSBlockAdapter<T : UIData>(
    private val lifecycleOwner: LifecycleOwner,
    data: MutableList<T>? = null
) : BaseQuickAdapter<T, CSBlockAdapter.CSBlockViewHolder>(data) {
    
    private val delegateManager = CSBlockUtils.createDelegateManager(lifecycleOwner)
    private val viewTypeBlockFactories = mutableMapOf<Int, (ViewGroup) -> UIBlock<out UIData>>()
    
    /**
     * 注册Block工厂
     * 
     * @param viewType 视图类型
     * @param factory Block创建工厂
     */
    fun registerBlockFactory(viewType: Int, factory: (ViewGroup) -> UIBlock<out UIData>) {
        viewTypeBlockFactories[viewType] = factory
    }
    
    /**
     * 获取数据项的视图类型
     * 子类必须实现此方法来确定每个数据项应该使用哪种视图类型
     */
    abstract fun getItemViewType(data: T): Int
    
    override fun getItemViewType(position: Int): Int {
        val item = items.getOrNull(position) ?: return 0
        return getItemViewType(item)
    }
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CSBlockViewHolder {
        val factory = viewTypeBlockFactories[viewType]
            ?: throw IllegalStateException("No block factory registered for viewType: $viewType")
        
        val blockViewHolder = delegateManager.createViewHolder(parent, viewType, factory)
        return CSBlockViewHolder(blockViewHolder)
    }
    
    override fun onBindViewHolder(holder: CSBlockViewHolder, position: Int, item: T?) {
        item?.let { data ->
            delegateManager.bindViewHolder(holder.blockViewHolder, data, position)
        }
    }
    
    override fun onViewRecycled(holder: CSBlockViewHolder) {
        super.onViewRecycled(holder)
        delegateManager.recycleViewHolder(holder.blockViewHolder, holder.itemViewType)
    }
    
    override fun onViewAttachedToWindow(holder: CSBlockViewHolder) {
        super.onViewAttachedToWindow(holder)
        delegateManager.onViewHolderVisibilityChanged(holder.blockViewHolder, true)
    }
    
    override fun onViewDetachedFromWindow(holder: CSBlockViewHolder) {
        super.onViewDetachedFromWindow(holder)
        delegateManager.onViewHolderVisibilityChanged(holder.blockViewHolder, false)
    }
    
    /**
     * 获取Block管理器
     */
    fun getBlockManager() = delegateManager.getBlockManager()
    
    /**
     * 获取Delegate管理器
     */
    fun getDelegateManager() = delegateManager
    
    /**
     * CSBlock ViewHolder
     * 包装了原生的BlockViewHolder以适配BRVAH
     */
    class CSBlockViewHolder(
        val blockViewHolder: com.github.moontseng.csblock.manager.BlockViewHolder
    ) : BaseViewHolder(blockViewHolder.itemView)
}

/**
 * 简化版的CSBlock适配器
 * 适用于单一视图类型的场景
 * 
 * @param T 数据类型，必须实现UIData接口
 * @param B Block类型，必须实现UIBlock接口
 */
abstract class SimpleCSBlockAdapter<T : UIData, B : UIBlock<T>>(
    private val lifecycleOwner: LifecycleOwner,
    data: MutableList<T>? = null
) : CSBlockAdapter<T>(lifecycleOwner, data) {
    
    companion object {
        private const val SINGLE_VIEW_TYPE = 1
    }
    
    init {
        registerBlockFactory(SINGLE_VIEW_TYPE) { parent ->
            createBlock(parent)
        }
    }
    
    /**
     * 创建Block实例
     * 子类实现此方法来创建具体的Block
     */
    abstract fun createBlock(parent: ViewGroup): B
    
    override fun getItemViewType(data: T): Int = SINGLE_VIEW_TYPE
}

/**
 * DSL风格的CSBlock适配器构建器
 */
class CSBlockAdapterBuilder<T : UIData> {
    
    private val blockFactories = mutableMapOf<Int, (ViewGroup) -> UIBlock<out UIData>>()
    private var viewTypeSelector: ((T) -> Int)? = null
    
    /**
     * 设置视图类型选择器
     */
    fun viewTypeSelector(selector: (T) -> Int) {
        viewTypeSelector = selector
    }
    
    /**
     * 注册Block工厂
     */
    fun <B : UIBlock<out UIData>> registerBlock(viewType: Int, factory: (ViewGroup) -> B) {
        blockFactories[viewType] = factory
    }
    
    /**
     * 构建适配器
     */
    fun build(lifecycleOwner: LifecycleOwner, data: MutableList<T>? = null): CSBlockAdapter<T> {
        val selector = viewTypeSelector ?: throw IllegalStateException("ViewType selector must be set")
        
        return object : CSBlockAdapter<T>(lifecycleOwner, data) {
            init {
                blockFactories.forEach { (viewType, factory) ->
                    registerBlockFactory(viewType, factory)
                }
            }
            
            override fun getItemViewType(data: T): Int = selector(data)
        }
    }
}

/**
 * DSL构建函数
 */
inline fun <T : UIData> csBlockAdapter(
    lifecycleOwner: LifecycleOwner,
    data: MutableList<T>? = null,
    builder: CSBlockAdapterBuilder<T>.() -> Unit
): CSBlockAdapter<T> {
    return CSBlockAdapterBuilder<T>().apply(builder).build(lifecycleOwner, data)
}
package com.github.moontseng.csblock.brvah.cymchad

import android.view.ViewGroup
import androidx.lifecycle.LifecycleOwner
import com.chad.library.adapter.base.provider.BaseItemProvider
import com.chad.library.adapter.base.viewholder.BaseViewHolder
import com.github.moontseng.csblock.manager.DelegateManager
import com.github.moontseng.csblock.ui.UIBlock
import com.github.moontseng.csblock.ui.UIData
import com.github.moontseng.csblock.util.CSBlockUtils

/**
 * CymChad BaseItemProvider的CSBlock适配器
 * 用于在现有的CymChad框架中集成CSBlock
 * 
 * @param T 数据类型，必须实现UIData接口
 * @author MoonTseng
 * @since 1.0.0
 */
abstract class CSBlockItemProvider<T : UIData>(
    private val lifecycleOwner: LifecycleOwner
) : BaseItemProvider<T>() {
    
    private val delegateManager = CSBlockUtils.createDelegateManager(lifecycleOwner)
    
    /**
     * 创建Block实例
     * 子类必须实现此方法来创建具体的Block
     */
    abstract fun createBlock(parent: ViewGroup): UIBlock<T>
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BaseViewHolder {
        val blockViewHolder = delegateManager.createViewHolder(parent, viewType) { 
            createBlock(parent)
        }
        return CSBlockViewHolder(blockViewHolder)
    }
    
    override fun convert(helper: BaseViewHolder, item: T) {
        val viewHolder = helper as CSBlockViewHolder
        delegateManager.bindViewHolder(viewHolder.blockViewHolder, item, helper.bindingAdapterPosition)
    }
    
    override fun onViewRecycled(holder: BaseViewHolder) {
        super.onViewRecycled(holder)
        if (holder is CSBlockViewHolder) {
            delegateManager.recycleViewHolder(holder.blockViewHolder, itemViewType)
        }
    }
    
    override fun onViewAttachedToWindow(holder: BaseViewHolder) {
        super.onViewAttachedToWindow(holder)
        if (holder is CSBlockViewHolder) {
            delegateManager.onViewHolderVisibilityChanged(holder.blockViewHolder, true)
        }
    }
    
    override fun onViewDetachedFromWindow(holder: BaseViewHolder) {
        super.onViewDetachedFromWindow(holder)
        if (holder is CSBlockViewHolder) {
            delegateManager.onViewHolderVisibilityChanged(holder.blockViewHolder, false)
        }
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
     * CSBlock ViewHolder包装类
     */
    private class CSBlockViewHolder(
        val blockViewHolder: com.github.moontseng.csblock.manager.BlockViewHolder
    ) : BaseViewHolder(blockViewHolder.itemView)
}

/**
 * 多类型CSBlock ItemProvider
 * 支持注册多个不同的Block来处理不同类型的数据
 */
abstract class CSBlockMultiItemProvider<T : UIData>(
    private val lifecycleOwner: LifecycleOwner
) : BaseItemProvider<T>() {
    
    private val delegateManager = CSBlockUtils.createDelegateManager(lifecycleOwner)
    private val blockFactories = mutableMapOf<Int, (ViewGroup) -> UIBlock<out UIData>>()
    
    /**
     * 注册Block工厂
     * 
     * @param viewType 视图类型
     * @param factory Block创建工厂
     */
    fun registerBlockFactory(viewType: Int, factory: (ViewGroup) -> UIBlock<out UIData>) {
        blockFactories[viewType] = factory
    }
    
    /**
     * 获取数据项的视图类型
     * 子类必须实现此方法来确定每个数据项应该使用哪种视图类型
     */
    abstract fun getDataViewType(data: T): Int
    
    override fun getItemViewType(position: Int, list: List<T>): Int {
        val item = list.getOrNull(position) ?: return 0
        return getDataViewType(item)
    }
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BaseViewHolder {
        val factory = blockFactories[viewType]
            ?: throw IllegalStateException("No block factory registered for viewType: $viewType")
        
        val blockViewHolder = delegateManager.createViewHolder(parent, viewType, factory)
        return CSBlockItemProvider.CSBlockViewHolder(blockViewHolder)
    }
    
    override fun convert(helper: BaseViewHolder, item: T) {
        val viewHolder = helper as CSBlockItemProvider.CSBlockViewHolder
        delegateManager.bindViewHolder(viewHolder.blockViewHolder, item, helper.bindingAdapterPosition)
    }
    
    override fun onViewRecycled(holder: BaseViewHolder) {
        super.onViewRecycled(holder)
        if (holder is CSBlockItemProvider.CSBlockViewHolder) {
            delegateManager.recycleViewHolder(holder.blockViewHolder, holder.itemViewType)
        }
    }
    
    override fun onViewAttachedToWindow(holder: BaseViewHolder) {
        super.onViewAttachedToWindow(holder)
        if (holder is CSBlockItemProvider.CSBlockViewHolder) {
            delegateManager.onViewHolderVisibilityChanged(holder.blockViewHolder, true)
        }
    }
    
    override fun onViewDetachedFromWindow(holder: BaseViewHolder) {
        super.onViewDetachedFromWindow(holder)
        if (holder is CSBlockItemProvider.CSBlockViewHolder) {
            delegateManager.onViewHolderVisibilityChanged(holder.blockViewHolder, false)
        }
    }
    
    /**
     * 获取Block管理器
     */
    fun getBlockManager() = delegateManager.getBlockManager()
    
    /**
     * 获取Delegate管理器
     */
    fun getDelegateManager() = delegateManager
}
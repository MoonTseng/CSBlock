package com.github.moontseng.csblock.native

import android.view.ViewGroup
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.RecyclerView
import com.github.moontseng.csblock.manager.DelegateManager
import com.github.moontseng.csblock.ui.UIBlock
import com.github.moontseng.csblock.ui.UIData
import com.github.moontseng.csblock.util.CSBlockUtils

/**
 * 原生RecyclerView的CSBlock适配器
 * 支持原生RecyclerView.Adapter + ViewHolder的方式使用CSBlock
 * 
 * @param T 数据类型，必须实现UIData接口
 * @author MoonTseng
 * @since 1.0.0
 */
abstract class CSBlockRecyclerAdapter<T : UIData>(
    private val lifecycleOwner: LifecycleOwner,
    private val data: MutableList<T> = mutableListOf()
) : RecyclerView.Adapter<CSBlockRecyclerAdapter.CSBlockViewHolder>() {
    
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
     * 子类可以重写此方法来支持多种视图类型
     */
    open fun getDataViewType(position: Int): Int = 0
    
    override fun getItemViewType(position: Int): Int {
        return getDataViewType(position)
    }
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CSBlockViewHolder {
        val factory = viewTypeBlockFactories[viewType]
            ?: throw IllegalStateException("No block factory registered for viewType: $viewType")
        
        val blockViewHolder = delegateManager.createViewHolder(parent, viewType, factory)
        return CSBlockViewHolder(blockViewHolder)
    }
    
    override fun onBindViewHolder(holder: CSBlockViewHolder, position: Int) {
        val item = data.getOrNull(position) ?: return
        delegateManager.bindViewHolder(holder.blockViewHolder, item, position)
    }
    
    override fun getItemCount(): Int = data.size
    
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
     * 更新数据
     */
    fun updateData(newData: List<T>) {
        data.clear()
        data.addAll(newData)
        notifyDataSetChanged()
    }
    
    /**
     * 添加数据
     */
    fun addData(item: T) {
        data.add(item)
        notifyItemInserted(data.size - 1)
    }
    
    /**
     * 添加数据列表
     */
    fun addData(items: List<T>) {
        val oldSize = data.size
        data.addAll(items)
        notifyItemRangeInserted(oldSize, items.size)
    }
    
    /**
     * 移除数据
     */
    fun removeData(position: Int) {
        if (position in 0 until data.size) {
            data.removeAt(position)
            notifyItemRemoved(position)
        }
    }
    
    /**
     * 获取数据项
     */
    fun getItem(position: Int): T? = data.getOrNull(position)
    
    /**
     * 获取所有数据
     */
    fun getData(): List<T> = data.toList()
    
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
     */
    class CSBlockViewHolder(
        val blockViewHolder: com.github.moontseng.csblock.manager.BlockViewHolder
    ) : RecyclerView.ViewHolder(blockViewHolder.itemView)
}

/**
 * 简化版的原生RecyclerView适配器
 * 适用于单一视图类型的场景
 * 
 * @param T 数据类型，必须实现UIData接口
 * @param B Block类型，必须实现UIBlock接口
 */
abstract class SimpleCSBlockRecyclerAdapter<T : UIData, B : UIBlock<T>>(
    lifecycleOwner: LifecycleOwner,
    data: MutableList<T> = mutableListOf()
) : CSBlockRecyclerAdapter<T>(lifecycleOwner, data) {
    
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
    
    override fun getDataViewType(position: Int): Int = SINGLE_VIEW_TYPE
}
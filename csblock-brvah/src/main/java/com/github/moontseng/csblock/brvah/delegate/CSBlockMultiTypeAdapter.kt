package com.github.moontseng.csblock.brvah.delegate

import android.view.ViewGroup
import com.chad.library.adapter4.BaseQuickAdapter
import com.chad.library.adapter4.viewholder.QuickViewHolder
import com.github.moontseng.csblock.ui.UIBlock
import com.github.moontseng.csblock.ui.UIData

/**
 * CSBlock多类型委托基类
 * 用于在BRVAH中实现多种不同类型的Block
 * 
 * @param T 数据类型
 * @param B Block类型
 * @author MoonTseng
 * @since 1.0.0
 */
abstract class CSBlockDelegate<T : UIData, B : UIBlock<T>> {
    
    /**
     * 判断是否处理该数据类型
     * 
     * @param data 数据项
     * @param position 位置
     * @return 是否处理
     */
    abstract fun isForViewType(data: UIData, position: Int): Boolean
    
    /**
     * 创建Block实例
     * 
     * @param parent 父容器
     * @return Block实例
     */
    abstract fun createBlock(parent: ViewGroup): B
    
    /**
     * 绑定数据到Block
     * 
     * @param block Block实例
     * @param data 数据项
     * @param position 位置
     */
    open fun bindBlock(block: B, data: T, position: Int) {
        block.bindData(data)
    }
    
    /**
     * 获取视图类型标识
     * 默认使用类名的哈希值
     */
    open fun getViewType(): Int {
        return this::class.java.name.hashCode()
    }
}

/**
 * CSBlock多类型适配器
 * 支持注册多个不同的Block委托来处理不同类型的数据
 * 
 * @param T 基础数据类型
 */
class CSBlockMultiTypeAdapter<T : UIData> : BaseQuickAdapter<T, CSBlockMultiTypeAdapter.MultiTypeViewHolder>() {
    
    private val delegates = mutableListOf<CSBlockDelegate<out T, out UIBlock<out T>>>()
    private val viewTypeMap = mutableMapOf<Int, CSBlockDelegate<out T, out UIBlock<out T>>>()
    
    /**
     * 注册Block委托
     * 
     * @param delegate Block委托
     */
    fun <D : T, B : UIBlock<D>> registerDelegate(delegate: CSBlockDelegate<D, B>) {
        @Suppress("UNCHECKED_CAST")
        val typedDelegate = delegate as CSBlockDelegate<out T, out UIBlock<out T>>
        
        delegates.add(typedDelegate)
        viewTypeMap[delegate.getViewType()] = typedDelegate
    }
    
    override fun getItemViewType(position: Int): Int {
        val item = items.getOrNull(position) ?: return 0
        
        for (delegate in delegates) {
            if (delegate.isForViewType(item, position)) {
                return delegate.getViewType()
            }
        }
        
        throw IllegalStateException("No delegate found for item at position $position: $item")
    }
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MultiTypeViewHolder {
        val delegate = viewTypeMap[viewType]
            ?: throw IllegalStateException("No delegate found for viewType: $viewType")
        
        val block = delegate.createBlock(parent)
        return MultiTypeViewHolder(block)
    }
    
    override fun onBindViewHolder(holder: MultiTypeViewHolder, position: Int, item: T?) {
        item?.let { data ->
            val delegate = viewTypeMap[holder.itemViewType]
            if (delegate != null) {
                @Suppress("UNCHECKED_CAST")
                val typedDelegate = delegate as CSBlockDelegate<T, UIBlock<T>>
                @Suppress("UNCHECKED_CAST")
                val typedBlock = holder.block as UIBlock<T>
                
                typedDelegate.bindBlock(typedBlock, data, position)
            }
        }
    }
    
    /**
     * 多类型ViewHolder
     */
    class MultiTypeViewHolder(
        val block: UIBlock<out UIData>
    ) : QuickViewHolder(block.rootView ?: throw IllegalStateException("Block rootView is null"))
}

/**
 * DSL风格的多类型适配器构建器
 */
class CSBlockMultiTypeAdapterBuilder<T : UIData> {
    
    private val delegates = mutableListOf<CSBlockDelegate<out T, out UIBlock<out T>>>()
    
    /**
     * 注册简单的Block委托
     */
    inline fun <reified D : T, B : UIBlock<D>> delegate(
        noinline isForViewType: (UIData, Int) -> Boolean,
        noinline createBlock: (ViewGroup) -> B
    ) {
        val delegate = object : CSBlockDelegate<D, B>() {
            override fun isForViewType(data: UIData, position: Int): Boolean {
                return data is D && isForViewType(data, position)
            }
            
            override fun createBlock(parent: ViewGroup): B {
                return createBlock(parent)
            }
        }
        
        @Suppress("UNCHECKED_CAST")
        delegates.add(delegate as CSBlockDelegate<out T, out UIBlock<out T>>)
    }
    
    /**
     * 注册委托实例
     */
    fun <D : T, B : UIBlock<D>> registerDelegate(delegate: CSBlockDelegate<D, B>) {
        @Suppress("UNCHECKED_CAST")
        delegates.add(delegate as CSBlockDelegate<out T, out UIBlock<out T>>)
    }
    
    /**
     * 构建适配器
     */
    fun build(): CSBlockMultiTypeAdapter<T> {
        val adapter = CSBlockMultiTypeAdapter<T>()
        delegates.forEach { delegate ->
            adapter.registerDelegate(delegate)
        }
        return adapter
    }
}

/**
 * DSL构建函数
 */
inline fun <T : UIData> csBlockMultiTypeAdapter(
    builder: CSBlockMultiTypeAdapterBuilder<T>.() -> Unit
): CSBlockMultiTypeAdapter<T> {
    return CSBlockMultiTypeAdapterBuilder<T>().apply(builder).build()
}
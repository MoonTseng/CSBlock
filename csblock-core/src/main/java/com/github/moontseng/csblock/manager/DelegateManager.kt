package com.github.moontseng.csblock.manager

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.github.moontseng.csblock.core.Block
import com.github.moontseng.csblock.ui.UIBlock
import com.github.moontseng.csblock.ui.UIData
import kotlinx.coroutines.*
import java.util.concurrent.ConcurrentHashMap

/**
 * Delegate管理器
 * 负责RecyclerView与Block的集成和ViewHolder的管理
 * 
 * @author MoonTseng
 * @since 1.0.0
 */
class DelegateManager {
    
    companion object {
        private const val CACHE_SIZE = 20
    }
    
    private val blockManager = BlockManager()
    private val viewHolderCache = ConcurrentHashMap<String, MutableList<BlockViewHolder>>()
    private val delegateScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    
    /**
     * 创建ViewHolder
     * 
     * @param parent 父容器
     * @param viewType 视图类型
     * @param blockFactory Block创建工厂
     * @return BlockViewHolder
     */
    fun createViewHolder(
        parent: ViewGroup,
        viewType: Int,
        blockFactory: (ViewGroup) -> UIBlock<out UIData>
    ): BlockViewHolder {
        val cacheKey = "type_$viewType"
        
        // 尝试从缓存获取
        val cachedHolders = viewHolderCache[cacheKey]
        if (!cachedHolders.isNullOrEmpty()) {
            return cachedHolders.removeAt(0)
        }
        
        // 创建新的ViewHolder
        val block = blockFactory(parent)
        blockManager.registerBlock(block)
        
        return BlockViewHolder(block)
    }
    
    /**
     * 绑定数据到ViewHolder
     * 
     * @param holder BlockViewHolder
     * @param data UI数据
     * @param position 位置
     */
    fun bindViewHolder(holder: BlockViewHolder, data: UIData, position: Int) {
        delegateScope.launch {
            try {
                holder.bind(data, position)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
    
    /**
     * 回收ViewHolder
     * 
     * @param holder BlockViewHolder
     * @param viewType 视图类型
     */
    fun recycleViewHolder(holder: BlockViewHolder, viewType: Int) {
        val cacheKey = "type_$viewType"
        val cachedHolders = viewHolderCache.getOrPut(cacheKey) { mutableListOf() }
        
        if (cachedHolders.size < CACHE_SIZE) {
            holder.unbind()
            cachedHolders.add(holder)
        } else {
            // 缓存已满，销毁ViewHolder
            destroyViewHolder(holder)
        }
    }
    
    /**
     * 销毁ViewHolder
     * 
     * @param holder BlockViewHolder
     */
    private fun destroyViewHolder(holder: BlockViewHolder) {
        delegateScope.launch {
            holder.block?.let { block ->
                blockManager.unregisterBlock(block.blockId)
            }
        }
    }
    
    /**
     * 处理ViewHolder可见性变化
     * 
     * @param holder BlockViewHolder
     * @param isVisible 是否可见
     */
    fun onViewHolderVisibilityChanged(holder: BlockViewHolder, isVisible: Boolean) {
        holder.setVisibilityAware(isVisible)
    }
    
    /**
     * 获取BlockManager
     * 
     * @return BlockManager实例
     */
    fun getBlockManager(): BlockManager {
        return blockManager
    }
    
    /**
     * 清理缓存
     */
    fun clearCache() {
        delegateScope.launch {
            viewHolderCache.values.forEach { holders ->
                holders.forEach { holder ->
                    destroyViewHolder(holder)
                }
            }
            viewHolderCache.clear()
        }
    }
    
    /**
     * 销毁管理器
     */
    fun destroy() {
        clearCache()
        blockManager.destroy()
        delegateScope.cancel()
    }
}

/**
 * Block ViewHolder
 * 将UIBlock与RecyclerView.ViewHolder结合
 */
class BlockViewHolder(
    val block: UIBlock<out UIData>?
) : RecyclerView.ViewHolder(block?.rootView ?: View(block?.rootView?.context)) {
    
    private var currentData: UIData? = null
    private var currentPosition: Int = -1
    
    /**
     * 绑定数据
     * 
     * @param data UI数据
     * @param position 位置
     */
    @Suppress("UNCHECKED_CAST")
    fun bind(data: UIData, position: Int) {
        currentData = data
        currentPosition = position
        
        (block as? UIBlock<UIData>)?.bindData(data)
    }
    
    /**
     * 解绑数据
     */
    fun unbind() {
        currentData = null
        currentPosition = -1
    }
    
    /**
     * 设置可见性感知
     * 
     * @param isVisible 是否可见
     */
    fun setVisibilityAware(isVisible: Boolean) {
        block?.setVisibilityAware(isVisible)
    }
    
    /**
     * 获取当前数据
     * 
     * @return 当前绑定的数据
     */
    fun getCurrentData(): UIData? {
        return currentData
    }
    
    /**
     * 获取当前位置
     * 
     * @return 当前位置
     */
    fun getCurrentPosition(): Int {
        return currentPosition
    }
}
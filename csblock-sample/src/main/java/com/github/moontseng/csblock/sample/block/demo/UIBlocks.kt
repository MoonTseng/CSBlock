package com.github.moontseng.csblock.sample.block.demo

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.widget.addTextChangedListener
import com.github.moontseng.csblock.base.BaseUIBlock
import com.github.moontseng.csblock.business.BlockService
import com.github.moontseng.csblock.sample.data.SimpleUIData
import com.github.moontseng.csblock.sample.databinding.BlockSearchBinding
import com.github.moontseng.csblock.sample.service.IAnalyticsService
import com.github.moontseng.csblock.ui.DefaultUIEvent
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * 搜索Block - 演示UI Block服务接口模式
 */
class SearchUIBlock : BaseUIBlock<SimpleUIData, BlockSearchBinding>() {
    
    override fun createViewBinding(): BlockSearchBinding {
        return BlockSearchBinding.inflate(LayoutInflater.from(rootView?.context))
    }
    
    override suspend fun onBindData(data: SimpleUIData) {
        // 这里可以根据数据更新UI状态
    }
    
    override suspend fun onBlockCreated() {
        super.onBlockCreated()
        setupSearchInput()
    }
    
    private fun setupSearchInput() {
        binding.etSearch.addTextChangedListener { text ->
            val query = text.toString().trim()
            if (query.isNotEmpty()) {
                // 使用服务接口记录搜索行为
                runSafely {
                    if (hasBlockService(IAnalyticsService::class)) {
                        getBlockService(IAnalyticsService::class)
                            .trackUserAction("search", query)
                    }
                }
                
                // 发送搜索事件
                sendUIEvent(DefaultUIEvent("search_query", query))
            }
        }
        
        binding.btnClear.setOnClickListener {
            binding.etSearch.setText("")
            sendUIEvent(DefaultUIEvent("search_clear", ""))
        }
    }
    
    /**
     * 设置搜索提示
     */
    fun setSearchHint(hint: String) {
        runOnUIThread {
            binding.etSearch.hint = hint
        }
    }
    
    /**
     * 清空搜索
     */
    fun clearSearch() {
        runOnUIThread {
            binding.etSearch.setText("")
        }
    }
}

/**
 * 头部Block - 演示简单的UI Block
 */
class HeaderUIBlock : BaseUIBlock<SimpleUIData, com.github.moontseng.csblock.sample.databinding.BlockHeaderBinding>() {
    
    override fun createViewBinding() = com.github.moontseng.csblock.sample.databinding.BlockHeaderBinding.inflate(
        LayoutInflater.from(rootView?.context)
    )
    
    override suspend fun onBindData(data: SimpleUIData) {
        binding.tvTitle.text = data.content
    }
    
    override suspend fun onBlockCreated() {
        super.onBlockCreated()
        binding.tvTitle.text = "CSBlock Demo"
        binding.btnMenu.setOnClickListener {
            // 处理菜单点击
            sendUIEvent(DefaultUIEvent("menu_click", ""))
        }
    }
}

/**
 * 内容Block - 演示列表展示和交互
 */
class ContentUIBlock : BaseUIBlock<SimpleUIData, com.github.moontseng.csblock.sample.databinding.BlockContentBinding>() {
    
    override fun createViewBinding() = com.github.moontseng.csblock.sample.databinding.BlockContentBinding.inflate(
        LayoutInflater.from(rootView?.context)
    )
    
    override suspend fun onBindData(data: SimpleUIData) {
        // 根据数据更新内容
    }
    
    override suspend fun onBlockCreated() {
        super.onBlockCreated()
        setupRecyclerView()
    }
    
    private fun setupRecyclerView() {
        // 这里可以设置RecyclerView
        // 在列表demo中会有完整实现
        binding.tvContent.text = "内容区域 - 这里可以是列表、网格等"
        
        binding.root.setOnClickListener {
            sendUIEvent(DefaultUIEvent("content_click", ""))
        }
    }
}

/**
 * 底部Block - 演示状态展示
 */
class FooterUIBlock : BaseUIBlock<SimpleUIData, com.github.moontseng.csblock.sample.databinding.BlockFooterBinding>() {
    
    override fun createViewBinding() = com.github.moontseng.csblock.sample.databinding.BlockFooterBinding.inflate(
        LayoutInflater.from(rootView?.context)
    )
    
    override suspend fun onBindData(data: SimpleUIData) {
        binding.tvStatus.text = data.content
    }
    
    override suspend fun onBlockCreated() {
        super.onBlockCreated()
        binding.tvStatus.text = "就绪"
    }
    
    /**
     * 更新状态
     */
    fun updateStatus(status: String) {
        runOnUIThread {
            binding.tvStatus.text = status
        }
    }
}
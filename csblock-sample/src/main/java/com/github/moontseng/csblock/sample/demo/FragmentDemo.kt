package com.github.moontseng.csblock.sample.demo

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.github.moontseng.csblock.sample.block.demo.*
import com.github.moontseng.csblock.sample.databinding.FragmentDocumentDemoBinding
import com.github.moontseng.csblock.sample.service.*
import com.github.moontseng.csblock.service.BlockServiceRegistry
import kotlinx.coroutines.launch

/**
 * Fragment场景Demo - 展示CSBlock框架在Fragment中的使用
 * 
 * 特点：
 * - Fragment生命周期管理
 * - 延迟初始化
 * - 资源清理
 * - Block复用
 * 
 * @author MoonTseng
 * @since 1.0.0
 */
class FragmentDemo : Fragment() {
    
    private var _binding: FragmentDocumentDemoBinding? = null
    private val binding get() = _binding!!
    
    // Block实例
    private val documentListBlock = DocumentListUIBlock()
    private val filterBlock = FilterUIBlock()
    private val statusBlock = StatusUIBlock()
    
    // 业务Block
    private val documentBusinessBlock = DocumentBusinessBlock()
    
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDocumentDemoBinding.inflate(inflater, container, false)
        return binding.root
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        setupServices()
        setupBlocks()
        setupBlockCommunication()
        loadData()
    }
    
    private fun setupServices() {
        // 注册Fragment级别的服务（如果需要的话）
        // 这里使用全局服务
        ensureServicesRegistered()
    }
    
    private fun ensureServicesRegistered() {
        if (!BlockServiceRegistry.hasService(IDocumentService::class)) {
            BlockServiceRegistry.registerService(
                IDocumentService::class,
                DocumentServiceImpl()
            )
        }
        
        if (!BlockServiceRegistry.hasService(IAnalyticsService::class)) {
            BlockServiceRegistry.registerService(
                IAnalyticsService::class,
                AnalyticsServiceImpl()
            )
        }
    }
    
    private fun setupBlocks() {
        viewLifecycleOwner.lifecycleScope.launch {
            // 初始化Block
            documentListBlock.onCreate()
            filterBlock.onCreate()
            statusBlock.onCreate()
            documentBusinessBlock.onCreate()
            
            // 绑定到容器
            documentListBlock.attachTo(binding.documentListContainer)
            filterBlock.attachTo(binding.filterContainer)
            statusBlock.attachTo(binding.statusContainer)
        }
    }
    
    private fun setupBlockCommunication() {
        // 监听过滤Block的事件
        viewLifecycleOwner.lifecycleScope.launch {
            filterBlock.uiEvents.collect { event ->
                when (event.eventType) {
                    "filter_changed" -> {
                        val filterType = event.data as String
                        documentBusinessBlock.applyFilter(filterType)
                        statusBlock.updateStatus("正在过滤...")
                    }
                    "sort_changed" -> {
                        val sortType = event.data as String
                        documentBusinessBlock.applySorting(sortType)
                        statusBlock.updateStatus("正在排序...")
                    }
                }
            }
        }
        
        // 监听文档列表Block的事件
        viewLifecycleOwner.lifecycleScope.launch {
            documentListBlock.uiEvents.collect { event ->
                when (event.eventType) {
                    "item_selected" -> {
                        val documentId = event.data as String
                        documentBusinessBlock.selectDocument(documentId)
                    }
                    "refresh_requested" -> {
                        loadData()
                    }
                }
            }
        }
    }
    
    private fun loadData() {
        viewLifecycleOwner.lifecycleScope.launch {
            statusBlock.updateStatus("加载中...")
            documentBusinessBlock.loadDocuments()
            statusBlock.updateStatus("加载完成")
        }
    }
    
    override fun onDestroyView() {
        super.onDestroyView()
        
        // 清理Block
        viewLifecycleOwner.lifecycleScope.launch {
            documentListBlock.onDestroy()
            filterBlock.onDestroy()
            statusBlock.onDestroy()
            documentBusinessBlock.onDestroy()
        }
        
        _binding = null
    }
}
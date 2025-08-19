package com.github.moontseng.csblock.sample.demo

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.github.moontseng.csblock.sample.R
import com.github.moontseng.csblock.sample.block.demo.*
import com.github.moontseng.csblock.sample.databinding.ActivityMainDemoBinding
import com.github.moontseng.csblock.sample.service.*
import com.github.moontseng.csblock.service.BlockServiceRegistry
import kotlinx.coroutines.launch

/**
 * Activity场景Demo - 展示CSBlock框架在Activity中的使用
 * 
 * 特点：
 * - 采用服务接口模式
 * - 组件化拆分
 * - Block间通信
 * - 生命周期管理
 * 
 * @author MoonTseng
 * @since 1.0.0
 */
class ActivityDemo : AppCompatActivity() {
    
    private lateinit var binding: ActivityMainDemoBinding
    
    // 使用新的Block架构
    private val headerBlock = HeaderUIBlock()
    private val searchBlock = SearchUIBlock()
    private val contentBlock = ContentUIBlock()
    private val footerBlock = FooterUIBlock()
    
    // 业务Block
    private val documentBusinessBlock = DocumentBusinessBlock()
    private val analyticsBusinessBlock = AnalyticsBusinessBlock()
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainDemoBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        setupServices()
        setupBlocks()
        setupBlockCommunication()
        loadInitialData()
    }
    
    /**
     * 设置服务
     */
    private fun setupServices() {
        // 注册服务实现
        BlockServiceRegistry.registerService(
            IDocumentService::class,
            DocumentServiceImpl()
        )
        
        BlockServiceRegistry.registerService(
            IImageService::class,
            ImageServiceImpl()
        )
        
        BlockServiceRegistry.registerService(
            IAnalyticsService::class,
            AnalyticsServiceImpl()
        )
    }
    
    /**
     * 设置Block
     */
    private fun setupBlocks() {
        lifecycleScope.launch {
            // 初始化UI Block
            headerBlock.onCreate()
            searchBlock.onCreate()
            contentBlock.onCreate()
            footerBlock.onCreate()
            
            // 初始化业务Block
            documentBusinessBlock.onCreate()
            analyticsBusinessBlock.onCreate()
            
            // 绑定到视图
            headerBlock.attachTo(binding.headerContainer)
            searchBlock.attachTo(binding.searchContainer)
            contentBlock.attachTo(binding.contentContainer)
            footerBlock.attachTo(binding.footerContainer)
        }
    }
    
    /**
     * 设置Block间通信
     */
    private fun setupBlockCommunication() {
        lifecycleScope.launch {
            // 搜索Block -> 业务Block
            searchBlock.uiEvents.collect { event ->
                when (event.eventType) {
                    "search_query" -> {
                        val query = event.data as String
                        documentBusinessBlock.searchDocuments(query)
                    }
                }
            }
        }
        
        lifecycleScope.launch {
            // 内容Block -> 业务Block
            contentBlock.uiEvents.collect { event ->
                when (event.eventType) {
                    "item_click" -> {
                        val documentId = event.data as String
                        documentBusinessBlock.openDocument(documentId)
                    }
                    "item_delete" -> {
                        val documentId = event.data as String
                        documentBusinessBlock.deleteDocument(documentId)
                    }
                }
            }
        }
    }
    
    /**
     * 加载初始数据
     */
    private fun loadInitialData() {
        lifecycleScope.launch {
            documentBusinessBlock.loadDocuments()
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        lifecycleScope.launch {
            // 清理Block
            headerBlock.onDestroy()
            searchBlock.onDestroy()
            contentBlock.onDestroy()
            footerBlock.onDestroy()
            documentBusinessBlock.onDestroy()
            analyticsBusinessBlock.onDestroy()
        }
    }
}
package com.github.moontseng.csblock.sample.block.demo

import com.github.moontseng.csblock.base.BaseBusinessBlock
import com.github.moontseng.csblock.business.BlockService
import com.github.moontseng.csblock.sample.service.IAnalyticsService
import com.github.moontseng.csblock.sample.service.IDocumentService
import kotlin.reflect.KClass

/**
 * 文档业务Block - 演示Business Block服务接口模式
 * 
 * 特点：
 * - 轻量化，专注业务逻辑
 * - 通过服务接口调用外部能力
 * - 处理Block间通信
 */
class DocumentBusinessBlock : BaseBusinessBlock() {
    
    override suspend fun onBlockCreated() {
        super.onBlockCreated()
        // 初始化业务逻辑
    }
    
    /**
     * 加载文档列表
     */
    suspend fun loadDocuments() {
        runSafely(
            onError = { e -> 
                println("加载文档失败: ${e.message}")
            }
        ) {
            // 使用服务接口加载数据
            val documents = getBlockService(IDocumentService::class).loadDocuments()
            
            // 记录分析事件
            getBlockService(IAnalyticsService::class)
                .trackEvent("documents_loaded", mapOf("count" to documents.size))
            
            // 通知UI更新（通过消息或事件）
            // sendEvent(...)
        }
    }
    
    /**
     * 搜索文档
     */
    suspend fun searchDocuments(query: String) {
        runSafely {
            val results = getBlockService(IDocumentService::class).searchDocuments(query)
            
            getBlockService(IAnalyticsService::class)
                .trackEvent("documents_searched", mapOf(
                    "query" to query,
                    "results_count" to results.size
                ))
            
            // 通知UI更新搜索结果
        }
    }
    
    /**
     * 打开文档
     */
    suspend fun openDocument(documentId: String) {
        runSafely {
            val document = getBlockService(IDocumentService::class).getDocumentDetail(documentId)
            
            if (document != null) {
                getBlockService(IAnalyticsService::class)
                    .trackUserAction("document_open", documentId)
                
                // 处理文档打开逻辑
            }
        }
    }
    
    /**
     * 删除文档
     */
    suspend fun deleteDocument(documentId: String) {
        runSafely {
            val success = getBlockService(IDocumentService::class).deleteDocument(documentId)
            
            if (success) {
                getBlockService(IAnalyticsService::class)
                    .trackUserAction("document_delete", documentId)
                
                // 刷新文档列表
                loadDocuments()
            }
        }
    }
    
    /**
     * 应用过滤器
     */
    suspend fun applyFilter(filterType: String) {
        runSafely {
            getBlockService(IAnalyticsService::class)
                .trackEvent("filter_applied", mapOf("filter_type" to filterType))
            
            // 根据过滤类型获取数据
            val documents = when (filterType) {
                "locked" -> getBlockService(IDocumentService::class).loadDocuments()
                    .filter { it.isLocked }
                "unlocked" -> getBlockService(IDocumentService::class).loadDocuments()
                    .filter { !it.isLocked }
                else -> getBlockService(IDocumentService::class).loadDocuments()
            }
            
            // 通知UI更新
            // 这里可以通过消息或事件通知UI Block
        }
    }
    
    /**
     * 应用排序
     */
    suspend fun applySorting(sortType: String) {
        runSafely {
            getBlockService(IAnalyticsService::class)
                .trackEvent("sort_applied", mapOf("sort_type" to sortType))
            
            // 获取数据并排序
            val documents = getBlockService(IDocumentService::class).loadDocuments()
            val sortedDocuments = when (sortType) {
                "title" -> documents.sortedBy { it.title }
                "date" -> documents.sortedByDescending { it.createTime }
                "size" -> documents.sortedByDescending { it.size }
                else -> documents
            }
            
            // 通知UI更新
        }
    }
    
    /**
     * 选择文档
     */
    suspend fun selectDocument(documentId: String) {
        runSafely {
            getBlockService(IAnalyticsService::class)
                .trackUserAction("document_select", documentId)
            
            // 处理文档选择逻辑
        }
    }
}

/**
 * 分析业务Block - 专门处理统计分析
 */
class AnalyticsBusinessBlock : BaseBusinessBlock() {
    
    override suspend fun onBlockCreated() {
        super.onBlockCreated()
        // 记录应用启动
        trackAppLaunch()
    }
    
    private suspend fun trackAppLaunch() {
        runSafely {
            getBlockService(IAnalyticsService::class)
                .trackEvent("app_launch", mapOf(
                    "timestamp" to System.currentTimeMillis(),
                    "version" to "1.0.0"
                ))
        }
    }
}
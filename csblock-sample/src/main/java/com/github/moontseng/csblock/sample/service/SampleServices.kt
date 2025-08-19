package com.github.moontseng.csblock.sample.service

import com.github.moontseng.csblock.business.BlockService
import com.github.moontseng.csblock.sample.data.DocumentData
import kotlinx.coroutines.flow.Flow

/**
 * 文档数据服务接口
 * 演示服务接口模式的使用
 */
interface IDocumentService : BlockService {
    override val serviceType: String get() = "DocumentService"
    
    /**
     * 加载文档列表
     */
    suspend fun loadDocuments(): List<DocumentData>
    
    /**
     * 搜索文档
     */
    suspend fun searchDocuments(query: String): List<DocumentData>
    
    /**
     * 获取文档详情
     */
    suspend fun getDocumentDetail(id: String): DocumentData?
    
    /**
     * 删除文档
     */
    suspend fun deleteDocument(id: String): Boolean
    
    /**
     * 观察文档变化
     */
    fun observeDocuments(): Flow<List<DocumentData>>
}

/**
 * 图片加载服务接口
 */
interface IImageService : BlockService {
    override val serviceType: String get() = "ImageService"
    
    /**
     * 加载图片
     */
    suspend fun loadImage(url: String, target: android.widget.ImageView)
    
    /**
     * 预加载图片
     */
    suspend fun preloadImage(url: String)
    
    /**
     * 清理缓存
     */
    suspend fun clearCache()
}

/**
 * 分析统计服务接口
 */
interface IAnalyticsService : BlockService {
    override val serviceType: String get() = "AnalyticsService"
    
    /**
     * 跟踪事件
     */
    suspend fun trackEvent(eventName: String, params: Map<String, Any> = emptyMap())
    
    /**
     * 跟踪页面访问
     */
    suspend fun trackPageView(pageName: String)
    
    /**
     * 跟踪用户行为
     */
    suspend fun trackUserAction(action: String, itemId: String)
}
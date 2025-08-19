package com.github.moontseng.csblock.sample.service

import android.widget.ImageView
import com.github.moontseng.csblock.sample.data.DocumentData
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * 文档服务实现
 */
class DocumentServiceImpl : IDocumentService {
    
    // 模拟数据
    private val mockDocuments = mutableListOf(
        DocumentData(
            id = "1",
            title = "Android开发指南",
            description = "全面的Android开发教程",
            thumbnailUrl = "https://example.com/android.jpg",
            pageCount = 120,
            size = 1024 * 1024 * 5L, // 5MB
            createTime = System.currentTimeMillis() - 86400000, // 1天前
            isLocked = false,
            isSelected = false
        ),
        DocumentData(
            id = "2", 
            title = "Kotlin协程详解",
            description = "深入理解Kotlin协程的使用",
            thumbnailUrl = "https://example.com/kotlin.jpg",
            pageCount = 80,
            size = 1024 * 1024 * 3L, // 3MB
            createTime = System.currentTimeMillis() - 172800000, // 2天前
            isLocked = true,
            isSelected = false
        ),
        DocumentData(
            id = "3",
            title = "架构设计模式",
            description = "移动应用架构设计最佳实践",
            thumbnailUrl = "https://example.com/architecture.jpg",
            pageCount = 200,
            size = 1024 * 1024 * 8L, // 8MB
            createTime = System.currentTimeMillis() - 259200000, // 3天前
            isLocked = false,
            isSelected = false
        )
    )
    
    override suspend fun loadDocuments(): List<DocumentData> {
        // 模拟网络延迟
        delay(500)
        return mockDocuments.toList()
    }
    
    override suspend fun searchDocuments(query: String): List<DocumentData> {
        delay(300)
        return mockDocuments.filter { 
            it.title.contains(query, ignoreCase = true) ||
            it.description.contains(query, ignoreCase = true)
        }
    }
    
    override suspend fun getDocumentDetail(id: String): DocumentData? {
        delay(200)
        return mockDocuments.find { it.id == id }
    }
    
    override suspend fun deleteDocument(id: String): Boolean {
        delay(100)
        val removed = mockDocuments.removeIf { it.id == id }
        return removed
    }
    
    override fun observeDocuments(): Flow<List<DocumentData>> = flow {
        while (true) {
            emit(mockDocuments.toList())
            delay(5000) // 每5秒发送一次更新
        }
    }
}

/**
 * 图片服务实现
 */
class ImageServiceImpl : IImageService {
    
    override suspend fun loadImage(url: String, target: ImageView) {
        // 模拟图片加载
        delay(100)
        // 在实际应用中，这里会使用Glide等库加载图片
        target.setImageResource(android.R.drawable.ic_menu_gallery)
    }
    
    override suspend fun preloadImage(url: String) {
        delay(50)
        // 预加载逻辑
    }
    
    override suspend fun clearCache() {
        delay(100)
        // 清理缓存逻辑
    }
}

/**
 * 分析服务实现
 */
class AnalyticsServiceImpl : IAnalyticsService {
    
    override suspend fun trackEvent(eventName: String, params: Map<String, Any>) {
        // 模拟上报延迟
        delay(50)
        println("Analytics: Event[$eventName] Params$params")
    }
    
    override suspend fun trackPageView(pageName: String) {
        delay(30)
        println("Analytics: PageView[$pageName]")
    }
    
    override suspend fun trackUserAction(action: String, itemId: String) {
        delay(30)
        println("Analytics: UserAction[$action] Item[$itemId]")
    }
}
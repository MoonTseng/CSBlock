package com.github.moontseng.csblock.sample.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.moontseng.csblock.sample.data.DocumentData
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 示例ViewModel
 * 演示数据获取和状态管理
 * 
 * @author MoonTseng
 * @since 1.0.0
 */
class SampleViewModel : ViewModel() {
    
    private val _documents = MutableLiveData<List<DocumentData>>()
    val documents: LiveData<List<DocumentData>> = _documents
    
    private val _loading = MutableLiveData<Boolean>()
    val loading: LiveData<Boolean> = _loading
    
    /**
     * 加载文档数据
     */
    suspend fun loadDocuments() {
        _loading.value = true
        
        viewModelScope.launch {
            try {
                // 模拟网络加载延迟
                delay(1000)
                
                // 生成示例数据
                val sampleDocuments = generateSampleDocuments()
                _documents.value = sampleDocuments
                
            } catch (e: Exception) {
                e.printStackTrace()
                _documents.value = emptyList()
            } finally {
                _loading.value = false
            }
        }
    }
    
    /**
     * 生成示例文档数据
     */
    private fun generateSampleDocuments(): List<DocumentData> {
        return listOf(
            DocumentData(
                id = "doc_1",
                title = "产品需求文档.pdf",
                description = "包含产品功能需求和技术规格说明",
                thumbnailUrl = "https://example.com/thumb1.jpg",
                pageCount = 15,
                size = 2_140_000L, // 2.1 MB
                createTime = System.currentTimeMillis() - 86400000, // 1天前
                isLocked = false
            ),
            DocumentData(
                id = "doc_2",
                title = "会议纪要_2024年第一季度.pdf",
                description = "季度总结和下季度计划讨论纪要",
                thumbnailUrl = "https://example.com/thumb2.jpg",
                pageCount = 8,
                size = 1_580_000L, // 1.58 MB
                createTime = System.currentTimeMillis() - 172800000, // 2天前
                isLocked = true
            ),
            DocumentData(
                id = "doc_3",
                title = "技术架构设计方案.pdf",
                description = "系统整体架构和技术选型说明",
                thumbnailUrl = "https://example.com/thumb3.jpg",
                pageCount = 25,
                size = 4_200_000L, // 4.2 MB
                createTime = System.currentTimeMillis() - 259200000, // 3天前
                isLocked = false
            ),
            DocumentData(
                id = "doc_4",
                title = "用户手册.pdf",
                description = "软件使用说明和常见问题解答",
                thumbnailUrl = "https://example.com/thumb4.jpg",
                pageCount = 32,
                size = 3_850_000L, // 3.85 MB
                createTime = System.currentTimeMillis() - 345600000, // 4天前
                isLocked = false
            ),
            DocumentData(
                id = "doc_5",
                title = "财务报表_Q1.pdf",
                description = "第一季度财务数据统计和分析报告",
                thumbnailUrl = "https://example.com/thumb5.jpg",
                pageCount = 12,
                size = 1_920_000L, // 1.92 MB
                createTime = System.currentTimeMillis() - 432000000, // 5天前
                isLocked = true
            ),
            DocumentData(
                id = "doc_6",
                title = "项目进度报告.pdf",
                description = "当前项目各模块开发进度和风险评估",
                thumbnailUrl = "https://example.com/thumb6.jpg",
                pageCount = 18,
                size = 2_670_000L, // 2.67 MB
                createTime = System.currentTimeMillis() - 518400000, // 6天前
                isLocked = false
            ),
            DocumentData(
                id = "doc_7",
                title = "API接口文档.pdf",
                description = "系统对外接口说明和调用示例",
                thumbnailUrl = "https://example.com/thumb7.jpg",
                pageCount = 45,
                size = 5_120_000L, // 5.12 MB
                createTime = System.currentTimeMillis() - 604800000, // 7天前
                isLocked = false
            ),
            DocumentData(
                id = "doc_8",
                title = "测试用例文档.pdf",
                description = "功能测试和性能测试用例详细说明",
                thumbnailUrl = "https://example.com/thumb8.jpg",
                pageCount = 28,
                size = 3_340_000L, // 3.34 MB
                createTime = System.currentTimeMillis() - 691200000, // 8天前
                isLocked = false
            )
        )
    }
}
package com.github.moontseng.csblock.manager

import android.view.ViewGroup
import com.github.moontseng.csblock.core.Block
import com.github.moontseng.csblock.business.BusinessBlock
import com.github.moontseng.csblock.business.BusinessData
import com.github.moontseng.csblock.ui.UIBlock
import com.github.moontseng.csblock.ui.UIData
import java.util.concurrent.ConcurrentHashMap

/**
 * 全局Block注册中心 - 支持大规模Block管理
 * 
 * @author MoonTseng
 * @since 1.0.0
 */
object GlobalBlockRegistry {
    
    private val uiBlockFactories = ConcurrentHashMap<String, UIBlockFactory<*>>()
    private val businessBlockFactories = ConcurrentHashMap<String, BusinessBlockFactory<*, *>>()
    private val blockMetadata = ConcurrentHashMap<String, BlockMetadata>()
    
    /**
     * 注册UIBlock工厂
     */
    fun <T : UIData> registerUIBlockFactory(
        name: String, 
        factory: (ViewGroup) -> UIBlock<T>,
        metadata: BlockMetadata = BlockMetadata(name)
    ) {
        uiBlockFactories[name] = UIBlockFactory(factory)
        blockMetadata[name] = metadata
    }
    
    /**
     * 注册BusinessBlock工厂
     */
    fun <T : BusinessData, R : UIData> registerBusinessBlockFactory(
        name: String, 
        factory: () -> BusinessBlock<T, R>,
        metadata: BlockMetadata = BlockMetadata(name)
    ) {
        businessBlockFactories[name] = BusinessBlockFactory(factory)
        blockMetadata[name] = metadata
    }
    
    /**
     * 创建UIBlock实例
     */
    @Suppress("UNCHECKED_CAST")
    fun <T : UIData> createUIBlock(name: String, parent: ViewGroup): UIBlock<T>? {
        return uiBlockFactories[name]?.create(parent) as? UIBlock<T>
    }
    
    /**
     * 创建BusinessBlock实例
     */
    @Suppress("UNCHECKED_CAST")
    fun <T : BusinessData, R : UIData> createBusinessBlock(name: String): BusinessBlock<T, R>? {
        return businessBlockFactories[name]?.create() as? BusinessBlock<T, R>
    }
    
    /**
     * 获取所有注册的UIBlock
     */
    fun getRegisteredUIBlocks(): List<String> {
        return uiBlockFactories.keys.toList()
    }
    
    /**
     * 获取所有注册的BusinessBlock
     */
    fun getRegisteredBusinessBlocks(): List<String> {
        return businessBlockFactories.keys.toList()
    }
    
    /**
     * 获取Block元数据
     */
    fun getBlockMetadata(name: String): BlockMetadata? {
        return blockMetadata[name]
    }
    
    /**
     * 搜索Block
     */
    fun searchBlocks(keyword: String): List<BlockSearchResult> {
        val results = mutableListOf<BlockSearchResult>()
        
        blockMetadata.forEach { (name, metadata) ->
            if (name.contains(keyword, ignoreCase = true) ||
                metadata.description.contains(keyword, ignoreCase = true) ||
                metadata.tags.any { it.contains(keyword, ignoreCase = true) }) {
                
                val type = when {
                    uiBlockFactories.containsKey(name) -> BlockType.UI
                    businessBlockFactories.containsKey(name) -> BlockType.BUSINESS
                    else -> BlockType.UNKNOWN
                }
                
                results.add(BlockSearchResult(name, type, metadata))
            }
        }
        
        return results
    }
    
    /**
     * 获取Block依赖关系
     */
    fun getBlockDependencies(blockName: String): List<String> {
        return blockMetadata[blockName]?.dependencies ?: emptyList()
    }
    
    /**
     * 验证Block依赖
     */
    fun validateDependencies(blockName: String): DependencyValidationResult {
        val metadata = blockMetadata[blockName] 
            ?: return DependencyValidationResult(false, "Block not found")
        
        val missingDependencies = metadata.dependencies.filter { dependency ->
            !blockMetadata.containsKey(dependency)
        }
        
        return if (missingDependencies.isEmpty()) {
            DependencyValidationResult(true, "All dependencies satisfied")
        } else {
            DependencyValidationResult(false, "Missing dependencies: ${missingDependencies.joinToString()}")
        }
    }
    
    /**
     * 清理注册中心
     */
    fun clear() {
        uiBlockFactories.clear()
        businessBlockFactories.clear()
        blockMetadata.clear()
    }
}

/**
 * UIBlock工厂类
 */
class UIBlockFactory<T : UIData>(
    private val factory: (ViewGroup) -> UIBlock<T>
) {
    fun create(parent: ViewGroup): UIBlock<T> = factory(parent)
}

/**
 * BusinessBlock工厂类
 */
class BusinessBlockFactory<T : BusinessData, R : UIData>(
    private val factory: () -> BusinessBlock<T, R>
) {
    fun create(): BusinessBlock<T, R> = factory()
}

/**
 * Block元数据
 */
data class BlockMetadata(
    val name: String,
    val description: String = "",
    val version: String = "1.0.0",
    val author: String = "",
    val tags: List<String> = emptyList(),
    val dependencies: List<String> = emptyList(),
    val category: String = "general"
)

/**
 * Block类型枚举
 */
enum class BlockType {
    UI,
    BUSINESS,
    UNKNOWN
}

/**
 * Block搜索结果
 */
data class BlockSearchResult(
    val name: String,
    val type: BlockType,
    val metadata: BlockMetadata
)

/**
 * 依赖验证结果
 */
data class DependencyValidationResult(
    val isValid: Boolean,
    val message: String
)

/**
 * Block配置构建器
 */
class BlockConfigBuilder {
    
    private val uiBlocks = mutableListOf<String>()
    private val businessBlocks = mutableListOf<String>()
    private val connections = mutableListOf<BlockConnectionConfig>()
    
    /**
     * 添加UIBlock
     */
    fun addUIBlock(name: String, containerId: String? = null): BlockConfigBuilder {
        uiBlocks.add(name)
        return this
    }
    
    /**
     * 添加BusinessBlock
     */
    fun addBusinessBlock(name: String): BlockConfigBuilder {
        businessBlocks.add(name)
        return this
    }
    
    /**
     * 连接Block
     */
    fun connect(sourceBlock: String, targetBlock: String, connectionType: String = "default"): BlockConfigBuilder {
        connections.add(BlockConnectionConfig(sourceBlock, targetBlock, connectionType))
        return this
    }
    
    /**
     * 构建配置
     */
    fun build(): BlockConfig {
        return BlockConfig(uiBlocks, businessBlocks, connections)
    }
}

/**
 * Block配置
 */
data class BlockConfig(
    val uiBlocks: List<String>,
    val businessBlocks: List<String>,
    val connections: List<BlockConnectionConfig>
)

/**
 * Block连接配置
 */
data class BlockConnectionConfig(
    val sourceBlock: String,
    val targetBlock: String,
    val connectionType: String
)

/**
 * Block配置解析器
 */
class BlockConfigParser {
    
    /**
     * 从JSON解析Block配置
     */
    fun parseFromJson(json: String): BlockConfig {
        // TODO: 实现JSON解析逻辑
        return BlockConfig(emptyList(), emptyList(), emptyList())
    }
    
    /**
     * 从XML解析Block配置
     */
    fun parseFromXml(xml: String): BlockConfig {
        // TODO: 实现XML解析逻辑
        return BlockConfig(emptyList(), emptyList(), emptyList())
    }
    
    /**
     * 从DSL解析Block配置
     */
    fun parseFromDsl(dsl: BlockConfigBuilder.() -> Unit): BlockConfig {
        return BlockConfigBuilder().apply(dsl).build()
    }
}

/**
 * 应用级Block注册帮助类
 */
class AppBlockRegistrar {
    
    /**
     * 注册常用的UIBlock
     */
    fun registerCommonUIBlocks() {
        GlobalBlockRegistry.apply {
            registerUIBlockFactory(
                "thumbnail", 
                { parent -> createThumbnailBlock(parent) },
                BlockMetadata(
                    name = "thumbnail",
                    description = "通用缩略图显示Block",
                    tags = listOf("ui", "image", "thumbnail"),
                    category = "media"
                )
            )
            
            registerUIBlockFactory(
                "metadata", 
                { parent -> createMetadataBlock(parent) },
                BlockMetadata(
                    name = "metadata",
                    description = "通用元数据显示Block",
                    tags = listOf("ui", "text", "metadata"),
                    category = "info"
                )
            )
            
            registerUIBlockFactory(
                "status", 
                { parent -> createStatusBlock(parent) },
                BlockMetadata(
                    name = "status",
                    description = "通用状态显示Block",
                    tags = listOf("ui", "status", "indicator"),
                    category = "status"
                )
            )
            
            registerUIBlockFactory(
                "actions", 
                { parent -> createActionBlock(parent) },
                BlockMetadata(
                    name = "actions",
                    description = "通用操作按钮Block",
                    tags = listOf("ui", "button", "action"),
                    category = "interaction"
                )
            )
        }
    }
    
    /**
     * 注册常用的BusinessBlock
     */
    fun registerCommonBusinessBlocks() {
        GlobalBlockRegistry.apply {
            registerBusinessBlockFactory(
                "document", 
                { createDocumentBusinessBlock() },
                BlockMetadata(
                    name = "document",
                    description = "通用文档业务逻辑Block",
                    tags = listOf("business", "document", "data"),
                    category = "document"
                )
            )
            
            registerBusinessBlockFactory(
                "search", 
                { createSearchBusinessBlock() },
                BlockMetadata(
                    name = "search",
                    description = "通用搜索业务逻辑Block",
                    tags = listOf("business", "search", "query"),
                    category = "search"
                )
            )
        }
    }
    
    // 工厂方法（需要具体实现）
    private fun createThumbnailBlock(parent: ViewGroup): UIBlock<*> {
        // TODO: 实现具体的Block创建逻辑
        throw NotImplementedError("需要具体实现")
    }
    
    private fun createMetadataBlock(parent: ViewGroup): UIBlock<*> {
        throw NotImplementedError("需要具体实现")
    }
    
    private fun createStatusBlock(parent: ViewGroup): UIBlock<*> {
        throw NotImplementedError("需要具体实现")
    }
    
    private fun createActionBlock(parent: ViewGroup): UIBlock<*> {
        throw NotImplementedError("需要具体实现")
    }
    
    private fun createDocumentBusinessBlock(): BusinessBlock<*, *> {
        throw NotImplementedError("需要具体实现")
    }
    
    private fun createSearchBusinessBlock(): BusinessBlock<*, *> {
        throw NotImplementedError("需要具体实现")
    }
}
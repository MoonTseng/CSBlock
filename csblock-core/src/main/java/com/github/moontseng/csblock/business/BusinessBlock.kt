package com.github.moontseng.csblock.business

import com.github.moontseng.csblock.core.Block
import com.github.moontseng.csblock.ui.UIData

/**
 * 简化的Business Block接口 - 专注业务逻辑处理和服务调用
 * 
 * 设计理念：
 * - 去除固定的数据处理方法，让业务Block更专注于具体业务
 * - 支持服务接口调用模式
 * - 提供生命周期管理和协程环境
 * 
 * @author MoonTseng
 * @since 1.0.0
 */
interface BusinessBlock : Block {
    // 继承Block的基础能力，专注于业务逻辑处理
}

/**
 * Block服务接口
 */
interface BlockService {
    /**
     * 服务类型
     */
    val serviceType: String
    
    /**
     * 服务版本
     */
    val version: String get() = "1.0.0"
    
    /**
     * 是否可用
     */
    val isAvailable: Boolean get() = true
    
    /**
     * 获取服务能力描述
     */
    fun getCapabilities(): List<String> = emptyList()
}

/**
 * 业务动作接口
 */
interface BusinessAction {
    val actionType: String
    val params: Map<String, Any> get() = emptyMap()
    val timestamp: Long get() = System.currentTimeMillis()
    val priority: Int get() = 0  // 优先级，数值越大优先级越高
}

/**
 * 默认业务动作实现
 */
data class DefaultBusinessAction(
    override val actionType: String,
    override val params: Map<String, Any> = emptyMap(),
    override val timestamp: Long = System.currentTimeMillis(),
    override val priority: Int = 0
) : BusinessAction

/**
 * 业务结果包装类
 */
sealed class BusinessResult<out T> {
    data class Success<T>(val data: T) : BusinessResult<T>()
    data class Error(val exception: Throwable, val message: String? = null) : BusinessResult<Nothing>()
    object Loading : BusinessResult<Nothing>()
    object Empty : BusinessResult<Nothing>()
}

/**
 * 业务数据基础接口
 */
interface BusinessData {
    /**
     * 数据唯一标识
     */
    val id: String
    
    /**
     * 数据时间戳
     */
    val timestamp: Long get() = System.currentTimeMillis()
    
    /**
     * 验证数据有效性
     */
    fun validate(): Boolean = true
    
    /**
     * 获取数据类型
     */
    fun getType(): String
}

/**
 * 业务请求接口
 */
interface BusinessRequest {
    val requestId: String get() = java.util.UUID.randomUUID().toString()
    val params: Map<String, Any> get() = emptyMap()
    val timeout: Long get() = 30_000L // 30秒超时
}

/**
 * 默认业务请求实现
 */
data class DefaultBusinessRequest(
    override val requestId: String = java.util.UUID.randomUUID().toString(),
    override val params: Map<String, Any> = emptyMap(),
    override val timeout: Long = 30_000L
) : BusinessRequest
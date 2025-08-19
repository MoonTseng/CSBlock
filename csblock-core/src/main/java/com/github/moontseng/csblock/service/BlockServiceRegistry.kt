package com.github.moontseng.csblock.service

import com.github.moontseng.csblock.business.BlockService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * Block服务注册中心
 * 提供getBlockService(IServiceClass::class).doXxx()调用方式
 * 
 * @author MoonTseng
 * @since 1.0.0
 */
object BlockServiceRegistry {
    
    private val services = mutableMapOf<KClass<out BlockService>, BlockService>()
    private val serviceProviders = mutableMapOf<KClass<out BlockService>, () -> BlockService>()
    private val registryScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    
    private val _serviceRegistered = MutableSharedFlow<KClass<out BlockService>>()
    val serviceRegistered: SharedFlow<KClass<out BlockService>> = _serviceRegistered.asSharedFlow()
    
    private val _serviceUnregistered = MutableSharedFlow<KClass<out BlockService>>()
    val serviceUnregistered: SharedFlow<KClass<out BlockService>> = _serviceUnregistered.asSharedFlow()
    
    /**
     * 注册服务实例
     */
    fun <T : BlockService> registerService(serviceClass: KClass<T>, service: T) {
        services[serviceClass] = service
        registryScope.launch {
            _serviceRegistered.emit(serviceClass)
        }
    }
    
    /**
     * 注册服务提供者（懒加载）
     */
    fun <T : BlockService> registerServiceProvider(serviceClass: KClass<T>, provider: () -> T) {
        serviceProviders[serviceClass] = provider
    }
    
    /**
     * 获取服务实例
     * 用法：getBlockService(IDataService::class).loadData()
     */
    fun <T : BlockService> getBlockService(serviceClass: KClass<T>): T {
        // 先检查已注册的服务实例
        services[serviceClass]?.let {
            return it as T
        }
        
        // 检查服务提供者
        serviceProviders[serviceClass]?.let { provider ->
            val service = provider() as T
            services[serviceClass] = service
            registryScope.launch {
                _serviceRegistered.emit(serviceClass)
            }
            return service
        }
        
        throw IllegalStateException("Service not found: ${serviceClass.simpleName}")
    }
    
    /**
     * 检查服务是否可用
     */
    fun hasService(serviceClass: KClass<out BlockService>): Boolean {
        return services.containsKey(serviceClass) || serviceProviders.containsKey(serviceClass)
    }
    
    /**
     * 注销服务
     */
    fun unregisterService(serviceClass: KClass<out BlockService>) {
        services.remove(serviceClass)
        serviceProviders.remove(serviceClass)
        registryScope.launch {
            _serviceUnregistered.emit(serviceClass)
        }
    }
    
    /**
     * 获取所有已注册的服务类型
     */
    fun getRegisteredServices(): Set<KClass<out BlockService>> {
        return services.keys + serviceProviders.keys
    }
    
    /**
     * 清空所有服务
     */
    fun clear() {
        services.clear()
        serviceProviders.clear()
    }
}

/**
 * 全局扩展函数，便于调用
 * 用法：getBlockService(IDataService::class).loadData()
 */
inline fun <reified T : BlockService> getBlockService(): T {
    return BlockServiceRegistry.getBlockService(T::class)
}

/**
 * 检查服务是否可用的扩展函数
 */
inline fun <reified T : BlockService> hasBlockService(): Boolean {
    return BlockServiceRegistry.hasService(T::class)
}
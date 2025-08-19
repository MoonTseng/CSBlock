package com.github.moontseng.csblock.sample

import android.app.Application
import com.github.moontseng.csblock.util.CSBlockConfig
import com.github.moontseng.csblock.util.CSBlockUtils

/**
 * 示例应用Application
 * 演示CSBlock框架的初始化
 * 
 * @author MoonTseng
 * @since 1.0.0
 */
class SampleApplication : Application() {
    
    override fun onCreate() {
        super.onCreate()
        
        // 初始化CSBlock框架
        val config = CSBlockConfig(
            debugMode = BuildConfig.DEBUG,
            defaultBlockPoolSize = 15,
            enablePerformanceMonitor = BuildConfig.DEBUG,
            blockCreationTimeout = 5000L,
            messageHandlingTimeout = 3000L
        )
        
        CSBlockUtils.initialize(this, config)
    }
    
    override fun onTerminate() {
        super.onTerminate()
        // 清理框架资源
        CSBlockUtils.cleanup()
    }
}
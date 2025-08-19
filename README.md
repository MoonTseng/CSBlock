## CSBlock 框架项目

CSBlock是一个基于Block模式的Android UI框架，旨在解决RecyclerView中ViewHolder代码重复和业务逻辑耦合的问题。

### 📋 项目特性

- **Block模式架构**: 将UI逻辑和业务逻辑分离为独立的Block组件
- **高度可复用**: Block可以在不同的场景下重复使用
- **性能优化**: 内置对象池、懒加载、异步膨胀等优化机制
- **BRVAH集成**: 与BaseRecyclerViewAdapterHelper无缝集成
- **消息通信**: 支持Block间的消息传递和事件通信
- **生命周期管理**: 自动管理Block的创建、激活、销毁等状态

### 🏗️ 架构设计

```
CSBlock框架
├── csblock-core          # 核心模块
│   ├── Block             # Block基础接口
│   ├── UIBlock           # UI Block接口
│   ├── BusinessBlock     # Business Block接口
│   ├── BlockManager      # Block生命周期管理
│   ├── DelegateManager   # Delegate管理
│   └── BlockMessageCenter # 消息中心
├── csblock-brvah         # BRVAH集成模块
│   ├── CSBlockAdapter    # 适配器实现
│   └── 多类型委托支持
└── csblock-sample        # 示例应用
    └── 使用示例和最佳实践
```

### 🚀 快速开始

#### 1. 添加依赖

```gradle
dependencies {
    implementation 'com.github.moontseng:csblock-core:1.0.0'
    implementation 'com.github.moontseng:csblock-brvah:1.0.0'
}
```

#### 2. 初始化框架

```kotlin
class MyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        
        val config = CSBlockConfig(
            debugMode = BuildConfig.DEBUG,
            defaultBlockPoolSize = 15,
            enablePerformanceMonitor = true
        )
        
        CSBlockUtils.initialize(this, config)
    }
}
```

#### 3. 创建数据类

```kotlin
data class DocumentData(
    val id: String,
    val title: String,
    val description: String
) : UIData {
    
    override fun <T> getDataForBlock(blockClass: Class<T>): T? {
        return if (blockClass.isInstance(this)) this as T else null
    }
    
    override fun validate(): Boolean {
        return id.isNotEmpty() && title.isNotEmpty()
    }
}
```

#### 4. 创建UI Block

```kotlin
class DocumentBlock(
    private val parent: ViewGroup
) : BaseUIBlock<DocumentData, ItemDocumentBinding>() {
    
    override fun createViewBinding(): ItemDocumentBinding {
        return ItemDocumentBinding.inflate(
            LayoutInflater.from(parent.context), 
            parent, 
            false
        )
    }
    
    override fun onBindData(data: DocumentData) {
        binding.tvTitle.text = data.title
        binding.tvDescription.text = data.description
    }
}
```

#### 5. 使用适配器

```kotlin
class MainActivity : AppCompatActivity() {
    
    private val adapter = object : SimpleCSBlockAdapter<DocumentData, DocumentBlock>(this) {
        override fun createBlock(parent: ViewGroup): DocumentBlock {
            return DocumentBlock(parent)
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        recyclerView.adapter = adapter
        adapter.submitList(documentList)
    }
}
```

### 🎯 核心概念

#### Block
Block是框架的核心概念，代表一个独立的功能单元：

- **UIBlock**: 负责UI展示和用户交互
- **BusinessBlock**: 负责业务逻辑和数据处理

#### 消息通信
Block间可以通过消息中心进行通信：

```kotlin
// 发送消息
sendMessage(BlockMessage("user_action", userData))

// 订阅消息
subscribeMessage("user_action") { message ->
    // 处理消息
}
```

#### 性能优化
框架内置多种性能优化机制：

- **对象池**: 复用Block实例，减少创建开销
- **懒加载**: 延迟加载非关键资源
- **异步膨胀**: 后台预膨胀View
- **可见性感知**: 仅在可见时加载内容

### 📚 详细文档

完整的技术文档请参考：[CSBlock_Framework_Documentation.md](CSBlock_Framework_Documentation.md)

### 🧪 示例项目

参考 `csblock-sample` 模块查看完整的使用示例，包括：

- 基础Block的创建和使用
- 多类型数据的处理
- 性能优化的实践
- 消息通信的应用

### 🤝 贡献

欢迎提交Issue和Pull Request来完善这个框架。

### 📄 许可证

本项目采用 [MIT License](LICENSE)。

---

**作者**: MoonTseng  
**版本**: 1.0.0  
**更新时间**: 2024年
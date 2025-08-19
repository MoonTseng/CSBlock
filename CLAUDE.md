# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

CSBlock is a universal Android UI framework based on the Block pattern, designed to solve business logic and UI coupling issues across large-scale Android projects. The framework provides a modular approach to decompose complex UI components and business logic into focused, reusable Block units that can be applied to Activities, Fragments, Custom Views, RecyclerView items, and any UI component requiring logic separation. This enables better maintainability, testability, and supports seamless migration during modularization.

## Repository Structure

The project is organized as a multi-module Android library:

- **csblock-core/**: Core framework module containing Block interfaces, managers, and base implementations
- **csblock-brvah/**: BRVAH (BaseRecyclerViewAdapterHelper) integration module for seamless adapter support  
- **csblock-sample/**: Sample application demonstrating framework usage and best practices

## Development Commands

### Build Commands
```bash
# Build all modules
./gradlew build

# Build specific module
./gradlew :csblock-core:build
./gradlew :csblock-brvah:build
./gradlew :csblock-sample:build

# Clean build
./gradlew clean
```

### Testing Commands
```bash
# Run all tests
./gradlew test

# Run unit tests for specific module
./gradlew :csblock-core:test
./gradlew :csblock-brvah:test

# Run instrumented tests
./gradlew connectedAndroidTest
```

### Code Quality
```bash
# Android lint check
./gradlew lint

# Kotlin code style check (if configured)
./gradlew ktlintCheck
```

### Sample App
```bash
# Install and run sample app
./gradlew :csblock-sample:installDebug
```

## Key Architecture Components

### Core Interfaces (`csblock-core/`)

- **Block**: Base interface for all Block components with lifecycle management (`core/Block.kt`)
- **UIBlock**: Interface for UI-focused blocks handling view binding and user interactions (`ui/UIBlock.kt`)
- **BusinessBlock**: Interface for business logic blocks handling data processing (`business/BusinessBlock.kt`)
- **BlockManager**: Central manager for Block lifecycle and state management (`manager/BlockManager.kt`)
- **BlockMessageCenter**: Message passing system between Blocks (`message/BlockMessageCenter.kt`)

### Key Base Classes

- **BaseUIBlock**: Abstract base implementation for UI blocks with ViewBinding support (`base/BaseUIBlock.kt`)
- **BaseBusinessBlock**: Abstract base implementation for business logic blocks (`base/BaseBusinessBlock.kt`)

### Integration Support (`csblock-brvah/`)

- **CSBlockAdapter**: Adapter implementation for BRVAH integration (`CSBlockAdapter.kt`)
- **CSBlockItemProvider**: Provider for multi-type adapters (`cymchad/CSBlockItemProvider.kt`)

## Data Flow Pattern

### Coroutines-First Architecture

The framework adopts modern Android development practices with coroutines at its core:

1. **Coroutine-Based Data Processing**: All data operations use structured concurrency
2. **Flow Integration**: Reactive data streams using StateFlow/SharedFlow for real-time updates
3. **Lifecycle-Aware Operations**: Automatic cancellation and scope management
4. **Suspend Functions**: Non-blocking operations for business logic processing

### Data Flow Sequence

1. **Business Data Input**: Raw data enters through BusinessBlock's suspend functions
2. **Async Processing**: BusinessBlock processes data using coroutines (IO/Default dispatchers)
3. **UI Data Emission**: Processed data emitted via StateFlow to UIBlock
4. **UI Updates**: UIBlock observes data changes and updates UI on Main dispatcher
5. **User Interactions**: UI events captured and sent through Channel/Flow to BusinessBlock
6. **Cross-Block Communication**: Message passing via coroutine channels and Flow operators

### Example Flow Pattern
```kotlin
class BusinessBlock {
    private val _uiState = MutableStateFlow(UIState.Loading)
    val uiState = _uiState.asStateFlow()
    
    suspend fun processData(input: RawData): UIData = withContext(Dispatchers.IO) {
        // Heavy processing
        transformData(input)
    }
}

class UIBlock {
    fun observeState() {
        businessBlock.uiState
            .flowWithLifecycle(lifecycle)
            .onEach { state -> updateUI(state) }
            .launchIn(viewLifecycleOwner.lifecycleScope)
    }
}
```

### ViewBinding Integration

CSBlock framework provides seamless ViewBinding support across all UI components:

#### UIBlock with ViewBinding
```kotlin
abstract class BaseUIBlock<T : UIData, VB : ViewBinding> : UIBlock<T> {
    protected lateinit var binding: VB
    
    abstract fun createViewBinding(): VB
    
    override fun onViewCreated() {
        binding = createViewBinding()
        setupViewBinding()
    }
    
    protected open fun setupViewBinding() {
        // Configure view binding setup
    }
}
```

#### Activity/Fragment Block Integration
```kotlin
class DocumentActivity : AppCompatActivity() {
    private lateinit var binding: ActivityDocumentBinding
    private val documentBlock = DocumentUIBlock()
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDocumentBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        // Initialize block with binding
        documentBlock.initWithBinding(binding.documentContainer)
    }
}
```

#### Custom View Block Implementation
```kotlin
class DocumentCustomView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {
    
    private val binding = ViewDocumentCustomBinding.inflate(
        LayoutInflater.from(context), this, true
    )
    
    private val documentBlock = DocumentUIBlock().apply {
        initWithBinding(binding)
    }
}
```

## Universal Usage Patterns

### Activity Block Integration

```kotlin
class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private val headerBlock = HeaderUIBlock()
    private val contentBlock = ContentUIBlock()
    private val businessLogicBlock = MainBusinessBlock()
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        setupBlocks()
        observeBusinessLogic()
    }
    
    private fun setupBlocks() {
        headerBlock.attach(binding.headerContainer)
        contentBlock.attach(binding.contentContainer)
        businessLogicBlock.initialize(this)
    }
    
    private fun observeBusinessLogic() {
        businessLogicBlock.uiState
            .flowWithLifecycle(lifecycle)
            .onEach { state ->
                headerBlock.updateState(state.headerState)
                contentBlock.updateState(state.contentState)
            }
            .launchIn(lifecycleScope)
    }
}
```

### Fragment Block Integration

```kotlin
class DocumentFragment : Fragment() {
    private var _binding: FragmentDocumentBinding? = null
    private val binding get() = _binding!!
    
    private val documentListBlock = DocumentListUIBlock()
    private val searchBlock = SearchUIBlock()
    private val documentBusinessBlock = DocumentBusinessBlock()
    
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDocumentBinding.inflate(inflater, container, false)
        return binding.root
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        // Attach blocks to specific containers
        documentListBlock.attach(binding.recyclerView)
        searchBlock.attach(binding.searchContainer)
        
        // Setup business logic with fragment scope
        documentBusinessBlock.initialize(viewLifecycleOwner)
        
        // Observe cross-block communication
        observeBlockInteractions()
    }
    
    private fun observeBlockInteractions() {
        // Search to list communication
        searchBlock.searchQuery
            .debounce(300)
            .onEach { query -> documentBusinessBlock.search(query) }
            .launchIn(viewLifecycleOwner.lifecycleScope)
            
        // Business logic to UI updates
        documentBusinessBlock.documentList
            .onEach { documents -> documentListBlock.updateDocuments(documents) }
            .launchIn(viewLifecycleOwner.lifecycleScope)
    }
}
```

### Custom View Component Blocks

```kotlin
class SmartDocumentCard @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {
    
    private val binding = ViewSmartDocumentCardBinding.inflate(
        LayoutInflater.from(context), this, true
    )
    
    // Decomposed into focused blocks
    private val thumbnailBlock = ThumbnailUIBlock()
    private val metadataBlock = MetadataUIBlock()
    private val actionBlock = ActionUIBlock()
    private val cardBusinessBlock = DocumentCardBusinessBlock()
    
    init {
        setupBlocks()
        setupInteractions()
    }
    
    private fun setupBlocks() {
        thumbnailBlock.attach(binding.thumbnailContainer)
        metadataBlock.attach(binding.metadataContainer)
        actionBlock.attach(binding.actionContainer)
        cardBusinessBlock.initialize()
    }
    
    private fun setupInteractions() {
        // Action clicks trigger business logic
        actionBlock.actionClicks
            .onEach { action -> cardBusinessBlock.handleAction(action) }
            .launchIn(CoroutineScope(Dispatchers.Main))
    }
    
    fun setDocument(document: Document) {
        cardBusinessBlock.setDocument(document)
    }
}
```

## Performance Features

- **Block Pool**: Object pooling for Block reuse (`pool/BlockPool.kt`)
- **Lazy Loading**: Deferred UI creation and data loading
- **Async Inflation**: Background view inflation to improve performance
- **Memory Management**: Automatic cleanup and memory pressure handling

## Framework Configuration

Framework initialization in Application class:
```kotlin
val config = CSBlockConfig(
    debugMode = BuildConfig.DEBUG,
    defaultBlockPoolSize = 15,
    enablePerformanceMonitor = true
)
CSBlockUtils.initialize(this, config)
```

## Common Development Patterns

### Creating a New Block
1. Define UIData class implementing the UIData interface
2. Create UIBlock extending BaseUIBlock with ViewBinding
3. Optionally create BusinessBlock for data processing
4. Register Block with appropriate adapter or provider

### Block Communication
- Use BlockMessageCenter for sending messages between blocks
- Implement handleMessage() for receiving messages
- Use BlockEvent system for event-driven communication
- Define BlockService interfaces for service exposure

## Modularization and Component Migration Support

### Module-Ready Block Architecture

CSBlock framework is designed with modularization in mind, enabling seamless migration when projects undergo component separation:

#### Block Dependency Injection
```kotlin
// Interface for cross-module communication
interface DocumentService {
    suspend fun getDocument(id: String): Document
    fun observeDocuments(): Flow<List<Document>>
}

// Business block with injected dependencies
class DocumentBusinessBlock(
    private val documentService: DocumentService,
    private val analytics: AnalyticsService
) : BaseBusinessBlock<DocumentRequest, DocumentUIData>() {
    
    override suspend fun processData(request: DocumentRequest): DocumentUIData {
        val document = documentService.getDocument(request.id)
        analytics.trackDocumentView(document.id)
        return document.toUIData()
    }
}
```

#### Cross-Module Block Registry
```kotlin
// Central registry for block discovery across modules
object BlockRegistry {
    private val blockFactories = mutableMapOf<String, () -> Block>()
    
    fun registerBlockFactory(moduleId: String, factory: () -> Block) {
        blockFactories[moduleId] = factory
    }
    
    fun createBlock(moduleId: String): Block? {
        return blockFactories[moduleId]?.invoke()
    }
}

// In feature module
class DocumentFeatureModule {
    fun initialize() {
        BlockRegistry.registerBlockFactory("document_list") {
            DocumentListUIBlock()
        }
    }
}
```

### Migration Strategy for Large Projects

#### Phase 1: Component Identification
1. **Identify Reusable UI Patterns**: Extract common UI components into potential blocks
2. **Map Business Logic Dependencies**: Document cross-component dependencies
3. **Define Block Boundaries**: Establish clear interfaces between UI and business logic

#### Phase 2: Incremental Block Conversion
```kotlin
// Legacy code coexistence pattern
class LegacyDocumentActivity : AppCompatActivity() {
    // New block-based components
    private val headerBlock = HeaderUIBlock()
    private val newContentBlock = ModernContentBlock()
    
    // Legacy components (gradually migrate)
    private lateinit var legacyDocumentList: LegacyDocumentListView
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Use blocks for new features
        setupModernBlocks()
        
        // Keep legacy components during transition
        setupLegacyComponents()
        
        // Gradually replace legacy with blocks
        migrateLegacyComponents()
    }
}
```

#### Phase 3: Module Extraction Support
```kotlin
// Block interface suitable for module extraction
interface ModuleBlock {
    val moduleId: String
    val dependencies: List<Class<out BlockService>>
    
    fun canMigrateToModule(): Boolean
    fun generateModuleManifest(): ModuleManifest
}

// Example implementation
class DocumentBlock : BaseUIBlock<DocumentData>(), ModuleBlock {
    override val moduleId = "feature_document"
    override val dependencies = listOf(
        ImageLoadingService::class,
        DocumentRepository::class
    )
    
    override fun canMigrateToModule(): Boolean {
        return dependencies.all { isServiceAvailable(it) }
    }
    
    override fun generateModuleManifest(): ModuleManifest {
        return ModuleManifest(
            moduleId = moduleId,
            blocks = listOf("DocumentBlock", "DocumentBusinessBlock"),
            services = listOf("DocumentService"),
            dependencies = dependencies.map { it.simpleName }
        )
    }
}
```

### Benefits for Modularization

1. **Clear Boundaries**: Blocks define explicit interfaces reducing module coupling
2. **Dependency Tracking**: Built-in service dependency mapping for module extraction
3. **Incremental Migration**: Gradual conversion without breaking existing functionality
4. **Testing Isolation**: Each block can be tested independently before module separation
5. **Service Discovery**: Built-in mechanisms for cross-module block communication

## Migration Guidance

When migrating existing ViewHolder/Provider code:
1. Extract UI logic into UIBlock implementations
2. Move business logic to BusinessBlock implementations  
3. Replace direct ViewHolder usage with CSBlock providers
4. Utilize framework's performance optimizations (pooling, lazy loading)

## Important Notes

- This project uses Kotlin 1.9.10 with target SDK 34
- ViewBinding is enabled across all modules
- Coroutines are used for async operations
- Gradle build tools version 8.1.2
- Uses Maven publishing via JitPack
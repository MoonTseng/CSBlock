package com.github.moontseng.csblock.sample

import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.github.moontseng.csblock.brvah.SimpleCSBlockAdapter
import com.github.moontseng.csblock.sample.block.DocumentBlock
import com.github.moontseng.csblock.sample.data.DocumentData
import com.github.moontseng.csblock.sample.databinding.ActivityMainBinding
import com.github.moontseng.csblock.sample.viewmodel.SampleViewModel
import kotlinx.coroutines.launch

/**
 * 主Activity - CSBlock框架使用示例
 * 
 * @author MoonTseng
 * @since 1.0.0
 */
class MainActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityMainBinding
    private val viewModel by viewModels<SampleViewModel>()
    private lateinit var adapter: DocumentAdapter
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        setupRecyclerView()
        observeViewModel()
        loadData()
    }
    
    private fun setupRecyclerView() {
        adapter = DocumentAdapter()
        
        binding.recyclerView.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = this@MainActivity.adapter
        }
    }
    
    private fun observeViewModel() {
        viewModel.documents.observe(this) { documents ->
            adapter.submitList(documents)
        }
        
        viewModel.loading.observe(this) { isLoading ->
            // 更新加载状态
            binding.progressBar.visibility = if (isLoading) 
                android.view.View.VISIBLE else android.view.View.GONE
        }
    }
    
    private fun loadData() {
        lifecycleScope.launch {
            viewModel.loadDocuments()
        }
    }
    
    /**
     * 文档适配器
     */
    private inner class DocumentAdapter : SimpleCSBlockAdapter<DocumentData, DocumentBlock>(
        lifecycleOwner = this@MainActivity
    ) {
        
        override fun createBlock(parent: android.view.ViewGroup): DocumentBlock {
            return DocumentBlock(
                parent = parent,
                onItemClick = { document ->
                    // 处理文档点击
                    handleDocumentClick(document)
                },
                onItemLongClick = { document ->
                    // 处理文档长按
                    handleDocumentLongClick(document)
                }
            )
        }
    }
    
    private fun handleDocumentClick(document: DocumentData) {
        // 处理文档点击事件
        android.widget.Toast.makeText(
            this,
            "点击了文档: ${document.title}",
            android.widget.Toast.LENGTH_SHORT
        ).show()
    }
    
    private fun handleDocumentLongClick(document: DocumentData) {
        // 处理文档长按事件
        android.widget.Toast.makeText(
            this,
            "长按了文档: ${document.title}",
            android.widget.Toast.LENGTH_SHORT
        ).show()
    }
}
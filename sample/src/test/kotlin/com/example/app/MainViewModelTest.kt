package com.example.app

import org.junit.Test

class MainViewModelTest {
    
    @Test
    fun `loadItems should update loading state`() {
        val viewModel = MainViewModel()
        viewModel.loadItems()
        // Assert loading completed
    }
    
    @Test
    fun testRefreshData() {
        val viewModel = MainViewModel()
        viewModel.refreshData()
    }
}

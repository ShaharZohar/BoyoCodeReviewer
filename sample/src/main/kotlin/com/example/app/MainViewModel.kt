package com.example.app

/**
 * A well-designed ViewModel following best practices.
 */
class MainViewModel {
    
    private var isLoading = false
    
    fun loadItems() {
        isLoading = true
        // Load items from repository
        isLoading = false
    }
    
    fun refreshData() {
        loadItems()
    }
}

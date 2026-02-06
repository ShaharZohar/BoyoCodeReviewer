package io.github.boyocodereview.core.rules

/**
 * Registry of all available rules.
 * 
 * Rules register themselves here and developers can query
 * available rules or get rules by ID.
 */
object RuleRegistry {
    private val rules = mutableMapOf<String, Rule>()
    
    /**
     * Register a rule.
     */
    fun register(rule: Rule) {
        rules[rule.id] = rule
    }
    
    /**
     * Get a rule by ID.
     */
    fun get(id: String): Rule? = rules[id]
    
    /**
     * Get all registered rules.
     */
    fun getAll(): List<Rule> = rules.values.toList()
    
    /**
     * Get rules by category.
     */
    fun getByCategory(category: io.github.boyocodereview.core.models.Category): List<Rule> {
        return rules.values.filter { it.category == category }
    }
    
    /**
     * Get all rule IDs.
     */
    fun getAllIds(): Set<String> = rules.keys.toSet()
    
    /**
     * Check if a rule exists.
     */
    fun exists(id: String): Boolean = rules.containsKey(id)
    
    /**
     * Clear all rules (useful for testing).
     */
    fun clear() {
        rules.clear()
    }
    
    /**
     * Get count of registered rules.
     */
    val size: Int get() = rules.size
}

package com.aidevteam.data

import android.content.Context
import com.aidevteam.domain.AgentRole
import com.aidevteam.domain.SpecialistRegistry

class AgentPromptStore(context: Context) {
    private val preferences = context.applicationContext
        .getSharedPreferences("agent_prompts", Context.MODE_PRIVATE)

    fun loadAll(): Map<String, String> = SpecialistRegistry.all.associate { role ->
        role.id to (preferences.getString(key(role.id), role.systemPrompt) ?: role.systemPrompt)
    }

    fun save(role: AgentRole, prompt: String) {
        preferences.edit().putString(key(role.id), prompt).apply()
    }

    private fun key(id: String) = "system_prompt_$id"
}

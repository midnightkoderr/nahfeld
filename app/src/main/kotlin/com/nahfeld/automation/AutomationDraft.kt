package com.nahfeld.automation

import com.nahfeld.vault.AutomationEntity

/** An action in the editor. [id] stays the same while the action changes. */
data class ActionEntry(val id: Int, val action: Action)

/** An automation while the user edits it. [id] is 0 for a new one. */
data class AutomationDraft(
    val id: Long = 0,
    val key: String = AutomationTrigger.newKey(),
    val name: String = "",
    val entries: List<ActionEntry> = emptyList(),
    private val nextId: Int = entries.size,
) {
    val complete: Boolean get() = name.isNotBlank() && entries.isNotEmpty() && entries.all { it.action.valid }

    val full: Boolean get() = entries.size >= MAX_ACTIONS

    fun add(action: Action) = copy(entries = entries + ActionEntry(nextId, action), nextId = nextId + 1)

    /** Does nothing if the entry is gone. */
    fun replace(entryId: Int, action: Action) =
        copy(entries = entries.map { if (it.id == entryId) it.copy(action = action) else it })

    fun remove(entryId: Int) = copy(entries = entries.filter { it.id != entryId })

    fun moveUp(entryId: Int): AutomationDraft {
        val index = entries.indexOfFirst { it.id == entryId }
        if (index < 1) return this
        return copy(entries = entries.toMutableList().apply { add(index - 1, removeAt(index)) })
    }

    fun toEntity() = AutomationEntity(id, key, name.trim(), ActionCodec.encode(entries.map { it.action }))

    companion object {
        /** Android only lets the app open others for about ten seconds after a tag. */
        const val MAX_ACTIONS = 6

        fun of(entity: AutomationEntity): AutomationDraft {
            val actions = runCatching { ActionCodec.decode(entity.actions) }.getOrDefault(emptyList())
            return AutomationDraft(
                entity.id,
                entity.key,
                entity.name,
                actions.mapIndexed { index, action -> ActionEntry(index, action) },
            )
        }
    }
}

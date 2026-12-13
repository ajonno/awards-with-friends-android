package com.aamsco.awardswithfriends.data.model

/**
 * Event type display names by slug and by document ID, filled whenever event types load
 * (see CeremonyRepository.eventTypesFlow). Lets a Competition name its award without a lookup
 * at every call site.
 */
object EventTypeNames {
    @Volatile
    private var names: Map<String, String> = emptyMap()

    fun update(eventTypes: List<EventTypeData>) {
        names = eventTypes
            .filter { it.displayName.isNotEmpty() }
            .flatMap { eventType ->
                listOfNotNull(
                    eventType.slug.takeIf { it.isNotEmpty() }?.let { it to eventType.displayName },
                    eventType.id.takeIf { it.isNotEmpty() }?.let { it to eventType.displayName }
                )
            }
            .toMap()
    }

    /** The display name for an event slug or ID; null when unknown or not loaded yet. */
    fun displayName(event: String?): String? = event?.let { names[it] }
}

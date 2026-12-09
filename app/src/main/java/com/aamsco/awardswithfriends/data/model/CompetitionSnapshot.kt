package com.aamsco.awardswithfriends.data.model

/**
 * One reading of a competition document.
 *
 * [competition] is null when the document does not exist. [isFromCache] says whether this reading
 * came from the local cache: offline, with nothing cached, Firestore reports a missing document
 * from the cache even though it may exist on the server.
 */
data class CompetitionSnapshot(
    val competition: Competition?,
    val isFromCache: Boolean
)

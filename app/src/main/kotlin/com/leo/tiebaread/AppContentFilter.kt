package com.leo.tiebaread

import com.leo.tiebaread.core.data.BlocklistEntity
import com.leo.tiebaread.core.model.BlocklistEntry
import com.leo.tiebaread.core.model.BlocklistEntryKind
import com.leo.tiebaread.core.model.TiebaBlocklistSnapshot

internal fun List<BlocklistEntity>.toBlocklistSnapshot(): TiebaBlocklistSnapshot =
    TiebaBlocklistSnapshot.from(mapNotNull(BlocklistEntity::toBlocklistEntry))

private fun BlocklistEntity.toBlocklistEntry(): BlocklistEntry? {
    val entryKind = BlocklistEntryKind.entries.firstOrNull { it.name == kind } ?: return null
    return BlocklistEntry(entryKind, value, numericId)
}

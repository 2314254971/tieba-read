package com.leo.tiebaread.feature.settings

import com.leo.tiebaread.core.model.Account
import com.leo.tiebaread.core.model.AppBrand
import com.leo.tiebaread.core.model.BlocklistEntry
import com.leo.tiebaread.core.model.BlocklistEntryKind
import com.leo.tiebaread.core.model.ImportedReaderFont
import com.leo.tiebaread.core.model.ReadingPreferences
import kotlinx.coroutines.flow.Flow

enum class SettingsAppearance { System, Light, Dark }

data class SettingsValues(
    val appearance: SettingsAppearance = SettingsAppearance.System,
    val highRiskOperationsEnabled: Boolean = false,
    val postingEnabled: Boolean = false,
    val replyingEnabled: Boolean = false,
    val likingEnabled: Boolean = false,
    val automaticSignEnabled: Boolean = false,
    val submissionRiskAcknowledged: Boolean = false,
    val reading: ReadingPreferences = ReadingPreferences(),
)

/**
 * Feature boundary for locally persisted preferences. The Android app can adapt
 * DataStore and Room to this contract without making the settings UI depend on
 * either persistence technology.
 */
interface SettingsRepository {
    val settings: Flow<SettingsValues>
    val blocklist: Flow<List<BlocklistEntry>>
    val readerFonts: Flow<List<ImportedReaderFont>>

    suspend fun setAppearance(value: SettingsAppearance)
    suspend fun setHighRiskOperationsEnabled(value: Boolean)
    suspend fun setPostingEnabled(value: Boolean)
    suspend fun setReplyingEnabled(value: Boolean)
    suspend fun setLikingEnabled(value: Boolean)
    suspend fun setAutomaticSignEnabled(value: Boolean)
    suspend fun acknowledgeSubmissionRisk()
    suspend fun setReadingPreferences(value: ReadingPreferences)
    suspend fun importReaderFont(uri: String)
    suspend fun removeReaderFont(id: String)
    suspend fun addBlocklistEntry(value: BlocklistEntry)
    suspend fun removeBlocklistEntry(value: BlocklistEntry)
    suspend fun clearBlocklist(kind: BlocklistEntryKind)
}

interface SettingsAccountActions {
    suspend fun signAllFollowedForums(): String
    suspend fun logOut()
}

data class SettingsHostState(
    val account: Account? = null,
    val versionName: String = "未知",
)

data class SettingsAboutInfo(
    val versionName: String,
    val projectUrl: String = AppBrand.projectUrl,
    val authorName: String = AppBrand.authorName,
    val authorUrl: String = AppBrand.authorUrl,
    val upstreamName: String = AppBrand.upstreamName,
    val upstreamUrl: String = AppBrand.upstreamUrl,
    val licenseName: String = AppBrand.licenseName,
    val licenseUrl: String = AppBrand.licenseUrl,
    val protobufLicenseUrl: String = "https://github.com/protocolbuffers/protobuf/blob/main/LICENSE",
)

internal fun canAddBlocklistEntry(
    entries: List<BlocklistEntry>,
    candidate: BlocklistEntry,
): Boolean {
    val normalized = com.leo.tiebaread.core.model.BlocklistPolicy.normalize(candidate) ?: return false
    val sameKind = entries.filter { it.kind == normalized.kind }
    return sameKind.size < com.leo.tiebaread.core.model.BlocklistPolicy.maximumEntriesPerKind &&
        sameKind.none { it.identity == normalized.identity }
}

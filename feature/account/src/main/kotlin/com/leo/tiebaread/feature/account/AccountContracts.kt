package com.leo.tiebaread.feature.account

import com.leo.tiebaread.core.model.Account
import com.leo.tiebaread.core.model.AccountThreadFavoritesPage
import com.leo.tiebaread.core.model.BrowsingHistoryEntry
import com.leo.tiebaread.core.model.MessageKind
import com.leo.tiebaread.core.model.MessagePage
import com.leo.tiebaread.core.model.OwnThreadDeletionTarget
import com.leo.tiebaread.core.model.ThreadSummary
import com.leo.tiebaread.core.model.UserProfile
import com.leo.tiebaread.core.model.UserProfileEditRequest
import com.leo.tiebaread.core.model.UserRelationshipKind
import com.leo.tiebaread.core.model.UserRelationshipPage
import com.leo.tiebaread.core.model.UserSummary
import com.leo.tiebaread.core.model.UserThreadsPage
import kotlinx.coroutines.flow.Flow

data class SavedAccountSummary(
    val id: String,
    val displayName: String,
    val portrait: String,
    val isActive: Boolean,
)

data class MeAccountSession(
    val activeAccount: Account?,
    val savedAccounts: List<SavedAccountSummary>,
    val maximumSavedAccountCount: Int,
)

/** Account feature boundaries. Implementations live in core:data. */
interface MeRepository {
    val session: Flow<MeAccountSession>
    val browsingHistory: Flow<List<BrowsingHistoryEntry>>
    suspend fun logout()
    suspend fun switchAccount(accountId: String)
    suspend fun removeAccount(accountId: String)
}

fun interface LoginRepository {
    suspend fun completeLogin(cookies: BaiduLoginCookies): Account
}

interface UserProfileRepository {
    suspend fun loadProfile(user: UserSummary): UserProfile
    suspend fun loadThreads(user: UserSummary, page: Int): UserThreadsPage
    suspend fun setFollow(user: UserSummary, followed: Boolean): Boolean
    suspend fun deleteOwnThread(target: OwnThreadDeletionTarget)
}

fun interface UserRelationshipRepository {
    suspend fun loadUsers(
        user: UserSummary,
        kind: UserRelationshipKind,
        page: Int,
    ): UserRelationshipPage
}

data class FollowingUpdatesPage(
    val threads: List<ThreadSummary>,
    val currentPage: Int,
    val followedUserCount: Int,
    val hasMore: Boolean,
    val unavailableUserCount: Int = 0,
)

fun interface FollowingUpdatesRepository {
    suspend fun loadPage(page: Int): FollowingUpdatesPage
}

fun interface MessagesRepository {
    suspend fun loadMessages(kind: MessageKind, page: Int): MessagePage
}

interface ThreadFavoritesRepository {
    suspend fun loadFavorites(page: Int): AccountThreadFavoritesPage
    suspend fun threadsWithReadingPosition(): Set<Long>
    suspend fun removeFavorites(threadIds: Set<Long>): ThreadFavoriteRemovalResult
}

data class ThreadFavoriteRemovalResult(
    val removedThreadIds: Set<Long> = emptySet(),
    val outcomeUnknownByThreadId: Map<Long, String> = emptyMap(),
    val failedByThreadId: Map<Long, String> = emptyMap(),
)

interface BrowsingHistoryRepository {
    val entries: Flow<List<BrowsingHistoryEntry>>
    suspend fun removeEntries(threadIds: Set<Long>)
    suspend fun clear()
}

fun interface ProfileEditRepository {
    suspend fun updateProfile(request: UserProfileEditRequest): UserProfile
}

internal fun Throwable.accountReadableMessage(): String =
    message?.trim()?.takeIf(String::isNotEmpty) ?: "操作失败，请稍后重试。"

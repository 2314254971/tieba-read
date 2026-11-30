package com.leo.tiebaread

import android.content.Context
import android.os.Build
import com.leo.tiebaread.core.data.AccountCredentialVault
import com.leo.tiebaread.core.data.AppSettingsStore
import com.leo.tiebaread.core.data.NetworkAccountMutationRepository
import com.leo.tiebaread.core.data.NetworkAccountRepository
import com.leo.tiebaread.core.data.NetworkAuthenticationRepository
import com.leo.tiebaread.core.data.TiebaPureDatabase
import com.leo.tiebaread.core.data.TiebaRepositories
import com.leo.tiebaread.core.model.Account
import com.leo.tiebaread.core.model.ReaderFontFamily
import com.leo.tiebaread.core.model.UserProfile
import com.leo.tiebaread.core.network.DefaultTiebaAccountService
import com.leo.tiebaread.core.network.DefaultTiebaReadService
import com.leo.tiebaread.core.network.DefaultTiebaWriteService
import com.leo.tiebaread.core.network.TiebaDeviceProfile
import com.leo.tiebaread.core.network.TiebaHttpClientFactory
import com.leo.tiebaread.core.network.TiebaRequestBuilder
import com.leo.tiebaread.core.network.TiebaTransport
import com.leo.tiebaread.feature.account.clearBaiduWebSession
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val credentialVault = AccountCredentialVault(appContext)
    val settings = AppSettingsStore(appContext)
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val currentSettings = settings.values.stateIn(
        scope = applicationScope,
        started = SharingStarted.Eagerly,
        initialValue = com.leo.tiebaread.core.data.AppSettings(),
    )
    val database = TiebaPureDatabase.getInstance(appContext)
    val readerFonts = AppReaderFontStore(appContext)

    private val requestBuilder = TiebaRequestBuilder(deviceProfile(appContext))
    private val transport = TiebaTransport(TiebaHttpClientFactory.create())
    private val readService = DefaultTiebaReadService(
        transport = transport,
        requestBuilder = requestBuilder,
    )
    private val accountService = DefaultTiebaAccountService(transport, requestBuilder)
    private val writeService = DefaultTiebaWriteService(
        transport,
        accountService,
        requestBuilder,
        highRiskEnabled = { currentSettings.value.highRiskOperationsEnabled },
    )
    private val accountSessions = AppAccountSessionController(
        initialState = credentialVault.load(),
        saveState = credentialVault::save,
        clearState = credentialVault::clear,
        activateSession = writeService::activateSession,
        invalidateAndDrain = writeService::invalidateAndDrain,
    )
    val account: StateFlow<Account?> = accountSessions.account
    val accounts: StateFlow<List<Account>> = accountSessions.accounts
    val sessionExpiration = SessionExpirationCoordinator(
        currentAccount = { account.value },
        logOut = ::removeCurrentAccount,
    )
    val authenticationRepository = NetworkAuthenticationRepository(accountService)
    val accountRepository = NetworkAccountRepository(accountService)
        .monitorSessions(sessionExpiration::report)
    val mutationRepository = NetworkAccountMutationRepository(writeService)
        .monitorSessions(sessionExpiration::report)
    val repositories = TiebaRepositories.network(readService)
        .monitorSessions(sessionExpiration::report)
    val savedThreadMedia = AppSavedThreadMediaStore(appContext)
    val savedThreads = AppSavedThreadRepository(
        database = database,
        repositories = repositories,
        account = { account.value },
        mediaStore = savedThreadMedia,
        context = appContext,
    )
    val featureRepositories = AppFeatureRepositories(
        repositories = repositories,
        database = database,
        account = { account.value },
        accountRepository = accountRepository,
        mutationRepository = mutationRepository,
        settings = { currentSettings.value },
        applicationScope = applicationScope,
    )
    val accountFeatures = AppAccountFeatureRepositories(
        account = account,
        accounts = accounts,
        saveAccount = ::replaceAccount,
        clearAccount = ::logOut,
        activateSavedAccount = ::switchAccount,
        removeSavedAccount = ::removeAccount,
        database = database,
        repositories = repositories,
        authenticationRepository = authenticationRepository,
        accountRepository = accountRepository,
        mutationRepository = mutationRepository,
    )
    val settingsRepository = AppSettingsRepository(settings, database, readerFonts)
    val settingsAccountActions = AppSettingsAccountActions(
        account = account,
        accountRepository = accountRepository,
        mutationRepository = mutationRepository,
        onLogout = ::removeCurrentAccount,
        automaticSignStore = AutomaticSignStore(appContext),
    )
    val composerRepository = AppComposerRepository(
        account,
        database,
        mutationRepository,
        AppDraftFileStore(appContext),
        submissionAllowed = { kind ->
            val current = currentSettings.value
            contentSubmissionEnabled(
                kind = kind,
                postingEnabled = current.postingEnabled,
                replyingEnabled = current.replyingEnabled,
                highRiskOperationsEnabled = current.highRiskOperationsEnabled,
            )
        },
    )
    var profilePendingEdit: UserProfile? = null
        private set

    init {
        applicationScope.launch {
            readerFonts.load()
            val persisted = settings.values.first()
            val selected = persisted.reading.fontFamily
            if (selected.importedId != null && readerFonts.entries.value.none { it.id == selected.importedId }) {
                settings.setReadingPreferences(persisted.reading.copy(fontFamily = ReaderFontFamily.System))
            }
        }
        applicationScope.launch { composerRepository.repairStorage() }
        applicationScope.launch { savedThreads.repairStorage() }
        applicationScope.launch {
            combine(account, currentSettings) { activeAccount, activeSettings ->
                activeAccount?.sessionIdentity() to
                    (activeSettings.autoSignEnabled && activeSettings.highRiskOperationsEnabled)
            }
                .distinctUntilChanged()
                .collect { (session, enabled) ->
                    if (session != null && enabled) {
                        runCatching { settingsAccountActions.signAutomaticallyIfNeeded() }
                    }
                }
        }
    }

    fun stageProfileEdit(profile: UserProfile?) {
        profilePendingEdit = profile
    }

    private suspend fun replaceAccount(expectedCurrent: Account?, value: Account) {
        if (accountSessions.addOrReplace(value, expectedCurrent)) resetSessionState()
    }

    suspend fun logOut() {
        account.value?.let { removeCurrentAccount(it) }
    }

    suspend fun switchAccount(accountId: String) {
        if (accountSessions.switchTo(accountId)) resetSessionState()
    }

    suspend fun removeAccount(accountId: String) {
        val sessionChanged = accountSessions.remove(accountId)
        if (sessionChanged) {
            resetSessionState()
            clearBaiduWebSession()
        }
    }

    private suspend fun removeCurrentAccount(expected: Account) {
        if (accountSessions.removeCurrent(expected)) {
            resetSessionState()
            clearBaiduWebSession()
        }
    }

    private fun resetSessionState() {
        profilePendingEdit = null
        featureRepositories.clearSessionCaches()
        sessionExpiration.dismissNotice()
    }

    private fun deviceProfile(context: Context): TiebaDeviceProfile {
        val preferences = context.getSharedPreferences("installation", Context.MODE_PRIVATE)
        val clientId = preferences.getString(CLIENT_ID_KEY, null)
            ?.takeIf(String::isNotBlank)
            ?: UUID.randomUUID().toString().also {
                check(preferences.edit().putString(CLIENT_ID_KEY, it).commit())
            }
        val metrics = context.resources.displayMetrics
        return TiebaDeviceProfile(
            clientId = clientId,
            osVersion = Build.VERSION.RELEASE,
            model = Build.MODEL.ifBlank { "Android" },
            brand = Build.BRAND.ifBlank { "Android" },
            screenWidthPixels = metrics.widthPixels.coerceAtLeast(1),
            screenHeightPixels = metrics.heightPixels.coerceAtLeast(1),
            screenDensity = metrics.density.toDouble().coerceAtLeast(0.1),
        )
    }

    private companion object {
        const val CLIENT_ID_KEY = "tieba_client_id_v1"
    }
}

package com.example.ui

import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.auth.DeviceCodePollResult
import com.example.data.auth.MicrosoftAuthService
import com.example.data.auth.MicrosoftDeviceCodeResponse
import com.example.data.device.ApkPackageExporter
import com.example.data.device.ApkPackageSummary
import com.example.data.device.DeviceTelemetry
import com.example.data.device.DeviceTelemetryAndPackInspector
import com.example.data.device.ImportedPackEntry
import com.example.data.firebase.NexvoroFirestoreRepository
import com.example.data.minecraft.EngineDownloadProgress
import com.example.data.minecraft.GameEngineManager
import com.example.data.minecraft.InstalledGameVersion
import com.example.data.minecraft.InstalledLocalFile
import com.example.data.minecraft.MinecraftMetadataService
import com.example.data.minecraft.MinecraftVersionDetail
import com.example.data.minecraft.MinecraftVersionEntry
import com.example.data.minecraft.ModrinthProject
import com.example.data.minecraft.NativeJavaEngineStatus
import com.example.data.minecraft.ServerSoftwareBuilds
import com.example.data.model.AccessTokenRecord
import com.example.data.model.Announcement
import com.example.data.model.AppSettings
import com.example.data.model.AuditLog
import com.example.data.model.LauncherProfile
import com.example.data.model.LocalServerConfig
import com.example.data.model.SavedServer
import com.example.data.model.UiState
import com.example.data.model.UserAccount
import com.example.data.network.MinecraftServerPinger
import com.example.data.network.ServerPingStatus
import com.example.data.security.LinkedMinecraftAccount
import com.example.data.security.SecureTokenVault
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MicrosoftAuthUiState(
    val isClientIdConfigured: Boolean = false,
    val isBusy: Boolean = false,
    val deviceCode: MicrosoftDeviceCodeResponse? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val accounts: List<LinkedMinecraftAccount> = emptyList(),
    val activeAccountUuid: String? = null
) {
    val activeAccount: LinkedMinecraftAccount?
        get() = accounts.firstOrNull { it.uuid == activeAccountUuid } ?: accounts.firstOrNull()
}

data class CuratedPublicServer(
    val name: String,
    val address: String,
    val port: Int,
    val category: String,
    val crossPlaySupported: Boolean,
    val bedrockPort: Int,
    val notes: String
)

class NexvoroViewModel(
    private val repository: NexvoroFirestoreRepository,
    private val microsoftAuthService: MicrosoftAuthService,
    private val metadataService: MinecraftMetadataService,
    private val serverPinger: MinecraftServerPinger,
    private val tokenVault: SecureTokenVault,
    private val deviceInspector: DeviceTelemetryAndPackInspector,
    private val gameEngineManager: GameEngineManager,
    private val apkExporter: ApkPackageExporter,
    val currentUserId: String
) : ViewModel() {

    // --- ACCOUNT & ADMIN AUTH ---
    private val _isAdminVerified = MutableStateFlow(false)
    val isAdminVerified: StateFlow<Boolean> = _isAdminVerified.asStateFlow()

    val userAccount: StateFlow<UiState<UserAccount?>> =
        repository.observeUserAccount(currentUserId).toUiStateFlow("userAccount")

    val userTokens: StateFlow<UiState<List<AccessTokenRecord>>> =
        repository.observeUserAccessTokens(currentUserId).toUiStateFlow("accessTokens")

    val profiles: StateFlow<UiState<List<LauncherProfile>>> =
        repository.observeLauncherProfiles(currentUserId).toUiStateFlow("profiles")

    val savedServers: StateFlow<UiState<List<SavedServer>>> =
        repository.observeSavedServers(currentUserId).toUiStateFlow("servers")

    val localServerConfigs: StateFlow<UiState<List<LocalServerConfig>>> =
        repository.observeLocalServerConfigs(currentUserId).toUiStateFlow("localServers")

    val activeAnnouncements: StateFlow<UiState<List<Announcement>>> =
        repository.observeActiveAnnouncements(currentUserId).toUiStateFlow("announcements")

    val globalSettings: StateFlow<UiState<AppSettings>> =
        repository.observeGlobalSettings(currentUserId).toUiStateFlow("appSettings")

    // Admin-only streams gated behind verified admin role so non-admins NEVER fire PERMISSION_DENIED queries
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val adminUsers: StateFlow<UiState<List<UserAccount>>> = _isAdminVerified
        .flatMapLatest { isAdmin ->
            if (isAdmin) repository.observeAllUsersForAdmin(currentUserId) else flowOf(emptyList())
        }
        .toUiStateFlow("adminUsers")

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val adminAllTokens: StateFlow<UiState<List<AccessTokenRecord>>> = _isAdminVerified
        .flatMapLatest { isAdmin ->
            if (isAdmin) repository.observeAllTokensForAdmin(currentUserId) else flowOf(emptyList())
        }
        .toUiStateFlow("adminAllTokens")

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val adminAnnouncements: StateFlow<UiState<List<Announcement>>> = _isAdminVerified
        .flatMapLatest { isAdmin ->
            if (isAdmin) repository.observeAllAnnouncementsForAdmin(currentUserId) else flowOf(emptyList())
        }
        .toUiStateFlow("adminAnnouncements")

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val adminAuditLogs: StateFlow<UiState<List<AuditLog>>> = _isAdminVerified
        .flatMapLatest { isAdmin ->
            if (isAdmin) repository.observeAuditLogsForAdmin(currentUserId) else flowOf(emptyList())
        }
        .toUiStateFlow("adminAuditLogs")

    // --- MICROSOFT OAUTH STATE ---
    private val _msAuthState = MutableStateFlow(
        MicrosoftAuthUiState(isClientIdConfigured = microsoftAuthService.isClientIdConfigured())
    )
    val msAuthState: StateFlow<MicrosoftAuthUiState> = _msAuthState.asStateFlow()
    private var msPollJob: Job? = null

    // --- MOJANG / LOADER / MODRINTH / PAPER METADATA ---
    private val _mojangVersions = MutableStateFlow<UiState<List<MinecraftVersionEntry>>>(UiState.Loading)
    val mojangVersions: StateFlow<UiState<List<MinecraftVersionEntry>>> = _mojangVersions.asStateFlow()

    private val _selectedVersionDetail = MutableStateFlow<MinecraftVersionDetail?>(null)
    val selectedVersionDetail: StateFlow<MinecraftVersionDetail?> = _selectedVersionDetail.asStateFlow()

    private val _loaderVersions = MutableStateFlow<List<String>>(emptyList())
    val loaderVersions: StateFlow<List<String>> = _loaderVersions.asStateFlow()

    private val _modrinthResults = MutableStateFlow<UiState<List<ModrinthProject>>>(UiState.Success(emptyList()))
    val modrinthResults: StateFlow<UiState<List<ModrinthProject>>> = _modrinthResults.asStateFlow()

    private val _importedPacks = MutableStateFlow<List<ImportedPackEntry>>(emptyList())
    val importedPacks: StateFlow<List<ImportedPackEntry>> = _importedPacks.asStateFlow()

    private val _serverBuilds = MutableStateFlow<ServerSoftwareBuilds?>(null)
    val serverBuilds: StateFlow<ServerSoftwareBuilds?> = _serverBuilds.asStateFlow()

    // --- LIVE SERVER PING MAP (Key = "host:port") ---
    private val _serverPingMap = MutableStateFlow<Map<String, ServerPingStatus>>(emptyMap())
    val serverPingMap: StateFlow<Map<String, ServerPingStatus>> = _serverPingMap.asStateFlow()

    // --- REAL ANDROID HARDWARE TELEMETRY ---
    private val _telemetry = MutableStateFlow(deviceInspector.readRealTelemetry())
    val telemetry: StateFlow<DeviceTelemetry> = _telemetry.asStateFlow()

    // --- LAUNCH LOGS & RCON CONSOLE ---
    private val _launchLogs = MutableStateFlow<List<String>>(emptyList())
    val launchLogs: StateFlow<List<String>> = _launchLogs.asStateFlow()

    private val _rconConsoleLines = MutableStateFlow<List<String>>(
        listOf("[NEXVORO RCON] Ready. Configure host, port, and RCON password to send live commands to your Paper/Purpur/Fabric server.")
    )
    val rconConsoleLines: StateFlow<List<String>> = _rconConsoleLines.asStateFlow()

    private val _rconBusy = MutableStateFlow(false)
    val rconBusy: StateFlow<Boolean> = _rconBusy.asStateFlow()

    // --- SNACKBAR / FEEDBACK MESSAGE ---
    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    // --- ACTIVE LAUNCHER PROFILE SELECTION ---
    private val _selectedProfileId = MutableStateFlow<String?>(null)
    val selectedProfileId: StateFlow<String?> = _selectedProfileId.asStateFlow()

    // --- REAL GAME FILE & ENGINE INSTALLER STATE ---
    val engineDownloadProgress: StateFlow<EngineDownloadProgress> = gameEngineManager.downloadProgress

    private val _installedVersions = MutableStateFlow<List<InstalledGameVersion>>(emptyList())
    val installedVersions: StateFlow<List<InstalledGameVersion>> = _installedVersions.asStateFlow()

    private val _installedMods = MutableStateFlow<List<InstalledLocalFile>>(emptyList())
    val installedMods: StateFlow<List<InstalledLocalFile>> = _installedMods.asStateFlow()

    private val _installedResourcePacks = MutableStateFlow<List<InstalledLocalFile>>(emptyList())
    val installedResourcePacks: StateFlow<List<InstalledLocalFile>> = _installedResourcePacks.asStateFlow()

    private val _installedShaderPacks = MutableStateFlow<List<InstalledLocalFile>>(emptyList())
    val installedShaderPacks: StateFlow<List<InstalledLocalFile>> = _installedShaderPacks.asStateFlow()

    private val _installedServerJars = MutableStateFlow<List<InstalledLocalFile>>(emptyList())
    val installedServerJars: StateFlow<List<InstalledLocalFile>> = _installedServerJars.asStateFlow()

    private val _nativeEngines = MutableStateFlow<List<NativeJavaEngineStatus>>(emptyList())
    val nativeEngines: StateFlow<List<NativeJavaEngineStatus>> = _nativeEngines.asStateFlow()

    // --- IN-APP APK BACKUP EXPORTER & HUB SECTION ROUTING ---
    private val _apkSummary = MutableStateFlow(apkExporter.readApkPackageSummary())
    val apkSummary: StateFlow<ApkPackageSummary> = _apkSummary.asStateFlow()

    private val _isExportingApk = MutableStateFlow(false)
    val isExportingApk: StateFlow<Boolean> = _isExportingApk.asStateFlow()

    private val _hubSectionRequest = MutableStateFlow<String?>(null)
    val hubSectionRequest: StateFlow<String?> = _hubSectionRequest.asStateFlow()

    val curatedDirectoryServers: List<CuratedPublicServer> = listOf(
        CuratedPublicServer(
            name = "Hypixel Network",
            address = "mc.hypixel.net",
            port = 25565,
            category = "MINIGAMES",
            crossPlaySupported = false,
            bedrockPort = 19132,
            notes = "Java Edition only. Requires legitimate Microsoft Minecraft Java account."
        ),
        CuratedPublicServer(
            name = "2b2t Anarchy",
            address = "2b2t.org",
            port = 25565,
            category = "SURVIVAL",
            crossPlaySupported = false,
            bedrockPort = 19132,
            notes = "Java Edition survival anarchy. Official Minecraft account required."
        ),
        CuratedPublicServer(
            name = "GeyserMC Test Server",
            address = "test.geysermc.org",
            port = 25565,
            category = "CROSSPLAY",
            crossPlaySupported = true,
            bedrockPort = 19132,
            notes = "Official Geyser/Floodgate reference server demonstrating Java-Bedrock cross-play."
        ),
        CuratedPublicServer(
            name = "CubeCraft Java/Bedrock",
            address = "play.cubecraft.net",
            port = 25565,
            category = "CROSSPLAY",
            crossPlaySupported = true,
            bedrockPort = 19132,
            notes = "Supports Java & Bedrock endpoints depending on server network routing."
        )
    )

    init {
        loadSavedMicrosoftAccounts()
        initializeAccountAndAdminStatus()
        refreshMojangVersions(includeSnapshots = false)
        fetchServerSoftwareBuilds("PAPER")
        searchModrinthCatalog(query = "sodium", projectType = "mod", mcVersion = "1.21.4", modLoader = "FABRIC")
        refreshInstalledEngineFiles()
    }

    private fun initializeAccountAndAdminStatus() {
        viewModelScope.launch {
            repository.ensureUserAccountInitialized().onFailure { e ->
                showToast("Account sync error: ${e.localizedMessage ?: "Check connection"}")
            }
            val admin = repository.verifyAdminAuthorization(currentUserId)
            _isAdminVerified.value = admin
        }
    }

    private fun loadSavedMicrosoftAccounts() {
        val (accounts, activeUuid) = tokenVault.loadMinecraftAccounts()
        _msAuthState.value = _msAuthState.value.copy(
            accounts = accounts,
            activeAccountUuid = activeUuid ?: accounts.firstOrNull()?.uuid
        )
    }

    // --- MICROSOFT OAUTH 2.0 DEVICE CODE FLOW ---

    fun startMicrosoftDeviceCodeLogin() {
        msPollJob?.cancel()
        viewModelScope.launch {
            _msAuthState.value = _msAuthState.value.copy(
                isBusy = true,
                errorMessage = null,
                statusMessage = "Requesting official Microsoft device code..."
            )
            repository.ensureUserAccountInitialized()
            microsoftAuthService.requestDeviceCode()
                .onSuccess { resp ->
                    _msAuthState.value = _msAuthState.value.copy(
                        isBusy = false,
                        deviceCode = resp,
                        statusMessage = "Open ${resp.verificationUri} and enter code ${resp.userCode}. Waiting for Microsoft approval..."
                    )
                    beginPollingDeviceCode(resp)
                }
                .onFailure { err ->
                    _msAuthState.value = _msAuthState.value.copy(
                        isBusy = false,
                        deviceCode = null,
                        errorMessage = err.localizedMessage ?: "Failed to initiate Microsoft OAuth."
                    )
                }
        }
    }

    private fun beginPollingDeviceCode(resp: MicrosoftDeviceCodeResponse) {
        msPollJob?.cancel()
        msPollJob = viewModelScope.launch {
            var intervalMs = (resp.intervalSec.coerceAtLeast(5)) * 1000L
            val deadline = System.currentTimeMillis() + (resp.expiresInSec * 1000L)
            while (System.currentTimeMillis() < deadline) {
                delay(intervalMs)
                when (val result = microsoftAuthService.pollDeviceCodeAndVerifyMinecraft(resp.deviceCode)) {
                    is DeviceCodePollResult.Pending -> Unit
                    is DeviceCodePollResult.SlowDown -> intervalMs += 5000L
                    is DeviceCodePollResult.Expired -> {
                        _msAuthState.value = _msAuthState.value.copy(
                            deviceCode = null,
                            statusMessage = null,
                            errorMessage = "Microsoft sign-in code expired. Please request a new code."
                        )
                        return@launch
                    }
                    is DeviceCodePollResult.Failed -> {
                        _msAuthState.value = _msAuthState.value.copy(
                            deviceCode = null,
                            statusMessage = null,
                            errorMessage = result.reason
                        )
                        return@launch
                    }
                    is DeviceCodePollResult.Authenticated -> {
                        val updatedList = _msAuthState.value.accounts
                            .filterNot { it.uuid == result.account.uuid } + result.account
                        tokenVault.saveMinecraftAccounts(updatedList, result.account.uuid)
                        _msAuthState.value = _msAuthState.value.copy(
                            deviceCode = null,
                            errorMessage = null,
                            statusMessage = "Verified Minecraft: Java Edition ownership for ${result.account.username}!",
                            accounts = updatedList,
                            activeAccountUuid = result.account.uuid
                        )
                        repository.updateLinkedMinecraftMeta(
                            currentUserId,
                            result.account.username,
                            result.account.uuid
                        )
                        showToast("Linked verified Java account: ${result.account.username}")
                        return@launch
                    }
                }
            }
        }
    }

    fun cancelMicrosoftLogin() {
        msPollJob?.cancel()
        _msAuthState.value = _msAuthState.value.copy(deviceCode = null, statusMessage = null, isBusy = false)
    }

    fun switchActiveMinecraftAccount(uuid: String) {
        val current = _msAuthState.value.accounts
        val target = current.firstOrNull { it.uuid == uuid } ?: return
        tokenVault.saveMinecraftAccounts(current, uuid)
        _msAuthState.value = _msAuthState.value.copy(activeAccountUuid = uuid)
        viewModelScope.launch {
            repository.updateLinkedMinecraftMeta(currentUserId, target.username, target.uuid)
        }
        showToast("Switched active Minecraft profile to ${target.username}")
    }

    fun refreshActiveMicrosoftAccount() {
        val active = _msAuthState.value.activeAccount ?: run {
            showToast("No linked Microsoft account to refresh.")
            return
        }
        viewModelScope.launch {
            _msAuthState.value = _msAuthState.value.copy(isBusy = true, errorMessage = null)
            microsoftAuthService.refreshAccountTokens(active)
                .onSuccess { refreshed ->
                    val updated = _msAuthState.value.accounts.map {
                        if (it.uuid == refreshed.uuid) refreshed else it
                    }
                    tokenVault.saveMinecraftAccounts(updated, refreshed.uuid)
                    _msAuthState.value = _msAuthState.value.copy(
                        isBusy = false,
                        accounts = updated,
                        statusMessage = "Refreshed Microsoft & Minecraft session for ${refreshed.username}"
                    )
                    showToast("Session tokens refreshed securely")
                }
                .onFailure { err ->
                    _msAuthState.value = _msAuthState.value.copy(
                        isBusy = false,
                        errorMessage = err.localizedMessage ?: "Token refresh failed. Please sign in again."
                    )
                }
        }
    }

    fun removeMicrosoftAccount(uuid: String) {
        val remaining = _msAuthState.value.accounts.filterNot { it.uuid == uuid }
        val nextActive = remaining.firstOrNull()?.uuid
        tokenVault.saveMinecraftAccounts(remaining, nextActive)
        _msAuthState.value = _msAuthState.value.copy(
            accounts = remaining,
            activeAccountUuid = nextActive,
            statusMessage = "Removed Microsoft account from encrypted Keystore vault."
        )
        viewModelScope.launch {
            val next = remaining.firstOrNull()
            repository.updateLinkedMinecraftMeta(currentUserId, next?.username.orEmpty(), next?.uuid.orEmpty())
        }
    }

    // --- LAUNCHER VERSIONS, PROFILES & PRE-FLIGHT DIAGNOSTICS ---

    fun refreshMojangVersions(includeSnapshots: Boolean) {
        viewModelScope.launch {
            _mojangVersions.value = UiState.Loading
            metadataService.fetchMojangVersions(includeSnapshots)
                .onSuccess { list ->
                    _mojangVersions.value = UiState.Success(list)
                    list.firstOrNull()?.let { fetchVersionDetails(it) }
                }
                .onFailure { err ->
                    _mojangVersions.value = UiState.Error(err.localizedMessage ?: "Could not reach piston-meta.mojang.com")
                }
        }
    }

    fun fetchVersionDetails(entry: MinecraftVersionEntry) {
        viewModelScope.launch {
            metadataService.fetchVersionDetail(entry.url).onSuccess { detail ->
                _selectedVersionDetail.value = detail
            }
        }
    }

    fun fetchModLoaderVersions(loader: String, mcVersion: String) {
        viewModelScope.launch {
            metadataService.fetchLoaderVersions(loader, mcVersion)
                .onSuccess { _loaderVersions.value = it }
                .onFailure { _loaderVersions.value = emptyList() }
        }
    }

    fun selectProfile(profileId: String) {
        _selectedProfileId.value = profileId
    }

    fun saveLauncherProfile(profile: LauncherProfile) {
        viewModelScope.launch {
            repository.saveLauncherProfile(profile)
                .onSuccess { id ->
                    _selectedProfileId.value = id
                    showToast("Saved launcher profile '${profile.name}'")
                }
                .onFailure { err ->
                    showToast("Failed to save profile: ${err.localizedMessage}")
                }
        }
    }

    fun deleteLauncherProfile(profileId: String) {
        viewModelScope.launch {
            repository.deleteLauncherProfile(profileId)
                .onSuccess { showToast("Deleted launcher profile") }
                .onFailure { showToast("Delete failed: ${it.localizedMessage}") }
        }
    }

    fun runLaunchPreFlight(profile: LauncherProfile) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val realTelemetry = deviceInspector.readRealTelemetry()
        _telemetry.value = realTelemetry
        val activeMc = _msAuthState.value.activeAccount
        val versionDetail = _selectedVersionDetail.value

        val logs = mutableListOf<String>()
        logs += "[$ts] [NEXVORO/PREFLIGHT] Initializing launch diagnostics for '${profile.name}'"
        logs += "[$ts] [PROFILE] MC ${profile.minecraftVersion} | Loader: ${profile.modLoader} ${profile.loaderVersion.ifBlank { "(default)" }} | Renderer: ${profile.renderer}"
        logs += "[$ts] [HARDWARE] Device ABI: ${realTelemetry.abiArchitecture} | Cores: ${realTelemetry.cpuCores} | Free RAM: ${realTelemetry.availableRamMb}MB / ${realTelemetry.totalRamMb}MB"

        if (profile.ramMb > realTelemetry.safeMaxLauncherRamMb) {
            logs += "[$ts] [WARN] Allocated RAM (${profile.ramMb}MB) exceeds recommended Android safety cap (${realTelemetry.safeMaxLauncherRamMb}MB). Lower RAM to prevent LMK crashes."
        } else {
            logs += "[$ts] [OK] Memory budget verified: -Xms512M -Xmx${profile.ramMb}M within Android safe limit."
        }

        if (activeMc == null || !activeMc.ownsMinecraftJava) {
            logs += "[$ts] [BLOCKED] Official Microsoft authentication + Minecraft: Java Edition ownership is required before launching online sessions. Never bypassed."
        } else {
            val expired = System.currentTimeMillis() >= activeMc.mcTokenExpiresAtEpochMs
            logs += if (expired) {
                "[$ts] [WARN] Minecraft token expired for ${activeMc.username}. Tap 'Refresh Session' in Hub -> Microsoft Account."
            } else {
                "[$ts] [OK] Verified Java Ownership: ${activeMc.username} (UUID: ${activeMc.uuid.take(8)}...)"
            }
        }

        if (versionDetail != null) {
            logs += "[$ts] [MANIFEST] Official Mojang client JAR SHA-1: ${versionDetail.clientJarSha1.take(12)}... (${versionDetail.clientJarSizeBytes / (1024 * 1024)} MB) | Required Java ${versionDetail.requiredJavaMajor}"
            if (profile.javaVersion < versionDetail.requiredJavaMajor) {
                logs += "[$ts] [WARN] Profile Java ${profile.javaVersion} is older than Mojang required Java ${versionDetail.requiredJavaMajor}."
            }
        } else {
            logs += "[$ts] [INFO] Version manifest queued from piston-meta.mojang.com for ${profile.minecraftVersion}."
        }

        logs += "[$ts] [CONTROLS] Loaded touch control layout '${profile.touchControlLayout}' | Scale ${profile.resolutionScale}%"
        logs += "[$ts] [JVM FLAGS] -Xmx${profile.ramMb}M ${profile.jvmArgs}"
        logs += "[$ts] [PLAY POLICY NOTICE] Google Play System Integrity policy prohibits apps distributed on Play Store from downloading & executing external JRE/LWJGL .so/.jar binaries at runtime (Dynamic Code Loading). This Play-compliant build validates official Mojang manifests, Microsoft ownership, mods, controls, and launch arguments. Full native JVM execution requires an external AArch64 OpenJDK + LWJGL sideloaded runtime build."

        _launchLogs.value = logs
        showToast("Launch pre-flight report generated (${logs.size} lines)")
    }

    fun buildLaunchLogText(): String = _launchLogs.value.joinToString("\n")

    fun refreshInstalledEngineFiles() {
        _installedVersions.value = gameEngineManager.listInstalledGameVersions()
        _installedMods.value = gameEngineManager.listInstalledFiles("mods")
        _installedResourcePacks.value = gameEngineManager.listInstalledFiles("resourcepacks")
        _installedShaderPacks.value = gameEngineManager.listInstalledFiles("shaderpacks")
        _installedServerJars.value = gameEngineManager.listInstalledFiles("servers")
        _nativeEngines.value = gameEngineManager.detectNativeJavaEngines()
    }

    fun installMojangClientFiles(versionEntry: MinecraftVersionEntry) {
        viewModelScope.launch {
            gameEngineManager.installMojangClientVersion(versionEntry)
                .onSuccess { installed ->
                    refreshInstalledEngineFiles()
                    showToast("Downloaded & SHA-1 verified Minecraft ${installed.versionId} (${installed.jarSizeBytes / (1024 * 1024)} MB)")
                }
                .onFailure { err ->
                    showToast("Game download failed: ${err.localizedMessage ?: "Network error"}")
                }
        }
    }

    fun getNativeEngineLaunchIntent(packageName: String) = gameEngineManager.getLaunchIntentForEngine(packageName)

    fun installModrinthFile(project: ModrinthProject, mcVersion: String?, modLoader: String?) {
        viewModelScope.launch {
            gameEngineManager.installModrinthProject(project, mcVersion, modLoader)
                .onSuccess { installed ->
                    refreshInstalledEngineFiles()
                    showToast("Installed ${installed.name} (${installed.sizeBytes / 1024} KB)")
                }
                .onFailure { err ->
                    showToast("Modrinth install failed: ${err.localizedMessage ?: "Unavailable"}")
                }
        }
    }

    fun deleteInstalledEngineFile(path: String) {
        if (gameEngineManager.deleteInstalledFile(path)) {
            refreshInstalledEngineFiles()
            showToast("Deleted file from device storage")
        }
    }

    fun downloadServerJarFiles(cfg: LocalServerConfig) {
        viewModelScope.launch {
            val props = generateServerPropertiesText(cfg)
            gameEngineManager.downloadServerSoftwareJar(cfg.software, cfg.minecraftVersion, props, cfg.eulaAccepted)
                .onSuccess { installed ->
                    refreshInstalledEngineFiles()
                    showToast("Downloaded ${installed.name} + server.properties + eula.txt")
                }
                .onFailure { err ->
                    showToast("Server JAR download failed: ${err.localizedMessage ?: "Network error"}")
                }
        }
    }

    fun requestHubSection(section: String) {
        _hubSectionRequest.value = section
    }

    fun consumeHubSectionRequest() {
        _hubSectionRequest.value = null
    }

    fun refreshApkSummary() {
        _apkSummary.value = apkExporter.readApkPackageSummary()
    }

    fun exportInstalledApkToUri(destUri: Uri) {
        viewModelScope.launch {
            _isExportingApk.value = true
            apkExporter.exportApkToUri(destUri)
                .onSuccess { bytes ->
                    val mb = String.format("%.1f", bytes / (1024.0 * 1024.0))
                    showToast("Saved ${_apkSummary.value.suggestedFileName} ($mb MB). Open ZArchiver -> Download -> Install!")
                }
                .onFailure { err ->
                    showToast("APK export failed: ${err.localizedMessage ?: "Permission denied"}")
                }
            _isExportingApk.value = false
        }
    }

    fun prepareApkShareIntent(onReady: (Intent) -> Unit) {
        viewModelScope.launch {
            _isExportingApk.value = true
            apkExporter.prepareShareableApkUri()
                .onSuccess { uri ->
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/vnd.android.package-archive"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, _apkSummary.value.suggestedFileName)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    onReady(Intent.createChooser(sendIntent, "Share ${_apkSummary.value.suggestedFileName}"))
                }
                .onFailure { err ->
                    showToast("Could not prepare APK share: ${err.localizedMessage ?: "Unavailable"}")
                }
            _isExportingApk.value = false
        }
    }

    // --- MULTIPLAYER SERVERS & REAL TCP SLP PING ---

    fun pingServer(host: String, port: Int) {
        val key = "${host.trim().lowercase()}:$port"
        viewModelScope.launch {
            _serverPingMap.value = _serverPingMap.value + (key to ServerPingStatus(
                checked = false,
                online = false,
                verificationSource = "Pinging..."
            ))
            val status = serverPinger.pingJavaServer(host, port)
            _serverPingMap.value = _serverPingMap.value + (key to status)
        }
    }

    fun saveMultiplayerServer(server: SavedServer) {
        viewModelScope.launch {
            repository.saveServer(server)
                .onSuccess {
                    showToast("Saved server '${server.name}'")
                    pingServer(server.address, server.port.toInt())
                }
                .onFailure { showToast("Could not save server: ${it.localizedMessage}") }
        }
    }

    fun deleteMultiplayerServer(serverId: String) {
        viewModelScope.launch {
            repository.deleteServer(serverId)
                .onSuccess { showToast("Server removed") }
                .onFailure { showToast("Delete failed: ${it.localizedMessage}") }
        }
    }

    // --- MODS, RESOURCE PACKS, SHADERS & BACKUP ---

    fun searchModrinthCatalog(query: String, projectType: String, mcVersion: String?, modLoader: String?) {
        viewModelScope.launch {
            _modrinthResults.value = UiState.Loading
            metadataService.searchModrinth(query, projectType, mcVersion, modLoader)
                .onSuccess { _modrinthResults.value = UiState.Success(it) }
                .onFailure { _modrinthResults.value = UiState.Error(it.localizedMessage ?: "Modrinth search failed") }
        }
    }

    fun importLocalPack(uri: Uri, packType: String) {
        val activeProf = (profiles.value as? UiState.Success)?.data?.let { list ->
            list.firstOrNull { it.id == _selectedProfileId.value } ?: list.firstOrNull()
        }
        viewModelScope.launch {
            deviceInspector.inspectImportedArchive(uri, packType, activeProf)
                .onSuccess { entry ->
                    _importedPacks.value = listOf(entry) + _importedPacks.value
                    showToast(
                        if (entry.compatibilityWarning != null) "Imported '${entry.displayName}' with compatibility warning"
                        else "Imported '${entry.displayName}' (${entry.detectedLoader})"
                    )
                }
                .onFailure { showToast("Failed to inspect archive: ${it.localizedMessage}") }
        }
    }

    fun removeImportedPack(id: String) {
        _importedPacks.value = _importedPacks.value.filterNot { it.id == id }
    }

    fun createBackupJson(): String {
        val pList = (profiles.value as? UiState.Success)?.data.orEmpty()
        val sList = (savedServers.value as? UiState.Success)?.data.orEmpty()
        return deviceInspector.exportBackupJson(pList, sList)
    }

    fun restoreFromBackupJson(json: String) {
        viewModelScope.launch {
            deviceInspector.parseBackupJson(json)
                .onSuccess { (restoredProfiles, restoredServers) ->
                    var count = 0
                    restoredProfiles.forEach { if (repository.saveLauncherProfile(it).isSuccess) count++ }
                    restoredServers.forEach { if (repository.saveServer(it).isSuccess) count++ }
                    showToast("Restored $count items from Nexvoro backup")
                }
                .onFailure { showToast("Restore failed: ${it.localizedMessage}") }
        }
    }

    // --- LOCAL / REMOTE SERVER MANAGER & REAL RCON CONSOLE ---

    fun refreshDeviceTelemetry() {
        _telemetry.value = deviceInspector.readRealTelemetry()
    }

    fun fetchServerSoftwareBuilds(software: String) {
        viewModelScope.launch {
            metadataService.fetchServerSoftwareBuilds(software)
                .onSuccess { _serverBuilds.value = it }
                .onFailure { showToast("Could not query $software API: ${it.localizedMessage}") }
        }
    }

    fun saveLocalServerConfig(cfg: LocalServerConfig) {
        viewModelScope.launch {
            repository.saveLocalServerConfig(cfg)
                .onSuccess { showToast("Saved server configuration '${cfg.name}'") }
                .onFailure { showToast("Save failed: ${it.localizedMessage}") }
        }
    }

    fun deleteLocalServerConfig(id: String) {
        viewModelScope.launch {
            repository.deleteLocalServerConfig(id)
                .onSuccess { showToast("Deleted server config") }
                .onFailure { showToast("Delete failed: ${it.localizedMessage}") }
        }
    }

    fun sendRconCommand(host: String, port: Int, password: String, command: String) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        viewModelScope.launch {
            _rconBusy.value = true
            _rconConsoleLines.value = (_rconConsoleLines.value + "[$ts] > /$command").takeLast(80)
            serverPinger.executeRconCommand(host, port, password, command)
                .onSuccess { output ->
                    _rconConsoleLines.value = (_rconConsoleLines.value + "[$ts] [SERVER] $output").takeLast(80)
                }
                .onFailure { err ->
                    _rconConsoleLines.value = (_rconConsoleLines.value + "[$ts] [RCON ERROR] ${err.localizedMessage ?: "Connection failed"}").takeLast(80)
                }
            _rconBusy.value = false
        }
    }

    fun generateServerPropertiesText(cfg: LocalServerConfig): String = buildString {
        appendLine("# Generated by Nexvoro Launcher — ${cfg.software} ${cfg.minecraftVersion}")
        appendLine("motd=${cfg.motd}")
        appendLine("server-port=${cfg.port}")
        appendLine("max-players=${cfg.maxPlayers}")
        appendLine("gamemode=${cfg.gamemode}")
        appendLine("difficulty=${cfg.difficulty}")
        appendLine("online-mode=${cfg.onlineMode}")
        appendLine("enable-rcon=true")
        appendLine("rcon.port=${cfg.rconPort}")
        appendLine("rcon.password=CHANGE_THIS_STRONG_PASSWORD")
        appendLine("view-distance=8")
        appendLine("simulation-distance=6")
        appendLine("pvp=true")
    }

    fun generateAikarStartupCommand(cfg: LocalServerConfig): String {
        val jarName = "${cfg.software.lowercase()}-${cfg.minecraftVersion}.jar"
        return "java -Xms${cfg.ramMb}M -Xmx${cfg.ramMb}M -XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:MaxGCPauseMillis=200 -XX:+UnlockExperimentalVMOptions -XX:+DisableExplicitGC -XX:G1NewSizePercent=30 -XX:G1MaxNewSizePercent=40 -jar $jarName --nogui"
    }

    // --- 24-HOUR NEXVORO ACCESS TOKENS ---

    fun issueDailyAccessToken(label: String) {
        val settings = (globalSettings.value as? UiState.Success)?.data
        if (settings != null && !settings.allowNewTokens) {
            showToast("Token issuance is currently paused by Super Admin.")
            return
        }
        viewModelScope.launch {
            repository.issueDailyAccessToken(label)
                .onSuccess { (rawToken, record) ->
                    tokenVault.saveSecret(SecureTokenVault.KEY_DAILY_ACCESS_TOKEN, rawToken)
                    showToast("Issued 24h token ${record.tokenPrefix} (stored encrypted in Android Keystore)")
                }
                .onFailure { err ->
                    showToast("Could not issue token: ${err.localizedMessage}")
                }
        }
    }

    fun revokeAccessToken(tokenId: String, isAdminAction: Boolean = false) {
        viewModelScope.launch {
            repository.revokeAccessToken(tokenId)
                .onSuccess {
                    if (isAdminAction) {
                        repository.writeAuditLog("REVOKE_ACCESS_TOKEN", tokenId, "Super Admin revoked token $tokenId")
                    }
                    showToast("Access token revoked server-side")
                }
                .onFailure { showToast("Revoke failed: ${it.localizedMessage}") }
        }
    }

    fun getLocalEncryptedTokenPreview(): String? {
        val raw = tokenVault.readSecret(SecureTokenVault.KEY_DAILY_ACCESS_TOKEN) ?: return null
        return if (raw.length > 14) "${raw.take(10)}••••${raw.takeLast(4)}" else "••••"
    }

    fun isDiscordClientIdConfigured(): Boolean {
        val cid = BuildConfig.DISCORD_CLIENT_ID.trim()
        return cid.isNotBlank() && cid != "CONFIGURE_IN_AISTUDIO_SECRETS"
    }

    fun buildDiscordOAuthUrl(): String? {
        if (!isDiscordClientIdConfigured()) return null
        val cid = BuildConfig.DISCORD_CLIENT_ID.trim()
        return "https://discord.com/api/oauth2/authorize?client_id=$cid&response_type=code&scope=identify%20guilds"
    }

    // --- SUPER ADMIN ACTIONS ---

    fun adminToggleUserSuspension(account: UserAccount) {
        val nextStatus = if (account.accountStatus == "ACTIVE") "SUSPENDED" else "ACTIVE"
        viewModelScope.launch {
            repository.adminUpdateUserStatus(account.userId, nextStatus, account.role)
                .onSuccess { showToast("Account ${account.displayName} set to $nextStatus") }
                .onFailure { showToast("Admin update failed: ${it.localizedMessage}") }
        }
    }

    fun adminPublishAnnouncement(title: String, message: String, priority: String) {
        viewModelScope.launch {
            repository.adminPublishAnnouncement(title, message, priority, active = true)
                .onSuccess { showToast("Announcement published live") }
                .onFailure { showToast("Publish failed: ${it.localizedMessage}") }
        }
    }

    fun adminToggleAnnouncement(announcement: Announcement) {
        viewModelScope.launch {
            repository.adminToggleAnnouncement(announcement.id, !announcement.active)
                .onSuccess { showToast("Updated announcement visibility") }
                .onFailure { showToast("Update failed: ${it.localizedMessage}") }
        }
    }

    fun adminDeleteAnnouncement(announcementId: String) {
        viewModelScope.launch {
            repository.adminDeleteAnnouncement(announcementId)
                .onSuccess { showToast("Announcement deleted") }
                .onFailure { showToast("Delete failed: ${it.localizedMessage}") }
        }
    }

    fun adminUpdateGlobalSettings(settings: AppSettings) {
        viewModelScope.launch {
            repository.adminSaveGlobalSettings(settings)
                .onSuccess { showToast("Global app settings updated & logged") }
                .onFailure { showToast("Settings update failed: ${it.localizedMessage}") }
        }
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    private fun <T> Flow<T>.toUiStateFlow(tag: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w("NexvoroVM", "Error observing $tag", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $tag"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    override fun onCleared() {
        super.onCleared()
        msPollJob?.cancel()
    }
}

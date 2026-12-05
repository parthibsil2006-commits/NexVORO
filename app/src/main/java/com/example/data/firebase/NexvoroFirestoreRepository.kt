package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.AccessTokenRecord
import com.example.data.model.Announcement
import com.example.data.model.AppSettings
import com.example.data.model.AuditLog
import com.example.data.model.LauncherProfile
import com.example.data.model.LocalServerConfig
import com.example.data.model.SavedServer
import com.example.data.model.UserAccount
import com.example.data.security.SecureTokenVault
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date

class NexvoroFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    private fun isBootstrappedAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    suspend fun verifyAdminAuthorization(uid: String): Boolean {
        if (uid.isBlank()) return false
        if (isBootstrappedAdmin()) return true
        return try {
            val snap = db.collection("admins").document(uid).get().await()
            snap.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "admins/$uid")
            false
        }
    }

    suspend fun ensureUserAccountInitialized(): Result<UserAccount> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Not authenticated"))
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val account = snap.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserAccount(id = uid, userId = uid, displayName = user.displayName ?: "Player", email = user.email ?: "")
                Result.success(account)
            } else {
                val safeName = (
                    user.displayName?.takeIf { it.isNotBlank() }
                        ?: user.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
                        ?: user.phoneNumber?.takeIf { it.isNotBlank() }
                        ?: "NexvoroPlayer"
                    ).take(60)
                val safeEmail = (user.email?.takeIf { it.length >= 3 } ?: "$uid@nexvoro.local").take(120)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "role" to "USER",
                    "accountStatus" to "ACTIVE",
                    "discordLinked" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                val created = docRef.get().await()
                    .toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserAccount(id = uid, userId = uid, displayName = safeName, email = safeEmail)
                Result.success(created)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserAccount(uid: String): Flow<UserAccount?> = flow {
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error -> logFlowErrorIfSignedIn(uid, error, OperationType.GET, path) }
        )
    }

    suspend fun updateLinkedMinecraftMeta(uid: String, mcUsername: String, mcUuid: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Refusing cross-user profile update" }
            db.collection("users").document(uid).update(
                mapOf(
                    "minecraftUsername" to mcUsername.take(32),
                    "minecraftUuid" to mcUuid.take(64),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDiscordLinked(uid: String, linked: Boolean): Result<Unit> {
        val path = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Refusing cross-user update" }
            db.collection("users").document(uid).update(
                mapOf(
                    "discordLinked" to linked,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- 24-HOUR DAILY ACCESS TOKENS ---

    fun observeUserAccessTokens(uid: String): Flow<List<AccessTokenRecord>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "accessTokens"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AccessTokenRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowErrorIfSignedIn(uid, error, OperationType.LIST, path) }
        )
    }

    suspend fun issueDailyAccessToken(label: String): Result<Pair<String, AccessTokenRecord>> {
        val path = "accessTokens"
        return try {
            val uid = requireUserId()
            val cleanLabel = label.trim().ifBlank { "Android Device Session" }.take(50)
            val (rawToken, prefix) = SecureTokenVault.generateRandomToken("NXV")
            val tokenHash = SecureTokenVault.sha256Hex(rawToken)
            val expiresAtDate = Date(System.currentTimeMillis() + 24L * 60L * 60L * 1000L)
            val expiresAtTs = Timestamp(expiresAtDate)

            val docRef = db.collection(path).document()
            val payload = mapOf(
                "userId" to uid,
                "tokenHash" to tokenHash,
                "tokenPrefix" to prefix,
                "label" to cleanLabel,
                "status" to "ACTIVE",
                "expiresAt" to expiresAtTs,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            val record = AccessTokenRecord(
                id = docRef.id,
                userId = uid,
                tokenHash = tokenHash,
                tokenPrefix = prefix,
                label = cleanLabel,
                status = "ACTIVE",
                expiresAt = expiresAtTs,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            Result.success(rawToken to record)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeAccessToken(tokenId: String): Result<Unit> {
        val path = "accessTokens/$tokenId"
        return try {
            val uid = requireUserId()
            require(tokenId.isNotBlank()) { "Token ID required" }
            db.collection("accessTokens").document(tokenId).update(
                mapOf(
                    "status" to "REVOKED",
                    "revokedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- LAUNCHER PROFILES ---

    fun observeLauncherProfiles(uid: String): Flow<List<LauncherProfile>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/profiles"
        emitAll(
            db.collection("users").document(uid).collection("profiles")
                .snapshots()
                .map { snap ->
                    snap.toObjects(LauncherProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowErrorIfSignedIn(uid, error, OperationType.LIST, path) }
        )
    }

    suspend fun saveLauncherProfile(profile: LauncherProfile): Result<String> {
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("profiles")
            val validLoader = if (profile.modLoader in ALLOWED_LOADERS) profile.modLoader else "FABRIC"
            val validRenderer = if (profile.renderer in ALLOWED_RENDERERS) profile.renderer else "ZINK"
            val safeRam = profile.ramMb.coerceIn(512L, 16384L)
            val safeJava = profile.javaVersion.coerceIn(8L, 25L)
            val safeRes = profile.resolutionScale.coerceIn(50L, 100L)
            val safeName = profile.name.trim().ifBlank { "Nexvoro Profile" }.take(60)
            val safeMc = profile.minecraftVersion.trim().ifBlank { "1.21.4" }.take(32)

            if (profile.id.isBlank()) {
                val docRef = col.document()
                val payload = mapOf(
                    "userId" to uid,
                    "name" to safeName,
                    "minecraftVersion" to safeMc,
                    "modLoader" to validLoader,
                    "loaderVersion" to profile.loaderVersion.take(40),
                    "javaVersion" to safeJava,
                    "ramMb" to safeRam,
                    "resolutionScale" to safeRes,
                    "renderer" to validRenderer,
                    "jvmArgs" to profile.jvmArgs.take(300),
                    "touchControlLayout" to profile.touchControlLayout.take(400),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(docRef.id)
            } else {
                val docRef = col.document(profile.id)
                docRef.update(
                    mapOf(
                        "name" to safeName,
                        "minecraftVersion" to safeMc,
                        "modLoader" to validLoader,
                        "loaderVersion" to profile.loaderVersion.take(40),
                        "javaVersion" to safeJava,
                        "ramMb" to safeRam,
                        "resolutionScale" to safeRes,
                        "renderer" to validRenderer,
                        "jvmArgs" to profile.jvmArgs.take(300),
                        "touchControlLayout" to profile.touchControlLayout.take(400),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(profile.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/profiles")
            Result.failure(e)
        }
    }

    suspend fun deleteLauncherProfile(profileId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(profileId.isNotBlank())
            db.collection("users").document(uid).collection("profiles").document(profileId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}/profiles/$profileId")
            Result.failure(e)
        }
    }

    // --- SAVED MULTIPLAYER SERVERS ---

    fun observeSavedServers(uid: String): Flow<List<SavedServer>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/servers"
        emitAll(
            db.collection("users").document(uid).collection("servers")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SavedServer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowErrorIfSignedIn(uid, error, OperationType.LIST, path) }
        )
    }

    suspend fun saveServer(server: SavedServer): Result<String> {
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("servers")
            val safeName = server.name.trim().ifBlank { "Minecraft Server" }.take(60)
            val safeAddr = server.address.trim().take(120)
            require(safeAddr.isNotBlank()) { "Server address is required" }
            val safePort = server.port.coerceIn(1L, 65535L)
            val safeBedrockPort = server.bedrockPort.coerceIn(1L, 65535L)
            val validCategory = if (server.category in ALLOWED_SERVER_CATEGORIES) server.category else "SURVIVAL"

            if (server.id.isBlank()) {
                val docRef = col.document()
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to safeName,
                        "address" to safeAddr,
                        "port" to safePort,
                        "category" to validCategory,
                        "crossPlaySupported" to server.crossPlaySupported,
                        "bedrockPort" to safeBedrockPort,
                        "notes" to server.notes.take(200),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(docRef.id)
            } else {
                val docRef = col.document(server.id)
                docRef.update(
                    mapOf(
                        "name" to safeName,
                        "address" to safeAddr,
                        "port" to safePort,
                        "category" to validCategory,
                        "crossPlaySupported" to server.crossPlaySupported,
                        "bedrockPort" to safeBedrockPort,
                        "notes" to server.notes.take(200),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(server.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/servers")
            Result.failure(e)
        }
    }

    suspend fun deleteServer(serverId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(serverId.isNotBlank())
            db.collection("users").document(uid).collection("servers").document(serverId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}/servers/$serverId")
            Result.failure(e)
        }
    }

    // --- LOCAL / REMOTE MANAGED SERVER CONFIGS ---

    fun observeLocalServerConfigs(uid: String): Flow<List<LocalServerConfig>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/localServers"
        emitAll(
            db.collection("users").document(uid).collection("localServers")
                .snapshots()
                .map { snap ->
                    snap.toObjects(LocalServerConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowErrorIfSignedIn(uid, error, OperationType.LIST, path) }
        )
    }

    suspend fun saveLocalServerConfig(cfg: LocalServerConfig): Result<String> {
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("localServers")
            val safeSoftware = if (cfg.software in ALLOWED_SERVER_SOFTWARE) cfg.software else "PAPER"
            val safeGamemode = if (cfg.gamemode in ALLOWED_GAMEMODES) cfg.gamemode else "survival"
            val safeDifficulty = if (cfg.difficulty in ALLOWED_DIFFICULTIES) cfg.difficulty else "normal"
            val safeName = cfg.name.trim().ifBlank { "My Java Server" }.take(60)
            val safeMc = cfg.minecraftVersion.trim().ifBlank { "1.21.4" }.take(32)
            val safePort = cfg.port.coerceIn(1024L, 65535L)
            val safePlayers = cfg.maxPlayers.coerceIn(1L, 100L)
            val safeRam = cfg.ramMb.coerceIn(512L, 8192L)
            val safeRconPort = cfg.rconPort.coerceIn(1L, 65535L)

            if (cfg.id.isBlank()) {
                val docRef = col.document()
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to safeName,
                        "software" to safeSoftware,
                        "minecraftVersion" to safeMc,
                        "port" to safePort,
                        "maxPlayers" to safePlayers,
                        "ramMb" to safeRam,
                        "gamemode" to safeGamemode,
                        "difficulty" to safeDifficulty,
                        "onlineMode" to cfg.onlineMode,
                        "rconHost" to cfg.rconHost.trim().take(120),
                        "rconPort" to safeRconPort,
                        "motd" to cfg.motd.take(120),
                        "eulaAccepted" to cfg.eulaAccepted,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(docRef.id)
            } else {
                val docRef = col.document(cfg.id)
                docRef.update(
                    mapOf(
                        "name" to safeName,
                        "software" to safeSoftware,
                        "minecraftVersion" to safeMc,
                        "port" to safePort,
                        "maxPlayers" to safePlayers,
                        "ramMb" to safeRam,
                        "gamemode" to safeGamemode,
                        "difficulty" to safeDifficulty,
                        "onlineMode" to cfg.onlineMode,
                        "rconHost" to cfg.rconHost.trim().take(120),
                        "rconPort" to safeRconPort,
                        "motd" to cfg.motd.take(120),
                        "eulaAccepted" to cfg.eulaAccepted,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(cfg.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/localServers")
            Result.failure(e)
        }
    }

    suspend fun deleteLocalServerConfig(serverId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(serverId.isNotBlank())
            db.collection("users").document(uid).collection("localServers").document(serverId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}/localServers/$serverId")
            Result.failure(e)
        }
    }

    // --- ANNOUNCEMENTS & GLOBAL SETTINGS ---

    fun observeActiveAnnouncements(uid: String): Flow<List<Announcement>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "announcements"
        emitAll(
            db.collection(path)
                .whereEqualTo("active", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Announcement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowErrorIfSignedIn(uid, error, OperationType.LIST, path) }
        )
    }

    fun observeGlobalSettings(uid: String): Flow<AppSettings> = flow {
        if (uid.isBlank()) {
            emit(AppSettings())
            return@flow
        }
        val path = "appSettings/global"
        emitAll(
            db.collection("appSettings").document("global")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(AppSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: AppSettings()
                    } else AppSettings()
                }
                .catch { error -> logFlowErrorIfSignedIn(uid, error, OperationType.GET, path) }
        )
    }

    // --- SUPER ADMIN PANEL OPERATIONS (Enforced server-side by firestore.rules) ---

    fun observeAllUsersForAdmin(adminUid: String): Flow<List<UserAccount>> = flow {
        if (adminUid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowErrorIfSignedIn(adminUid, error, OperationType.LIST, "users") }
        )
    }

    fun observeAllTokensForAdmin(adminUid: String): Flow<List<AccessTokenRecord>> = flow {
        if (adminUid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("accessTokens")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AccessTokenRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowErrorIfSignedIn(adminUid, error, OperationType.LIST, "accessTokens") }
        )
    }

    fun observeAllAnnouncementsForAdmin(adminUid: String): Flow<List<Announcement>> = flow {
        if (adminUid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("announcements")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Announcement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowErrorIfSignedIn(adminUid, error, OperationType.LIST, "announcements") }
        )
    }

    fun observeAuditLogsForAdmin(adminUid: String): Flow<List<AuditLog>> = flow {
        if (adminUid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("auditLogs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowErrorIfSignedIn(adminUid, error, OperationType.LIST, "auditLogs") }
        )
    }

    suspend fun adminUpdateUserStatus(targetUid: String, newStatus: String, newRole: String): Result<Unit> {
        val path = "users/$targetUid"
        return try {
            requireUserId()
            val safeStatus = if (newStatus in listOf("ACTIVE", "SUSPENDED")) newStatus else "ACTIVE"
            val safeRole = if (newRole in listOf("USER", "SUPER_ADMIN")) newRole else "USER"
            db.collection("users").document(targetUid).update(
                mapOf(
                    "accountStatus" to safeStatus,
                    "role" to safeRole,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog("UPDATE_USER_ACCOUNT", targetUid, "Set status=$safeStatus, role=$safeRole")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminPublishAnnouncement(title: String, message: String, priority: String, active: Boolean): Result<Unit> {
        val path = "announcements"
        return try {
            val uid = requireUserId()
            val safePriority = if (priority in listOf("INFO", "UPDATE", "CRITICAL")) priority else "INFO"
            val docRef = db.collection(path).document()
            docRef.set(
                mapOf(
                    "title" to title.trim().ifBlank { "Nexvoro Update" }.take(100),
                    "message" to message.trim().ifBlank { "Announcement details." }.take(500),
                    "priority" to safePriority,
                    "active" to active,
                    "authorUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog("PUBLISH_ANNOUNCEMENT", docRef.id, "Published [$safePriority] ${title.take(60)}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminToggleAnnouncement(announcementId: String, active: Boolean): Result<Unit> {
        val path = "announcements/$announcementId"
        return try {
            requireUserId()
            db.collection("announcements").document(announcementId).update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog("TOGGLE_ANNOUNCEMENT", announcementId, "Set active=$active")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteAnnouncement(announcementId: String): Result<Unit> {
        val path = "announcements/$announcementId"
        return try {
            requireUserId()
            db.collection("announcements").document(announcementId).delete().await()
            writeAuditLog("DELETE_ANNOUNCEMENT", announcementId, "Deleted announcement")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSaveGlobalSettings(settings: AppSettings): Result<Unit> {
        val path = "appSettings/global"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("appSettings").document("global")
            val exists = docRef.get().await().exists()
            val safeMinMc = settings.minMinecraftVersion.trim().ifBlank { "1.20.4" }.take(32)
            val safeJava = settings.recommendedJavaVersion.coerceIn(8L, 25L)
            if (exists) {
                docRef.update(
                    mapOf(
                        "maintenanceMode" to settings.maintenanceMode,
                        "maintenanceMessage" to settings.maintenanceMessage.take(200),
                        "minMinecraftVersion" to safeMinMc,
                        "recommendedJavaVersion" to safeJava,
                        "allowNewTokens" to settings.allowNewTokens,
                        "privacyPolicyUrl" to settings.privacyPolicyUrl.take(300),
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "maintenanceMode" to settings.maintenanceMode,
                        "maintenanceMessage" to settings.maintenanceMessage.take(200),
                        "minMinecraftVersion" to safeMinMc,
                        "recommendedJavaVersion" to safeJava,
                        "allowNewTokens" to settings.allowNewTokens,
                        "privacyPolicyUrl" to settings.privacyPolicyUrl.take(300),
                        "updatedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            writeAuditLog(
                "UPDATE_APP_SETTINGS",
                "global",
                "maintenance=${settings.maintenanceMode}, allowTokens=${settings.allowNewTokens}, minMc=$safeMinMc"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun writeAuditLog(action: String, targetId: String, details: String): Result<Unit> {
        val path = "auditLogs"
        return try {
            val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
            val docRef = db.collection(path).document()
            docRef.set(
                mapOf(
                    "adminUid" to user.uid,
                    "adminEmail" to (user.email?.takeIf { it.length >= 3 } ?: "admin@nexvoro.local").take(120),
                    "action" to action.take(60),
                    "targetId" to targetId.take(128),
                    "details" to details.take(400),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun logFlowErrorIfSignedIn(
        uid: String,
        error: Throwable,
        operationType: OperationType,
        path: String
    ): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "parthib.sil2006@gmail.com"
        private val ALLOWED_LOADERS = setOf("VANILLA", "FABRIC", "FORGE", "NEOFORGE")
        private val ALLOWED_RENDERERS = setOf("GL4ES", "ZINK", "ANGLE", "MOBILEGLUES")
        private val ALLOWED_SERVER_CATEGORIES = setOf("SURVIVAL", "SMP", "MINIGAMES", "CROSSPLAY", "PRIVATE")
        private val ALLOWED_SERVER_SOFTWARE = setOf("PAPER", "PURPUR", "FABRIC")
        private val ALLOWED_GAMEMODES = setOf("survival", "creative", "adventure")
        private val ALLOWED_DIFFICULTIES = setOf("peaceful", "easy", "normal", "hard")
    }
}

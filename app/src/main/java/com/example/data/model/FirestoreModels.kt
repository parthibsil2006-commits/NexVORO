package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: String = "USER",
    val accountStatus: String = "ACTIVE",
    val minecraftUsername: String = "",
    val minecraftUuid: String = "",
    val discordLinked: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AccessTokenRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tokenHash: String = "",
    val tokenPrefix: String = "",
    val label: String = "",
    val status: String = "ACTIVE",
    val expiresAt: Timestamp? = null,
    val revokedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LauncherProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val minecraftVersion: String = "1.21.4",
    val modLoader: String = "FABRIC",
    val loaderVersion: String = "",
    val javaVersion: Long = 21L,
    val ramMb: Long = 2048L,
    val resolutionScale: Long = 85L,
    val renderer: String = "ZINK",
    val jvmArgs: String = "-XX:+UseG1GC -XX:+UnlockExperimentalVMOptions",
    val touchControlLayout: String = "pro_combat_v1",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedServer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val address: String = "",
    val port: Long = 25565L,
    val category: String = "SURVIVAL",
    val crossPlaySupported: Boolean = false,
    val bedrockPort: Long = 19132L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LocalServerConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val software: String = "PAPER",
    val minecraftVersion: String = "1.21.4",
    val port: Long = 25565L,
    val maxPlayers: Long = 10L,
    val ramMb: Long = 2048L,
    val gamemode: String = "survival",
    val difficulty: String = "normal",
    val onlineMode: Boolean = true,
    val rconHost: String = "",
    val rconPort: Long = 25575L,
    val motd: String = "Nexvoro Managed Java Server",
    val eulaAccepted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val priority: String = "INFO",
    val active: Boolean = true,
    val authorUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppSettings(
    @DocumentId val id: String = "",
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "",
    val minMinecraftVersion: String = "1.20.4",
    val recommendedJavaVersion: Long = 21L,
    val allowNewTokens: Boolean = true,
    val privacyPolicyUrl: String = "https://nexvoro.app/privacy",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val adminEmail: String = "",
    val action: String = "",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

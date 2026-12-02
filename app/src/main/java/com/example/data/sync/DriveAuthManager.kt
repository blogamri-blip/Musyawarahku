package com.example.data.sync

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed class DriveAuthOutcome {
    data class Authorized(val accessToken: String) : DriveAuthOutcome()
    data class NeedsResolution(val pendingIntent: PendingIntent) : DriveAuthOutcome()
    data class Error(val message: String) : DriveAuthOutcome()
}

class DriveAuthManager(private val context: Context) {
    private val scopes = listOf(
        Scope("https://www.googleapis.com/auth/drive.file"),
        Scope("https://www.googleapis.com/auth/userinfo.email")
    )

    suspend fun authorizeDrive(): DriveAuthOutcome {
        return try {
            val request = AuthorizationRequest.Builder()
                .setRequestedScopes(scopes)
                .build()

            val result: AuthorizationResult = Identity
                .getAuthorizationClient(context)
                .authorize(request)
                .awaitTask()

            val pendingIntent = result.pendingIntent
            val token = result.accessToken
            when {
                result.hasResolution() && pendingIntent != null -> {
                    DriveAuthOutcome.NeedsResolution(pendingIntent)
                }
                !token.isNullOrBlank() -> {
                    DriveAuthOutcome.Authorized(token)
                }
                else -> {
                    DriveAuthOutcome.Error("Token akses Google Drive tidak tersedia.")
                }
            }
        } catch (e: ApiException) {
            DriveAuthOutcome.Error(mapApiException(e))
        } catch (e: Exception) {
            DriveAuthOutcome.Error(e.localizedMessage ?: "Gagal mengotorisasi Google Drive.")
        }
    }

    fun extractTokenFromIntent(intent: Intent?): Result<String> {
        return try {
            val result = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(intent)
            val token = result.accessToken
            if (!token.isNullOrBlank()) {
                Result.success(token)
            } else {
                Result.failure(IllegalStateException("Izin Google Drive tidak diberikan."))
            }
        } catch (e: ApiException) {
            Result.failure(IllegalStateException(mapApiException(e), e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun mapApiException(e: ApiException): String {
        return when (e.statusCode) {
            16 -> "Proses izin Google Drive dibatalkan."
            10 -> "Konfigurasi OAuth Android (SHA-1/Client ID) belum terdaftar di Google Cloud."
            7 -> "Tidak ada koneksi internet untuk menghubungi layanan Google."
            else -> "Gagal terhubung ke Google Drive (Kode ${e.statusCode})."
        }
    }

    private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { exception ->
            if (cont.isActive) cont.resumeWithException(exception)
        }
        addOnCanceledListener {
            cont.cancel()
        }
    }
}

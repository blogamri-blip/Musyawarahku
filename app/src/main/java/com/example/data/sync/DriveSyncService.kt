package com.example.data.sync

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class DriveSyncService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val fileListAdapter = moshi.adapter(DriveFileListResponse::class.java)
    private val fileDtoAdapter = moshi.adapter(DriveFileDto::class.java)
    private val userInfoAdapter = moshi.adapter(UserInfoResponse::class.java)
    private val meetingPayloadAdapter = moshi.adapter(MeetingBackupPayload::class.java)
    private val membersPayloadAdapter = moshi.adapter(MembersBackupPayload::class.java)

    suspend fun fetchUserEmail(accessToken: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("https://www.googleapis.com/oauth2/v3/userinfo")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body?.string() ?: return@use null
                userInfoAdapter.fromJson(body)?.email
            }
        }.getOrNull()
    }

    suspend fun ensureBackupFolder(
        accessToken: String,
        cachedFolderId: String?
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!cachedFolderId.isNullOrBlank() && verifyFileExists(accessToken, cachedFolderId)) {
                return@runCatching cachedFolderId
            }

            val query = "name = '$BACKUP_FOLDER_NAME' and mimeType = 'application/vnd.google-apps.folder' and trashed = false"
            val encodedQuery = URLEncoder.encode(query, "UTF-8")
            val searchReq = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files?q=$encodedQuery&fields=files(id,name,mimeType)")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            client.newCall(searchReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val existing = fileListAdapter.fromJson(body)?.files?.firstOrNull()
                    if (existing != null) {
                        return@runCatching existing.id
                    }
                } else if (resp.code == 401) {
                    throw DriveUnauthorizedException()
                }
            }

            val folderMeta = JSONObject().apply {
                put("name", BACKUP_FOLDER_NAME)
                put("mimeType", "application/vnd.google-apps.folder")
            }
            val createReq = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files?fields=id,name")
                .header("Authorization", "Bearer $accessToken")
                .post(folderMeta.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(createReq).execute().use { resp ->
                if (resp.code == 401) throw DriveUnauthorizedException()
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Gagal membuat folder Drive (${resp.code}): $body")
                }
                fileDtoAdapter.fromJson(body)?.id
                    ?: throw IllegalStateException("ID folder Google Drive tidak ditemukan.")
            }
        }
    }

    suspend fun uploadOrUpdateJson(
        accessToken: String,
        folderId: String,
        existingFileId: String?,
        fileName: String,
        jsonContent: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val canPatch = !existingFileId.isNullOrBlank() && verifyFileExists(accessToken, existingFileId)
            if (canPatch && existingFileId != null) {
                val patchReq = Request.Builder()
                    .url("https://www.googleapis.com/upload/drive/v3/files/$existingFileId?uploadType=media&fields=id")
                    .header("Authorization", "Bearer $accessToken")
                    .patch(jsonContent.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                client.newCall(patchReq).execute().use { resp ->
                    if (resp.code == 401) throw DriveUnauthorizedException()
                    if (resp.isSuccessful) {
                        return@runCatching existingFileId
                    }
                }
            }

            val metadataJson = JSONObject().apply {
                put("name", fileName)
                put("parents", JSONArray().put(folderId))
                put("mimeType", "application/json")
            }

            val multipartBody = MultipartBody.Builder()
                .setType("multipart/related".toMediaType())
                .addPart(
                    metadataJson.toString()
                        .toRequestBody("application/json; charset=utf-8".toMediaType())
                )
                .addPart(
                    jsonContent
                        .toRequestBody("application/json; charset=utf-8".toMediaType())
                )
                .build()

            val postReq = Request.Builder()
                .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id")
                .header("Authorization", "Bearer $accessToken")
                .post(multipartBody)
                .build()

            client.newCall(postReq).execute().use { resp ->
                if (resp.code == 401) throw DriveUnauthorizedException()
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Upload gagal (${resp.code}): $body")
                }
                fileDtoAdapter.fromJson(body)?.id
                    ?: throw IllegalStateException("Gagal membaca file ID dari Google Drive.")
            }
        }
    }

    suspend fun uploadOrUpdatePdf(
        accessToken: String,
        folderId: String,
        existingFileId: String?,
        fileName: String,
        pdfFile: File
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val canPatch = !existingFileId.isNullOrBlank() && verifyFileExists(accessToken, existingFileId)
            if (canPatch && existingFileId != null) {
                val patchReq = Request.Builder()
                    .url("https://www.googleapis.com/upload/drive/v3/files/$existingFileId?uploadType=media&fields=id")
                    .header("Authorization", "Bearer $accessToken")
                    .patch(pdfFile.asRequestBody("application/pdf".toMediaType()))
                    .build()
                client.newCall(patchReq).execute().use { resp ->
                    if (resp.code == 401) throw DriveUnauthorizedException()
                    if (resp.isSuccessful) {
                        return@runCatching existingFileId
                    }
                }
            }

            val metadataJson = JSONObject().apply {
                put("name", fileName)
                put("parents", JSONArray().put(folderId))
                put("mimeType", "application/pdf")
            }

            val multipartBody = MultipartBody.Builder()
                .setType("multipart/related".toMediaType())
                .addPart(
                    metadataJson.toString()
                        .toRequestBody("application/json; charset=utf-8".toMediaType())
                )
                .addPart(pdfFile.asRequestBody("application/pdf".toMediaType()))
                .build()

            val postReq = Request.Builder()
                .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id")
                .header("Authorization", "Bearer $accessToken")
                .post(multipartBody)
                .build()

            client.newCall(postReq).execute().use { resp ->
                if (resp.code == 401) throw DriveUnauthorizedException()
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Upload PDF gagal (${resp.code}): $body")
                }
                fileDtoAdapter.fromJson(body)?.id
                    ?: throw IllegalStateException("Gagal membaca PDF file ID dari Google Drive.")
            }
        }
    }

    suspend fun findFileIdByName(
        accessToken: String,
        folderId: String,
        fileName: String
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val query = "'$folderId' in parents and name = '$fileName' and trashed = false"
            val encodedQuery = URLEncoder.encode(query, "UTF-8")
            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files?q=$encodedQuery&fields=files(id,name)")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                fileListAdapter.fromJson(body)?.files?.firstOrNull()?.id
            }
        }.getOrNull()
    }

    suspend fun listBackupJsonFiles(
        accessToken: String,
        folderId: String
    ): Result<List<DriveFileDto>> = withContext(Dispatchers.IO) {
        runCatching {
            val query = "'$folderId' in parents and mimeType = 'application/json' and trashed = false"
            val encodedQuery = URLEncoder.encode(query, "UTF-8")
            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files?q=$encodedQuery&fields=files(id,name,mimeType,modifiedTime)&pageSize=100")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                if (resp.code == 401) throw DriveUnauthorizedException()
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Gagal membaca daftar backup Drive (${resp.code}).")
                }
                fileListAdapter.fromJson(body)?.files ?: emptyList()
            }
        }
    }

    suspend fun downloadFileText(accessToken: String, fileId: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.code == 401) throw DriveUnauthorizedException()
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Gagal mengunduh file Drive (${resp.code}).")
                    }
                    body
                }
            }
        }

    fun serializeMeeting(payload: MeetingBackupPayload): String =
        meetingPayloadAdapter.toJson(payload)

    fun deserializeMeeting(json: String): MeetingBackupPayload? =
        runCatching { meetingPayloadAdapter.fromJson(json) }.getOrNull()

    fun serializeMembers(payload: MembersBackupPayload): String =
        membersPayloadAdapter.toJson(payload)

    fun deserializeMembers(json: String): MembersBackupPayload? =
        runCatching { membersPayloadAdapter.fromJson(json) }.getOrNull()

    private fun verifyFileExists(accessToken: String, fileId: String): Boolean {
        val req = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files/$fileId?fields=id,trashed")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use false
                val text = resp.body?.string().orEmpty()
                val json = JSONObject(text)
                !json.optBoolean("trashed", false)
            }
        }.getOrDefault(false)
    }

    class DriveUnauthorizedException : IllegalStateException("Sesi Google Drive kedaluwarsa. Silakan hubungkan ulang.")

    companion object {
        const val BACKUP_FOLDER_NAME = "MusyawarahKu Backup"
        const val MEMBERS_BACKUP_FILE = "anggota_musyawarah.json"
    }
}

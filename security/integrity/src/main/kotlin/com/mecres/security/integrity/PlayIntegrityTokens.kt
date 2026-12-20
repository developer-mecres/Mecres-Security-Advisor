package com.mecres.security.integrity

import android.content.Context
import kotlinx.coroutines.sync.withLock
import com.google.android.play.core.integrity.IntegrityManagerFactory
import com.google.android.play.core.integrity.StandardIntegrityManager
import com.mecres.security.data.IntegrityStore
import kotlinx.coroutines.suspendCancellableCoroutine
import java.time.Instant
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Play Integrity Standard request (section 7). CHECK AT BUILD: cloud project number, that
 * environment details (playProtectVerdict) are enabled in Play Console, and the daily quota.
 */
class PlayIntegrityTokens(private val context: Context, private val cloudProjectNumber: Long) : IntegrityTokens {
    private val providerLock = kotlinx.coroutines.sync.Mutex()
    @Volatile private var provider: StandardIntegrityManager.StandardIntegrityTokenProvider? = null

    override suspend fun token(requestHash: String): String {
        val p = providerLock.withLock { provider ?: prepare().also { provider = it } }
        return suspendCancellableCoroutine { cont ->
            p.request(StandardIntegrityManager.StandardIntegrityTokenRequest.builder().setRequestHash(requestHash).build())
                .addOnSuccessListener { cont.resume(it.token()) }
                .addOnFailureListener { cont.resumeWithException(it) }
        }
    }

    private suspend fun prepare(): StandardIntegrityManager.StandardIntegrityTokenProvider = suspendCancellableCoroutine { cont ->
        IntegrityManagerFactory.createStandard(context)
            .prepareIntegrityToken(StandardIntegrityManager.PrepareIntegrityTokenRequest.builder().setCloudProjectNumber(cloudProjectNumber).build())
            .addOnSuccessListener { cont.resume(it) }
            .addOnFailureListener { cont.resumeWithException(it) }
    }
}

class RoomIntegrityResults(private val store: IntegrityStore) : IntegrityResults {
    override suspend fun latest() = store.latest()?.let { IntegrityResult(it.checkedAt, it.playProtect) }
    override suspend fun save(at: Instant, playProtect: String?, appRecognition: String?) = store.save(at, playProtect, appRecognition)
}

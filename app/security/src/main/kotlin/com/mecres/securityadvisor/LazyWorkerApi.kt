package com.mecres.securityadvisor

import com.mecres.core.network.FeedbackRequest
import com.mecres.core.network.NonceResponse
import com.mecres.core.network.VerdictRequest
import com.mecres.core.network.VerdictResponse
import com.mecres.core.network.WorkerApi

/**
 * Builds the network client on the first call, not when the app starts. The scanner is wired to
 * the Play Protect check, so every background start would otherwise create a client it never uses.
 */
class LazyWorkerApi(create: () -> WorkerApi) : WorkerApi {
    private val real by lazy(create)

    override suspend fun nonce(): NonceResponse = real.nonce()
    override suspend fun verdict(body: VerdictRequest): VerdictResponse = real.verdict(body)
    override suspend fun feedback(token: String, body: FeedbackRequest) = real.feedback(token, body)
}

package com.example.data.remote

import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.CancellableCall
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.io.IOException

class PipePipeDownloaderImpl(
    private val client: OkHttpClient
) : Downloader() {

    private fun buildOkRequest(request: Request): okhttp3.Request {
        val method = request.httpMethod()
        val dataToSend = request.dataToSend()
        val requestBody = when {
            dataToSend != null -> dataToSend.toRequestBody()
            method.equals("POST", ignoreCase = true) || method.equals("PUT", ignoreCase = true) ->
                ByteArray(0).toRequestBody()
            else -> null
        }

        val okBuilder = okhttp3.Request.Builder()
            .method(method, requestBody)
            .url(request.url())

        var hasUserAgent = false
        request.headers().forEach { (key, values) ->
            if (key.equals("User-Agent", ignoreCase = true)) {
                hasUserAgent = true
            }
            okBuilder.removeHeader(key)
            values.forEach { value ->
                okBuilder.addHeader(key, value)
            }
        }
        if (!hasUserAgent) {
            okBuilder.header(
                "User-Agent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"
            )
        }
        return okBuilder.build()
    }

    override fun execute(request: Request): Response {
        client.newCall(buildOkRequest(request)).execute().use { response ->
            if (response.code == 429) {
                throw ReCaptchaException("reCaptcha Challenge requested", request.url())
            }
            val rawBytes = response.body?.bytes() ?: ByteArray(0)
            val bodyString = rawBytes.toString(Charsets.UTF_8)
            val latestUrl = response.request.url.toString()
            return Response(
                response.code,
                response.message,
                response.headers.toMultimap(),
                bodyString,
                rawBytes,
                latestUrl
            )
        }
    }

    override fun executeAsync(request: Request, callback: AsyncCallback): CancellableCall {
        val call = client.newCall(buildOkRequest(request))
        val cancellable = CancellableCall(call)
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                cancellable.setFinished()
                callback.onError(e)
            }

            override fun onResponse(call: Call, response: okhttp3.Response) {
                try {
                    response.use { res ->
                        if (res.code == 429) {
                            callback.onError(ReCaptchaException("reCaptcha Challenge requested", request.url()))
                        } else {
                            val rawBytes = res.body?.bytes() ?: ByteArray(0)
                            val bodyString = rawBytes.toString(Charsets.UTF_8)
                            callback.onSuccess(
                                Response(
                                    res.code,
                                    res.message,
                                    res.headers.toMultimap(),
                                    bodyString,
                                    rawBytes,
                                    res.request.url.toString()
                                )
                            )
                        }
                    }
                } catch (e: Exception) {
                    callback.onError(e)
                } finally {
                    cancellable.setFinished()
                }
            }
        })
        return cancellable
    }
}

package com.mambamusic.app.playback

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import com.mambamusic.app.data.MusicRepo
import com.mambamusic.app.data.NpDownloader
import com.mambamusic.app.data.ResolvedStream
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import java.io.IOException
import java.io.InputStream

/**
 * Lee el audio de YouTube por pedazos (de 1 MB) para que no lo frenen,
 * igual que lo hace NewPipe. Entiende direcciones del tipo mamba://yt/<id>.
 */
class YtDataSource(private val client: OkHttpClient) : BaseDataSource(true) {

    class Factory(private val client: OkHttpClient) : DataSource.Factory {
        override fun createDataSource(): DataSource = YtDataSource(client)
    }

    private class StatusException(val code: Int) : IOException("HTTP $code")

    private var spec: DataSpec? = null
    private var stream: ResolvedStream? = null
    private var position = 0L
    private var end = -1L // fin absoluto (exclusivo); -1 = desconocido
    private var response: Response? = null
    private var body: InputStream? = null
    private var opened = false

    override fun open(dataSpec: DataSpec): Long {
        spec = dataSpec
        transferInitializing(dataSpec)
        val id = MusicRepo.videoIdFromUri(dataSpec.uri)
            ?: throw IOException("Dirección no válida: ${dataSpec.uri}")

        val length = try {
            try {
                start(resolve(id, false), dataSpec)
            } catch (e: StatusException) {
                // La dirección pudo vencer: se pide una nueva una vez.
                closeResponse()
                MusicRepo.forgetStream(id)
                start(MusicRepo.resolveStream(id, forceRefresh = true, avoidDirect = stream?.direct == true), dataSpec)
            }
        } catch (e: IOException) {
            throw e
        } catch (e: Exception) {
            throw IOException(e.message ?: "No se pudo abrir la canción", e)
        }
        opened = true
        transferStarted(dataSpec)
        return length
    }

    private fun resolve(id: String, refresh: Boolean): ResolvedStream =
        MusicRepo.resolveStream(id, forceRefresh = refresh)

    private fun start(s: ResolvedStream, dataSpec: DataSpec): Long {
        stream = s
        position = dataSpec.position
        val length = when {
            dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.length
            s.contentLength > 0 -> (s.contentLength - dataSpec.position).coerceAtLeast(0)
            else -> C.LENGTH_UNSET.toLong()
        }
        end = if (length == C.LENGTH_UNSET.toLong()) -1L else position + length
        if (end < 0 || position < end) openChunk()
        return length
    }

    private fun openChunk() {
        val s = stream ?: throw IOException("Sin audio")
        closeResponse()
        val chunkEnd = if (end > 0) minOf(position + CHUNK, end) else -1L
        if (s.direct) {
            // Cliente ANDROID_VR: GET normal con Range, como VIVI Music.
            val b = Request.Builder().url(s.url)
                .header("User-Agent", s.userAgent ?: NpDownloader.USER_AGENT)
                .header("Accept-Encoding", "identity")
            if (chunkEnd > 0) b.header("Range", "bytes=$position-${chunkEnd - 1}")
            else if (position > 0) b.header("Range", "bytes=$position-")
            val r = client.newCall(b.build()).execute()
            if (!r.isSuccessful) {
                val code = r.code
                r.close()
                throw StatusException(code)
            }
            response = r
            body = r.body?.byteStream()
            return
        }
        var url = s.url
        if (chunkEnd > 0) {
            url += "&range=$position-${chunkEnd - 1}"
        } else if (position > 0) {
            url += "&range=$position-"
        }

        val builder = Request.Builder()
            .url(url)
            .post(POST_BODY.toRequestBody(null))
            .header("Accept-Encoding", "identity")
            .header("TE", "trailers")

        if (YoutubeParsingHelper.isVisionOsStreamingUrl(url)) {
            builder.header("User-Agent", YoutubeParsingHelper.getVisionOsUserAgent(null))
        } else {
            builder.header("User-Agent", NpDownloader.USER_AGENT)
        }
        if (YoutubeParsingHelper.isWebStreamingUrl(url)) {
            builder.header("Origin", "https://www.youtube.com")
            builder.header("Referer", "https://www.youtube.com")
            builder.header("Sec-Fetch-Dest", "empty")
            builder.header("Sec-Fetch-Mode", "cors")
            builder.header("Sec-Fetch-Site", "cross-site")
        }

        val resp = client.newCall(builder.build()).execute()
        if (!resp.isSuccessful) {
            val code = resp.code
            resp.close()
            throw StatusException(code)
        }
        response = resp
        body = resp.body?.byteStream()
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (end >= 0 && position >= end) return C.RESULT_END_OF_INPUT

        var attempt = 0
        while (true) {
            val input = body ?: return C.RESULT_END_OF_INPUT
            val wanted = if (end >= 0) minOf(length.toLong(), end - position).toInt() else length
            val n = input.read(buffer, offset, wanted)
            if (n > 0) {
                position += n
                bytesTransferred(n)
                return n
            }
            // Se acabó este pedazo.
            closeResponse()
            if (end < 0 || position >= end || attempt > 0) return C.RESULT_END_OF_INPUT
            attempt++
            openChunk()
        }
    }

    override fun getUri(): Uri? = spec?.uri

    override fun close() {
        closeResponse()
        if (opened) {
            opened = false
            transferEnded()
        }
        spec = null
    }

    private fun closeResponse() {
        try {
            body?.close()
        } catch (_: IOException) {
        }
        response?.close()
        body = null
        response = null
    }

    companion object {
        private const val CHUNK = 1L shl 20 // 1 MB
        private val POST_BODY = byteArrayOf(0x78, 0)
    }
}

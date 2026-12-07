package com.bayiptv.app

import android.os.Handler
import android.os.Looper
import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors
import java.util.zip.GZIPInputStream

object Net {
    const val UA = "BAYIPTV/2.0 (Android)"

    fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    fun open(link: String): InputStream {
        var current = link
        repeat(6) {
            val c = (URL(current).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 45000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", UA)
            }
            val code = c.responseCode
            if (code in 300..399) {
                val next = c.getHeaderField("Location") ?: throw IOException("HTTP $code")
                c.disconnect()
                current = URL(URL(current), next).toString()
            } else {
                if (code !in 200..299) {
                    c.disconnect()
                    throw IOException("HTTP $code")
                }
                val stream = BufferedInputStream(c.inputStream, 32768)
                stream.mark(2)
                val gzip = stream.read() == 0x1f && stream.read() == 0x8b
                stream.reset()
                return if (gzip) GZIPInputStream(stream, 32768) else stream
            }
        }
        throw IOException("Too many redirects")
    }

    fun text(link: String, limit: Int = 8 * 1024 * 1024): String = open(link).bufferedReader().use { r ->
        val out = StringBuilder()
        val buf = CharArray(8192)
        while (true) {
            val n = r.read(buf)
            if (n < 0) break
            out.append(buf, 0, n)
            if (out.length > limit) throw IOException("Response too large")
        }
        out.toString()
    }
}

object Bg {
    private val pool = Executors.newFixedThreadPool(3)
    private val main = Handler(Looper.getMainLooper())

    private val slowPool = Executors.newSingleThreadExecutor()

    fun <T> run(work: () -> T, done: (Result<T>) -> Unit) = submit(pool, work, done)

    fun <T> slow(work: () -> T, done: (Result<T>) -> Unit) = submit(slowPool, work, done)

    private fun <T> submit(pool: java.util.concurrent.Executor, work: () -> T, done: (Result<T>) -> Unit) {
        pool.execute {
            val result = runCatching(work)
            main.post { done(result) }
        }
    }
}

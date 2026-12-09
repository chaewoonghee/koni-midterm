package com.koni.adapters

import android.content.Context
import android.net.Uri
import com.koni.core.OfflineDocumentPort
import com.koni.core.OfflineWriteResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

class AndroidOfflineDocumentAdapter(context: Context, private val io: CoroutineDispatcher) : OfflineDocumentPort {
    private val resolver = context.applicationContext.contentResolver

    override suspend fun write(uri: String, html: String): OfflineWriteResult = withContext(io) {
        val parsed = runCatching { Uri.parse(uri) }.getOrNull() ?: return@withContext OfflineWriteResult.Failed
        try {
            val output = resolver.openOutputStream(parsed, "w") ?: return@withContext OfflineWriteResult.Failed
            output.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(html)
                writer.flush()
            }
            OfflineWriteResult.Saved
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            runCatching { android.provider.DocumentsContract.deleteDocument(resolver, parsed) }
            OfflineWriteResult.Failed
        }
    }
}

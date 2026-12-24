package com.droiddeck.launcher.stores

import android.content.Context
import android.util.Log
import androidx.compose.runtime.mutableStateMapOf
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

object StoreSizes {
    private const val TAG = "StoreSizes"

    val known = mutableStateMapOf<String, Long>()

    private val sizeRequests = ConcurrentHashMap<String, CompletableFuture<Long?>>()
    private val diskRequests = ConcurrentHashMap<String, CompletableFuture<Long?>>()
    private val pool = Executors.newFixedThreadPool(3, com.droiddeck.launcher.stores.download.DownloadQueue.workerFactory("sizes"))

    fun size(item: CatalogItem): Long = known[item.key] ?: item.sizeBytes

    private val NO_REMOTE_SIZE = setOf(Store.BATTLENET)
    private val settled = mutableStateMapOf<String, Boolean>()

    // A size that can still arrive this session: not known yet, the store can report one, and no lookup came back empty.
    fun coming(item: CatalogItem): Boolean =
        item.accessible && item.sizeBytes <= 0 && item.store !in NO_REMOTE_SIZE && !known.containsKey(item.key) && settled[item.key] != true

    private val caches = ConcurrentHashMap<Store, SizeCache>()
    private fun cache(context: Context, store: Store) = caches.getOrPut(store) { SizeCache.forStore(context.applicationContext.filesDir, store) }

    fun request(context: Context, item: CatalogItem) {
        if (!item.accessible || item.sizeBytes > 0 || known.containsKey(item.key)) return
        resolve(context, item).whenComplete { bytes, _ ->
            StoresState.post { if (bytes != null && bytes > 0) known[item.key] = bytes else settled[item.key] = true }
        }
    }

    fun resolve(context: Context, item: CatalogItem): CompletableFuture<Long?> {
        val available = known[item.key] ?: item.sizeBytes.takeIf { it > 0 }
        if (!item.accessible || item.sizeBytes > 0) return CompletableFuture.completedFuture(available)
        if (available != null) return CompletableFuture.completedFuture(available)
        val app = context.applicationContext
        val version = item.extra["version"].orEmpty()
        return shared(sizeRequests, item.key) {
            CompletableFuture.supplyAsync({
                val cached = cache(app, item.store).get(item.id, version)
                val bytes = cached ?: runCatching { fetch(app, item) }
                    .onFailure { Log.w(TAG, "${item.key}: ${it.javaClass.simpleName}") }
                    .getOrNull()
                bytes?.takeIf { it > 0 }?.also {
                    cache(app, item.store).put(item.id, version, it)
                }
            }, pool).exceptionally { error ->
                Log.w(TAG, "${item.key}: size resolution failed", error)
                null
            }
        }
    }

    internal fun shared(
        requests: ConcurrentHashMap<String, CompletableFuture<Long?>>,
        key: String,
        start: () -> CompletableFuture<Long?>,
    ): CompletableFuture<Long?> {
        var created: CompletableFuture<Long?>? = null
        val shared = requests.computeIfAbsent(key) { CompletableFuture<Long?>().also { created = it } }
        if (created === shared) {
            val source = runCatching(start).getOrElse { failure ->
                CompletableFuture<Long?>().apply { completeExceptionally(failure) }
            }
            source.whenComplete { bytes, error ->
                if (bytes == null) requests.remove(key, shared)
                if (error != null) shared.completeExceptionally(error) else shared.complete(bytes)
            }
        }
        return shared
    }

    val onDisk = mutableStateMapOf<String, Long>()

    fun requestDisk(context: Context, key: String, game: InstalledStoreGame) {
        resolveDisk(context, key, game).thenAccept { bytes ->
            if (bytes != null) StoresState.post { onDisk[key] = bytes }
        }
    }

    fun resolveDisk(context: Context, key: String, game: InstalledStoreGame): CompletableFuture<Long?> {
        onDisk[key]?.let { return CompletableFuture.completedFuture(it) }
        val app = context.applicationContext
        val version = "disk:${game.sidecar.installedAt}:${game.sidecar.installVersion}"
        return shared(diskRequests, key) {
            CompletableFuture.supplyAsync({
                val c = cache(app, game.sidecar.store)
                c.get("disk:${game.sidecar.id}", version)
                    ?: game.folder.walkTopDown().filter { it.isFile && !it.name.startsWith(".droiddeck") }
                        .sumOf { it.length() }.also { c.put("disk:${game.sidecar.id}", version, it) }
            }, pool).thenApply { it.takeIf { bytes -> bytes > 0 } }.exceptionally { error ->
                Log.w(TAG, "$key: disk size resolution failed", error)
                null
            }
        }
    }

    private fun fetch(context: Context, item: CatalogItem): Long = when (item.store) {
        Store.BATTLENET -> 0L
        Store.STEAM -> 0L
    }
}

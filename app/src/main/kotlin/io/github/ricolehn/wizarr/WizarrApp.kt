package io.github.ricolehn.wizarr

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import io.github.ricolehn.wizarr.data.pictures.addPictures
import io.github.ricolehn.wizarr.data.repo.ConnectionManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class WizarrApp : Application(), SingletonImageLoader.Factory {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
        val lifecycle = ProcessLifecycleOwner.get().lifecycle
        lifecycle.addObserver(graph.lock)
        lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) {
                    graph.inFront = true
                }

                override fun onStop(owner: LifecycleOwner) {
                    graph.inFront = false
                    val repository = (graph.connections.state.value as? ConnectionManager.State.Ready)?.repository
                    val accounts = repository?.accounts?.state?.value?.value ?: return
                    graph.scope.launch {
                        graph.watch.seen(repository, accounts)
                        graph.widgetStore.update(repository, graph.settings.settings.first().dismissed)
                    }
                }
            }
        )
        graph.scope.launch { graph.watch.keepScheduled() }
        graph.scope.launch { graph.widgetStore.registerPreview() }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                addPictures()
                add(OkHttpNetworkFetcherFactory(callFactory = { graph.http }))
            }
            .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.2).build() }
            .diskCache {
                DiskCache.Builder().directory(context.cacheDir.resolve("posters")).maxSizeBytes(64L * 1024 * 1024).build()
            }
            .crossfade(220)
            .build()
}

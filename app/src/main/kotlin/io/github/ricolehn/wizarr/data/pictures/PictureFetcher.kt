package io.github.ricolehn.wizarr.data.pictures

import android.graphics.Bitmap
import android.os.Build
import coil3.ComponentRegistry
import coil3.Extras
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.decode.BitmapFactoryDecoder
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.getExtra
import coil3.key.Keyer
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.Options
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.request.transformations
import coil3.size.Scale
import coil3.size.Size
import coil3.toBitmap
import coil3.transform.CircleCropTransformation
import io.github.ricolehn.wizarr.data.model.Picture
import io.github.ricolehn.wizarr.data.model.Place
import java.io.ByteArrayOutputStream
import java.io.IOException
import okio.Buffer
import okio.FileSystem

class NoPicture : IOException("No picture") {
    override fun fillInStackTrace(): Throwable = this
}

private val LoaderKey = Extras.Key<PictureLoader?>(default = null)

fun Picture.request(context: PlatformContext, loader: PictureLoader): ImageRequest.Builder =
    ImageRequest.Builder(context).data(this).placeholderMemoryCacheKey(name).apply { extras[LoaderKey] = loader }

suspend fun Picture.loadBitmap(size: Int, context: PlatformContext, loader: PictureLoader, round: Boolean = false): Bitmap? {
    val request = request(context, loader).size(size).allowHardware(false).memoryCachePolicy(CachePolicy.DISABLED)
    if (round) request.transformations(CircleCropTransformation())
    return (SingletonImageLoader.get(context).execute(request.build()) as? SuccessResult)?.image?.toBitmap()
}

fun ComponentRegistry.Builder.addPictures(): ComponentRegistry.Builder =
    add(Keyer<Picture> { picture, _ -> picture.name }, Picture::class)
        .add(Fetcher.Factory<Picture> { picture, options, loader -> PictureFetcher(picture, options, loader) }, Picture::class)

private class PictureFetcher(private val picture: Picture, private val options: Options, private val loader: ImageLoader) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val asset = picture.places.firstNotNullOfOrNull { place -> (place as? Place.Web)?.url?.takeIf { it.startsWith(ASSETS_PREFIX) } }
        if (asset != null) return toResult(options.context.assets.open(asset.removePrefix(ASSETS_PREFIX)).use { it.readBytes() }, DataSource.DISK)
        val pictureLoader = options.getExtra(LoaderKey) ?: throw NoPicture()
        val found = pictureLoader.get(picture, loader.imageCache(options.context)) as? ImageResult.Found ?: throw NoPicture()
        return toResult(found.bytes, if (found.fromCache) DataSource.DISK else DataSource.NETWORK)
    }

    private fun toResult(bytes: ByteArray, source: DataSource) =
        SourceFetchResult(ImageSource(Buffer().write(bytes), options.fileSystem), mimeType = null, dataSource = source)

    private companion object {
        const val ASSETS_PREFIX = "file:///android_asset/"
    }
}

fun ImageLoader.imageCache(context: PlatformContext): ImageCache = ImageCache(diskCache, memoryCache, { downscale(context, it) })

private suspend fun downscale(context: PlatformContext, bytes: ByteArray): ByteArray {
    val options = Options(context, size = Size(480, 480), scale = Scale.FILL)
    val bitmap = BitmapFactoryDecoder(ImageSource(Buffer().write(bytes), FileSystem.SYSTEM), options).decode().image.toBitmap()
    val format = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
    return ByteArrayOutputStream().also { bitmap.compress(format, 86, it) }.toByteArray()
}

package io.github.dipu69_star.kairox.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.Log
import java.io.ByteArrayOutputStream
import kotlin.math.min

/**
 * Gallery profile-image codec (1.4.4; decode hardened 1.7.4). There is
 * no Firebase Storage in this project, so a gallery-picked avatar/banner
 * is compressed to a small JPEG and stored Base64-encoded on the user's
 * own profile doc (photoData / bannerData, rules v8+). Decoding a stored
 * value is a plain Base64 decode; Coil then loads the ByteArray like any
 * other image model.
 */
fun decodeProfileImage(data: String?): ByteArray? {
    if (data.isNullOrBlank()) return null
    return try {
        Base64.decode(data, Base64.DEFAULT)
    } catch (e: IllegalArgumentException) {
        null
    }
}

/**
 * Outcome of [encodeGalleryImage]. Failures are typed so the UI can tell
 * the user WHAT went wrong (1.7.4 — in 1.7.3 every failure collapsed
 * into one null and one generic "could not use that photo" message,
 * which made a real on-device failure impossible to diagnose).
 */
sealed interface GalleryEncodeResult {
    data class Success(val encoded: String) : GalleryEncodeResult

    data class Failure(val reason: Reason) : GalleryEncodeResult {
        /** Short, specific, user-facing explanation of this failure. */
        val message: String
            get() = when (reason) {
                Reason.UNREADABLE ->
                    "Could not read that photo — please try a different one"
                Reason.TOO_LARGE ->
                    "That photo is too large to use — please try a different one"
                Reason.FAILED ->
                    "Could not use that photo — please try a different one"
            }
    }

    enum class Reason {
        /** The picked image could not be decoded at all (format/stream). */
        UNREADABLE,

        /** It decoded, but never compressed under the size budget. */
        TOO_LARGE,

        /** Anything else (including out-of-memory) while preparing it. */
        FAILED
    }
}

/** Largest power-of-two sample that keeps both dimensions >= [desired]. */
private fun sampleSizeFor(width: Int, height: Int, desiredWidth: Int, desiredHeight: Int): Int {
    var sample = 1
    while (width / (sample * 2) >= desiredWidth && height / (sample * 2) >= desiredHeight) {
        sample *= 2
    }
    return sample
}

/**
 * Decodes the picked [uri] down to roughly the target size, never at
 * full resolution. Two engines are tried, because neither covers every
 * real-world file on every phone (1.7.4):
 *
 * 1. [ImageDecoder] (API 28+) — the platform codec path. It decodes
 *    HEIC/HEIF and AVIF stills that [BitmapFactory] cannot open on some
 *    OEM builds (the 1.7.3 failure on a Vivo: BitmapFactory-only decode
 *    returned null for the picked photo), and it applies EXIF
 *    orientation itself. The software allocator is forced so the result
 *    can always be cropped/scaled afterwards.
 * 2. Sampled [BitmapFactory] — the pre-1.7.4 path, kept as a fallback
 *    for anything ImageDecoder rejects.
 *
 * Returns null only when BOTH engines fail.
 */
private fun decodePickedBitmap(
    context: Context,
    uri: Uri,
    targetWidth: Int,
    targetHeight: Int
): Bitmap? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        try {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            // Aim for ~2x the target: enough headroom for the center
            // crop, bounded memory on huge camera photos.
            val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val sample = sampleSizeFor(
                    info.size.width, info.size.height,
                    targetWidth * 2, targetHeight * 2
                )
                if (sample > 1) decoder.setTargetSampleSize(sample)
            }
            if (decoded.width > 0 && decoded.height > 0) return decoded
            decoded.recycle()
        } catch (t: Throwable) {
            Log.e("ProfileImages", "ImageDecoder failed for picked image", t)
        }
    }

    // BitmapFactory fallback: bounds first, then a sampled decode, so a
    // full-resolution photo is never loaded into memory.
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, bounds)
        } ?: return null
    } catch (t: Throwable) {
        Log.e("ProfileImages", "Bounds decode failed for picked image", t)
        return null
    }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        Log.e(
            "ProfileImages",
            "Bounds decode produced no size (mime=${bounds.outMimeType})"
        )
        return null
    }
    val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, targetWidth, targetHeight)
    }
    return try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, decodeOpts)
        }
    } catch (t: Throwable) {
        Log.e("ProfileImages", "Sampled decode failed for picked image", t)
        null
    }
}

/**
 * Reads [uri] (from the Android Photo Picker — no storage permission is
 * involved), center-crops it to the target aspect, resizes it to at most
 * [targetWidth]x[targetHeight], and JPEG-encodes + Base64-encodes it.
 * Quality and scale step down until the encoded string fits [maxChars].
 * Call on a background dispatcher: this does real decode/encode work.
 */
fun encodeGalleryImage(
    context: Context,
    uri: Uri,
    targetWidth: Int,
    targetHeight: Int,
    maxChars: Int
): GalleryEncodeResult {
    val source = try {
        decodePickedBitmap(context, uri, targetWidth, targetHeight)
    } catch (t: Throwable) {
        Log.e("ProfileImages", "Decode failed for picked image", t)
        null
    } ?: return GalleryEncodeResult.Failure(GalleryEncodeResult.Reason.UNREADABLE)

    try {
        // Center-crop to the target aspect ratio.
        val targetAspect = targetWidth.toFloat() / targetHeight.toFloat()
        val sourceAspect = source.width.toFloat() / source.height.toFloat()
        val cropWidth: Int
        val cropHeight: Int
        if (sourceAspect > targetAspect) {
            cropHeight = source.height
            cropWidth = (cropHeight * targetAspect).toInt().coerceAtLeast(1)
        } else {
            cropWidth = source.width
            cropHeight = (cropWidth / targetAspect).toInt().coerceAtLeast(1)
        }
        val cropX = (source.width - cropWidth) / 2
        val cropY = (source.height - cropHeight) / 2
        val cropped = try {
            Bitmap.createBitmap(source, cropX, cropY, cropWidth, cropHeight)
        } catch (t: Throwable) {
            Log.e("ProfileImages", "Crop failed for picked image", t)
            source.recycle()
            return GalleryEncodeResult.Failure(GalleryEncodeResult.Reason.FAILED)
        }
        if (cropped !== source) source.recycle()

        // Never upscale: scale down to the target, keeping the aspect.
        val baseScale = min(
            1f,
            min(
                targetWidth.toFloat() / cropped.width.toFloat(),
                targetHeight.toFloat() / cropped.height.toFloat()
            )
        )

        // Step quality, then scale, until the Base64 fits the budget.
        val scaleSteps = floatArrayOf(1f, 0.75f, 0.5f, 0.35f)
        val qualitySteps = intArrayOf(80, 70, 60, 50, 40)
        for (scaleStep in scaleSteps) {
            val outWidth = (cropped.width * baseScale * scaleStep).toInt().coerceAtLeast(1)
            val outHeight = (cropped.height * baseScale * scaleStep).toInt().coerceAtLeast(1)
            val scaled = if (outWidth == cropped.width && outHeight == cropped.height) {
                cropped
            } else {
                try {
                    Bitmap.createScaledBitmap(cropped, outWidth, outHeight, true)
                } catch (t: Throwable) {
                    Log.e("ProfileImages", "Scale failed for picked image", t)
                    null
                } ?: continue
            }
            for (quality in qualitySteps) {
                val bytes = ByteArrayOutputStream()
                val ok = try {
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, bytes)
                } catch (t: Throwable) {
                    Log.e("ProfileImages", "JPEG compress failed for picked image", t)
                    false
                }
                if (ok) {
                    val encoded = Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
                    if (encoded.length <= maxChars) {
                        if (scaled !== cropped) scaled.recycle()
                        cropped.recycle()
                        return GalleryEncodeResult.Success(encoded)
                    }
                }
            }
            if (scaled !== cropped) scaled.recycle()
        }
        cropped.recycle()
        return GalleryEncodeResult.Failure(GalleryEncodeResult.Reason.TOO_LARGE)
    } catch (t: Throwable) {
        // Includes OutOfMemoryError: report it, never crash the picker flow.
        Log.e("ProfileImages", "Encoding picked image failed", t)
        return GalleryEncodeResult.Failure(GalleryEncodeResult.Reason.FAILED)
    }
}

package com.focusforge.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import java.io.File
import java.nio.ByteBuffer

/**
 * Lightweight, zero-dependency video trimmer and FocusForge report compositor
 * using Android's MediaMetadataRetriever + MediaCodec + MediaMuxer.
 * Caps trimmed output to [MAX_CLIP_DURATION_MS] (30 seconds).
 */
object VideoTrimmer {
    const val MAX_CLIP_DURATION_MS = 30_000L

    fun getVideoDurationMs(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            durStr?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    fun extractThumbnails(context: Context, uri: Uri, count: Int = 8): List<Bitmap> {
        val retriever = MediaMetadataRetriever()
        val frames = mutableListOf<Bitmap>()
        return try {
            retriever.setDataSource(context, uri)
            val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            if (durMs <= 0L) return emptyList()
            val step = (durMs / count.coerceAtLeast(1)).coerceAtLeast(1L)
            for (i in 0 until count) {
                val timeUs = (i * step) * 1000L
                val bmp = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (bmp != null) {
                    val scaled = Bitmap.createScaledBitmap(bmp, 96, 128, true)
                    if (scaled != bmp) bmp.recycle()
                    frames.add(scaled)
                }
            }
            frames
        } catch (_: Exception) {
            frames
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Trims [sourceUri] to [startMs]..[endMs] (max 30s) and composites [reportOverlay]
     * on top of the video frames so the FocusForge Report appears over the playing video.
     * Falls back to raw [trimVideo] if hardware/software encoding fails.
     */
    fun trimAndOverlayReport(
        context: Context,
        sourceUri: Uri,
        startMs: Long,
        endMs: Long,
        reportOverlay: Bitmap,
        muteOriginalAudio: Boolean = false,
        externalAudioUri: Uri? = null
    ): File? {
        val clampedStartMs = startMs.coerceAtLeast(0L)
        val clampedEndMs = endMs.coerceIn(clampedStartMs + 1000L, clampedStartMs + MAX_CLIP_DURATION_MS)
        val durationMs = clampedEndMs - clampedStartMs

        val outDir = File(context.cacheDir, "shared").apply { mkdirs() }
        val outFile = File(outDir, "focusforge_report_clip_${System.currentTimeMillis()}.mp4")

        val outW = 720
        val outH = 900
        val fps = 15

        val retriever = MediaMetadataRetriever()
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var audioExtractor: MediaExtractor? = null
        var inputSurface: android.view.Surface? = null

        return try {
            retriever.setDataSource(context, sourceUri)

            val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, outW, outH).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, 2_400_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            }

            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            encoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = encoder.createInputSurface()
            encoder.start()

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            // Check optional audio track (external audio takes priority; muteOriginalAudio omits original audio)
            val audioSourceUri = externalAudioUri ?: if (!muteOriginalAudio) sourceUri else null
            var srcAudioTrack = -1
            var audioFormat: MediaFormat? = null
            if (audioSourceUri != null) {
                audioExtractor = MediaExtractor().apply { setDataSource(context, audioSourceUri, null) }
                for (i in 0 until audioExtractor.trackCount) {
                    val fmt = audioExtractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                    if (mime.startsWith("audio/")) {
                        srcAudioTrack = i
                        audioFormat = fmt
                        audioExtractor.selectTrack(i)
                        break
                    }
                }
            }

            val scaledOverlay = Bitmap.createScaledBitmap(reportOverlay, outW, outH, true)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

            val bufferInfo = MediaCodec.BufferInfo()
            var muxerVideoTrack = -1
            var muxerAudioTrack = -1
            var muxerStarted = false

            val totalFrames = ((durationMs * fps) / 1000L).toInt().coerceAtLeast(1)
            val frameStepUs = 1_000_000L / fps

            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) encoder.signalEndOfInputStream()
                while (true) {
                    val outIdx = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)
                    if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        if (!endOfStream) break
                    } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        if (!muxerStarted) {
                            muxerVideoTrack = muxer.addTrack(encoder.outputFormat)
                            if (audioFormat != null) {
                                muxerAudioTrack = muxer.addTrack(audioFormat)
                            }
                            muxer.start()
                            muxerStarted = true
                        }
                    } else if (outIdx >= 0) {
                        val encoded = encoder.getOutputBuffer(outIdx)
                        if (encoded != null && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bufferInfo.size > 0 && muxerStarted) {
                            encoded.position(bufferInfo.offset)
                            encoded.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(muxerVideoTrack, encoded, bufferInfo)
                        }
                        encoder.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                    }
                }
            }

            for (frameIdx in 0 until totalFrames) {
                val ptsUs = frameIdx * frameStepUs
                val srcTimeUs = (clampedStartMs * 1000L) + ptsUs
                val frameBmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        srcTimeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST,
                        outW,
                        outH
                    )
                } else {
                    retriever.getFrameAtTime(srcTimeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                }

                val canvas: Canvas = inputSurface.lockHardwareCanvas()
                try {
                    if (frameBmp != null) {
                        val scale = maxOf(outW.toFloat() / frameBmp.width, outH.toFloat() / frameBmp.height)
                        val sw = frameBmp.width * scale
                        val sh = frameBmp.height * scale
                        val left = (outW - sw) / 2f
                        val top = (outH - sh) / 2f
                        canvas.drawBitmap(frameBmp, null, RectF(left, top, left + sw, top + sh), paint)
                        frameBmp.recycle()
                    }
                    canvas.drawBitmap(scaledOverlay, 0f, 0f, paint)
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }
                drainEncoder(false)
            }
            drainEncoder(true)

            // Mux trimmed audio if present
            if (muxerStarted && audioExtractor != null && srcAudioTrack >= 0 && muxerAudioTrack >= 0) {
                val isExternal = externalAudioUri != null
                val startUs = if (isExternal) 0L else clampedStartMs * 1000L
                val endUs = if (isExternal) durationMs * 1000L else clampedEndMs * 1000L
                val audioBuf = ByteBuffer.allocate(256 * 1024)
                val audioInfo = MediaCodec.BufferInfo()
                audioExtractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                while (true) {
                    audioInfo.offset = 0
                    audioInfo.size = audioExtractor.readSampleData(audioBuf, 0)
                    if (audioInfo.size < 0) break
                    val sampleUs = audioExtractor.sampleTime
                    if (sampleUs > endUs) break
                    if (sampleUs >= startUs) {
                        audioInfo.presentationTimeUs = sampleUs - startUs
                        audioInfo.flags = audioExtractor.sampleFlags
                        muxer.writeSampleData(muxerAudioTrack, audioBuf, audioInfo)
                    }
                    audioExtractor.advance()
                }
            }

            if (scaledOverlay !== reportOverlay) scaledOverlay.recycle()
            outFile
        } catch (_: Exception) {
            outFile.delete()
            trimVideo(context, sourceUri, clampedStartMs, clampedEndMs)
        } finally {
            try { inputSurface?.release() } catch (_: Exception) {}
            try { encoder?.stop() } catch (_: Exception) {}
            try { encoder?.release() } catch (_: Exception) {}
            try { muxer?.stop() } catch (_: Exception) {}
            try { muxer?.release() } catch (_: Exception) {}
            try { audioExtractor?.release() } catch (_: Exception) {}
            try { retriever.release() } catch (_: Exception) {}
        }
    }

    fun trimVideo(
        context: Context,
        sourceUri: Uri,
        startMs: Long,
        endMs: Long
    ): File? {
        val clampedStartUs = startMs.coerceAtLeast(0L) * 1000L
        val clampedEndMs = endMs.coerceIn(startMs + 1000L, startMs + MAX_CLIP_DURATION_MS)
        val clampedEndUs = clampedEndMs * 1000L

        val outDir = File(context.cacheDir, "shared").apply { mkdirs() }
        val outFile = File(outDir, "focusforge_clip_${System.currentTimeMillis()}.mp4")

        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        return try {
            extractor.setDataSource(context, sourceUri, null)
            val trackCount = extractor.trackCount
            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val trackIndexMap = HashMap<Int, Int>()
            var maxBufferSize = 1024 * 1024
            for (i in 0 until trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    extractor.selectTrack(i)
                    val dstIndex = muxer.addTrack(format)
                    trackIndexMap[i] = dstIndex
                    if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        val size = format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
                        if (size > maxBufferSize) maxBufferSize = size
                    }
                }
            }

            if (trackIndexMap.isEmpty()) {
                return null
            }

            muxer.start()
            val buffer = ByteBuffer.allocate(maxBufferSize)
            val bufferInfo = MediaCodec.BufferInfo()
            extractor.seekTo(clampedStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)

            while (true) {
                bufferInfo.offset = 0
                bufferInfo.size = extractor.readSampleData(buffer, 0)
                if (bufferInfo.size < 0) {
                    bufferInfo.size = 0
                    break
                }
                val sampleTimeUs = extractor.sampleTime
                if (sampleTimeUs > clampedEndUs) {
                    break
                }
                if (sampleTimeUs >= clampedStartUs) {
                    bufferInfo.presentationTimeUs = sampleTimeUs - clampedStartUs
                    bufferInfo.flags = extractor.sampleFlags
                    val trackIdx = extractor.sampleTrackIndex
                    val dstTrack = trackIndexMap[trackIdx]
                    if (dstTrack != null) {
                        muxer.writeSampleData(dstTrack, buffer, bufferInfo)
                    }
                }
                extractor.advance()
            }
            outFile
        } catch (_: Exception) {
            outFile.delete()
            null
        } finally {
            try {
                muxer?.stop()
            } catch (_: Exception) {
            }
            try {
                muxer?.release()
            } catch (_: Exception) {
            }
            try {
                extractor.release()
            } catch (_: Exception) {
            }
        }
    }
}

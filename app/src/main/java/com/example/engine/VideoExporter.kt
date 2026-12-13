package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.model.ExportFormat
import com.example.model.StudioProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.sqrt

data class ExportResult(
    val format: ExportFormat,
    val fileName: String,
    val galleryUri: Uri?,
    val shareUri: Uri,
    val localFile: File,
    val publicLocationLabel: String
)

class VideoExporter(private val context: Context) {

    private val exportDir: File by lazy {
        File(context.cacheDir, "exports").apply { mkdirs() }
    }

    suspend fun exportProject(
        project: StudioProject,
        format: ExportFormat,
        playheadSec: Float,
        audioEnvelope: FloatArray,
        exportAspect: com.example.model.AspectRatioMode = project.aspectRatio,
        exportResolution: com.example.model.ExportResolutionPreset = com.example.model.ExportResolutionPreset.FHD_1080P,
        exportFps: Int = project.fps,
        onProgress: (Float, String) -> Unit
    ): Result<ExportResult> = withContext(Dispatchers.Default) {
        runCatching {
            val safeTitle = project.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "VectorAnimation" }
            val timestamp = System.currentTimeMillis() / 1000
            val fileName = "${safeTitle}_$timestamp.${format.extension}"
            val tempOut = File(exportDir, fileName)

            val renderProject = project.copy(
                aspectRatio = exportAspect,
                fps = exportFps.coerceIn(12, 60),
                cameraZoom = 1.0f,
                cameraPanX = 0f,
                cameraPanY = 0f
            )
            val (targetW, targetH) = computeExportDimensions(exportAspect, exportResolution)

            when (format) {
                ExportFormat.MP4_H264_AAC -> {
                    exportMp4Video(renderProject, targetW, targetH, renderProject.fps, exportResolution, tempOut, audioEnvelope, onProgress)
                }
                ExportFormat.WEBM_VP8 -> {
                    exportWebmVideo(renderProject, targetW, targetH, renderProject.fps, tempOut, audioEnvelope, onProgress)
                }
                ExportFormat.PNG_SEQUENCE_ZIP -> {
                    exportPngSequenceZip(renderProject, targetW, targetH, tempOut, audioEnvelope, onProgress)
                }
                ExportFormat.PNG_SINGLE_FRAME -> {
                    exportSinglePngFrame(renderProject, targetW, targetH, tempOut, playheadSec, audioEnvelope, onProgress)
                }
                ExportFormat.AUDIO_M4A_AAC -> {
                    exportAudioM4a(renderProject, tempOut, onProgress)
                }
                ExportFormat.AUDIO_WAV_PCM -> {
                    exportAudioWav(renderProject, tempOut, onProgress)
                }
            }

            onProgress(0.96f, "Saving to device library...")
            val (galleryUri, locationLabel) = saveToMediaStore(tempOut, fileName, format)
            val shareUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                tempOut
            )
            onProgress(1.0f, "Export complete!")
            ExportResult(
                format = format,
                fileName = fileName,
                galleryUri = galleryUri,
                shareUri = shareUri,
                localFile = tempOut,
                publicLocationLabel = locationLabel
            )
        }
    }

    private fun computeExportDimensions(
        aspect: com.example.model.AspectRatioMode,
        resolution: com.example.model.ExportResolutionPreset
    ): Pair<Int, Int> {
        val baseW = aspect.widthPx.toFloat()
        val baseH = aspect.heightPx.toFloat()
        val shortEdge = minOf(baseW, baseH).coerceAtLeast(1f)
        val scale = resolution.shortEdgePx.toFloat() / shortEdge
        val w = (((baseW * scale).toInt() + 8) / 16 * 16).coerceAtLeast(256)
        val h = (((baseH * scale).toInt() + 8) / 16 * 16).coerceAtLeast(256)
        return w to h
    }

    private fun exportMp4Video(
        project: StudioProject,
        width: Int,
        height: Int,
        fps: Int,
        resolution: com.example.model.ExportResolutionPreset,
        outFile: File,
        audioEnvelope: FloatArray,
        onProgress: (Float, String) -> Unit
    ) {
        val totalFrames = (project.durationSec * fps).toInt().coerceAtLeast(fps)

        onProgress(0.05f, "Mixing audio tracks...")
        val mixedPcm = mixProjectAudioPcm(project, sampleRate = 44100)
        val liveEnvelope = if (audioEnvelope.isNotEmpty()) audioEnvelope else computeEnvelopeFromPcm(mixedPcm, 44100, fps)

        val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, 8_000_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val audioFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, 44100, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }

        val videoEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        videoEncoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val inputSurface = videoEncoder.createInputSurface()
        videoEncoder.start()

        val audioEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        audioEncoder.configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        audioEncoder.start()

        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

        var eglHelper: VideoSurfaceEglHelper? = null
        val useEgl = runCatching {
            VideoSurfaceEglHelper(inputSurface, width, height).also { it.init(); eglHelper = it }
            true
        }.getOrDefault(false)

        val frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val frameCanvas = Canvas(frameBitmap)

        var videoTrackIdx = -1
        var audioTrackIdx = -1
        var muxerStarted = false

        val videoBufferInfo = MediaCodec.BufferInfo()
        val audioBufferInfo = MediaCodec.BufferInfo()

        val pendingVideoSamples = mutableListOf<Pair<ByteArray, MediaCodec.BufferInfo>>()
        val pendingAudioSamples = mutableListOf<Pair<ByteArray, MediaCodec.BufferInfo>>()

        try {
            // 1. Encode all Video Frames
            for (frame in 0 until totalFrames) {
                val timeSec = frame / fps.toFloat()
                val amp = if (frame < liveEnvelope.size) liveEnvelope[frame] else 0f

                if (useEgl) {
                    frameCanvas.drawColor(android.graphics.Color.BLACK)
                    StudioStageRenderer.renderFrame(
                        canvas = frameCanvas,
                        project = project,
                        width = width.toFloat(),
                        height = height.toFloat(),
                        timeSec = timeSec,
                        audioAmplitude = amp,
                        context = context,
                        showSelectionOverlay = false,
                        exactForExport = true
                    )
                    val ptsNs = frame * 1_000_000_000L / fps
                    eglHelper?.drawBitmapFrame(frameBitmap, ptsNs)
                } else {
                    val surfCanvas = inputSurface.lockCanvas(null)
                    try {
                        surfCanvas.drawColor(android.graphics.Color.BLACK)
                        StudioStageRenderer.renderFrame(
                            canvas = surfCanvas,
                            project = project,
                            width = width.toFloat(),
                            height = height.toFloat(),
                            timeSec = timeSec,
                            audioAmplitude = amp,
                            context = context,
                            showSelectionOverlay = false,
                            exactForExport = true
                        )
                    } finally {
                        inputSurface.unlockCanvasAndPost(surfCanvas)
                    }
                }

                // Drain available video packets
                while (true) {
                    val outIdx = videoEncoder.dequeueOutputBuffer(videoBufferInfo, 0)
                    if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        videoTrackIdx = muxer.addTrack(videoEncoder.outputFormat)
                    } else if (outIdx >= 0) {
                        val outBuf = videoEncoder.getOutputBuffer(outIdx)
                        if (outBuf != null && videoBufferInfo.size > 0 &&
                            (videoBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                        ) {
                            outBuf.position(videoBufferInfo.offset)
                            outBuf.limit(videoBufferInfo.offset + videoBufferInfo.size)
                            val copy = ByteArray(videoBufferInfo.size)
                            outBuf.get(copy)
                            val infoCopy = MediaCodec.BufferInfo().apply {
                                val normalizedPts = if (useEgl) videoBufferInfo.presentationTimeUs else (pendingVideoSamples.size * 1_000_000L / fps)
                                set(0, copy.size, normalizedPts, videoBufferInfo.flags)
                            }
                            pendingVideoSamples.add(copy to infoCopy)
                        }
                        videoEncoder.releaseOutputBuffer(outIdx, false)
                    } else {
                        break
                    }
                }

                if (frame % 3 == 0) {
                    val progress = 0.08f + 0.65f * (frame.toFloat() / totalFrames)
                    onProgress(progress, "Rendering frame ${frame + 1} / $totalFrames (${resolution.label} @ ${fps}fps)")
                }
            }

            videoEncoder.signalEndOfInputStream()
            var vDone = false
            while (!vDone) {
                val outIdx = videoEncoder.dequeueOutputBuffer(videoBufferInfo, 10_000)
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    if (videoTrackIdx < 0) videoTrackIdx = muxer.addTrack(videoEncoder.outputFormat)
                } else if (outIdx >= 0) {
                    val outBuf = videoEncoder.getOutputBuffer(outIdx)
                    if (outBuf != null && videoBufferInfo.size > 0 &&
                        (videoBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                    ) {
                        outBuf.position(videoBufferInfo.offset)
                        outBuf.limit(videoBufferInfo.offset + videoBufferInfo.size)
                        val copy = ByteArray(videoBufferInfo.size)
                        outBuf.get(copy)
                        val infoCopy = MediaCodec.BufferInfo().apply {
                            val normalizedPts = if (useEgl) videoBufferInfo.presentationTimeUs else (pendingVideoSamples.size * 1_000_000L / fps)
                            set(0, copy.size, normalizedPts, videoBufferInfo.flags)
                        }
                        pendingVideoSamples.add(copy to infoCopy)
                    }
                    videoEncoder.releaseOutputBuffer(outIdx, false)
                    if ((videoBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        vDone = true
                    }
                }
            }

            // 2. Encode all Mixed Audio Samples to AAC
            onProgress(0.76f, "Encoding AAC audio track...")
            encodePcmToAacSamples(audioEncoder, mixedPcm, 44100) { fmt ->
                audioTrackIdx = muxer.addTrack(fmt)
            }.let { pendingAudioSamples.addAll(it) }

            // 3. Mux both Video + Audio cleanly
            if (videoTrackIdx >= 0 && audioTrackIdx >= 0) {
                muxer.start()
                muxerStarted = true
                onProgress(0.88f, "Muxing H.264 + AAC MP4...")

                for ((bytes, info) in pendingVideoSamples) {
                    muxer.writeSampleData(videoTrackIdx, ByteBuffer.wrap(bytes), info)
                }
                for ((bytes, info) in pendingAudioSamples) {
                    muxer.writeSampleData(audioTrackIdx, ByteBuffer.wrap(bytes), info)
                }
            } else {
                throw IllegalStateException("Failed to initialize MP4 muxer tracks")
            }
        } finally {
            eglHelper?.release()
            frameBitmap.recycle()
            runCatching { videoEncoder.stop() }
            runCatching { videoEncoder.release() }
            runCatching { audioEncoder.stop() }
            runCatching { audioEncoder.release() }
            runCatching { inputSurface.release() }
            if (muxerStarted) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }

    private fun exportWebmVideo(
        project: StudioProject,
        width: Int,
        height: Int,
        fps: Int,
        outFile: File,
        audioEnvelope: FloatArray,
        onProgress: (Float, String) -> Unit
    ) {
        val totalFrames = (project.durationSec * fps).toInt().coerceAtLeast(fps)

        val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_VP8, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, 5_000_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_VP8)
        encoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val inputSurface = encoder.createInputSurface()
        encoder.start()

        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM)
        var trackIndex = -1
        var muxerStarted = false

        var eglHelper: VideoSurfaceEglHelper? = null
        val useEgl = runCatching {
            VideoSurfaceEglHelper(inputSurface, width, height).also { it.init(); eglHelper = it }
            true
        }.getOrDefault(false)

        val frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val frameCanvas = Canvas(frameBitmap)
        val bufferInfo = MediaCodec.BufferInfo()
        var writtenFrames = 0

        try {
            for (frame in 0 until totalFrames) {
                val timeSec = frame / fps.toFloat()
                val amp = if (frame < audioEnvelope.size) audioEnvelope[frame] else 0f
                if (useEgl) {
                    frameCanvas.drawColor(android.graphics.Color.BLACK)
                    StudioStageRenderer.renderFrame(frameCanvas, project, width.toFloat(), height.toFloat(), timeSec, amp, context = context, showSelectionOverlay = false, exactForExport = true)
                    eglHelper?.drawBitmapFrame(frameBitmap, frame * 1_000_000_000L / fps)
                } else {
                    val c = inputSurface.lockCanvas(null)
                    try {
                        c.drawColor(android.graphics.Color.BLACK)
                        StudioStageRenderer.renderFrame(c, project, width.toFloat(), height.toFloat(), timeSec, amp, context = context, showSelectionOverlay = false, exactForExport = true)
                    } finally {
                        inputSurface.unlockCanvasAndPost(c)
                    }
                }

                while (true) {
                    val outIdx = encoder.dequeueOutputBuffer(bufferInfo, 0)
                    if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        trackIndex = muxer.addTrack(encoder.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    } else if (outIdx >= 0) {
                        val outBuf = encoder.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0 && muxerStarted &&
                            (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                        ) {
                            if (!useEgl) {
                                bufferInfo.presentationTimeUs = writtenFrames * 1_000_000L / fps
                            }
                            writtenFrames++
                            muxer.writeSampleData(trackIndex, outBuf, bufferInfo)
                        }
                        encoder.releaseOutputBuffer(outIdx, false)
                    } else {
                        break
                    }
                }
                if (frame % 4 == 0) {
                    onProgress(0.1f + 0.8f * (frame.toFloat() / totalFrames), "Encoding WebM VP8 frame ${frame + 1}/$totalFrames")
                }
            }

            encoder.signalEndOfInputStream()
            var done = false
            while (!done) {
                val outIdx = encoder.dequeueOutputBuffer(bufferInfo, 10_000)
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED && !muxerStarted) {
                    trackIndex = muxer.addTrack(encoder.outputFormat)
                    muxer.start()
                    muxerStarted = true
                } else if (outIdx >= 0) {
                    val outBuf = encoder.getOutputBuffer(outIdx)
                    if (outBuf != null && bufferInfo.size > 0 && muxerStarted &&
                        (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                    ) {
                        if (!useEgl) {
                            bufferInfo.presentationTimeUs = writtenFrames * 1_000_000L / fps
                        }
                        writtenFrames++
                        muxer.writeSampleData(trackIndex, outBuf, bufferInfo)
                    }
                    encoder.releaseOutputBuffer(outIdx, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) done = true
                }
            }
        } finally {
            eglHelper?.release()
            frameBitmap.recycle()
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            runCatching { inputSurface.release() }
            if (muxerStarted) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }

    private fun exportPngSequenceZip(
        project: StudioProject,
        width: Int,
        height: Int,
        outFile: File,
        audioEnvelope: FloatArray,
        onProgress: (Float, String) -> Unit
    ) {
        val fps = 15 // 15fps crisp frame sequence keeps ZIP manageable while smooth
        val totalFrames = (project.durationSec * fps).toInt().coerceAtLeast(15)
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            val pngBytes = ByteArrayOutputStream()
            for (f in 0 until totalFrames) {
                val t = f / fps.toFloat()
                val envIdx = (t * 30f).toInt()
                val amp = if (envIdx < audioEnvelope.size) audioEnvelope[envIdx] else 0f
                canvas.drawColor(android.graphics.Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)
                StudioStageRenderer.renderFrame(canvas, project, width.toFloat(), height.toFloat(), t, amp, context = context, showSelectionOverlay = false, exactForExport = true)

                pngBytes.reset()
                bmp.compress(Bitmap.CompressFormat.PNG, 100, pngBytes)
                zos.putNextEntry(ZipEntry(String.format("frame_%04d.png", f + 1)))
                zos.write(pngBytes.toByteArray())
                zos.closeEntry()

                if (f % 3 == 0) {
                    onProgress(0.05f + 0.88f * (f.toFloat() / totalFrames), "Packing PNG frame ${f + 1}/$totalFrames")
                }
            }
        }
        bmp.recycle()
    }

    private fun exportSinglePngFrame(
        project: StudioProject,
        width: Int,
        height: Int,
        outFile: File,
        playheadSec: Float,
        audioEnvelope: FloatArray,
        onProgress: (Float, String) -> Unit
    ) {
        onProgress(0.3f, "Rendering ${width}x${height} PNG snapshot...")
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val envIdx = (playheadSec * 30f).toInt()
        val amp = if (envIdx in audioEnvelope.indices) audioEnvelope[envIdx] else 0f
        StudioStageRenderer.renderFrame(canvas, project, width.toFloat(), height.toFloat(), playheadSec, amp, context = context, showSelectionOverlay = false, exactForExport = true)
        FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        onProgress(0.9f, "PNG snapshot rendered")
    }

    private fun exportAudioM4a(
        project: StudioProject,
        outFile: File,
        onProgress: (Float, String) -> Unit
    ) {
        onProgress(0.2f, "Mixing audio tracks...")
        val pcm = mixProjectAudioPcm(project, 44100)
        val audioFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, 44100, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        codec.configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        codec.start()

        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var trackIdx = -1
        var started = false
        try {
            onProgress(0.55f, "Encoding M4A AAC...")
            val samples = encodePcmToAacSamples(codec, pcm, 44100) { fmt ->
                trackIdx = muxer.addTrack(fmt)
            }
            if (trackIdx >= 0) {
                muxer.start()
                started = true
                for ((bytes, info) in samples) {
                    muxer.writeSampleData(trackIdx, ByteBuffer.wrap(bytes), info)
                }
            }
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            if (started) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }

    private fun exportAudioWav(
        project: StudioProject,
        outFile: File,
        onProgress: (Float, String) -> Unit
    ) {
        onProgress(0.3f, "Mixing lossless 44.1kHz WAV...")
        val pcm = mixProjectAudioPcm(project, 44100)
        val byteLen = pcm.size * 2
        val header = ByteArrayOutputStream(44).apply {
            write("RIFF".toByteArray())
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(36 + byteLen).array())
            write("WAVE".toByteArray())
            write("fmt ".toByteArray())
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(16).array())
            write(ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(1).array())
            write(ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(1).array())
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(44100).array())
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(44100 * 2).array())
            write(ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(2).array())
            write(ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(16).array())
            write("data".toByteArray())
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(byteLen).array())
        }.toByteArray()

        FileOutputStream(outFile).use { out ->
            out.write(header)
            val bb = ByteBuffer.allocate(pcm.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            for (s in pcm) bb.putShort(s)
            out.write(bb.array())
        }
        onProgress(0.9f, "WAV file ready")
    }

    private fun mixProjectAudioPcm(project: StudioProject, sampleRate: Int): ShortArray {
        val totalSamples = (project.durationSec * sampleRate).toInt().coerceAtLeast(sampleRate)
        val mix = FloatArray(totalSamples)
        val voiceRanges = project.audioTracks
            .filter { !it.isBgm && it.isVisible && !it.isMuted && it.durationSec > 0.05f }
            .map { it.startTimeSec to (it.startTimeSec + it.durationSec) }

        for (track in project.audioTracks) {
            if (!track.isVisible || track.isMuted || track.filePath.isBlank() || !File(track.filePath).exists()) continue
            val trackPcm = AudioMixerAndTtsEngine.decodeAudioToMonoPcm(track.filePath, sampleRate)
            if (trackPcm.isEmpty()) continue

            val startSample = (track.startTimeSec * sampleRate).toInt().coerceAtLeast(0)
            val maxSamples = (track.durationSec * sampleRate).toInt().coerceAtLeast(1)
            val trimSamples = (track.trimStartSec * sampleRate).toInt().coerceIn(0, (trackPcm.size - 1).coerceAtLeast(0))
            val spd = track.speed.coerceIn(0.5f, 2.0f)
            val vol = track.volume.coerceIn(0f, 1.5f)
            val fadeInSamples = (track.fadeInSec * sampleRate).toInt().coerceAtLeast(0)
            val fadeOutSamples = (track.fadeOutSec * sampleRate).toInt().coerceAtLeast(0)

            val availSrcSamples = (trackPcm.size - trimSamples).coerceAtLeast(1)
            val limit = if (track.isBgm) {
                minOf(maxSamples, totalSamples - startSample).coerceAtLeast(0)
            } else {
                val maxOutForSrc = (availSrcSamples / spd).toInt()
                minOf(maxOutForSrc, maxSamples, totalSamples - startSample).coerceAtLeast(0)
            }

            for (i in 0 until limit) {
                val dstIdx = startSample + i
                if (dstIdx >= totalSamples) break
                val srcPosF = trimSamples + i * spd
                val srcIdx = if (track.isBgm) {
                    (srcPosF.toInt() % trackPcm.size)
                } else {
                    srcPosF.toInt().coerceIn(0, trackPcm.lastIndex)
                }
                val fadeInGain = if (fadeInSamples > 0 && i < fadeInSamples) i.toFloat() / fadeInSamples else 1f
                val rem = limit - 1 - i
                val fadeOutGain = if (fadeOutSamples > 0 && rem < fadeOutSamples) (rem.coerceAtLeast(0)).toFloat() / fadeOutSamples else 1f
                val dstTimeSec = dstIdx.toFloat() / sampleRate.toFloat()
                val duckMul = if (track.isBgm && track.autoDuckingEnabled) {
                    AudioMixerAndTtsEngine.computeAutoDuckingMultiplier(dstTimeSec, voiceRanges)
                } else {
                    1.0f
                }
                mix[dstIdx] += trackPcm[srcIdx] * vol * fadeInGain * fadeOutGain * duckMul
            }
        }

        for (video in project.videos) {
            if (!video.isVisible || video.isMuted || video.volume <= 0.01f || video.filePath.isBlank() || !File(video.filePath).exists()) continue
            val videoPcm = AudioMixerAndTtsEngine.decodeAudioToMonoPcm(video.filePath, sampleRate)
            if (videoPcm.isEmpty()) continue
            val startSample = (video.startTimeSec * sampleRate).toInt().coerceAtLeast(0)
            val clipDurSec = (video.endTimeSec - video.startTimeSec).coerceAtLeast(0.4f)
            val maxSamples = (clipDurSec * sampleRate).toInt().coerceAtLeast(1)
            val trimSamples = (video.trimStartSec * sampleRate).toInt().coerceIn(0, (videoPcm.size - 1).coerceAtLeast(0))
            val spd = video.speed.coerceIn(0.5f, 2.0f)
            val vol = video.volume.coerceIn(0f, 1.5f)
            val limit = minOf(maxSamples, totalSamples - startSample).coerceAtLeast(0)
            val avail = (videoPcm.size - trimSamples).coerceAtLeast(1)
            for (i in 0 until limit) {
                val dstIdx = startSample + i
                if (dstIdx >= totalSamples) break
                val srcIdx = trimSamples + ((i * spd).toInt() % avail)
                mix[dstIdx] += videoPcm[srcIdx] * vol
            }
        }

        return ShortArray(totalSamples) { i ->
            mix[i].toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun computeEnvelopeFromPcm(pcm: ShortArray, sampleRate: Int, fps: Int): FloatArray {
        val spf = (sampleRate / fps).coerceAtLeast(1)
        val count = (pcm.size / spf).coerceAtLeast(1)
        return FloatArray(count) { f ->
            val start = f * spf
            val end = (start + spf).coerceAtMost(pcm.size)
            var sumSq = 0.0
            for (i in start until end) {
                val n = pcm[i] / 32768.0
                sumSq += n * n
            }
            (sqrt(sumSq / (end - start).coerceAtLeast(1)).toFloat() * 4.5f).coerceIn(0f, 1f)
        }
    }

    private fun encodePcmToAacSamples(
        audioEncoder: MediaCodec,
        pcm: ShortArray,
        sampleRate: Int,
        onFormatReady: (MediaFormat) -> Unit
    ): List<Pair<ByteArray, MediaCodec.BufferInfo>> {
        val results = mutableListOf<Pair<ByteArray, MediaCodec.BufferInfo>>()
        val info = MediaCodec.BufferInfo()
        var cursor = 0
        var eosSent = false
        var outputDone = false
        var formatReported = false
        val chunkSamples = 1024

        while (!outputDone) {
            if (!eosSent) {
                val inIdx = audioEncoder.dequeueInputBuffer(5000)
                if (inIdx >= 0) {
                    val inBuf = audioEncoder.getInputBuffer(inIdx)!!
                    inBuf.clear()
                    if (cursor >= pcm.size) {
                        audioEncoder.queueInputBuffer(
                            inIdx, 0, 0,
                            (pcm.size.toLong() * 1_000_000L) / sampleRate,
                            MediaCodec.BUFFER_FLAG_END_OF_STREAM
                        )
                        eosSent = true
                    } else {
                        val remaining = pcm.size - cursor
                        val count = remaining.coerceAtMost(chunkSamples).coerceAtMost(inBuf.remaining() / 2)
                        val bb = ByteBuffer.allocate(count * 2).order(ByteOrder.LITTLE_ENDIAN)
                        for (i in 0 until count) bb.putShort(pcm[cursor + i])
                        inBuf.put(bb.array())
                        val ptsUs = (cursor.toLong() * 1_000_000L) / sampleRate
                        audioEncoder.queueInputBuffer(inIdx, 0, count * 2, ptsUs, 0)
                        cursor += count
                    }
                }
            }

            val outIdx = audioEncoder.dequeueOutputBuffer(info, 5000)
            if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED && !formatReported) {
                onFormatReady(audioEncoder.outputFormat)
                formatReported = true
            } else if (outIdx >= 0) {
                val outBuf = audioEncoder.getOutputBuffer(outIdx)
                if (outBuf != null && info.size > 0 &&
                    (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                ) {
                    outBuf.position(info.offset)
                    outBuf.limit(info.offset + info.size)
                    val copy = ByteArray(info.size)
                    outBuf.get(copy)
                    val infoCopy = MediaCodec.BufferInfo().apply {
                        set(0, copy.size, info.presentationTimeUs, info.flags)
                    }
                    results.add(copy to infoCopy)
                }
                audioEncoder.releaseOutputBuffer(outIdx, false)
                if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                    outputDone = true
                }
            }
        }
        return results
    }

    private fun saveToMediaStore(
        sourceFile: File,
        fileName: String,
        format: ExportFormat
    ): Pair<Uri?, String> {
        val resolver = context.contentResolver
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val (collection, relativePath) = when (format) {
                ExportFormat.MP4_H264_AAC, ExportFormat.WEBM_VP8 ->
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_MOVIES}/VectorStudio"
                ExportFormat.PNG_SINGLE_FRAME ->
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_PICTURES}/VectorStudio"
                ExportFormat.AUDIO_M4A_AAC, ExportFormat.AUDIO_WAV_PCM ->
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_MUSIC}/VectorStudio"
                ExportFormat.PNG_SEQUENCE_ZIP ->
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_DOWNLOADS}/VectorStudio"
            }

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, format.mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(collection, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(sourceFile).use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri to relativePath
        } else {
            val subDir = when (format) {
                ExportFormat.MP4_H264_AAC, ExportFormat.WEBM_VP8 -> Environment.DIRECTORY_MOVIES
                ExportFormat.PNG_SINGLE_FRAME -> Environment.DIRECTORY_PICTURES
                ExportFormat.AUDIO_M4A_AAC, ExportFormat.AUDIO_WAV_PCM -> Environment.DIRECTORY_MUSIC
                ExportFormat.PNG_SEQUENCE_ZIP -> Environment.DIRECTORY_DOWNLOADS
            }
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(subDir), "VectorStudio").apply { mkdirs() }
            val dest = File(dir, fileName)
            runCatching {
                FileInputStream(sourceFile).use { input ->
                    FileOutputStream(dest).use { output -> input.copyTo(output) }
                }
            }
            Uri.fromFile(dest) to "$subDir/VectorStudio"
        }
    }
}

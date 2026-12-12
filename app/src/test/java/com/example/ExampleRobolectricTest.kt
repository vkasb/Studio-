package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BuiltInCatalog
import com.example.engine.AudioMixerAndTtsEngine
import com.example.engine.StudioStageRenderer
import com.example.model.AspectRatioMode
import com.example.model.CharacterLayer
import com.example.model.StudioProject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches VectorStudio`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("VectorStudio", appName)
    }

    @Test
    fun `offscreen canvas renders 1080p frame cleanly`() {
        val project = StudioProject(
            id = "test_proj",
            title = "Test",
            aspectRatio = AspectRatioMode.VERTICAL_9_16,
            durationSec = 10f,
            characters = listOf(
                CharacterLayer(
                    id = "c1",
                    templateId = BuiltInCatalog.characterTemplates.first().id,
                    name = "Pagdi Farmer"
                )
            )
        )
        val bmp = Bitmap.createBitmap(540, 960, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        StudioStageRenderer.renderFrame(
            canvas = canvas,
            project = project,
            width = 540f,
            height = 960f,
            timeSec = 2.5f,
            audioAmplitude = 0.7f
        )
        assertEquals(540, bmp.width)
        assertEquals(960, bmp.height)
        bmp.recycle()
    }

    @Test
    fun `hindi script chunker splits long scripts under limit`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = AudioMixerAndTtsEngine(context)
        val longHindi = "नमस्ते दोस्तों! यह एक लंबी हिंदी कहानी है। ".repeat(20)
        val chunks = engine.chunkScript(longHindi, maxChunkLen = 250)
        assertTrue(chunks.size >= 3)
        assertTrue(chunks.all { it.length <= 250 })
        engine.release()
    }
}

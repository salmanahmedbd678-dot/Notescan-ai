package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Shader
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.core.app.ApplicationProvider
import com.example.engine.DocumentEdgeDetector
import com.example.engine.EnhancementParams
import com.example.engine.FilterMode
import com.example.engine.ImageEnhancer
import com.example.engine.PerspectiveWarper
import com.example.engine.QuadPoints
import com.example.ui.components.CropInteractiveView
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExampleRobolectricTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("NoteScan AI", appName)
  }

  @Test
  fun `detects normal A4 white paper on dark table and warps accurately`() {
    val bmp = createDocumentScene(
      width = 800,
      height = 1100,
      bgColor = Color.rgb(30, 35, 45),
      paperColor = Color.rgb(245, 245, 245),
      corners = listOf(
        PointF(120f, 140f),
        PointF(680f, 140f),
        PointF(680f, 960f),
        PointF(120f, 960f)
      )
    )

    val result = DocumentEdgeDetector.detectDocument(bmp)
    assertTrue("Expected auto-detection to succeed", result.isAutoDetected)
    assertTrue("Expected convex quad", result.quad.isValidConvexQuad())
    // Corners should be close to normalized (0.15, 0.127) .. (0.85, 0.873)
    assertEquals(0.15f, result.quad.topLeft.x, 0.08f)
    assertEquals(0.127f, result.quad.topLeft.y, 0.08f)
    assertEquals(0.85f, result.quad.bottomRight.x, 0.08f)
    assertEquals(0.873f, result.quad.bottomRight.y, 0.08f)

    val warped = PerspectiveWarper.warpPerspective(bmp, result.quad)
    assertTrue(warped.width > 400)
    assertTrue(warped.height > 600)
  }

  @Test
  fun `detects white paper on light background`() {
    val bmp = createDocumentScene(
      width = 800,
      height = 1000,
      bgColor = Color.rgb(195, 190, 182),
      paperColor = Color.rgb(252, 252, 252),
      corners = listOf(
        PointF(140f, 150f),
        PointF(660f, 150f),
        PointF(660f, 850f),
        PointF(140f, 850f)
      )
    )

    val result = DocumentEdgeDetector.detectDocument(bmp)
    assertTrue(result.isAutoDetected)
    assertTrue(result.quad.isValidConvexQuad())
    assertTrue(result.quad.topLeft.x > 0.08f)
    assertTrue(result.quad.bottomRight.x < 0.92f)
  }

  @Test
  fun `detects rotated tilted document and preserves perspective`() {
    val bmp = createDocumentScene(
      width = 800,
      height = 1000,
      bgColor = Color.rgb(45, 32, 22),
      paperColor = Color.rgb(248, 248, 245),
      corners = listOf(
        PointF(180f, 160f),
        PointF(640f, 220f),
        PointF(580f, 860f),
        PointF(120f, 800f)
      )
    )

    val result = DocumentEdgeDetector.detectDocument(bmp)
    assertTrue(result.isAutoDetected)
    assertTrue(result.quad.isValidConvexQuad())

    val warped = PerspectiveWarper.warpPerspective(bmp, result.quad)
    val enhanced = ImageEnhancer.enhance(warped, EnhancementParams(mode = FilterMode.COLOR))
    assertEquals(warped.width, enhanced.width)
    assertEquals(warped.height, enhanced.height)
  }

  @Test
  fun `detects document with diagonal shadow`() {
    val bmp = createDocumentScene(
      width = 800,
      height = 1000,
      bgColor = Color.rgb(38, 42, 50),
      paperColor = Color.rgb(242, 242, 242),
      corners = listOf(
        PointF(110f, 130f),
        PointF(690f, 130f),
        PointF(690f, 870f),
        PointF(110f, 870f)
      ),
      addShadow = true
    )

    val result = DocumentEdgeDetector.detectDocument(bmp)
    assertTrue(result.isAutoDetected)
    assertTrue(result.quad.isValidConvexQuad())
  }

  @Test
  fun `detects handwritten notebook page without breaking on internal ink`() {
    val bmp = createDocumentScene(
      width = 800,
      height = 1000,
      bgColor = Color.rgb(55, 40, 30),
      paperColor = Color.rgb(250, 249, 244),
      corners = listOf(
        PointF(130f, 120f),
        PointF(670f, 120f),
        PointF(670f, 880f),
        PointF(130f, 880f)
      ),
      addNotebookContent = true
    )

    val result = DocumentEdgeDetector.detectDocument(bmp)
    assertTrue(result.isAutoDetected)
    assertTrue(result.quad.isValidConvexQuad())
    assertTrue(abs(result.quad.topLeft.x - 130f / 800f) < 0.10f)
    assertTrue(abs(result.quad.bottomRight.x - 670f / 800f) < 0.10f)
  }

  @Test
  fun `detects landscape document and preserves landscape aspect ratio`() {
    val bmp = createDocumentScene(
      width = 1100,
      height = 800,
      bgColor = Color.rgb(30, 30, 35),
      paperColor = Color.rgb(246, 246, 246),
      corners = listOf(
        PointF(130f, 110f),
        PointF(970f, 110f),
        PointF(970f, 690f),
        PointF(130f, 690f)
      )
    )

    val result = DocumentEdgeDetector.detectDocument(bmp)
    assertTrue(result.isAutoDetected)
    val warped = PerspectiveWarper.warpPerspective(bmp, result.quad)
    assertTrue("Landscape document should stay wider than tall", warped.width > warped.height)
  }

  @Test
  fun `low confidence featureless image falls back safely to manual crop`() {
    val blank = Bitmap.createBitmap(600, 800, Bitmap.Config.ARGB_8888)
    blank.eraseColor(Color.rgb(128, 128, 128))

    val result = DocumentEdgeDetector.detectDocument(blank)
    assertFalse("Featureless frame must not report confident auto-crop", result.isAutoDetected)
    assertTrue(result.quad.isValidConvexQuad())
    assertTrue(result.quad.area() > 0.80f)
  }

  @Test
  fun `quad validation rejects crossed bowtie shapes and supports 90 degree rotation`() {
    val crossed = QuadPoints(
      topLeft = PointF(0.1f, 0.1f),
      topRight = PointF(0.9f, 0.9f),
      bottomRight = PointF(0.9f, 0.1f),
      bottomLeft = PointF(0.1f, 0.9f)
    )
    assertFalse("Crossed quad must be rejected", crossed.isValidConvexQuad())

    val outOfBounds = QuadPoints(
      topLeft = PointF(-0.1f, 0.1f),
      topRight = PointF(0.9f, 0.1f),
      bottomRight = PointF(0.9f, 0.9f),
      bottomLeft = PointF(0.1f, 0.9f)
    )
    assertFalse("Out-of-bounds quad must be rejected", outOfBounds.isValidConvexQuad())

    val valid = QuadPoints(
      topLeft = PointF(0.2f, 0.1f),
      topRight = PointF(0.8f, 0.1f),
      bottomRight = PointF(0.8f, 0.9f),
      bottomLeft = PointF(0.2f, 0.9f)
    )
    assertTrue(valid.isValidConvexQuad())

    val rotated = valid.rotated90Clockwise()
    assertTrue(rotated.isValidConvexQuad())
    assertEquals(0.1f, rotated.topLeft.x, 0.001f)
    assertEquals(0.2f, rotated.topLeft.y, 0.001f)
  }

  @Test
  fun `manual crop editor handles slow fast and edge corner drags smoothly`() {
    val bmp = Bitmap.createBitmap(400, 600, Bitmap.Config.ARGB_8888)
    bmp.eraseColor(Color.WHITE)
    var latestQuad = QuadPoints.defaultNormalizedQuad(0.1f)

    composeRule.setContent {
      CropInteractiveView(
        bitmap = bmp,
        currentQuad = latestQuad,
        onQuadChanged = { latestQuad = it }
      )
    }

    composeRule.waitForIdle()

    // Perform drag gesture on the crop view near top-left corner toward the outer edge
    composeRule.onRoot().performTouchInput {
      val startX = width * 0.1f
      val startY = height * 0.1f
      swipe(
        start = androidx.compose.ui.geometry.Offset(startX, startY),
        end = androidx.compose.ui.geometry.Offset(0f, 0f),
        durationMillis = 120L
      )
    }
    composeRule.waitForIdle()

    assertTrue("Quad must remain valid convex after edge drag", latestQuad.isValidConvexQuad())
    assertTrue(latestQuad.topLeft.x >= 0f && latestQuad.topLeft.y >= 0f)
  }

  @Test
  fun `fresh repository starts with zero example documents and only shows saved docs`() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = com.example.data.local.AppDatabase.getInstance(context)
    val initialDocs = db.documentDao().getAllDocuments().first()
    assertEquals(0, initialDocs.size)

    // Verify MIGRATION_1_2 deletes leftover sample doc while preserving user-saved docs
    db.documentDao().insertDocument(
      com.example.data.model.DocumentEntity(title = "CS201 & Calc Summary Notes", folder = "Lecture Notes")
    )
    db.documentDao().insertDocument(
      com.example.data.model.DocumentEntity(title = "My Real Physics Notes", folder = "Lecture Notes")
    )
    com.example.data.local.AppDatabase.MIGRATION_1_2.migrate(db.openHelper.writableDatabase)

    val afterMigration = db.documentDao().getAllDocuments().first()
    assertEquals(1, afterMigration.size)
    assertEquals("My Real Physics Notes", afterMigration.first().title)
  }

  @Test
  fun `image enhancer handles all modes cleanly`() {
    val bmp = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
    bmp.eraseColor(Color.rgb(200, 200, 200))
    for (mode in FilterMode.values()) {
      val out = ImageEnhancer.enhance(bmp, EnhancementParams(mode = mode, sharpness = 0.8f))
      assertEquals(200, out.width)
      assertEquals(200, out.height)
    }
  }

  @Test
  fun `batch capture preserves shutter order and rejects duplicate capture tokens`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val vm = com.example.ui.viewmodel.ScanSessionViewModel(app)
    vm.startNewSession(folder = "Lecture Notes")

    val page1 = Bitmap.createBitmap(120, 160, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
    val page2 = Bitmap.createBitmap(140, 160, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.GREEN) }
    val page3 = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLUE) }

    assertTrue(vm.addCapturedImage(page1, proceedToCrop = false, captureToken = "tok_1"))
    assertFalse("Duplicate token must be rejected", vm.addCapturedImage(page1, proceedToCrop = false, captureToken = "tok_1"))
    assertTrue(vm.addCapturedImage(page2, proceedToCrop = false, captureToken = "tok_2"))
    assertTrue(vm.addCapturedImage(page3, proceedToCrop = false, captureToken = "tok_3"))

    val pages = vm.uiState.value.pages
    assertEquals(3, pages.size)
    assertEquals(120, pages[0].rawBitmap.width)
    assertEquals(140, pages[1].rawBitmap.width)
    assertEquals(160, pages[2].rawBitmap.width)
  }

  @Test
  fun `retake replaces targeted page slot in place without altering batch size`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val vm = com.example.ui.viewmodel.ScanSessionViewModel(app)
    vm.startNewSession()

    val p1 = Bitmap.createBitmap(100, 140, Bitmap.Config.ARGB_8888)
    val p2 = Bitmap.createBitmap(110, 140, Bitmap.Config.ARGB_8888)
    val p3 = Bitmap.createBitmap(120, 140, Bitmap.Config.ARGB_8888)
    val replacement = Bitmap.createBitmap(222, 140, Bitmap.Config.ARGB_8888)

    vm.addCapturedImage(p1, proceedToCrop = false, captureToken = "r1")
    vm.addCapturedImage(p2, proceedToCrop = false, captureToken = "r2")
    vm.addCapturedImage(p3, proceedToCrop = false, captureToken = "r3")

    vm.startRetakingPage(1)
    assertEquals(1, vm.uiState.value.retakingPageIndex)
    vm.addCapturedImage(replacement, proceedToCrop = false, captureToken = "r2_new")

    val pages = vm.uiState.value.pages
    assertEquals(3, pages.size)
    assertEquals(null, vm.uiState.value.retakingPageIndex)
    assertEquals(100, pages[0].rawBitmap.width)
    assertEquals(222, pages[1].rawBitmap.width)
    assertEquals(120, pages[2].rawBitmap.width)
  }

  @Test
  fun `discardCameraVisitPages removes only newly added pages and keeps baseline`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val vm = com.example.ui.viewmodel.ScanSessionViewModel(app)
    vm.startNewSession()

    val base1 = Bitmap.createBitmap(100, 140, Bitmap.Config.ARGB_8888)
    val base2 = Bitmap.createBitmap(105, 140, Bitmap.Config.ARGB_8888)
    val extra = Bitmap.createBitmap(199, 140, Bitmap.Config.ARGB_8888)

    vm.addCapturedImage(base1, captureToken = "b1")
    vm.addCapturedImage(base2, captureToken = "b2")
    val baselineIds = vm.uiState.value.pages.map { it.id }

    vm.markCameraVisitBaseline()
    assertEquals(0, vm.uiState.value.newlyAddedCount)

    vm.addCapturedImage(extra, captureToken = "b3")
    assertEquals(1, vm.uiState.value.newlyAddedCount)
    assertEquals(3, vm.uiState.value.pages.size)

    vm.discardCameraVisitPages()
    assertEquals(baselineIds, vm.uiState.value.pages.map { it.id })
    assertEquals(0, vm.uiState.value.newlyAddedCount)
  }

  @Test
  fun `gallery staging deduplicates appended uris and preserves selection order`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val vm = com.example.ui.viewmodel.ScanSessionViewModel(app)
    val u1 = android.net.Uri.parse("content://media/external/images/media/101")
    val u2 = android.net.Uri.parse("content://media/external/images/media/102")
    val u3 = android.net.Uri.parse("content://media/external/images/media/103")
    val u4 = android.net.Uri.parse("content://media/external/images/media/104")

    vm.stageGalleryUris(listOf(u3, u1, u2), append = false)
    assertEquals(listOf(u3, u1, u2), vm.uiState.value.selectedGalleryUrisInOrder)

    vm.toggleGalleryUriSelection(u1)
    assertEquals(listOf(u3, u2), vm.uiState.value.selectedGalleryUrisInOrder)

    // Append with duplicate u3 and new u4; u1 stays deselected, u3 not duplicated, order intact
    vm.stageGalleryUris(listOf(u3, u4), append = true)
    assertEquals(listOf(u3, u1, u2, u4), vm.uiState.value.stagedGalleryUris)
    assertEquals(listOf(u3, u2, u4), vm.uiState.value.selectedGalleryUrisInOrder)
  }

  private fun createDocumentScene(
    width: Int,
    height: Int,
    bgColor: Int,
    paperColor: Int,
    corners: List<PointF>,
    addShadow: Boolean = false,
    addNotebookContent: Boolean = false
  ): Bitmap {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawColor(bgColor)

    val path = Path().apply {
      moveTo(corners[0].x, corners[0].y)
      lineTo(corners[1].x, corners[1].y)
      lineTo(corners[2].x, corners[2].y)
      lineTo(corners[3].x, corners[3].y)
      close()
    }

    val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = paperColor
      style = Paint.Style.FILL
    }
    canvas.drawPath(path, paperPaint)

    if (addNotebookContent) {
      val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(160, 195, 235)
        strokeWidth = 2f
      }
      val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(25, 40, 80)
        textSize = 24f
      }
      val minX = corners.minOf { it.x } + 30f
      val maxX = corners.maxOf { it.x } - 30f
      val minY = corners.minOf { it.y } + 50f
      val maxY = corners.maxOf { it.y } - 50f

      var y = minY
      while (y < maxY) {
        canvas.drawLine(minX, y, maxX, y, linePaint)
        canvas.drawText("Lecture Notes - Integral Calculus", minX + 12f, y - 6f, inkPaint)
        y += 45f
      }
    }

    if (addShadow) {
      val shadowPaint = Paint().apply {
        shader = LinearGradient(
          0f, 0f, width.toFloat(), height.toFloat(),
          intArrayOf(Color.argb(95, 0, 0, 0), Color.TRANSPARENT),
          floatArrayOf(0f, 0.65f),
          Shader.TileMode.CLAMP
        )
      }
      canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), shadowPaint)
    }

    return bmp
  }
}

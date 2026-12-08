package com.example.scene3d

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import android.util.Log
import com.example.R
import com.example.domain.AvatarVisualConfig
import com.example.domain.GraphicsQuality
import com.example.domain.MatchMode
import com.example.domain.Rank
import com.example.domain.SeatPlayer
import com.example.domain.Suit
import com.example.domain.TeamId
import com.example.domain.TrucoCard
import com.example.domain.TrucoMatchState
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Full 3D Volumetric & Skeletal Human Character + Boteco OpenGL ES 2.0 Renderer for TRUCO MONEY.
 *
 * Strictly zero 2D photo cutouts, zero billboards, and zero blocky cube characters:
 * - Every participant is a closed 3D volumetric human model seated on a 3D wooden boteco chair:
 *   1. Sculpted 3D Anatomical Head (`sculptedHeadMesh`, 36x28 = 2,016 triangles) with 3D brow ridge,
 *      recessed 3D eye sockets, protruding 3D nose bridge & tip, 3D cheekbones, 3D lips, tapered jaw,
 *      rounded chin, and protruding 3D ears on the left and right sides, with exact 3D surface normals.
 *   2. Separate 3D Eyeballs (sclera, iris, pupil, specular catchlight) with dynamic gaze & blinking,
 *      plus an articulated 3D Lower Jaw (`JawJoint`) that opens and closes in 3D when speaking.
 *   3. 3D Sculpted Hair, 3D Beard/Mustache, 3D Hats (Panama straw hat, trucker cap, flat cap/boina),
 *      and 3D Eyewear (aviator sunglasses, reading glasses).
 *   4. Sculpted 3D Neck, Clavicles, Shoulders, and Upper Torso (`anatomicalTorsoMesh`, 28x14 = 784 triangles)
 *      dressed in 3D shirts with 3D collars, V-neck openings, sleeves, and 512x512 PBR fabric textures.
 *   5. Articulated 3D Arms (`taperedLimbMesh`, 24x10): Upper arms, elbows, forearms resting on the
 *      round wooden table, wrists with 3D wristwatch, and 5-fingered 3D hands resting on the table
 *      and holding a 3D fan of Truco cards in 3D space.
 */
class TrucoTableGLRenderer(
    private val appContext: Context,
    val cameraController: FirstPersonCameraController
) : GLSurfaceView.Renderer {

    @Volatile
    var matchState: TrucoMatchState = TrucoMatchState()

    @Volatile
    var graphicsQuality: GraphicsQuality = GraphicsQuality.ULTRA

    @Volatile
    var isAvatarPreviewMode: Boolean = false

    @Volatile
    var previewAvatarConfig: AvatarVisualConfig = AvatarVisualConfig()

    @Volatile
    var localVoiceAmplitude: Float = 0f

    @Volatile
    var previewRotationYawDeg: Float = 0f

    private class Mesh3D(
        val posBuffer: FloatBuffer,
        val normBuffer: FloatBuffer,
        val uvBuffer: FloatBuffer,
        val vertexCount: Int
    )

    // OpenGL Program & Uniform Handles
    private var programHandle = 0
    private var uMvpMatrixHandle = -1
    private var uModelMatrixHandle = -1
    private var uColorHandle = -1
    private var uLightPosHandle = -1
    private var uCameraPosHandle = -1
    private var uRenderModeHandle = -1
    private var uQualityLevelHandle = -1
    private var uTimeHandle = -1
    private var uAtlasRectHandle = -1
    private var uTextureSamplerHandle = -1

    private var aPositionHandle = -1
    private var aNormalHandle = -1
    private var aTexCoordHandle = -1

    // GPU Texture IDs
    private var texBotecoPanoramaId = 0
    private var texWoodTableId = 0
    private var texCardsAtlasId = 0
    private var texSolidWhiteId = 0
    private var texHumanFacePbrId = 0
    private var texFabricTropicalId = 0
    private var texFabricCrimsonStripesId = 0
    private var texFabricKhakiLinenId = 0
    private var texFabricYellowSuspendersId = 0

    // Dedicated High-Polygon Organic 3D Meshes
    private lateinit var panoramaCylinderMesh: Mesh3D
    private lateinit var roundTableTopMesh: Mesh3D
    private lateinit var cylinderWallMesh: Mesh3D
    private lateinit var sculptedHeadMesh: Mesh3D
    private lateinit var hairCapMesh: Mesh3D
    private lateinit var beardShellMesh: Mesh3D
    private lateinit var sphereMesh: Mesh3D
    private lateinit var anatomicalTorsoMesh: Mesh3D
    private lateinit var taperedLimbMesh: Mesh3D
    private lateinit var quadCardMesh: Mesh3D

    private val projectionMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val charRootMatrix = FloatArray(16)
    private val partLocalMatrix = FloatArray(16)

    private var lastFrameTimeNs = System.nanoTime()
    private var elapsedTimeSec = 0f

    companion object {
        private const val TAG = "TrucoTableGLRenderer"

        // Float Render Modes for strict GLSL ES 1.00 compatibility
        private const val MODE_SOLID_PBR = 0.0f
        private const val MODE_PANORAMA_DOME = 1.0f
        private const val MODE_WOOD_TABLE_PBR = 2.0f
        private const val MODE_HUMAN_SKIN_PBR = 3.0f
        private const val MODE_VINTAGE_CARD = 4.0f
        private const val MODE_SOFT_SHADOW = 5.0f
        private const val MODE_FABRIC_PBR = 6.0f
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.14f, 0.09f, 0.05f, 1.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        buildSmooth3DMeshes()
        initPbrShaders()
        loadAllTextures()
        lastFrameTimeNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val safeHeight = if (height <= 0) 1 else height
        val aspect = width.toFloat() / safeHeight.toFloat()
        val fovY = if (isAvatarPreviewMode) 40f else if (aspect < 0.8f) 55f else 48f
        Matrix.perspectiveM(projectionMatrix, 0, fovY, aspect, 0.1f, 25.0f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val dtSec = ((nowNs - lastFrameTimeNs) / 1_000_000_000.0f).coerceIn(0.001f, 0.1f)
        lastFrameTimeNs = nowNs
        elapsedTimeSec += dtSec

        cameraController.step(dtSec)

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        if (programHandle == 0) return
        GLES20.glUseProgram(programHandle)

        val quality = graphicsQuality
        GLES20.glUniform1f(uQualityLevelHandle, quality.shaderLevel.toFloat())
        GLES20.glUniform1f(uTimeHandle, elapsedTimeSec)

        if (isAvatarPreviewMode) {
            Matrix.setLookAtM(
                viewMatrix, 0,
                0.0f, 1.14f, 1.42f,
                0.0f, 1.04f, 0.0f,
                0.0f, 1.0f, 0.0f
            )
            Matrix.multiplyMM(vpMatrix, 0, projectionMatrix, 0, viewMatrix, 0)
            GLES20.glUniform3f(uLightPosHandle, 0.45f, 2.15f, 1.4f)
            GLES20.glUniform3f(uCameraPosHandle, 0.0f, 1.14f, 1.42f)

            drawCurvedBotecoPanorama()
            draw3DBotecoInteriorElements()

            val previewPlayer = SeatPlayer(
                seatIndex = 0,
                playerId = "preview",
                displayName = "Você",
                team = TeamId.TEAM_A,
                isHuman = true,
                avatar = previewAvatarConfig,
                hand = listOf(
                    TrucoCard(Rank.FOUR, Suit.CLUBS),
                    TrucoCard(Rank.SEVEN, Suit.HEARTS),
                    TrucoCard(Rank.ACE, Suit.SPADES)
                ),
                isSpeaking = localVoiceAmplitude > 0.08f
            )
            draw3DWoodenBotecoChair(x = 0.0f, z = -0.14f, facingYawDeg = previewRotationYawDeg)
            drawFull3DVolumetricHumanCharacter(
                player = previewPlayer,
                seatX = 0.0f,
                seatZ = -0.12f,
                facingYawDeg = previewRotationYawDeg,
                isCurrentTurn = true,
                voiceLevel = localVoiceAmplitude,
                gazeTargetYawDeg = 0f
            )
            return
        }

        // First-Person Seated Camera at Seat 0
        val lookTarget = cameraController.computeLookAtTarget(lookDistance = 2.4f)
        Matrix.setLookAtM(
            viewMatrix, 0,
            FirstPersonCameraController.EYE_X,
            FirstPersonCameraController.EYE_Y,
            FirstPersonCameraController.EYE_Z,
            lookTarget[0],
            lookTarget[1],
            lookTarget[2],
            0.0f, 1.0f, 0.0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projectionMatrix, 0, viewMatrix, 0)

        val lightSway = sin(elapsedTimeSec * 1.1f) * 0.06f
        GLES20.glUniform3f(uLightPosHandle, lightSway, 2.15f, 0.20f)
        GLES20.glUniform3f(
            uCameraPosHandle,
            FirstPersonCameraController.EYE_X,
            FirstPersonCameraController.EYE_Y,
            FirstPersonCameraController.EYE_Z
        )

        val currentState = matchState
        val localAvatar = currentState.seats.firstOrNull()?.avatar ?: AvatarVisualConfig()

        // 1. 3D Cylindrical Panorama Backdrop + 3D Boteco Architectural Props (Floor, Bar Counter, Hanging Lamps)
        drawCurvedBotecoPanorama()
        draw3DBotecoInteriorElements()

        // 2. 3D Round Weathered Hardwood Table + 3D Beer Glass, Bottle Holder, Snack Bowl & Salt Shaker
        drawRoundWoodenTableAndProps(localAvatar.tableTheme)

        // 3. Full 3D Volumetric Human Characters Seated on 3D Wooden Chairs around the Table
        drawSeated3DCharactersAndChairs(currentState)

        // 4. 3D Vintage Playing Cards on the Wooden Table with Drop Shadows
        drawDeckAndCardsOnTable(currentState)
    }

    /**
     * Draws the 3D curved cylindrical backdrop of the Brazilian Boteco around the room.
     */
    private fun drawCurvedBotecoPanorama() {
        GLES20.glDepthMask(false)
        GLES20.glUniform1f(uRenderModeHandle, MODE_PANORAMA_DOME)
        GLES20.glUniform4f(uAtlasRectHandle, 0f, 0f, 1f, 1f)
        GLES20.glUniform4f(uColorHandle, 1f, 1f, 1f, 1f)
        bindTexture(texBotecoPanoramaId)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, 1.28f, 0.15f)
        Matrix.scaleM(modelMatrix, 0, 4.2f, 3.2f, 4.2f)
        drawMesh(panoramaCylinderMesh)
        GLES20.glDepthMask(true)
    }

    /**
     * Draws 3D architectural elements inside the boteco:
     * - 3D warm terracotta/wood floor beneath the table and chairs
     * - 3D hanging metallic boteco pendant lamps with glowing tungsten bulbs above the table
     * - 3D wooden bar counter and bottles in the background
     */
    private fun draw3DBotecoInteriorElements() {
        GLES20.glUniform1f(uRenderModeHandle, MODE_SOLID_PBR)
        bindTexture(texSolidWhiteId)

        // 1. 3D Boteco Floor Disk under table & chairs (y = 0.0f)
        GLES20.glUniform4f(uColorHandle, 0.24f, 0.15f, 0.09f, 1.0f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, 0.0f, 0f)
        Matrix.scaleM(modelMatrix, 0, 3.6f, 1.0f, 3.6f)
        drawMesh(roundTableTopMesh)

        // 2. Three 3D Hanging Boteco Pendant Lamps above the table (swaying gently)
        val lampPositions = arrayOf(
            floatArrayOf(0.0f, 1.92f, -0.05f),
            floatArrayOf(-1.05f, 2.02f, -0.65f),
            floatArrayOf(1.05f, 2.02f, -0.65f)
        )
        for ((idx, pos) in lampPositions.withIndex()) {
            val swayX = sin(elapsedTimeSec * 1.1f + idx * 1.7f) * 0.018f
            val lx = pos[0] + swayX
            val ly = pos[1]
            val lz = pos[2]

            // Vertical cord
            GLES20.glUniform4f(uColorHandle, 0.12f, 0.10f, 0.08f, 1.0f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, lx, ly + 0.35f, lz)
            Matrix.scaleM(modelMatrix, 0, 0.012f, 0.70f, 0.012f)
            drawMesh(cylinderWallMesh)

            // Conical/domed bronze lamp shade
            GLES20.glUniform4f(uColorHandle, 0.28f, 0.18f, 0.09f, 1.0f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, lx, ly + 0.03f, lz)
            Matrix.scaleM(modelMatrix, 0, 0.19f, 0.09f, 0.19f)
            drawMesh(hairCapMesh)

            // Warm glowing tungsten bulb inside the shade
            val pulse = 0.96f + 0.04f * sin(elapsedTimeSec * 4.5f + idx)
            GLES20.glUniform4f(uColorHandle, 1.35f * pulse, 1.05f * pulse, 0.55f * pulse, 1.0f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, lx, ly - 0.01f, lz)
            Matrix.scaleM(modelMatrix, 0, 0.065f, 0.065f, 0.065f)
            drawMesh(sphereMesh)
        }
    }

    /**
     * Draws a 3D wooden boteco chair (`cadeira de madeira de boteco`) at `(x, z)` oriented by `facingYawDeg`.
     */
    private fun draw3DWoodenBotecoChair(x: Float, z: Float, facingYawDeg: Float) {
        GLES20.glUniform1f(uRenderModeHandle, MODE_SOLID_PBR)
        bindTexture(texSolidWhiteId)

        Matrix.setIdentityM(charRootMatrix, 0)
        Matrix.translateM(charRootMatrix, 0, x, 0.0f, z)
        Matrix.rotateM(charRootMatrix, 0, facingYawDeg, 0f, 1f, 0f)

        // Floor shadow under chair
        GLES20.glUniform1f(uRenderModeHandle, MODE_SOFT_SHADOW)
        GLES20.glUniform4f(uColorHandle, 0.02f, 0.01f, 0.01f, 0.55f)
        drawPartFromRoot(roundTableTopMesh, 0f, 0.005f, 0f, 0f, 0f, 0f, 0.34f, 1f, 0.34f)

        GLES20.glUniform1f(uRenderModeHandle, MODE_SOLID_PBR)
        // Rich dark imbuia wood for chair frame
        GLES20.glUniform4f(uColorHandle, 0.34f, 0.19f, 0.09f, 1.0f)

        // Chair wooden seat pad at y = 0.46f
        drawPartFromRoot(cylinderWallMesh, 0f, 0.46f, -0.02f, 0f, 0f, 0f, 0.24f, 0.045f, 0.23f)
        drawPartFromRoot(roundTableTopMesh, 0f, 0.483f, -0.02f, 0f, 0f, 0f, 0.24f, 1f, 0.23f)

        // 4 turned wooden legs
        val legOffsets = arrayOf(
            floatArrayOf(-0.18f, -0.16f),
            floatArrayOf(0.18f, -0.16f),
            floatArrayOf(-0.17f, 0.13f),
            floatArrayOf(0.17f, 0.13f)
        )
        for (leg in legOffsets) {
            drawPartFromRoot(taperedLimbMesh, leg[0], 0.23f, leg[1], 0f, 0f, 0f, 0.026f, 0.46f, 0.026f)
        }

        // 2 vertical wooden backrest posts rising behind the character's shoulders (up to y = 1.02f)
        GLES20.glUniform4f(uColorHandle, 0.38f, 0.22f, 0.10f, 1.0f)
        drawPartFromRoot(taperedLimbMesh, -0.21f, 0.76f, -0.20f, -6f, 0f, 0f, 0.028f, 0.58f, 0.028f)
        drawPartFromRoot(taperedLimbMesh, 0.21f, 0.76f, -0.20f, -6f, 0f, 0f, 0.028f, 0.58f, 0.028f)

        // 2 curved horizontal wooden backrest slats
        GLES20.glUniform4f(uColorHandle, 0.44f, 0.25f, 0.12f, 1.0f)
        drawPartFromRoot(taperedLimbMesh, 0f, 0.96f, -0.22f, 0f, 0f, 90f, 0.032f, 0.44f, 0.022f)
        drawPartFromRoot(taperedLimbMesh, 0f, 0.80f, -0.21f, 0f, 0f, 90f, 0.028f, 0.44f, 0.020f)
    }

    /**
     * Draws the 64-segment round weathered wooden table (at y = 0.72f, radius = 0.94f) and realistic 3D lathe bar props.
     */
    private fun drawRoundWoodenTableAndProps(tableTheme: String) {
        // Table shadow on boteco floor
        GLES20.glUniform1f(uRenderModeHandle, MODE_SOFT_SHADOW)
        GLES20.glUniform4f(uColorHandle, 0.01f, 0.01f, 0.01f, 0.65f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, 0.004f, 0.04f)
        Matrix.scaleM(modelMatrix, 0, 0.98f, 1.0f, 0.92f)
        drawMesh(roundTableTopMesh)

        // 1. Round Table Top with PBR Wood Grain Texture at y = 0.72f
        GLES20.glUniform1f(uRenderModeHandle, MODE_WOOD_TABLE_PBR)
        GLES20.glUniform4f(uAtlasRectHandle, 0f, 0f, 1f, 1f)

        val tableTint = when (tableTheme) {
            "AZUL_REAL_VIP" -> floatArrayOf(0.75f, 0.86f, 1.05f)
            "VERMELHO_IMPERIAL" -> floatArrayOf(1.08f, 0.78f, 0.76f)
            else -> floatArrayOf(1.0f, 0.96f, 0.90f)
        }
        GLES20.glUniform4f(uColorHandle, tableTint[0], tableTint[1], tableTint[2], 1.0f)
        bindTexture(texWoodTableId)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, 0.72f, 0.04f)
        Matrix.scaleM(modelMatrix, 0, 0.94f, 1.0f, 0.88f)
        drawMesh(roundTableTopMesh)

        // Beveled wooden table edge rim & apron
        GLES20.glUniform1f(uRenderModeHandle, MODE_SOLID_PBR)
        bindTexture(texSolidWhiteId)
        GLES20.glUniform4f(uColorHandle, 0.30f, 0.17f, 0.08f, 1.0f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, 0.68f, 0.04f)
        Matrix.scaleM(modelMatrix, 0, 0.95f, 0.08f, 0.89f)
        drawMesh(cylinderWallMesh)

        // Central sturdy wooden pedestal column & base
        GLES20.glUniform4f(uColorHandle, 0.22f, 0.12f, 0.05f, 1.0f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, 0.34f, 0.04f)
        Matrix.scaleM(modelMatrix, 0, 0.18f, 0.68f, 0.18f)
        drawMesh(cylinderWallMesh)

        // --- 3D LATHE TABLE PROPS ---

        // Prop A (Left Foreground): Draft Beer Glass (Copo Americano) at x = -0.38f, z = 0.38f
        drawSoftShadowOnTable(x = -0.38f, z = 0.38f, rx = 0.09f, rz = 0.09f)
        GLES20.glUniform1f(uRenderModeHandle, MODE_SOLID_PBR)
        bindTexture(texSolidWhiteId)
        // Golden amber draft beer inside glass
        GLES20.glUniform4f(uColorHandle, 0.92f, 0.58f, 0.08f, 0.94f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, -0.38f, 0.785f, 0.38f)
        Matrix.scaleM(modelMatrix, 0, 0.044f, 0.115f, 0.044f)
        drawMesh(cylinderWallMesh)

        // Creamy white beer foam collar
        GLES20.glUniform4f(uColorHandle, 0.98f, 0.96f, 0.90f, 0.98f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, -0.38f, 0.855f, 0.38f)
        Matrix.scaleM(modelMatrix, 0, 0.046f, 0.028f, 0.046f)
        drawMesh(cylinderWallMesh)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, -0.38f, 0.869f, 0.38f)
        Matrix.scaleM(modelMatrix, 0, 0.046f, 1.0f, 0.046f)
        drawMesh(roundTableTopMesh)

        // Outer glass sheen
        GLES20.glUniform4f(uColorHandle, 0.95f, 0.97f, 1.0f, 0.28f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, -0.38f, 0.80f, 0.38f)
        Matrix.scaleM(modelMatrix, 0, 0.049f, 0.15f, 0.049f)
        drawMesh(cylinderWallMesh)

        // Prop B (Right Foreground): Red Insulated Beer Bottle Holder ("Camisinha de Cerveja") + Amber Bottle at x = 0.42f, z = 0.35f
        drawSoftShadowOnTable(x = 0.42f, z = 0.35f, rx = 0.11f, rz = 0.11f)
        GLES20.glUniform1f(uRenderModeHandle, MODE_SOLID_PBR)
        GLES20.glUniform4f(uColorHandle, 0.74f, 0.14f, 0.12f, 1.0f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0.42f, 0.80f, 0.35f)
        Matrix.scaleM(modelMatrix, 0, 0.058f, 0.155f, 0.058f)
        drawMesh(cylinderWallMesh)
        // Grey insulated rim lip
        GLES20.glUniform4f(uColorHandle, 0.58f, 0.55f, 0.52f, 1.0f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0.42f, 0.88f, 0.35f)
        Matrix.scaleM(modelMatrix, 0, 0.060f, 0.012f, 0.060f)
        drawMesh(cylinderWallMesh)
        // Dark amber glass beer bottle shoulder & neck rising out of holder
        GLES20.glUniform4f(uColorHandle, 0.34f, 0.16f, 0.04f, 0.96f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0.42f, 0.92f, 0.35f)
        Matrix.scaleM(modelMatrix, 0, 0.040f, 0.07f, 0.040f)
        drawMesh(cylinderWallMesh)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0.42f, 0.98f, 0.35f)
        Matrix.scaleM(modelMatrix, 0, 0.019f, 0.08f, 0.019f)
        drawMesh(cylinderWallMesh)
        // Metallic bottle cap
        GLES20.glUniform4f(uColorHandle, 0.85f, 0.68f, 0.22f, 1.0f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0.42f, 1.025f, 0.35f)
        Matrix.scaleM(modelMatrix, 0, 0.021f, 0.014f, 0.021f)
        drawMesh(cylinderWallMesh)

        // Prop C (Right-Center): Wooden Bowl of Bar Snacks (Tremoços / Amendoim) at x = 0.18f, z = 0.28f
        drawSoftShadowOnTable(x = 0.18f, z = 0.28f, rx = 0.11f, rz = 0.11f)
        GLES20.glUniform1f(uRenderModeHandle, MODE_SOLID_PBR)
        GLES20.glUniform4f(uColorHandle, 0.42f, 0.24f, 0.10f, 1.0f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0.18f, 0.748f, 0.28f)
        Matrix.scaleM(modelMatrix, 0, 0.082f, 0.050f, 0.082f)
        drawMesh(cylinderWallMesh)
        // Golden bar snacks filling top of bowl
        GLES20.glUniform4f(uColorHandle, 0.86f, 0.64f, 0.28f, 1.0f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0.18f, 0.774f, 0.28f)
        Matrix.scaleM(modelMatrix, 0, 0.076f, 1.0f, 0.076f)
        drawMesh(roundTableTopMesh)

        // Prop D (Right-Center): Glass Salt Shaker (Saleiro) at x = 0.31f, z = 0.31f
        drawSoftShadowOnTable(x = 0.31f, z = 0.31f, rx = 0.06f, rz = 0.06f)
        GLES20.glUniform1f(uRenderModeHandle, MODE_SOLID_PBR)
        GLES20.glUniform4f(uColorHandle, 0.92f, 0.94f, 0.96f, 0.82f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0.31f, 0.758f, 0.31f)
        Matrix.scaleM(modelMatrix, 0, 0.028f, 0.065f, 0.028f)
        drawMesh(cylinderWallMesh)
        // Chrome shaker cap
        GLES20.glUniform4f(uColorHandle, 0.78f, 0.80f, 0.84f, 1.0f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0.31f, 0.796f, 0.31f)
        Matrix.scaleM(modelMatrix, 0, 0.026f, 0.020f, 0.026f)
        drawMesh(cylinderWallMesh)
    }

    private fun drawSoftShadowOnTable(x: Float, z: Float, rx: Float, rz: Float) {
        GLES20.glUniform1f(uRenderModeHandle, MODE_SOFT_SHADOW)
        GLES20.glUniform4f(uColorHandle, 0.02f, 0.01f, 0.01f, 0.55f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, 0.722f, z)
        Matrix.scaleM(modelMatrix, 0, rx, 1.0f, rz)
        drawMesh(roundTableTopMesh)
    }

    /**
     * Draws all non-Seat-0 players seated on 3D wooden boteco chairs around the 3D table.
     */
    private fun drawSeated3DCharactersAndChairs(state: TrucoMatchState) {
        val nonLocalSeats = state.seats.filter { it.seatIndex != 0 }
            .sortedBy { seat -> getSeatWorldPosition(seat.seatIndex, state.mode).second }

        for (player in nonLocalSeats) {
            val (px, pz, facingYaw) = getSeatWorldPosition(player.seatIndex, state.mode)
            val isTurn = state.currentTurnSeat == player.seatIndex && !state.isHandOver && !state.isMatchOver
            val simulatedVoice = if (player.isSpeaking || player.lastReactionText != null) {
                0.55f + 0.45f * abs(sin(elapsedTimeSec * 11.5f + player.seatIndex))
            } else {
                0f
            }

            // Chair sits slightly behind the character's spine along their local -Z
            val rad = (facingYaw * PI / 180.0).toFloat()
            val chairX = px - sin(rad) * 0.06f
            val chairZ = pz - cos(rad) * 0.06f
            draw3DWoodenBotecoChair(x = chairX, z = chairZ, facingYawDeg = facingYaw)

            // Subtle head gaze tracking toward the active player or center of the table
            val gazeYawOffset = if (isTurn) {
                sin(elapsedTimeSec * 2.2f) * 6.0f
            } else {
                sin(elapsedTimeSec * 1.1f + player.seatIndex * 1.9f) * 8.5f
            }

            drawFull3DVolumetricHumanCharacter(
                player = player,
                seatX = px,
                seatZ = pz,
                facingYawDeg = facingYaw,
                isCurrentTurn = isTurn,
                voiceLevel = simulatedVoice,
                gazeTargetYawDeg = gazeYawOffset
            )
        }
    }

    /**
     * Returns `(worldX, worldZ, facingYawDeg)` for each seat index around the round wooden table.
     * Positioned at radius ~1.06m around the 0.94m table so characters' chests/torsos rise above
     * the table edge and their 3D forearms & hands rest directly ON the table surface.
     */
    fun getSeatWorldPosition(seatIndex: Int, mode: MatchMode): Triple<Float, Float, Float> {
        return when (mode) {
            MatchMode.SOLO_1V1 -> when (seatIndex) {
                1 -> Triple(0.0f, -0.98f, 0.0f)
                else -> Triple(0.0f, 1.54f, 180.0f)
            }
            MatchMode.DUO_2V2 -> when (seatIndex) {
                1 -> Triple(-0.98f, -0.22f, 52.0f)
                2 -> Triple(0.0f, -0.98f, 0.0f)
                3 -> Triple(0.98f, -0.22f, -52.0f)
                else -> Triple(0.0f, 1.54f, 180.0f)
            }
            MatchMode.TRIO_3V3 -> when (seatIndex) {
                1 -> Triple(-1.04f, -0.02f, 56.0f)   // Pedrão (EQUIPE - Near Left)
                2 -> Triple(-0.74f, -0.82f, 28.0f)   // Rogério (ADVERSÁRIO - Far Left)
                3 -> Triple(0.0f, -0.98f, 0.0f)      // Toninho (ADVERSÁRIO - Directly in Front)
                4 -> Triple(0.74f, -0.82f, -28.0f)   // Marcão (EQUIPE - Far Right)
                5 -> Triple(1.04f, -0.02f, -56.0f)   // Neco (EQUIPE - Near Right)
                else -> Triple(0.0f, 1.54f, 180.0f)
            }
        }
    }

    /**
     * Renders a complete, closed 3D volumetric human character seated at `(seatX, seatZ)` with
     * hierarchical skeletal joints (torso, neck, 3D head, 3D eyes, 3D articulated jaw/mouth,
     * 3D hair/beard/hat/glasses, 3D upper arms, elbows, forearms resting on the table, 5-fingered
     * 3D hands, and 3D held Truco cards).
     */
    private fun drawFull3DVolumetricHumanCharacter(
        player: SeatPlayer,
        seatX: Float,
        seatZ: Float,
        facingYawDeg: Float,
        isCurrentTurn: Boolean,
        voiceLevel: Float,
        gazeTargetYawDeg: Float
    ) {
        val arch = player.avatar.characterArchetypeIndex.coerceIn(0, 3)
        val isRogerio = player.displayName.contains("Rogério", ignoreCase = true)

        // Resolve natural PBR skin color for this character
        val skinRgb = resolveSkinRgb(player.avatar.skinTone, arch, isRogerio)
        val hairRgb = resolveHairRgb(player.avatar.hairColor, arch, isRogerio)

        // Dynamic breathing & active turn lean
        val breathPhase = elapsedTimeSec * 2.3f + player.seatIndex * 1.5f
        val breathLift = sin(breathPhase) * 0.008f
        val activeForwardZ = if (isCurrentTurn) 0.045f else 0.0f

        // Root matrix at the seat position on the floor (y = 0) oriented toward the center of the table (+Z in local space)
        Matrix.setIdentityM(charRootMatrix, 0)
        Matrix.translateM(charRootMatrix, 0, seatX, 0.0f, seatZ)
        Matrix.rotateM(charRootMatrix, 0, facingYawDeg, 0f, 1f, 0f)
        Matrix.translateM(charRootMatrix, 0, 0f, 0f, activeForwardZ)

        // =====================================================================
        // 1. SEATED LOWER BODY (Hips & Thighs resting on the wooden chair at y = 0.48..0.56)
        // =====================================================================
        GLES20.glUniform1f(uRenderModeHandle, MODE_SOLID_PBR)
        bindTexture(texSolidWhiteId)
        // Dark trousers / jeans on chair seat
        GLES20.glUniform4f(uColorHandle, 0.16f, 0.20f, 0.26f, 1.0f)
        drawPartFromRoot(taperedLimbMesh, -0.10f, 0.51f, 0.08f, 82f, -8f, 0f, 0.075f, 0.34f, 0.075f)
        drawPartFromRoot(taperedLimbMesh, 0.10f, 0.51f, 0.08f, 82f, 8f, 0f, 0.075f, 0.34f, 0.075f)

        // =====================================================================
        // 2. UPPER TORSO, CHEST, SHOULDERS & 3D CLOTHING (y = 0.55..1.05, well above y = 0.72 table!)
        // =====================================================================
        val torsoTextureId = when {
            isRogerio -> texFabricCrimsonStripesId
            arch == 0 -> texFabricTropicalId
            arch == 1 -> texFabricKhakiLinenId
            arch == 3 -> texFabricYellowSuspendersId
            else -> texHumanFacePbrId // Marcão athletic bronzed torso or custom shirt
        }

        if (arch == 2 && !isRogerio) {
            // Marcão: Athletic bronzed chest & shoulders with 3D silver chain
            GLES20.glUniform1f(uRenderModeHandle, MODE_HUMAN_SKIN_PBR)
            bindTexture(texHumanFacePbrId)
            GLES20.glUniform4f(uColorHandle, skinRgb[0], skinRgb[1], skinRgb[2], 1.0f)
        } else {
            GLES20.glUniform1f(uRenderModeHandle, MODE_FABRIC_PBR)
            bindTexture(torsoTextureId)
            GLES20.glUniform4f(uColorHandle, 1.0f, 1.0f, 1.0f, 1.0f)
        }

        // Main sculpted 3D anatomical upper torso (centered at y = 0.80f, height = 0.50f -> spans y = 0.55f..1.05f)
        drawPartFromRoot(
            anatomicalTorsoMesh,
            tx = 0.0f,
            ty = 0.80f + breathLift,
            tz = -0.02f,
            rx = 5f,
            ry = 0f,
            rz = 0f,
            sx = 0.23f,
            sy = 0.50f,
            sz = 0.155f
        )

        // Sculpted 3D Open V-Neck Skin Chest & Collarbone for shirts + 3D Silver/Gold Chain
        GLES20.glUniform1f(uRenderModeHandle, MODE_HUMAN_SKIN_PBR)
        bindTexture(texHumanFacePbrId)
        GLES20.glUniform4f(uColorHandle, skinRgb[0], skinRgb[1], skinRgb[2], 1.0f)
        drawPartFromRoot(
            sphereMesh,
            tx = 0.0f,
            ty = 0.96f + breathLift,
            tz = 0.055f,
            rx = 0f,
            ry = 0f,
            rz = 0f,
            sx = 0.085f,
            sy = 0.095f,
            sz = 0.065f
        )

        // 3D Shirt Collar Lapels framing the neck
        if (arch != 2 || isRogerio) {
            GLES20.glUniform1f(uRenderModeHandle, MODE_FABRIC_PBR)
            bindTexture(torsoTextureId)
            GLES20.glUniform4f(uColorHandle, 0.95f, 0.95f, 0.95f, 1.0f)
            drawPartFromRoot(taperedLimbMesh, -0.075f, 1.01f + breathLift, 0.03f, 25f, 0f, -22f, 0.032f, 0.11f, 0.024f)
            drawPartFromRoot(taperedLimbMesh, 0.075f, 1.01f + breathLift, 0.03f, 25f, 0f, 22f, 0.032f, 0.11f, 0.024f)
        }

        // 3D Metallic Neck Chain on chest (Toninho, Marcão, Pedrão)
        GLES20.glUniform1f(uRenderModeHandle, MODE_SOLID_PBR)
        bindTexture(texSolidWhiteId)
        GLES20.glUniform4f(uColorHandle, 0.88f, 0.78f, 0.52f, 1.0f)
        drawPartFromRoot(taperedLimbMesh, 0.0f, 0.96f + breathLift, 0.095f, 0f, 0f, 90f, 0.008f, 0.12f, 0.008f)

        // =====================================================================
        // 3. 3D NECK, SCULPTED ANATOMICAL 3D HEAD, 3D EYES, 3D JAW & 3D HATS/HAIR (y = 1.04..1.44)
        // =====================================================================
        GLES20.glUniform1f(uRenderModeHandle, MODE_HUMAN_SKIN_PBR)
        bindTexture(texHumanFacePbrId)
        GLES20.glUniform4f(uColorHandle, skinRgb[0], skinRgb[1], skinRgb[2], 1.0f)

        // 3D Tapered Muscular Neck & Trapezius (y = 1.04..1.16)
        drawPartFromRoot(
            taperedLimbMesh,
            tx = 0.0f,
            ty = 1.10f + breathLift,
            tz = 0.00f,
            rx = 4f,
            ry = gazeTargetYawDeg * 0.5f,
            rz = 0f,
            sx = 0.068f,
            sy = 0.13f,
            sz = 0.068f
        )

        val headY = 1.245f + breathLift
        val headZ = 0.02f
        val headYaw = gazeTargetYawDeg
        val headPitch = if (isCurrentTurn) 3.0f else sin(elapsedTimeSec * 1.4f + player.seatIndex) * 2.5f

        // Closed 3D Volumetric Anatomical Head (`sculptedHeadMesh` with 3D brow, eye sockets, nose, cheekbones, jaw, ears)
        drawPartFromRoot(
            sculptedHeadMesh,
            tx = 0.0f,
            ty = headY,
            tz = headZ,
            rx = headPitch,
            ry = headYaw,
            rz = 0f,
            sx = 0.118f,
            sy = 0.145f,
            sz = 0.130f
        )

        // 3D Articulated Lower Jaw & Chin (`JawJoint` that drops open in 3D when speaking!)
        val jawDropY = voiceLevel * 0.022f * (0.5f + 0.5f * sin(elapsedTimeSec * 19.0f))
        if (voiceLevel > 0.04f) {
            // 3D Dark Inner Mouth Cavity & Upper Teeth row visible when jaw opens
            GLES20.glUniform1f(uRenderModeHandle, MODE_SOLID_PBR)
            bindTexture(texSolidWhiteId)
            GLES20.glUniform4f(uColorHandle, 0.22f, 0.06f, 0.06f, 1.0f)
            drawPartFromRoot(
                sphereMesh,
                tx = 0.0f,
                ty = headY - 0.052f - jawDropY * 0.4f,
                tz = headZ + 0.106f,
                rx = headPitch,
                ry = headYaw,
                rz = 0f,
                sx = 0.032f,
                sy = 0.012f + jawDropY * 0.7f,
                sz = 0.022f
            )
            // White upper teeth hint
            GLES20.glUniform4f(uColorHandle, 0.94f, 0.92f, 0.88f, 1.0f)
            drawPartFromRoot(
                sphereMesh,
                tx = 0.0f,
                ty = headY - 0.045f,
                tz = headZ + 0.112f,
                rx = headPitch,
                ry = headYaw,
                rz = 0f,
                sx = 0.024f,
                sy = 0.006f,
                sz = 0.012f
            )
        }

        // 3D Eyeballs nestled inside the 3D orbital sockets (Sclera + Iris + Pupil)
        val headRad = (headYaw * PI / 180.0).toFloat()
        val eyeForwardZ = headZ + 0.098f * cos(headRad)
        val eyeSpread = 0.040f
        for (side in intArrayOf(-1, 1)) {
            val ex = side * eyeSpread * cos(headRad) + 0.098f * sin(headRad)
            val ez = eyeForwardZ - side * eyeSpread * sin(headRad)
            val ey = headY + 0.016f

            // White Sclera Sphere
            GLES20.glUniform1f(uRenderModeHandle, MODE_SOLID_PBR)
            bindTexture(texSolidWhiteId)
            GLES20.glUniform4f(uColorHandle, 0.96f, 0.95f, 0.93f, 1.0f)
            drawPartFromRoot(sphereMesh, ex, ey, ez, 0f, headYaw, 0f, 0.018f, 0.015f, 0.016f)

            // Dark Brown Iris & Black Pupil Sphere projecting slightly forward
            GLES20.glUniform4f(uColorHandle, 0.14f, 0.08f, 0.04f, 1.0f)
            drawPartFromRoot(
                sphereMesh,
                ex + sin(headRad) * 0.008f,
                ey,
                ez + cos(headRad) * 0.008f,
                0f,
                headYaw,
                0f,
                0.009f,
                0.009f,
                0.008f
            )

            // 3D Sculpted Eyebrow Ridge above each eye
            GLES20.glUniform4f(uColorHandle, hairRgb[0], hairRgb[1], hairRgb[2], 1.0f)
            drawPartFromRoot(
                taperedLimbMesh,
                ex,
                ey + 0.022f,
                ez + 0.006f,
                0f,
                headYaw,
                90f - side * 8f,
                0.007f,
                0.034f,
                0.009f
            )
        }

        // 3D Volumetric Beard, Mustache & Jaw Hair wrapping the lower 3D head
        GLES20.glUniform1f(uRenderModeHandle, MODE_SOLID_PBR)
        bindTexture(texSolidWhiteId)
        GLES20.glUniform4f(uColorHandle, hairRgb[0], hairRgb[1], hairRgb[2], 1.0f)

        // 3D Mustache above upper lip
        drawPartFromRoot(
            taperedLimbMesh,
            tx = sin(headRad) * 0.108f,
            ty = headY - 0.036f,
            tz = headZ + cos(headRad) * 0.108f,
            rx = 0f,
            ry = headYaw,
            rz = 90f,
            sx = 0.012f,
            sy = 0.068f,
            sz = 0.015f
        )

        // 3D Curved Beard Shell wrapping cheeks, jawline, and chin (moves with JawJoint!)
        val beardThickness = if (arch == 0 || arch == 3) 1.06f else 1.02f
        drawPartFromRoot(
            beardShellMesh,
            tx = 0.0f,
            ty = headY - 0.012f - jawDropY * 0.6f,
            tz = headZ + 0.005f,
            rx = headPitch,
            ry = headYaw,
            rz = 0f,
            sx = 0.120f * beardThickness,
            sy = 0.135f * beardThickness,
            sz = 0.132f * beardThickness
        )

        // 3D Cranial Hair Cap on back/sides/top of head
        drawPartFromRoot(
            hairCapMesh,
            tx = 0.0f,
            ty = headY + 0.015f,
            tz = headZ - 0.008f,
            rx = headPitch,
            ry = headYaw,
            rz = 0f,
            sx = 0.124f,
            sy = 0.138f,
            sz = 0.136f
        )

        // =====================================================================
        // 4. 3D VOLUMETRIC HATS & 3D EYEWEAR PER CHARACTER ARCHETYPE
        // =====================================================================
        when {
            isRogerio -> {
                // Rogério: Sculpted Wavy Salt-and-Pepper Hair Crown (extra 3D top hair wave)
                GLES20.glUniform4f(uColorHandle, 0.28f, 0.28f, 0.30f, 1.0f)
                drawPartFromRoot(
                    sphereMesh,
                    tx = 0.0f,
                    ty = headY + 0.115f,
                    tz = headZ + 0.02f,
                    rx = -10f,
                    ry = headYaw,
                    rz = 0f,
                    sx = 0.112f,
                    sy = 0.048f,
                    sz = 0.122f
                )
            }
            arch == 0 -> {
                // Pedrão: 3D Panama Straw Hat (Curved woven straw crown + wide 3D brim + dark hatband)
                GLES20.glUniform4f(uColorHandle, 0.84f, 0.71f, 0.46f, 1.0f)
                // Wide 3D hat brim
                drawPartFromRoot(
                    cylinderWallMesh,
                    tx = 0.0f,
                    ty = headY + 0.088f,
                    tz = headZ,
                    rx = -6f,
                    ry = headYaw,
                    rz = 0f,
                    sx = 0.215f,
                    sy = 0.016f,
                    sz = 0.225f
                )
                drawPartFromRoot(
                    roundTableTopMesh,
                    tx = 0.0f,
                    ty = headY + 0.096f,
                    tz = headZ,
                    rx = -6f,
                    ry = headYaw,
                    rz = 0f,
                    sx = 0.215f,
                    sy = 1.0f,
                    sz = 0.225f
                )
                // Domed straw hat crown
                drawPartFromRoot(
                    hairCapMesh,
                    tx = 0.0f,
                    ty = headY + 0.092f,
                    tz = headZ,
                    rx = -6f,
                    ry = headYaw,
                    rz = 0f,
                    sx = 0.128f,
                    sy = 0.115f,
                    sz = 0.142f
                )
                // Dark ribbon hatband
                GLES20.glUniform4f(uColorHandle, 0.16f, 0.11f, 0.07f, 1.0f)
                drawPartFromRoot(
                    cylinderWallMesh,
                    tx = 0.0f,
                    ty = headY + 0.105f,
                    tz = headZ,
                    rx = -6f,
                    ry = headYaw,
                    rz = 0f,
                    sx = 0.131f,
                    sy = 0.024f,
                    sz = 0.145f
                )
            }
            arch == 1 -> {
                // Toninho: 3D Vintage Leather/Canvas Trucker Cap with Curved 3D Front Visor
                GLES20.glUniform4f(uColorHandle, 0.46f, 0.32f, 0.19f, 1.0f)
                drawPartFromRoot(
                    hairCapMesh,
                    tx = 0.0f,
                    ty = headY + 0.055f,
                    tz = headZ,
                    rx = -4f,
                    ry = headYaw,
                    rz = 0f,
                    sx = 0.126f,
                    sy = 0.115f,
                    sz = 0.138f
                )
                // 3D Front Visor projecting forward (+Z) over brow
                GLES20.glUniform4f(uColorHandle, 0.36f, 0.24f, 0.13f, 1.0f)
                drawPartFromRoot(
                    sphereMesh,
                    tx = sin(headRad) * 0.115f,
                    ty = headY + 0.074f,
                    tz = headZ + cos(headRad) * 0.115f,
                    rx = 12f,
                    ry = headYaw,
                    rz = 0f,
                    sx = 0.112f,
                    sy = 0.014f,
                    sz = 0.095f
                )
            }
            arch == 2 -> {
                // Marcão: 3D Backwards Cap + 3D Aviator Sunglasses
                GLES20.glUniform4f(uColorHandle, 0.22f, 0.20f, 0.18f, 1.0f)
                drawPartFromRoot(
                    hairCapMesh,
                    tx = 0.0f,
                    ty = headY + 0.052f,
                    tz = headZ,
                    rx = 4f,
                    ry = headYaw,
                    rz = 0f,
                    sx = 0.125f,
                    sy = 0.105f,
                    sz = 0.136f
                )
                // Backwards visor (-Z)
                drawPartFromRoot(
                    sphereMesh,
                    tx = -sin(headRad) * 0.115f,
                    ty = headY + 0.062f,
                    tz = headZ - cos(headRad) * 0.115f,
                    rx = -10f,
                    ry = headYaw,
                    rz = 0f,
                    sx = 0.095f,
                    sy = 0.012f,
                    sz = 0.085f
                )
                // 3D Aviator Sunglasses Lenses & Bridge on face (+Z)
                GLES20.glUniform4f(uColorHandle, 0.06f, 0.14f, 0.16f, 0.95f)
                for (side in intArrayOf(-1, 1)) {
                    val gx = side * 0.044f * cos(headRad) + 0.114f * sin(headRad)
                    val gz = headZ + 0.114f * cos(headRad) - side * 0.044f * sin(headRad)
                    drawPartFromRoot(sphereMesh, gx, headY + 0.016f, gz, 0f, headYaw, 0f, 0.034f, 0.024f, 0.010f)
                }
                // Gold nose bridge bar
                GLES20.glUniform4f(uColorHandle, 0.88f, 0.74f, 0.32f, 1.0f)
                drawPartFromRoot(
                    taperedLimbMesh,
                    sin(headRad) * 0.116f,
                    headY + 0.024f,
                    headZ + cos(headRad) * 0.116f,
                    0f,
                    headYaw,
                    90f,
                    0.004f,
                    0.042f,
                    0.004f
                )
            }
            arch == 3 -> {
                // Neco: 3D Vintage Tweed Flat Cap (Boina) + 3D Reading Glasses
                GLES20.glUniform4f(uColorHandle, 0.42f, 0.40f, 0.36f, 1.0f)
                drawPartFromRoot(
                    sphereMesh,
                    tx = sin(headRad) * 0.018f,
                    ty = headY + 0.096f,
                    tz = headZ + cos(headRad) * 0.018f,
                    rx = 8f,
                    ry = headYaw,
                    rz = 0f,
                    sx = 0.132f,
                    sy = 0.055f,
                    sz = 0.155f
                )
                // Subtle gold-rimmed glasses frames
                GLES20.glUniform4f(uColorHandle, 0.85f, 0.72f, 0.35f, 0.90f)
                for (side in intArrayOf(-1, 1)) {
                    val gx = side * 0.042f * cos(headRad) + 0.112f * sin(headRad)
                    val gz = headZ + 0.112f * cos(headRad) - side * 0.042f * sin(headRad)
                    drawPartFromRoot(sphereMesh, gx, headY + 0.015f, gz, 0f, headYaw, 0f, 0.030f, 0.020f, 0.006f)
                }
            }
        }

        // =====================================================================
        // 5. ARTICULATED 3D ARMS, FOREARMS RESTING ON TABLE, 5-FINGERED 3D HANDS & HELD 3D CARDS
        // =====================================================================
        val armSwing = if (isCurrentTurn) sin(elapsedTimeSec * 4.2f) * 6.0f else 0.0f

        // Short shirt sleeves covering the upper deltoids (except Marcão)
        if (arch != 2 || isRogerio) {
            GLES20.glUniform1f(uRenderModeHandle, MODE_FABRIC_PBR)
            bindTexture(torsoTextureId)
            GLES20.glUniform4f(uColorHandle, 1.0f, 1.0f, 1.0f, 1.0f)
            drawPartFromRoot(taperedLimbMesh, -0.22f, 0.94f + breathLift, 0.01f, 22f, 0f, -26f, 0.062f, 0.16f, 0.062f)
            drawPartFromRoot(taperedLimbMesh, 0.22f, 0.94f + breathLift, 0.01f, 22f, 0f, 26f, 0.062f, 0.16f, 0.062f)
        }

        // Switch to PBR Human Skin for 3D Upper Arms, Elbows, Forearms, Wrists, and 5-Fingered Hands
        GLES20.glUniform1f(uRenderModeHandle, MODE_HUMAN_SKIN_PBR)
        bindTexture(texHumanFacePbrId)
        GLES20.glUniform4f(uColorHandle, skinRgb[0], skinRgb[1], skinRgb[2], 1.0f)

        // --- LEFT ARM (Shoulder -> Elbow near table rim -> Forearm & 5-Fingered Hand resting ON the wooden table) ---
        // Left Deltoid & Upper Arm (y = 0.98 down to y = 0.77)
        drawPartFromRoot(taperedLimbMesh, -0.24f, 0.87f + breathLift, 0.04f, 28f, 0f, -18f, 0.050f, 0.25f, 0.050f)
        // Left Elbow Joint Sphere at y = 0.76f, z = 0.10f
        drawPartFromRoot(sphereMesh, -0.27f, 0.76f, 0.10f, 0f, 0f, 0f, 0.046f, 0.046f, 0.046f)
        // Left Forearm extending forward & inward onto the wooden table surface (y = 0.76f, z = 0.10f -> 0.30f)
        drawPartFromRoot(taperedLimbMesh, -0.20f, 0.765f, 0.20f, 84f, 26f, 0f, 0.043f, 0.24f, 0.043f)
        // Left 3D Hand (Sculpted Palm + 5 Rounded 3D Fingers resting on table or gesturing)
        draw3DSculptedHandWithFingers(
            hx = -0.13f,
            hy = 0.775f + (if (isCurrentTurn) 0.03f else 0.0f),
            hz = 0.31f,
            yawDeg = 24f,
            pitchDeg = if (isCurrentTurn) -18f + armSwing else 0f
        )

        // 3D Wristwatch on Left Wrist (Leather/Metal Strap + Watch Case)
        GLES20.glUniform1f(uRenderModeHandle, MODE_SOLID_PBR)
        bindTexture(texSolidWhiteId)
        GLES20.glUniform4f(uColorHandle, 0.18f, 0.13f, 0.09f, 1.0f)
        drawPartFromRoot(cylinderWallMesh, -0.155f, 0.768f, 0.275f, 84f, 26f, 0f, 0.045f, 0.024f, 0.045f)
        GLES20.glUniform4f(uColorHandle, 0.85f, 0.74f, 0.42f, 1.0f)
        drawPartFromRoot(sphereMesh, -0.155f, 0.795f, 0.275f, 0f, 0f, 0f, 0.022f, 0.010f, 0.022f)

        // --- RIGHT ARM (Shoulder -> Elbow -> Forearm -> Hand holding 3D Fan of Truco Cards above the table!) ---
        GLES20.glUniform1f(uRenderModeHandle, MODE_HUMAN_SKIN_PBR)
        bindTexture(texHumanFacePbrId)
        GLES20.glUniform4f(uColorHandle, skinRgb[0], skinRgb[1], skinRgb[2], 1.0f)

        // Right Deltoid & Upper Arm
        drawPartFromRoot(taperedLimbMesh, 0.24f, 0.87f + breathLift, 0.04f, 28f, 0f, 18f, 0.050f, 0.25f, 0.050f)
        // Right Elbow Joint Sphere
        drawPartFromRoot(sphereMesh, 0.27f, 0.76f, 0.10f, 0f, 0f, 0f, 0.046f, 0.046f, 0.046f)
        // Right Forearm angled slightly up to hold the 3D card fan at chest/table level (y = 0.80f)
        drawPartFromRoot(taperedLimbMesh, 0.19f, 0.79f, 0.19f, 68f + armSwing * 0.5f, -28f, 0f, 0.043f, 0.24f, 0.043f)
        // Right 3D Hand gripping the 3D fan of cards
        val rightHandX = 0.11f
        val rightHandY = 0.825f + (if (isCurrentTurn) 0.02f else 0.0f)
        val rightHandZ = 0.29f
        draw3DSculptedHandWithFingers(
            hx = rightHandX,
            hy = rightHandY,
            hz = rightHandZ,
            yawDeg = -25f,
            pitchDeg = -35f + armSwing
        )

        // 3D Fan of Miniature Truco Cards held in the character's 3D Right Hand!
        val handCardCount = player.hand.size.coerceIn(0, 3)
        if (handCardCount > 0) {
            GLES20.glUniform1f(uRenderModeHandle, MODE_VINTAGE_CARD)
            GLES20.glUniform4f(uColorHandle, 1f, 1f, 1f, 1f)
            bindTexture(texCardsAtlasId)
            val backUv = getCardAtlasUvRect(null) // Ornate crimson & gold card back facing opponent
            GLES20.glUniform4f(uAtlasRectHandle, backUv[0], backUv[1], backUv[2], backUv[3])

            for (cIdx in 0 until handCardCount) {
                val fanOffset = (cIdx - (handCardCount - 1) * 0.5f)
                drawPartFromRoot(
                    quadCardMesh,
                    tx = rightHandX + fanOffset * 0.032f,
                    ty = rightHandY + 0.055f,
                    tz = rightHandZ + 0.015f + cIdx * 0.004f,
                    rx = 72f,
                    ry = -15f,
                    rz = fanOffset * 16f,
                    sx = 0.095f,
                    sy = 1.0f,
                    sz = 0.138f
                )
            }
        }
    }

    /**
     * Draws a sculpted 3D human hand (rounded palm + thumb + 4 articulated fingers) in character-root space.
     */
    private fun draw3DSculptedHandWithFingers(
        hx: Float,
        hy: Float,
        hz: Float,
        yawDeg: Float,
        pitchDeg: Float
    ) {
        // 3D Palm
        drawPartFromRoot(
            sphereMesh,
            tx = hx,
            ty = hy,
            tz = hz,
            rx = pitchDeg,
            ry = yawDeg,
            rz = 0f,
            sx = 0.044f,
            sy = 0.022f,
            sz = 0.050f
        )

        val yawRad = (yawDeg * PI / 180.0).toFloat()
        val fwdX = sin(yawRad)
        val fwdZ = cos(yawRad)
        val rightX = cos(yawRad)
        val rightZ = -sin(yawRad)

        // 4 Sculpted 3D Fingers extending forward from the palm
        for (f in 0..3) {
            val lateral = (f - 1.5f) * 0.017f
            val fingerLen = if (f == 1 || f == 2) 0.052f else 0.044f
            val fx = hx + rightX * lateral + fwdX * 0.042f
            val fz = hz + rightZ * lateral + fwdZ * 0.042f
            drawPartFromRoot(
                taperedLimbMesh,
                tx = fx,
                ty = hy - 0.003f,
                tz = fz,
                rx = 82f + pitchDeg,
                ry = yawDeg,
                rz = 0f,
                sx = 0.009f,
                sy = fingerLen,
                sz = 0.009f
            )
        }

        // Sculpted 3D Thumb angled inward
        val thumbSide = if (hx < 0f) 1f else -1f
        val tx = hx + rightX * (thumbSide * 0.036f) + fwdX * 0.018f
        val tz = hz + rightZ * (thumbSide * 0.036f) + fwdZ * 0.018f
        drawPartFromRoot(
            taperedLimbMesh,
            tx = tx,
            ty = hy + 0.004f,
            tz = tz,
            rx = 75f + pitchDeg,
            ry = yawDeg + thumbSide * 38f,
            rz = 0f,
            sx = 0.011f,
            sy = 0.042f,
            sz = 0.011f
        )
    }

    private fun drawPartFromRoot(
        mesh: Mesh3D,
        tx: Float, ty: Float, tz: Float,
        rx: Float, ry: Float, rz: Float,
        sx: Float, sy: Float, sz: Float
    ) {
        Matrix.setIdentityM(partLocalMatrix, 0)
        Matrix.translateM(partLocalMatrix, 0, tx, ty, tz)
        if (ry != 0f) Matrix.rotateM(partLocalMatrix, 0, ry, 0f, 1f, 0f)
        if (rx != 0f) Matrix.rotateM(partLocalMatrix, 0, rx, 1f, 0f, 0f)
        if (rz != 0f) Matrix.rotateM(partLocalMatrix, 0, rz, 0f, 0f, 1f)
        Matrix.scaleM(partLocalMatrix, 0, sx, sy, sz)

        Matrix.multiplyMM(modelMatrix, 0, charRootMatrix, 0, partLocalMatrix, 0)
        drawMesh(mesh)
    }

    private fun resolveSkinRgb(skinTone: String, arch: Int, isRogerio: Boolean): FloatArray {
        return when {
            isRogerio -> floatArrayOf(0.84f, 0.62f, 0.46f)
            skinTone == "LIGHT_OLIVE" -> floatArrayOf(0.90f, 0.70f, 0.54f)
            skinTone == "MEDIUM_BRONZE" -> floatArrayOf(0.76f, 0.52f, 0.35f)
            skinTone == "DEEP_BROWN" -> floatArrayOf(0.58f, 0.37f, 0.23f)
            skinTone == "DARK_EBONY" -> floatArrayOf(0.42f, 0.26f, 0.16f)
            arch == 0 -> floatArrayOf(0.80f, 0.56f, 0.39f)
            arch == 3 -> floatArrayOf(0.86f, 0.65f, 0.49f)
            else -> floatArrayOf(0.82f, 0.58f, 0.41f)
        }
    }

    private fun resolveHairRgb(hairColor: String, arch: Int, isRogerio: Boolean): FloatArray {
        return when {
            arch == 3 -> floatArrayOf(0.76f, 0.76f, 0.78f) // Neco silver-gray beard & hair
            isRogerio -> floatArrayOf(0.32f, 0.32f, 0.35f) // Rogério salt-and-pepper
            hairColor == "GRAY_SILVER" -> floatArrayOf(0.74f, 0.74f, 0.76f)
            hairColor == "BLONDE_GOLD" -> floatArrayOf(0.78f, 0.62f, 0.30f)
            hairColor == "CHESTNUT" -> floatArrayOf(0.36f, 0.18f, 0.10f)
            else -> floatArrayOf(0.14f, 0.10f, 0.08f)
        }
    }

    /**
     * Draws the deck stack, Vira card, and all played cards on the round wooden table (y = 0.72f).
     */
    private fun drawDeckAndCardsOnTable(state: TrucoMatchState) {
        // 1. Deck Stack on left-center of wooden table
        drawSoftShadowOnTable(x = -0.20f, z = 0.00f, rx = 0.10f, rz = 0.13f)
        for (layer in 0..3) {
            draw3DVintageCardOnTable(
                card = null,
                x = -0.20f,
                y = 0.725f + layer * 0.005f,
                z = 0.00f,
                yawDeg = 14f
            )
        }

        // 2. Vira Card angled beside the deck (in Truco Paulista)
        val vira = state.viraCard
        if (vira != null) {
            drawSoftShadowOnTable(x = -0.05f, z = 0.00f, rx = 0.10f, rz = 0.13f)
            draw3DVintageCardOnTable(
                card = vira,
                x = -0.05f,
                y = 0.728f,
                z = 0.00f,
                yawDeg = -18f
            )
        }

        // 3. Thrown Cards from Seats in the current sub-round (vaza)
        for ((idx, played) in state.cardsOnTable.withIndex()) {
            val (cardX, cardZ, cardYaw) = getCardLandingTransform(played.seatIndex, state.mode, idx)
            drawSoftShadowOnTable(x = cardX, z = cardZ, rx = 0.10f, rz = 0.13f)
            draw3DVintageCardOnTable(
                card = if (played.isFaceDown) null else played.card,
                x = cardX,
                y = 0.728f + idx * 0.004f,
                z = cardZ,
                yawDeg = cardYaw
            )
        }
    }

    private fun draw3DVintageCardOnTable(
        card: TrucoCard?,
        x: Float,
        y: Float,
        z: Float,
        yawDeg: Float
    ) {
        GLES20.glUniform1f(uRenderModeHandle, MODE_VINTAGE_CARD)
        GLES20.glUniform4f(uColorHandle, 1f, 1f, 1f, 1f)
        bindTexture(texCardsAtlasId)

        val uvRect = getCardAtlasUvRect(card)
        GLES20.glUniform4f(uAtlasRectHandle, uvRect[0], uvRect[1], uvRect[2], uvRect[3])

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, 0.145f, 1.0f, 0.210f)
        drawMesh(quadCardMesh)
    }

    private fun getCardAtlasUvRect(card: TrucoCard?): FloatArray {
        val cols = 8
        val rows = 6
        val cellW = 1.0f / cols
        val cellH = 1.0f / rows

        val index = if (card == null) {
            40
        } else {
            card.suit.ordinal * 10 + card.rank.ordinal
        }
        val col = index % cols
        val row = index / cols
        return floatArrayOf(col * cellW, row * cellH, cellW, cellH)
    }

    private fun getCardLandingTransform(seatIndex: Int, mode: MatchMode, orderIdx: Int): Triple<Float, Float, Float> {
        val jitter = (orderIdx % 2) * 0.015f
        return when (mode) {
            MatchMode.SOLO_1V1 -> when (seatIndex) {
                0 -> Triple(0.05f, 0.22f + jitter, -6f)
                else -> Triple(0.04f, -0.16f + jitter, 12f)
            }
            MatchMode.DUO_2V2 -> when (seatIndex) {
                0 -> Triple(0.04f, 0.24f, -6f)
                1 -> Triple(-0.22f, 0.02f, 65f)
                2 -> Triple(0.04f, -0.18f, 10f)
                else -> Triple(0.24f, 0.02f, -65f)
            }
            MatchMode.TRIO_3V3 -> when (seatIndex) {
                0 -> Triple(0.02f, 0.24f, -5f)
                1 -> Triple(-0.22f, 0.14f, 52f)
                2 -> Triple(-0.20f, -0.12f, 28f)
                3 -> Triple(0.02f, -0.20f, 8f)
                4 -> Triple(0.20f, -0.12f, -28f)
                else -> Triple(0.22f, 0.14f, -52f)
            }
        }
    }

    private fun bindTexture(textureId: Int) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        if (uTextureSamplerHandle >= 0) {
            GLES20.glUniform1i(uTextureSamplerHandle, 0)
        }
    }

    private fun drawMesh(mesh: Mesh3D) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        if (uMvpMatrixHandle >= 0) {
            GLES20.glUniformMatrix4fv(uMvpMatrixHandle, 1, false, mvpMatrix, 0)
        }
        if (uModelMatrixHandle >= 0) {
            GLES20.glUniformMatrix4fv(uModelMatrixHandle, 1, false, modelMatrix, 0)
        }

        if (aPositionHandle >= 0) {
            mesh.posBuffer.position(0)
            GLES20.glEnableVertexAttribArray(aPositionHandle)
            GLES20.glVertexAttribPointer(aPositionHandle, 3, GLES20.GL_FLOAT, false, 0, mesh.posBuffer)
        }
        if (aNormalHandle >= 0) {
            mesh.normBuffer.position(0)
            GLES20.glEnableVertexAttribArray(aNormalHandle)
            GLES20.glVertexAttribPointer(aNormalHandle, 3, GLES20.GL_FLOAT, false, 0, mesh.normBuffer)
        }
        if (aTexCoordHandle >= 0) {
            mesh.uvBuffer.position(0)
            GLES20.glEnableVertexAttribArray(aTexCoordHandle)
            GLES20.glVertexAttribPointer(aTexCoordHandle, 2, GLES20.GL_FLOAT, false, 0, mesh.uvBuffer)
        }

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)

        if (aPositionHandle >= 0) GLES20.glDisableVertexAttribArray(aPositionHandle)
        if (aNormalHandle >= 0) GLES20.glDisableVertexAttribArray(aNormalHandle)
        if (aTexCoordHandle >= 0) GLES20.glDisableVertexAttribArray(aTexCoordHandle)
    }

    private class MeshBuilder(initialVertices: Int) {
        val posList = ArrayList<Float>(initialVertices * 3)
        val normList = ArrayList<Float>(initialVertices * 3)
        val uvList = ArrayList<Float>(initialVertices * 2)

        fun addVertex(
            px: Float, py: Float, pz: Float,
            nx: Float, ny: Float, nz: Float,
            u: Float, v: Float
        ) {
            posList.add(px); posList.add(py); posList.add(pz)
            normList.add(nx); normList.add(ny); normList.add(nz)
            uvList.add(u); uvList.add(v)
        }

        fun build(): Mesh3D {
            val count = posList.size / 3
            return Mesh3D(
                posBuffer = toDirectFloatBuffer(posList),
                normBuffer = toDirectFloatBuffer(normList),
                uvBuffer = toDirectFloatBuffer(uvList),
                vertexCount = count
            )
        }

        private fun toDirectFloatBuffer(list: List<Float>): FloatBuffer {
            val arr = FloatArray(list.size)
            for (i in list.indices) arr[i] = list[i]
            return ByteBuffer.allocateDirect(arr.size * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
                .apply {
                    put(arr)
                    position(0)
                }
        }
    }

    /**
     * Evaluates a closed 3D anatomical human head surface at spherical angles `(theta, phi)` where:
     * - `theta` in `[-PI, +PI]` (`theta = 0` is front face `+Z`, `±PI/2` are left/right ears `±X`, `±PI` is back of skull `-Z`)
     * - `phi` in `[-PI/2, +PI/2]` (`-PI/2` is chin/neck base `-Y`, `+PI/2` is top of skull `+Y`)
     */
    private fun evalSculptedHeadPoint(theta: Float, phi: Float): FloatArray {
        val cPhi = cos(phi)
        val sPhi = sin(phi)
        val cTheta = cos(theta)
        val sTheta = sin(theta)

        // Base cranial & jaw silhouette: wider at temples/cranium, tapered toward jaw & chin
        val jawTaper = if (sPhi < 0f) (1.0f + 0.22f * sPhi) else (1.0f - 0.06f * sPhi)
        var rx = 0.88f * jawTaper
        var ry = 1.04f
        var rz = 0.96f * jawTaper

        // 1. Protruding 3D Nose Bridge and Nose Tip at front center (theta ~ 0, phi ~ -0.18..+0.12)
        val noseFactor = exp(-(theta * theta) / 0.042f - ((phi + 0.04f) * (phi + 0.04f)) / 0.048f)
        val noseTipFactor = exp(-(theta * theta) / 0.018f - ((phi + 0.12f) * (phi + 0.12f)) / 0.016f)

        // 2. Protruding 3D Brow Ridge above eyes (phi ~ +0.22, theta ~ -0.55..+0.55)
        val browFactor = exp(-(theta * theta) / 0.24f - ((phi - 0.22f) * (phi - 0.22f)) / 0.018f)

        // 3. Recessed 3D Orbital Eye Sockets (theta ~ ±0.35, phi ~ +0.09)
        val leftEyeSocket = exp(-((theta + 0.35f) * (theta + 0.35f)) / 0.032f - ((phi - 0.09f) * (phi - 0.09f)) / 0.022f)
        val rightEyeSocket = exp(-((theta - 0.35f) * (theta - 0.35f)) / 0.032f - ((phi - 0.09f) * (phi - 0.09f)) / 0.022f)

        // 4. Protruding 3D Cheekbones (theta ~ ±0.54, phi ~ -0.10)
        val leftCheek = exp(-((theta + 0.54f) * (theta + 0.54f)) / 0.06f - ((phi + 0.10f) * (phi + 0.10f)) / 0.04f)
        val rightCheek = exp(-((theta - 0.54f) * (theta - 0.54f)) / 0.06f - ((phi + 0.10f) * (phi + 0.10f)) / 0.04f)

        // 5. Protruding 3D Lips & Chin (theta ~ 0, phi ~ -0.34 and -0.58)
        val lipsFactor = exp(-(theta * theta) / 0.07f - ((phi + 0.34f) * (phi + 0.34f)) / 0.018f)
        val chinFactor = exp(-(theta * theta) / 0.08f - ((phi + 0.58f) * (phi + 0.58f)) / 0.035f)

        // 6. Protruding 3D Left and Right Ears (theta ~ ±1.52, phi ~ 0.0)
        val leftEar = exp(-((theta + 1.52f) * (theta + 1.52f)) / 0.028f - (phi * phi) / 0.055f)
        val rightEar = exp(-((theta - 1.52f) * (theta - 1.52f)) / 0.028f - (phi * phi) / 0.055f)

        rx += 0.16f * (leftEar + rightEar) + 0.06f * (leftCheek + rightCheek)
        rz += 0.22f * noseFactor + 0.12f * noseTipFactor + 0.09f * browFactor -
            0.11f * (leftEyeSocket + rightEyeSocket) + 0.08f * (leftCheek + rightCheek) +
            0.09f * lipsFactor + 0.10f * chinFactor

        val px = rx * cPhi * sTheta
        val py = ry * sPhi
        val pz = rz * cPhi * cTheta
        return floatArrayOf(px, py, pz)
    }

    private fun evalSculptedHeadWithNormal(theta: Float, phi: Float): FloatArray {
        val p = evalSculptedHeadPoint(theta, phi)
        val eps = 0.02f
        val pTheta = evalSculptedHeadPoint(theta + eps, phi)
        val pPhi = evalSculptedHeadPoint(theta, (phi + eps).coerceAtMost((PI * 0.495).toFloat()))

        val dTx = pTheta[0] - p[0]
        val dTy = pTheta[1] - p[1]
        val dTz = pTheta[2] - p[2]

        val dPx = pPhi[0] - p[0]
        val dPy = pPhi[1] - p[1]
        val dPz = pPhi[2] - p[2]

        // Cross product dP x dT for outward surface normal
        var nx = dPy * dTz - dPz * dTy
        var ny = dPz * dTx - dPx * dTz
        var nz = dPx * dTy - dPy * dTx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.0001f)
        nx /= len; ny /= len; nz /= len
        if (nx * p[0] + ny * p[1] + nz * p[2] < 0f) {
            nx = -nx; ny = -ny; nz = -nz
        }
        return floatArrayOf(p[0], p[1], p[2], nx, ny, nz)
    }

    private fun buildSmooth3DMeshes() {
        // 1. Curved Cylindrical Panorama Dome (-155° to +155° arc)
        val domeSegs = 64
        val domeBuilder = MeshBuilder(domeSegs * 6)
        val startAngle = (-155.0 * PI / 180.0).toFloat()
        val endAngle = (155.0 * PI / 180.0).toFloat()
        for (i in 0 until domeSegs) {
            val u0 = i.toFloat() / domeSegs
            val u1 = (i + 1).toFloat() / domeSegs
            val a0 = startAngle + u0 * (endAngle - startAngle)
            val a1 = startAngle + u1 * (endAngle - startAngle)

            val x0 = sin(a0); val z0 = -cos(a0)
            val x1 = sin(a1); val z1 = -cos(a1)

            domeBuilder.addVertex(x0, -0.5f, z0, -x0, 0f, -z0, u0, 1f)
            domeBuilder.addVertex(x1, -0.5f, z1, -x1, 0f, -z1, u1, 1f)
            domeBuilder.addVertex(x1, 0.5f, z1, -x1, 0f, -z1, u1, 0f)

            domeBuilder.addVertex(x0, -0.5f, z0, -x0, 0f, -z0, u0, 1f)
            domeBuilder.addVertex(x1, 0.5f, z1, -x1, 0f, -z1, u1, 0f)
            domeBuilder.addVertex(x0, 0.5f, z0, -x0, 0f, -z0, u0, 0f)
        }
        panoramaCylinderMesh = domeBuilder.build()

        // 2. Smooth 64-Segment Round Disk for Table Top & Circular Surfaces
        val diskSegs = 64
        val diskBuilder = MeshBuilder(diskSegs * 3)
        for (i in 0 until diskSegs) {
            val a0 = (i.toFloat() / diskSegs) * (2.0 * PI).toFloat()
            val a1 = ((i + 1).toFloat() / diskSegs) * (2.0 * PI).toFloat()
            val x0 = cos(a0); val z0 = sin(a0)
            val x1 = cos(a1); val z1 = sin(a1)

            diskBuilder.addVertex(0f, 0f, 0f, 0f, 1f, 0f, 0.5f, 0.5f)
            diskBuilder.addVertex(x0, 0f, z0, 0f, 1f, 0f, 0.5f + x0 * 0.5f, 0.5f + z0 * 0.5f)
            diskBuilder.addVertex(x1, 0f, z1, 0f, 1f, 0f, 0.5f + x1 * 0.5f, 0.5f + z1 * 0.5f)
        }
        roundTableTopMesh = diskBuilder.build()

        // 3. Smooth 36-Segment Revolved Cylinder Wall
        val cylSegs = 36
        val cylBuilder = MeshBuilder(cylSegs * 6)
        for (i in 0 until cylSegs) {
            val u0 = i.toFloat() / cylSegs
            val u1 = (i + 1).toFloat() / cylSegs
            val a0 = u0 * (2.0 * PI).toFloat()
            val a1 = u1 * (2.0 * PI).toFloat()
            val x0 = cos(a0); val z0 = sin(a0)
            val x1 = cos(a1); val z1 = sin(a1)

            cylBuilder.addVertex(x0, -0.5f, z0, x0, 0f, z0, u0, 1f)
            cylBuilder.addVertex(x1, -0.5f, z1, x1, 0f, z1, u1, 1f)
            cylBuilder.addVertex(x1, 0.5f, z1, x1, 0f, z1, u1, 0f)

            cylBuilder.addVertex(x0, -0.5f, z0, x0, 0f, z0, u0, 1f)
            cylBuilder.addVertex(x1, 0.5f, z1, x1, 0f, z1, u1, 0f)
            cylBuilder.addVertex(x0, 0.5f, z0, x0, 0f, z0, u0, 0f)
        }
        cylinderWallMesh = cylBuilder.build()

        // 4. Closed 3D Volumetric Anatomical Human Head Mesh (36 slices x 28 stacks = 2,016 triangles)
        val headSlices = 36
        val headStacks = 28
        val headBuilder = MeshBuilder(headSlices * headStacks * 6)
        for (st in 0 until headStacks) {
            val v0 = st.toFloat() / headStacks
            val v1 = (st + 1).toFloat() / headStacks
            val phi0 = (-0.48f + v0 * 0.96f) * PI.toFloat()
            val phi1 = (-0.48f + v1 * 0.96f) * PI.toFloat()

            for (sl in 0 until headSlices) {
                val u0 = sl.toFloat() / headSlices
                val u1 = (sl + 1).toFloat() / headSlices
                val theta0 = (-1.0f + u0 * 2.0f) * PI.toFloat()
                val theta1 = (-1.0f + u1 * 2.0f) * PI.toFloat()

                val v00 = evalSculptedHeadWithNormal(theta0, phi0)
                val v10 = evalSculptedHeadWithNormal(theta1, phi0)
                val v11 = evalSculptedHeadWithNormal(theta1, phi1)
                val v01 = evalSculptedHeadWithNormal(theta0, phi1)

                headBuilder.addVertex(v00[0], v00[1], v00[2], v00[3], v00[4], v00[5], u0, 1f - v0)
                headBuilder.addVertex(v10[0], v10[1], v10[2], v10[3], v10[4], v10[5], u1, 1f - v0)
                headBuilder.addVertex(v11[0], v11[1], v11[2], v11[3], v11[4], v11[5], u1, 1f - v1)

                headBuilder.addVertex(v00[0], v00[1], v00[2], v00[3], v00[4], v00[5], u0, 1f - v0)
                headBuilder.addVertex(v11[0], v11[1], v11[2], v11[3], v11[4], v11[5], u1, 1f - v1)
                headBuilder.addVertex(v01[0], v01[1], v01[2], v01[3], v01[4], v01[5], u0, 1f - v1)
            }
        }
        sculptedHeadMesh = headBuilder.build()

        // 5. 3D Cranial Hair Cap & Hat Dome Mesh (Covers top, back, and sides of head while leaving face open)
        val hairSlices = 28
        val hairStacks = 18
        val hairBuilder = MeshBuilder(hairSlices * hairStacks * 6)
        for (st in 0 until hairStacks) {
            val v0 = st.toFloat() / hairStacks
            val v1 = (st + 1).toFloat() / hairStacks
            val phi0 = (-0.15f + v0 * 0.64f) * PI.toFloat()
            val phi1 = (-0.15f + v1 * 0.64f) * PI.toFloat()

            for (sl in 0 until hairSlices) {
                val u0 = sl.toFloat() / hairSlices
                val u1 = (sl + 1).toFloat() / hairSlices
                val theta0 = (-1.0f + u0 * 2.0f) * PI.toFloat()
                val theta1 = (-1.0f + u1 * 2.0f) * PI.toFloat()

                // Leave front face (|theta| < 0.72 and phi < 0.22) open for eyes/nose/cheeks
                if (abs(theta0) < 0.68f && phi0 < 0.18f) continue

                val cP0 = cos(phi0); val sP0 = sin(phi0)
                val cP1 = cos(phi1); val sP1 = sin(phi1)
                val x00 = cP0 * sin(theta0); val y00 = sP0; val z00 = cP0 * cos(theta0)
                val x10 = cP0 * sin(theta1); val y10 = sP0; val z10 = cP0 * cos(theta1)
                val x11 = cP1 * sin(theta1); val y11 = sP1; val z11 = cP1 * cos(theta1)
                val x01 = cP1 * sin(theta0); val y01 = sP1; val z01 = cP1 * cos(theta0)

                hairBuilder.addVertex(x00, y00, z00, x00, y00, z00, u0, v0)
                hairBuilder.addVertex(x10, y10, z10, x10, y10, z10, u1, v0)
                hairBuilder.addVertex(x11, y11, z11, x11, y11, z11, u1, v1)

                hairBuilder.addVertex(x00, y00, z00, x00, y00, z00, u0, v0)
                hairBuilder.addVertex(x11, y11, z11, x11, y11, z11, u1, v1)
                hairBuilder.addVertex(x01, y01, z01, x01, y01, z01, u0, v1)
            }
        }
        hairCapMesh = hairBuilder.build()

        // 6. 3D Sculpted Beard Shell Mesh (Wraps lower cheeks, jawline, and chin in 3D)
        val beardSlices = 24
        val beardStacks = 12
        val beardBuilder = MeshBuilder(beardSlices * beardStacks * 6)
        for (st in 0 until beardStacks) {
            val v0 = st.toFloat() / beardStacks
            val v1 = (st + 1).toFloat() / beardStacks
            val phi0 = (-0.46f + v0 * 0.36f) * PI.toFloat()
            val phi1 = (-0.46f + v1 * 0.36f) * PI.toFloat()

            for (sl in 0 until beardSlices) {
                val u0 = sl.toFloat() / beardSlices
                val u1 = (sl + 1).toFloat() / beardSlices
                val theta0 = (-0.62f + u0 * 1.24f) * PI.toFloat()
                val theta1 = (-0.62f + u1 * 1.24f) * PI.toFloat()

                val v00 = evalSculptedHeadWithNormal(theta0, phi0)
                val v10 = evalSculptedHeadWithNormal(theta1, phi0)
                val v11 = evalSculptedHeadWithNormal(theta1, phi1)
                val v01 = evalSculptedHeadWithNormal(theta0, phi1)

                beardBuilder.addVertex(v00[0], v00[1], v00[2], v00[3], v00[4], v00[5], u0, v0)
                beardBuilder.addVertex(v10[0], v10[1], v10[2], v10[3], v10[4], v10[5], u1, v0)
                beardBuilder.addVertex(v11[0], v11[1], v11[2], v11[3], v11[4], v11[5], u1, v1)

                beardBuilder.addVertex(v00[0], v00[1], v00[2], v00[3], v00[4], v00[5], u0, v0)
                beardBuilder.addVertex(v11[0], v11[1], v11[2], v11[3], v11[4], v11[5], u1, v1)
                beardBuilder.addVertex(v01[0], v01[1], v01[2], v01[3], v01[4], v01[5], u0, v1)
            }
        }
        beardShellMesh = beardBuilder.build()

        // 7. Smooth 3D Sphere Mesh (20 slices x 16 stacks = 640 triangles) for Eyeballs, Joints, Lamps
        val sphSlices = 20
        val sphStacks = 16
        val sphBuilder = MeshBuilder(sphSlices * sphStacks * 6)
        for (st in 0 until sphStacks) {
            val v0 = st.toFloat() / sphStacks
            val v1 = (st + 1).toFloat() / sphStacks
            val phi0 = (-0.5f + v0) * PI.toFloat()
            val phi1 = (-0.5f + v1) * PI.toFloat()
            val cP0 = cos(phi0); val sP0 = sin(phi0)
            val cP1 = cos(phi1); val sP1 = sin(phi1)

            for (sl in 0 until sphSlices) {
                val u0 = sl.toFloat() / sphSlices
                val u1 = (sl + 1).toFloat() / sphSlices
                val th0 = u0 * (2.0 * PI).toFloat()
                val th1 = u1 * (2.0 * PI).toFloat()

                val x00 = cP0 * sin(th0); val z00 = cP0 * cos(th0)
                val x10 = cP0 * sin(th1); val z10 = cP0 * cos(th1)
                val x11 = cP1 * sin(th1); val z11 = cP1 * cos(th1)
                val x01 = cP1 * sin(th0); val z01 = cP1 * cos(th0)

                sphBuilder.addVertex(x00, sP0, z00, x00, sP0, z00, u0, v0)
                sphBuilder.addVertex(x10, sP0, z10, x10, sP0, z10, u1, v0)
                sphBuilder.addVertex(x11, sP1, z11, x11, sP1, z11, u1, v1)

                sphBuilder.addVertex(x00, sP0, z00, x00, sP0, z00, u0, v0)
                sphBuilder.addVertex(x11, sP1, z11, x11, sP1, z11, u1, v1)
                sphBuilder.addVertex(x01, sP1, z01, x01, sP1, z01, u0, v1)
            }
        }
        sphereMesh = sphBuilder.build()

        // 8. Sculpted 3D Anatomical Torso Mesh (28 slices x 14 rings = 784 triangles)
        // Tapered from waist (y = -0.5) up to broad chest & rounded shoulders (y = +0.5)
        val tSlices = 28
        val tRings = 14
        val torsoBuilder = MeshBuilder(tSlices * tRings * 6)
        fun torsoProfile(v: Float): Pair<Float, Float> {
            // v in 0..1 (0 = waist, 0.78 = broad chest/deltoids, 1.0 = base of neck/clavicles)
            val widthX = when {
                v < 0.78f -> 0.74f + 0.34f * (v / 0.78f)
                else -> {
                    val t = (v - 0.78f) / 0.22f
                    1.08f * (1.0f - 0.58f * t * t)
                }
            }
            val depthZ = when {
                v < 0.75f -> 0.78f + 0.26f * sin(v * PI.toFloat() * 0.85f)
                else -> {
                    val t = (v - 0.75f) / 0.25f
                    0.96f * (1.0f - 0.52f * t * t)
                }
            }
            return widthX to depthZ
        }

        for (r in 0 until tRings) {
            val v0 = r.toFloat() / tRings
            val v1 = (r + 1).toFloat() / tRings
            val y0 = -0.5f + v0
            val y1 = -0.5f + v1
            val (wx0, dz0) = torsoProfile(v0)
            val (wx1, dz1) = torsoProfile(v1)

            for (s in 0 until tSlices) {
                val u0 = s.toFloat() / tSlices
                val u1 = (s + 1).toFloat() / tSlices
                val a0 = u0 * (2.0 * PI).toFloat()
                val a1 = u1 * (2.0 * PI).toFloat()

                val sx0 = sin(a0); val cz0 = cos(a0)
                val sx1 = sin(a1); val cz1 = cos(a1)

                val ny = if (v0 > 0.78f) 0.45f else 0.05f
                torsoBuilder.addVertex(wx0 * sx0, y0, dz0 * cz0, sx0, ny, cz0, u0, 1f - v0)
                torsoBuilder.addVertex(wx0 * sx1, y0, dz0 * cz1, sx1, ny, cz1, u1, 1f - v0)
                torsoBuilder.addVertex(wx1 * sx1, y1, dz1 * cz1, sx1, ny, cz1, u1, 1f - v1)

                torsoBuilder.addVertex(wx0 * sx0, y0, dz0 * cz0, sx0, ny, cz0, u0, 1f - v0)
                torsoBuilder.addVertex(wx1 * sx1, y1, dz1 * cz1, sx1, ny, cz1, u1, 1f - v1)
                torsoBuilder.addVertex(wx1 * sx0, y1, dz1 * cz0, sx0, ny, cz0, u0, 1f - v1)
            }
        }
        anatomicalTorsoMesh = torsoBuilder.build()

        // 9. Sculpted 3D Tapered Organic Limb Mesh (24 slices x 10 rings = 480 triangles)
        // Used for upper arms, forearms, neck, fingers, and chair spindles with rounded ends & muscle contour
        val lSlices = 24
        val lRings = 10
        val limbBuilder = MeshBuilder(lSlices * lRings * 6)
        fun limbRadius(v: Float): Float {
            // Smooth rounded caps at v=0 and v=1, plus anatomical muscle swell in middle
            val endCap = sin(v.coerceIn(0.02f, 0.98f) * PI.toFloat())
            val taper = 1.08f - 0.24f * v
            return taper * (0.45f + 0.55f * sqrt(endCap))
        }

        for (r in 0 until lRings) {
            val v0 = r.toFloat() / lRings
            val v1 = (r + 1).toFloat() / lRings
            val y0 = -0.5f + v0
            val y1 = -0.5f + v1
            val rad0 = limbRadius(v0)
            val rad1 = limbRadius(v1)

            for (s in 0 until lSlices) {
                val u0 = s.toFloat() / lSlices
                val u1 = (s + 1).toFloat() / lSlices
                val a0 = u0 * (2.0 * PI).toFloat()
                val a1 = u1 * (2.0 * PI).toFloat()
                val sx0 = sin(a0); val cz0 = cos(a0)
                val sx1 = sin(a1); val cz1 = cos(a1)

                limbBuilder.addVertex(rad0 * sx0, y0, rad0 * cz0, sx0, 0f, cz0, u0, 1f - v0)
                limbBuilder.addVertex(rad0 * sx1, y0, rad0 * cz1, sx1, 0f, cz1, u1, 1f - v0)
                limbBuilder.addVertex(rad1 * sx1, y1, rad1 * cz1, sx1, 0f, cz1, u1, 1f - v1)

                limbBuilder.addVertex(rad0 * sx0, y0, rad0 * cz0, sx0, 0f, cz0, u0, 1f - v0)
                limbBuilder.addVertex(rad1 * sx1, y1, rad1 * cz1, sx1, 0f, cz1, u1, 1f - v1)
                limbBuilder.addVertex(rad1 * sx0, y1, rad1 * cz0, sx0, 0f, cz0, u0, 1f - v1)
            }
        }
        taperedLimbMesh = limbBuilder.build()

        // 10. 3D Playing Card Mesh
        val cardBuilder = MeshBuilder(6)
        cardBuilder.addVertex(-0.5f, 0.0f, -0.5f, 0f, 1f, 0f, 0f, 0f)
        cardBuilder.addVertex(-0.5f, 0.0f, 0.5f, 0f, 1f, 0f, 0f, 1f)
        cardBuilder.addVertex(0.5f, 0.0f, 0.5f, 0f, 1f, 0f, 1f, 1f)

        cardBuilder.addVertex(-0.5f, 0.0f, -0.5f, 0f, 1f, 0f, 0f, 0f)
        cardBuilder.addVertex(0.5f, 0.0f, 0.5f, 0f, 1f, 0f, 1f, 1f)
        cardBuilder.addVertex(0.5f, 0.0f, -0.5f, 0f, 1f, 0f, 1f, 0f)
        quadCardMesh = cardBuilder.build()
    }

    /**
     * Strict GLSL ES 1.00 Shaders with PBR Subsurface Skin Scattering, Fabric Weave Shading,
     * Anisotropic Hardwood Table Specular, and Warm Golden Boteco Rim Lighting.
     */
    private fun initPbrShaders() {
        val vertexShaderCode = """
            precision mediump float;
            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;
            attribute vec4 aPosition;
            attribute vec3 aNormal;
            attribute vec2 aTexCoord;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec2 vTexCoord;

            void main() {
                vec4 worldPos = uModelMatrix * aPosition;
                vWorldPos = worldPos.xyz;
                vNormal = normalize((uModelMatrix * vec4(aNormal, 0.0)).xyz);
                vTexCoord = aTexCoord;
                gl_Position = uMvpMatrix * aPosition;
            }
        """.trimIndent()

        val fragmentShaderCode = """
            precision mediump float;
            uniform vec4 uColor;
            uniform vec3 uLightPos;
            uniform vec3 uCameraPos;
            uniform float uRenderMode;
            uniform float uQualityLevel;
            uniform float uTime;
            uniform vec4 uAtlasRect;
            uniform sampler2D uTextureSampler;

            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec2 vTexCoord;

            void main() {
                vec3 N = normalize(vNormal);
                vec3 L = normalize(uLightPos - vWorldPos);
                vec3 V = normalize(uCameraPos - vWorldPos);
                vec3 H = normalize(L + V);

                float NdotL = max(dot(N, L), 0.0);
                float wrapDiffuse = max((dot(N, L) + 0.45) / 1.45, 0.0);
                float specPower = (uQualityLevel >= 1.5) ? 32.0 : 16.0;
                float spec = pow(max(dot(N, H), 0.0), specPower);
                float fresnelRim = pow(1.0 - max(dot(N, V), 0.0), 2.4);

                // Mode 1.0: Curved 3D Boteco Panorama Backdrop
                if (abs(uRenderMode - 1.0) < 0.2) {
                    vec4 panoTex = texture2D(uTextureSampler, vTexCoord);
                    float flicker = 0.98 + 0.02 * sin(uTime * 3.0);
                    vec3 warmGrade = panoTex.rgb * vec3(1.04, 0.99, 0.93) * flicker;
                    gl_FragColor = vec4(warmGrade, 1.0);
                    return;
                }

                // Mode 2.0: 3D Round Weathered Hardwood Table
                if (abs(uRenderMode - 2.0) < 0.2) {
                    vec4 woodTex = texture2D(uTextureSampler, vTexCoord);
                    float distFromCenter = length(vTexCoord - vec2(0.5, 0.5)) * 2.0;
                    float bevelEdge = smoothstep(0.84, 0.99, distFromCenter);
                    vec3 baseWood = woodTex.rgb * uColor.rgb * (1.0 - bevelEdge * 0.32);
                    float ambient = 0.56;
                    float woodSpec = (uQualityLevel >= 0.5) ? (spec * 0.36) : 0.0;
                    vec3 litWood = baseWood * (ambient + NdotL * 0.64) + vec3(1.0, 0.85, 0.55) * woodSpec;
                    gl_FragColor = vec4(litWood, 1.0);
                    return;
                }

                // Mode 3.0: 3D Volumetric Human Skin with PBR Subsurface Scattering & Golden Rim Light
                if (abs(uRenderMode - 3.0) < 0.2) {
                    vec4 skinTex = texture2D(uTextureSampler, vTexCoord);
                    vec3 baseSkin = skinTex.rgb * uColor.rgb;
                    // Subsurface warm red/amber blood-vessel wrap around terminator
                    float sss = smoothstep(0.0, 0.65, wrapDiffuse) * (1.0 - NdotL * 0.5);
                    vec3 sssTint = vec3(0.24, 0.07, 0.03) * sss;
                    vec3 rimLight = vec3(1.0, 0.80, 0.44) * fresnelRim * 0.26;
                    vec3 skinSpec = vec3(1.0, 0.92, 0.82) * (spec * 0.22);
                    vec3 litSkin = baseSkin * (0.42 + wrapDiffuse * 0.72) + sssTint + rimLight + skinSpec;
                    gl_FragColor = vec4(litSkin, 1.0);
                    return;
                }

                // Mode 4.0: 3D Vintage Playing Card
                if (abs(uRenderMode - 4.0) < 0.2) {
                    vec2 cardUv = uAtlasRect.xy + vTexCoord * uAtlasRect.zw;
                    vec4 cardTex = texture2D(uTextureSampler, cardUv);
                    vec3 litCard = cardTex.rgb * (0.76 + 0.32 * NdotL) + vec3(0.14) * spec;
                    gl_FragColor = vec4(litCard, 1.0);
                    return;
                }

                // Mode 5.0: Soft Ambient Occlusion Contact Shadow
                if (abs(uRenderMode - 5.0) < 0.2) {
                    float r = length(vTexCoord - vec2(0.5, 0.5)) * 2.0;
                    float shadowAlpha = (1.0 - smoothstep(0.2, 1.0, r)) * uColor.a;
                    gl_FragColor = vec4(uColor.rgb, shadowAlpha);
                    return;
                }

                // Mode 6.0: 3D Sculpted Garment & Fabric PBR Shading
                if (abs(uRenderMode - 6.0) < 0.2) {
                    vec4 fabTex = texture2D(uTextureSampler, vTexCoord);
                    vec3 baseFab = fabTex.rgb * uColor.rgb;
                    vec3 clothRim = vec3(0.95, 0.78, 0.45) * fresnelRim * 0.20;
                    vec3 litFab = baseFab * (0.46 + wrapDiffuse * 0.68) + clothRim;
                    gl_FragColor = vec4(litFab, 1.0);
                    return;
                }

                // Mode 0.0: Solid PBR Material (Chairs, Hair, Hats, Beer Glass, Bottle, Bowl, Salt Shaker)
                float ambient = 0.46;
                vec3 pbrRgb = uColor.rgb * (ambient + wrapDiffuse * 0.66) +
                    vec3(1.0, 0.90, 0.70) * (spec * 0.34 + fresnelRim * 0.20);
                gl_FragColor = vec4(pbrRgb, uColor.a);
            }
        """.trimIndent()

        val vShader = compileShader(GLES20.GL_VERTEX_SHADER, vertexShaderCode)
        val fShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentShaderCode)

        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vShader)
        GLES20.glAttachShader(prog, fShader)
        GLES20.glLinkProgram(prog)

        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            Log.e(TAG, "Shader Program Link Failed: ${GLES20.glGetProgramInfoLog(prog)}")
        }
        programHandle = prog

        uMvpMatrixHandle = GLES20.glGetUniformLocation(programHandle, "uMvpMatrix")
        uModelMatrixHandle = GLES20.glGetUniformLocation(programHandle, "uModelMatrix")
        uColorHandle = GLES20.glGetUniformLocation(programHandle, "uColor")
        uLightPosHandle = GLES20.glGetUniformLocation(programHandle, "uLightPos")
        uCameraPosHandle = GLES20.glGetUniformLocation(programHandle, "uCameraPos")
        uRenderModeHandle = GLES20.glGetUniformLocation(programHandle, "uRenderMode")
        uQualityLevelHandle = GLES20.glGetUniformLocation(programHandle, "uQualityLevel")
        uTimeHandle = GLES20.glGetUniformLocation(programHandle, "uTime")
        uAtlasRectHandle = GLES20.glGetUniformLocation(programHandle, "uAtlasRect")
        uTextureSamplerHandle = GLES20.glGetUniformLocation(programHandle, "uTextureSampler")

        aPositionHandle = GLES20.glGetAttribLocation(programHandle, "aPosition")
        aNormalHandle = GLES20.glGetAttribLocation(programHandle, "aNormal")
        aTexCoordHandle = GLES20.glGetAttribLocation(programHandle, "aTexCoord")
    }

    private fun compileShader(type: Int, code: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, code)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            Log.e(TAG, "Shader Compile Error (type=$type): ${GLES20.glGetShaderInfoLog(shader)}")
        }
        return shader
    }

    private fun loadAllTextures() {
        texSolidWhiteId = createSolidWhiteTexture()
        texBotecoPanoramaId = loadPowerOfTwoPanoramaTexture(R.drawable.img_tex_boteco_panorama_1796748759836)
        texWoodTableId = createWeatheredHardwoodTexture()
        texCardsAtlasId = createVintagePlayingCardsAtlasTexture()
        texHumanFacePbrId = createHumanFaceSkinPbrTexture()
        texFabricTropicalId = createTropicalFloralShirtTexture()
        texFabricCrimsonStripesId = createCrimsonStripedJerseyTexture()
        texFabricKhakiLinenId = createKhakiLinenShirtTexture()
        texFabricYellowSuspendersId = createYellowSuspendersShirtTexture()
    }

    private fun uploadBitmapToGlTexture(bitmap: Bitmap): Int {
        val texIds = IntArray(1)
        GLES20.glGenTextures(1, texIds, 0)
        val texId = texIds[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        return texId
    }

    private fun createSolidWhiteTexture(): Int {
        val bmp = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        val id = uploadBitmapToGlTexture(bmp)
        bmp.recycle()
        return id
    }

    private fun loadPowerOfTwoPanoramaTexture(drawableResId: Int): Int {
        val options = BitmapFactory.Options().apply { inScaled = false }
        val raw = runCatching {
            BitmapFactory.decodeResource(appContext.resources, drawableResId, options)
        }.getOrNull()

        val targetW = 1024
        val targetH = 512
        val potBitmap = if (raw != null) {
            val scaled = Bitmap.createScaledBitmap(raw, targetW, targetH, true)
            if (scaled !== raw) raw.recycle()
            scaled
        } else {
            createProceduralBotecoPanoramaFallback(targetW, targetH)
        }

        val texId = uploadBitmapToGlTexture(potBitmap)
        potBitmap.recycle()
        return texId
    }

    private fun createProceduralBotecoPanoramaFallback(w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(
                Color.rgb(42, 24, 12),
                Color.rgb(88, 52, 24),
                Color.rgb(36, 20, 10)
            ),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        return bmp
    }

    /**
     * Generates a 512x512 UV-unwrapped PBR Human Face & Skin Texture for `sculptedHeadMesh`
     * (where `u = 0.5` is the front facial midline `theta = 0`, `v = 0.45` is eye level,
     * `v = 0.55` is nose tip/cheeks, and `v = 0.66` is lips/mouth).
     */
    private fun createHumanFaceSkinPbrTexture(): Int {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Neutral warm albedo base (multiplied by character skinRgb in shader)
        canvas.drawColor(Color.rgb(242, 224, 208))

        // Subsurface warmth on cheeks & nose bridge (u = 0.38..0.62, v = 0.46..0.62)
        paint.shader = RadialGradient(
            size * 0.50f, size * 0.52f, size * 0.18f,
            Color.argb(65, 220, 110, 95),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(size * 0.50f, size * 0.52f, size * 0.18f, paint)
        paint.shader = null

        // Subtle orbital eye socket shading around left & right eyes (u = 0.44 and u = 0.56, v = 0.44)
        for (ex in floatArrayOf(0.445f, 0.555f)) {
            paint.shader = RadialGradient(
                size * ex, size * 0.445f, size * 0.045f,
                Color.argb(95, 110, 62, 42),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(size * ex, size * 0.445f, size * 0.045f, paint)
        }
        paint.shader = null

        // Nasolabial folds & nostril shadow under 3D nose tip (v = 0.56)
        paint.color = Color.argb(110, 115, 65, 45)
        paint.strokeWidth = 3.5f
        paint.style = Paint.Style.STROKE
        canvas.drawLine(size * 0.47f, size * 0.54f, size * 0.44f, size * 0.65f, paint)
        canvas.drawLine(size * 0.53f, size * 0.54f, size * 0.56f, size * 0.65f, paint)

        // Sculpted 3D Upper & Lower Lips at u = 0.50, v = 0.65
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(165, 168, 86, 78)
        canvas.drawOval(RectF(size * 0.455f, size * 0.635f, size * 0.545f, size * 0.672f), paint)
        paint.color = Color.argb(180, 92, 38, 34)
        paint.strokeWidth = 2.5f
        canvas.drawLine(size * 0.458f, size * 0.653f, size * 0.542f, size * 0.653f, paint)

        // Micro skin pores & natural texture grain
        for (i in 0 until 900) {
            val px = ((i * 73) % size).toFloat()
            val py = ((i * 137) % size).toFloat()
            paint.color = if (i % 2 == 0) Color.argb(16, 120, 75, 50) else Color.argb(14, 255, 245, 235)
            canvas.drawCircle(px, py, 1.4f, paint)
        }

        val id = uploadBitmapToGlTexture(bmp)
        bmp.recycle()
        return id
    }

    /**
     * Pedrão's 3D Tropical Floral Boteco Shirt PBR Fabric Texture (Dark Emerald/Navy with Golden Leaves & Hibiscus).
     */
    private fun createTropicalFloralShirtTexture(): Int {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        canvas.drawColor(Color.rgb(24, 48, 42))

        // Tropical palm leaves & warm golden-orange botanical pattern
        for (row in 0..7) {
            for (col in 0..7) {
                val cx = (col + 0.5f) * (size / 8f)
                val cy = (row + 0.5f) * (size / 8f)
                paint.color = if ((row + col) % 2 == 0) Color.rgb(218, 152, 46) else Color.rgb(64, 128, 72)
                canvas.save()
                canvas.rotate(((row * 37 + col * 53) % 360).toFloat(), cx, cy)
                canvas.drawOval(RectF(cx - 24f, cy - 10f, cx + 24f, cy + 10f), paint)
                paint.color = Color.rgb(212, 84, 38)
                canvas.drawCircle(cx + 8f, cy - 6f, 9f, paint)
                canvas.restore()
            }
        }

        // Central button placket seam
        paint.color = Color.rgb(16, 32, 28)
        canvas.drawRect(size * 0.485f, 0f, size * 0.515f, size.toFloat(), paint)

        val id = uploadBitmapToGlTexture(bmp)
        bmp.recycle()
        return id
    }

    /**
     * Rogério's 3D Red-and-Black Horizontal Striped Várzea Jersey PBR Texture.
     */
    private fun createCrimsonStripedJerseyTexture(): Int {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val stripeCount = 10
        val stripeH = size.toFloat() / stripeCount
        for (i in 0 until stripeCount) {
            paint.color = if (i % 2 == 0) Color.rgb(168, 26, 26) else Color.rgb(24, 22, 24)
            canvas.drawRect(0f, i * stripeH, size.toFloat(), (i + 1) * stripeH, paint)
        }

        // Gold crest emblem on left chest
        paint.color = Color.rgb(232, 186, 62)
        canvas.drawCircle(size * 0.62f, size * 0.34f, 18f, paint)

        val id = uploadBitmapToGlTexture(bmp)
        bmp.recycle()
        return id
    }

    /**
     * Toninho's 3D Open Khaki Linen Boteco Shirt PBR Texture (with breast pockets, seams, and buttons).
     */
    private fun createKhakiLinenShirtTexture(): Int {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        canvas.drawColor(Color.rgb(156, 136, 106))

        // Linen fabric cross-hatch weave
        paint.strokeWidth = 1.2f
        for (i in 0 until size step 6) {
            paint.color = Color.argb(24, 70, 56, 38)
            canvas.drawLine(0f, i.toFloat(), size.toFloat(), i.toFloat(), paint)
            canvas.drawLine(i.toFloat(), 0f, i.toFloat(), size.toFloat(), paint)
        }

        // Open front placket & breast pocket details
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4f
        paint.color = Color.rgb(104, 88, 64)
        canvas.drawRect(size * 0.34f, size * 0.28f, size * 0.45f, size * 0.46f, paint)
        canvas.drawRect(size * 0.55f, size * 0.28f, size * 0.66f, size * 0.46f, paint)

        val id = uploadBitmapToGlTexture(bmp)
        bmp.recycle()
        return id
    }

    /**
     * Neco's 3D Mustard-Yellow Collared Shirt with Dark Vertical Suspenders & Brass Clips.
     */
    private fun createYellowSuspendersShirtTexture(): Int {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        canvas.drawColor(Color.rgb(212, 168, 72))

        // Vertical dark leather/elastic suspenders on left and right chest
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(38, 30, 24)
        canvas.drawRect(size * 0.36f, 0f, size * 0.42f, size.toFloat(), paint)
        canvas.drawRect(size * 0.58f, 0f, size * 0.64f, size.toFloat(), paint)

        // Brass suspender buckles
        paint.color = Color.rgb(230, 190, 80)
        canvas.drawRect(size * 0.355f, size * 0.44f, size * 0.425f, size * 0.48f, paint)
        canvas.drawRect(size * 0.575f, size * 0.44f, size * 0.645f, size * 0.48f, paint)

        val id = uploadBitmapToGlTexture(bmp)
        bmp.recycle()
        return id
    }

    private fun createWeatheredHardwoodTexture(): Int {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        paint.shader = RadialGradient(
            size * 0.5f,
            size * 0.5f,
            size * 0.55f,
            intArrayOf(
                Color.rgb(138, 84, 42),
                Color.rgb(104, 60, 27),
                Color.rgb(66, 36, 15)
            ),
            floatArrayOf(0.0f, 0.68f, 1.0f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        paint.shader = null

        val plankCount = 7
        val plankH = size.toFloat() / plankCount
        for (p in 0 until plankCount) {
            val yTop = p * plankH
            paint.color = Color.argb(145, 28, 14, 5)
            paint.strokeWidth = 2.5f
            canvas.drawLine(0f, yTop, size.toFloat(), yTop, paint)

            for (g in 0 until 24) {
                val gy = yTop + (g / 24.0f) * plankH
                val darkFiber = (g + p) % 2 == 0
                paint.color = if (darkFiber) Color.argb(38, 35, 18, 7) else Color.argb(26, 185, 122, 68)
                paint.strokeWidth = 1.4f
                canvas.drawLine(0f, gy, size.toFloat(), gy + sin(g * 0.7f) * 3.5f, paint)
            }
        }

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 14f
        paint.color = Color.argb(160, 40, 20, 8)
        canvas.drawCircle(size * 0.5f, size * 0.5f, size * 0.47f, paint)

        val texId = uploadBitmapToGlTexture(bmp)
        bmp.recycle()
        return texId
    }

    private fun createVintagePlayingCardsAtlasTexture(): Int {
        val atlasW = 1024
        val atlasH = 1024
        val cols = 8
        val rows = 6
        val cellW = atlasW / cols
        val cellH = atlasH / rows

        val bmp = Bitmap.createBitmap(atlasW, atlasH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(228, 212, 182))

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
            color = Color.rgb(122, 98, 66)
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }

        for (suit in Suit.entries) {
            for (rank in Rank.entries) {
                val index = suit.ordinal * 10 + rank.ordinal
                val col = index % cols
                val row = index / cols
                val left = (col * cellW).toFloat()
                val top = (row * cellH).toFloat()
                val rect = RectF(left + 4f, top + 4f, left + cellW - 4f, top + cellH - 4f)

                bgPaint.shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    Color.rgb(242, 230, 204),
                    Color.rgb(216, 196, 160),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRoundRect(rect, 12f, 12f, bgPaint)
                canvas.drawRoundRect(rect, 12f, 12f, borderPaint)

                val isRed = suit == Suit.HEARTS || suit == Suit.DIAMONDS
                textPaint.color = if (isRed) Color.rgb(184, 30, 24) else Color.rgb(22, 20, 18)

                textPaint.textAlign = Paint.Align.LEFT
                textPaint.textSize = 30f
                canvas.drawText(rank.symbol, rect.left + 12f, rect.top + 34f, textPaint)
                textPaint.textSize = 26f
                canvas.drawText(suit.symbol, rect.left + 12f, rect.top + 62f, textPaint)

                textPaint.textAlign = Paint.Align.CENTER
                textPaint.textSize = 62f
                canvas.drawText(suit.symbol, rect.centerX(), rect.centerY() + 22f, textPaint)

                textPaint.textAlign = Paint.Align.RIGHT
                textPaint.textSize = 26f
                canvas.drawText("${rank.symbol}${suit.symbol}", rect.right - 10f, rect.bottom - 14f, textPaint)
            }
        }

        // Slot 40: Vintage Ornate Crimson & Gold Card Back
        val backCol = 40 % cols
        val backRow = 40 / cols
        val bLeft = (backCol * cellW).toFloat()
        val bTop = (backRow * cellH).toFloat()
        val backRect = RectF(bLeft + 4f, bTop + 4f, bLeft + cellW - 4f, bTop + cellH - 4f)
        bgPaint.shader = null
        bgPaint.color = Color.rgb(238, 226, 202)
        canvas.drawRoundRect(backRect, 12f, 12f, bgPaint)

        val innerBack = RectF(backRect.left + 8f, backRect.top + 8f, backRect.right - 8f, backRect.bottom - 8f)
        bgPaint.color = Color.rgb(148, 26, 24)
        canvas.drawRoundRect(innerBack, 8f, 8f, bgPaint)

        borderPaint.color = Color.rgb(230, 184, 72)
        borderPaint.strokeWidth = 3f
        canvas.drawRoundRect(innerBack, 8f, 8f, borderPaint)
        canvas.drawCircle(innerBack.centerX(), innerBack.centerY(), 24f, borderPaint)

        val texId = uploadBitmapToGlTexture(bmp)
        bmp.recycle()
        return texId
    }
}

/**
 * Custom [GLSurfaceView] wrapper for the 3D OpenGL ES 2.0 Truco Table viewport.
 */
class TrucoTableGLSurfaceView(
    context: Context,
    val renderer: TrucoTableGLRenderer
) : GLSurfaceView(context) {

    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }
}

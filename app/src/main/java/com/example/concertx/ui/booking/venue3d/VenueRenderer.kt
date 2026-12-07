package com.example.concertx.ui.booking.venue3d

import android.graphics.Color
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.SystemClock
import com.example.concertx.data.booking.Seat
import com.example.concertx.data.booking.SeatSection
import com.example.concertx.data.booking.VenueLayout
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class VenueRenderer(
    private val seat: Seat?,
    private val sectionColors: Map<SeatSection, Int>,
    private val backgroundColor: Int
) : GLSurfaceView.Renderer {

    enum class CameraMode { SEAT, OVERVIEW }

    @Volatile
    var cameraMode = CameraMode.SEAT
        private set

    private var program = 0
    private var positionHandle = 0
    private var normalHandle = 0
    private var colorHandle = 0
    private var mvpHandle = 0
    private var lightHandle = 0
    private var tintHandle = 0
    private var emissiveHandle = 0
    private var alphaHandle = 0
    private var fogColorHandle = 0

    private lateinit var staticMesh: Mesh
    private lateinit var crowdMesh: Mesh
    private lateinit var screenMesh: Mesh
    private lateinit var highlightMesh: Mesh
    private lateinit var beaconMesh: Mesh
    private lateinit var beamMesh: Mesh

    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val viewProjection = FloatArray(16)
    private val model = FloatArray(16)
    private val mvp = FloatArray(16)
    private val fogColor = floatArrayOf(
        Color.red(backgroundColor) / 255f,
        Color.green(backgroundColor) / 255f,
        Color.blue(backgroundColor) / 255f
    )

    private val seatEye = VenueLayout.eyePosition(seat)
    private val seatTarget = VenueLayout.STAGE_TARGET
    private val baseYaw: Float
    private val basePitch: Float

    @Volatile
    private var yawOffset = 0f

    @Volatile
    private var pitchOffset = 0f

    @Volatile
    private var orbitAngle = 0f

    private var transitionFrom = 1f
    private var transitionTo = 0f
    private var transitionStart = 0L
    private var startTime = 0L

    init {
        val dx = seatTarget[0] - seatEye[0]
        val dy = seatTarget[1] - seatEye[1]
        val dz = seatTarget[2] - seatEye[2]
        baseYaw = atan2(dx, dz)
        basePitch = atan2(dy, sqrt(dx * dx + dz * dz))
    }

    fun setCameraMode(mode: CameraMode) {
        if (mode == cameraMode) return
        val now = SystemClock.uptimeMillis()
        transitionFrom = currentOverviewWeight(now)
        transitionTo = if (mode == CameraMode.OVERVIEW) 1f else 0f
        transitionStart = now
        cameraMode = mode
    }

    fun look(deltaX: Float, deltaY: Float) {
        if (cameraMode == CameraMode.OVERVIEW) {
            orbitAngle -= deltaX * ORBIT_SENSITIVITY
        } else {
            yawOffset = (yawOffset - deltaX * LOOK_SENSITIVITY).coerceIn(-MAX_YAW, MAX_YAW)
            pitchOffset = (pitchOffset - deltaY * LOOK_SENSITIVITY).coerceIn(-MAX_PITCH, MAX_PITCH)
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(fogColor[0], fogColor[1], fogColor[2], 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        program = createProgram()
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        normalHandle = GLES20.glGetAttribLocation(program, "aNormal")
        colorHandle = GLES20.glGetAttribLocation(program, "aColor")
        mvpHandle = GLES20.glGetUniformLocation(program, "uMvp")
        lightHandle = GLES20.glGetUniformLocation(program, "uLight")
        tintHandle = GLES20.glGetUniformLocation(program, "uTint")
        emissiveHandle = GLES20.glGetUniformLocation(program, "uEmissive")
        alphaHandle = GLES20.glGetUniformLocation(program, "uAlpha")
        fogColorHandle = GLES20.glGetUniformLocation(program, "uFogColor")

        staticMesh = buildStaticScene().build().also { it.upload() }
        crowdMesh = buildCrowd().build().also { it.upload() }
        screenMesh = buildScreens().build().also { it.upload() }
        highlightMesh = buildHighlight().build().also { it.upload() }
        beaconMesh = buildBeacon().build().also { it.upload() }
        beamMesh = MeshBuilder().beam(BEAM_LENGTH, BEAM_RADIUS, Color.WHITE).build().also { it.upload() }

        startTime = SystemClock.uptimeMillis()
        transitionStart = startTime
        transitionFrom = 1f
        transitionTo = if (cameraMode == CameraMode.OVERVIEW) 1f else 0f
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1)
        Matrix.perspectiveM(projection, 0, FIELD_OF_VIEW, aspect, NEAR_PLANE, FAR_PLANE)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = SystemClock.uptimeMillis()
        val time = (now - startTime) / 1000f
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        updateCamera(now, time)
        Matrix.multiplyMM(viewProjection, 0, projection, 0, view, 0)

        GLES20.glUseProgram(program)
        GLES20.glUniform3f(lightHandle, 0.35f, 0.9f, 0.45f)
        GLES20.glUniform3fv(fogColorHandle, 1, fogColor, 0)

        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
        drawMesh(staticMesh, identity(), 0f, 0f, 0f, 0f, 0f, 1f)

        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, 0f, (sin(time * CROWD_BOUNCE_SPEED) * CROWD_BOUNCE_HEIGHT).coerceAtLeast(0f), 0f)
        drawMesh(crowdMesh, model, 0f, 0f, 0f, 0f, 0f, 1f)

        val hue = (time * SCREEN_HUE_SPEED) % 360f
        val screenColor = Color.HSVToColor(floatArrayOf(hue, SCREEN_SATURATION, SCREEN_VALUE))
        drawMesh(
            screenMesh, identity(),
            Color.red(screenColor) / 255f, Color.green(screenColor) / 255f, Color.blue(screenColor) / 255f,
            SCREEN_TINT, 1f, 1f
        )

        val glow = 0.5f + 0.5f * sin(time * HIGHLIGHT_PULSE_SPEED)
        drawMesh(highlightMesh, identity(), 1f, 0.84f, 0.2f, 0.4f + 0.5f * glow, 0.6f, 1f)

        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        val overviewWeight = currentOverviewWeight(now)
        if (overviewWeight > 0.01f) {
            drawMesh(beaconMesh, identity(), 1f, 0.84f, 0.2f, 1f, 1f, (0.25f + 0.35f * glow) * overviewWeight)
        }
        drawBeams(time, SEAT_BEAM_FACTOR + (1f - SEAT_BEAM_FACTOR) * overviewWeight)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawBeams(time: Float, strength: Float) {
        BEAM_X.forEachIndexed { index, x ->
            val swing = sin(time * BEAM_SWING_SPEED + index * 1.3f) * BEAM_SWING_DEGREES
            val tilt = BEAM_TILT_DEGREES + sin(time * 0.6f + index) * 10f
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, x, TRUSS_HEIGHT, -1f)
            Matrix.rotateM(model, 0, -tilt, 1f, 0f, 0f)
            Matrix.rotateM(model, 0, swing, 0f, 0f, 1f)
            val hue = (time * 40f + index * 70f) % 360f
            val color = Color.HSVToColor(floatArrayOf(hue, 0.7f, 1f))
            drawMesh(
                beamMesh, model,
                Color.red(color) / 255f, Color.green(color) / 255f, Color.blue(color) / 255f,
                1f, 1f, BEAM_ALPHA * strength
            )
        }
    }

    private fun drawMesh(
        mesh: Mesh,
        modelMatrix: FloatArray,
        tintR: Float,
        tintG: Float,
        tintB: Float,
        tintAmount: Float,
        emissive: Float,
        alpha: Float
    ) {
        Matrix.multiplyMM(mvp, 0, viewProjection, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvp, 0)
        GLES20.glUniform4f(tintHandle, tintR, tintG, tintB, tintAmount)
        GLES20.glUniform1f(emissiveHandle, emissive)
        GLES20.glUniform1f(alphaHandle, alpha)
        mesh.draw(positionHandle, normalHandle, colorHandle)
    }

    private val identityMatrix = FloatArray(16).also { Matrix.setIdentityM(it, 0) }

    private fun identity(): FloatArray = identityMatrix

    private fun currentOverviewWeight(now: Long): Float {
        val t = ((now - transitionStart) / TRANSITION_MILLIS.toFloat()).coerceIn(0f, 1f)
        val eased = t * t * (3f - 2f * t)
        return transitionFrom + (transitionTo - transitionFrom) * eased
    }

    private fun updateCamera(now: Long, time: Float) {
        val weight = currentOverviewWeight(now)
        val angle = orbitAngle + if (cameraMode == CameraMode.OVERVIEW) time * ORBIT_AUTO_SPEED else 0f
        val overviewEye = floatArrayOf(
            sin(angle) * ORBIT_RADIUS,
            ORBIT_HEIGHT,
            ORBIT_CENTER_Z + cos(angle) * ORBIT_RADIUS
        )
        val overviewTarget = floatArrayOf(0f, 0f, ORBIT_CENTER_Z - 6f)
        val yaw = baseYaw + yawOffset
        val pitch = basePitch + pitchOffset
        val seatLook = floatArrayOf(
            seatEye[0] + sin(yaw) * cos(pitch) * 10f,
            seatEye[1] + sin(pitch) * 10f,
            seatEye[2] + cos(yaw) * cos(pitch) * 10f
        )
        val eye = FloatArray(3) { seatEye[it] + (overviewEye[it] - seatEye[it]) * weight }
        val target = FloatArray(3) { seatLook[it] + (overviewTarget[it] - seatLook[it]) * weight }
        Matrix.setLookAtM(view, 0, eye[0], eye[1], eye[2], target[0], target[1], target[2], 0f, 1f, 0f)
    }

    private fun buildScreens(): MeshBuilder {
        val mesh = MeshBuilder()
        addLedWall(mesh, VenueLayout.SCREEN.minX, SCREEN_BOTTOM, VenueLayout.SCREEN.maxX, SCREEN_TOP, VenueLayout.SCREEN.minZ, SCREEN_COLUMNS, SCREEN_ROWS)
        addLedWall(mesh, -17.5f, 4f, -15f, 9f, -6f, SIDE_SCREEN_COLUMNS, SIDE_SCREEN_ROWS)
        addLedWall(mesh, 15f, 4f, 17.5f, 9f, -6f, SIDE_SCREEN_COLUMNS, SIDE_SCREEN_ROWS)
        return mesh
    }

    private fun addLedWall(
        mesh: MeshBuilder,
        minX: Float,
        minY: Float,
        maxX: Float,
        maxY: Float,
        z: Float,
        columns: Int,
        rows: Int
    ) {
        val cellW = (maxX - minX) / columns
        val cellH = (maxY - minY) / rows
        for (column in 0 until columns) {
            for (row in 0 until rows) {
                val x = minX + column * cellW
                val y = minY + row * cellH
                val shade = if ((column + row) % 2 == 0) LED_DARK else LED_LIGHT
                mesh.box(x + LED_GAP, y + LED_GAP, z, x + cellW - LED_GAP, y + cellH - LED_GAP, z + LED_DEPTH, shade)
            }
        }
    }

    private fun buildStaticScene(): MeshBuilder {
        val mesh = MeshBuilder()
        mesh.box(-30f, -0.2f, -14f, 30f, 0f, 52f, FLOOR)
        mesh.box(-30f, 0f, -14.5f, 30f, 20f, -14f, WALL)
        mesh.box(-30.5f, 0f, -14f, -30f, 20f, 52f, WALL)
        mesh.box(30f, 0f, -14f, 30.5f, 20f, 52f, WALL)
        mesh.box(-30f, 0f, 52f, 30f, 20f, 52.5f, WALL)
        for (z in listOf(-2f, 10f, 22f, 34f, 46f)) mesh.box(-30f, 17.6f, z - 0.3f, 30f, 18f, z + 0.3f, TRUSS)

        val stage = VenueLayout.STAGE
        mesh.box(stage.minX, 0f, stage.minZ, stage.maxX, 1.6f, stage.maxZ, STAGE)
        mesh.box(stage.minX, 1.45f, stage.maxZ - 0.05f, stage.maxX, 1.6f, stage.maxZ + 0.05f, STAGE_LIP)
        mesh.box(-11.8f, 0f, -1.3f, -11.2f, TRUSS_HEIGHT, -0.7f, TRUSS)
        mesh.box(11.2f, 0f, -1.3f, 11.8f, TRUSS_HEIGHT, -0.7f, TRUSS)
        mesh.box(-11.8f, TRUSS_HEIGHT, -1.3f, 11.8f, TRUSS_HEIGHT + 0.6f, -0.7f, TRUSS)
        mesh.box(-15f, 0f, -4f, -12.5f, 7f, -1.5f, SPEAKER)
        mesh.box(12.5f, 0f, -4f, 15f, 7f, -1.5f, SPEAKER)
        mesh.box(-2f, 1.6f, -5f, 2f, 2.4f, -3.4f, SPEAKER)

        val festival = VenueLayout.FESTIVAL_AREA
        mesh.box(festival.minX, 0f, festival.minZ, festival.maxX, 0.03f, festival.maxZ, darken(sectionColors.getValue(SeatSection.FESTIVAL), 0.25f))
        mesh.box(festival.minX, 0f, festival.minZ - 0.1f, festival.maxX, 1.1f, festival.minZ, BARRIER)
        mesh.box(festival.minX, 0f, festival.maxZ, festival.maxX, 1.1f, festival.maxZ + 0.1f, BARRIER)
        mesh.box(-14f, 0f, 2.5f, 14f, 1.1f, 2.6f, BARRIER)

        listOf(SeatSection.VIP, SeatSection.CAT1, SeatSection.CAT2).forEach { section ->
            val seatColor = darken(sectionColors.getValue(section), 0.75f)
            val backColor = darken(sectionColors.getValue(section), 0.55f)
            val halfWidth = section.seatsPerRow * VenueLayout.SEAT_SPACING / 2f + 0.6f
            for (row in 0 until section.rows) {
                val z = VenueLayout.rowZ(section, row)
                val y = VenueLayout.rowY(section, row)
                if (y > 0f) mesh.box(-halfWidth, 0f, z - 0.56f, halfWidth, y, z + 0.56f, RISER)
                for (number in 1..section.seatsPerRow) {
                    val x = VenueLayout.seatX(section, number)
                    mesh.box(x - 0.34f, y, z - 0.28f, x + 0.34f, y + 0.45f, z + 0.28f, seatColor)
                    mesh.box(x - 0.34f, y + 0.45f, z + 0.18f, x + 0.34f, y + 0.95f, z + 0.28f, backColor)
                }
            }
        }

        for (step in 0 until SIDE_STAND_STEPS) {
            val height = 0.8f + step * 0.7f
            mesh.box(18f + step, 0f, 4f, 19f + step, height, 38f, RISER)
            mesh.box(-19f - step, 0f, 4f, -18f - step, height, 38f, RISER)
        }
        return mesh
    }

    private fun buildCrowd(): MeshBuilder {
        val mesh = MeshBuilder()
        val random = Random(CROWD_SEED)
        val area = VenueLayout.FESTIVAL_AREA
        val viewpoint = VenueLayout.FESTIVAL_VIEWPOINT
        var placed = 0
        while (placed < CROWD_SIZE) {
            val x = area.minX + 0.6f + random.nextFloat() * (area.maxX - area.minX - 1.2f)
            val z = area.minZ + 0.6f + random.nextFloat() * (area.maxZ - area.minZ - 1.2f)
            val dx = x - viewpoint[0]
            val dz = z - viewpoint[2]
            if (seat == null && dx * dx + dz * dz < CROWD_CLEARANCE) continue
            val height = 1.45f + random.nextFloat() * 0.35f
            val shirt = CROWD_COLORS[random.nextInt(CROWD_COLORS.size)]
            mesh.box(x - 0.22f, 0f, z - 0.15f, x + 0.22f, height - 0.28f, z + 0.15f, shirt)
            mesh.box(x - 0.12f, height - 0.26f, z - 0.12f, x + 0.12f, height, z + 0.12f, SKIN)
            placed++
        }
        return mesh
    }

    private fun buildHighlight(): MeshBuilder {
        val mesh = MeshBuilder()
        if (seat == null) {
            val viewpoint = VenueLayout.FESTIVAL_VIEWPOINT
            mesh.box(viewpoint[0] - 0.6f, 0.03f, viewpoint[2] - 0.6f, viewpoint[0] + 0.6f, 0.08f, viewpoint[2] + 0.6f, Color.WHITE)
        } else {
            val position = VenueLayout.seatPosition(seat)
            mesh.box(position[0] - 0.4f, position[1], position[2] - 0.32f, position[0] + 0.4f, position[1] + 0.5f, position[2] + 0.32f, Color.WHITE)
        }
        return mesh
    }

    private fun buildBeacon(): MeshBuilder {
        val position = if (seat == null) {
            floatArrayOf(VenueLayout.FESTIVAL_VIEWPOINT[0], 0f, VenueLayout.FESTIVAL_VIEWPOINT[2])
        } else {
            VenueLayout.seatPosition(seat)
        }
        return MeshBuilder().box(
            position[0] - 0.25f, position[1] + 0.5f, position[2] - 0.25f,
            position[0] + 0.25f, position[1] + BEACON_HEIGHT, position[2] + 0.25f,
            Color.WHITE
        )
    }

    private fun darken(color: Int, factor: Float): Int = Color.rgb(
        (Color.red(color) * factor).toInt(),
        (Color.green(color) * factor).toInt(),
        (Color.blue(color) * factor).toInt()
    )

    private fun createProgram(): Int {
        val vertexShader = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fragmentShader = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        return GLES20.glCreateProgram().also { id ->
            GLES20.glAttachShader(id, vertexShader)
            GLES20.glAttachShader(id, fragmentShader)
            GLES20.glLinkProgram(id)
        }
    }

    private fun compileShader(type: Int, source: String): Int =
        GLES20.glCreateShader(type).also { id ->
            GLES20.glShaderSource(id, source)
            GLES20.glCompileShader(id)
        }

    private companion object {
        const val FIELD_OF_VIEW = 62f
        const val NEAR_PLANE = 0.1f
        const val FAR_PLANE = 200f
        const val TRANSITION_MILLIS = 2200L
        const val ORBIT_RADIUS = 58f
        const val ORBIT_HEIGHT = 40f
        const val ORBIT_CENTER_Z = 20f
        const val ORBIT_AUTO_SPEED = 0.08f
        const val ORBIT_SENSITIVITY = 0.006f
        const val LOOK_SENSITIVITY = 0.004f
        const val MAX_YAW = 1.9f
        const val MAX_PITCH = 0.7f
        const val TRUSS_HEIGHT = 12f
        const val BEAM_LENGTH = 22f
        const val BEAM_RADIUS = 2.2f
        const val BEAM_ALPHA = 0.16f
        const val BEAM_TILT_DEGREES = 35f
        const val BEAM_SWING_DEGREES = 28f
        const val BEAM_SWING_SPEED = 0.9f
        const val BEACON_HEIGHT = 9f
        const val SCREEN_HUE_SPEED = 30f
        const val SCREEN_SATURATION = 0.55f
        const val SCREEN_VALUE = 1f
        const val SCREEN_TINT = 0.7f
        const val SEAT_BEAM_FACTOR = 0.25f
        const val SCREEN_BOTTOM = 4.5f
        const val SCREEN_TOP = 10.5f
        const val SCREEN_COLUMNS = 10
        const val SCREEN_ROWS = 4
        const val SIDE_SCREEN_COLUMNS = 2
        const val SIDE_SCREEN_ROWS = 3
        const val LED_GAP = 0.06f
        const val LED_DEPTH = 0.3f
        val LED_DARK = Color.rgb(60, 60, 80)
        val LED_LIGHT = Color.rgb(150, 150, 170)
        const val HIGHLIGHT_PULSE_SPEED = 4f
        const val CROWD_BOUNCE_SPEED = 7f
        const val CROWD_BOUNCE_HEIGHT = 0.08f
        const val CROWD_SIZE = 280
        const val CROWD_SEED = 7
        const val CROWD_CLEARANCE = 1.6f
        const val SIDE_STAND_STEPS = 8
        val BEAM_X = floatArrayOf(-9f, -4.5f, 0f, 4.5f, 9f)
        val FLOOR = Color.rgb(40, 36, 62)
        val WALL = Color.rgb(30, 26, 52)
        val TRUSS = Color.rgb(70, 70, 82)
        val STAGE = Color.rgb(16, 16, 20)
        val STAGE_LIP = Color.rgb(168, 85, 247)
        val SPEAKER = Color.rgb(28, 28, 32)
        val BARRIER = Color.rgb(120, 120, 130)
        val RISER = Color.rgb(58, 54, 86)
        val SKIN = Color.rgb(170, 130, 100)
        val CROWD_COLORS = listOf(
            Color.rgb(30, 30, 40), Color.rgb(60, 20, 40), Color.rgb(20, 40, 70),
            Color.rgb(90, 90, 100), Color.rgb(120, 30, 60), Color.rgb(40, 60, 40)
        )

        const val VERTEX_SHADER = """
            uniform mat4 uMvp;
            uniform vec3 uLight;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            attribute vec3 aColor;
            varying vec3 vLit;
            varying vec3 vBase;
            varying float vFog;
            void main() {
                float diffuse = max(dot(normalize(aNormal), normalize(uLight)), 0.0);
                vLit = aColor * (0.5 + 0.6 * diffuse);
                vBase = aColor;
                gl_Position = uMvp * vec4(aPosition, 1.0);
                vFog = clamp((gl_Position.w - 45.0) / 140.0, 0.0, 0.5);
            }
        """

        const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec4 uTint;
            uniform float uEmissive;
            uniform float uAlpha;
            uniform vec3 uFogColor;
            varying vec3 vLit;
            varying vec3 vBase;
            varying float vFog;
            void main() {
                vec3 color = mix(vLit, vBase, uEmissive);
                color = mix(color, uTint.rgb, uTint.a);
                color = mix(color, uFogColor, vFog * (1.0 - uEmissive));
                gl_FragColor = vec4(color, uAlpha);
            }
        """
    }
}

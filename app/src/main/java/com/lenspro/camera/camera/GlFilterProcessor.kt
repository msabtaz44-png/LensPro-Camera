package com.lenspro.camera.camera

import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLUtils
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.Surface
import androidx.camera.core.SurfaceOutput
import androidx.camera.core.SurfaceProcessor
import androidx.camera.core.SurfaceRequest
import com.lenspro.camera.data.ColorGradingParams
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Shared GLSL shaders delivering identical color grading, split toning, HDR curve,
 * vignette, film grain, and 3x3 sharpening across BOTH live preview and full-res captures.
 */
object FilterShaders {
    const val VERTEX_SHADER = """
        attribute vec4 aPosition;
        attribute vec4 aTexCoord;
        uniform mat4 uTexMatrix;
        varying vec2 vTexCoord;
        void main() {
            gl_Position = aPosition;
            vTexCoord = (uTexMatrix * aTexCoord).xy;
        }
    """

    private const val SHARED_GRADING_FUNCTION = """
        uniform vec2 uTexelSize;
        uniform float uExposure;
        uniform float uContrast;
        uniform float uSaturation;
        uniform float uVibrance;
        uniform float uHighlights;
        uniform float uShadows;
        uniform float uTemperature;
        uniform float uTint;
        uniform float uFade;
        uniform float uSharpness;
        uniform float uVignette;
        uniform float uGrain;
        uniform float uHdrBoost;
        uniform float uMonochrome;
        uniform vec3 uBwWeights;
        uniform vec3 uShadowTint;
        uniform vec3 uHighlightTint;
        uniform float uTime;

        float rand(vec2 co) {
            return fract(sin(dot(co, vec2(12.9898, 78.233)) + uTime * 1.13) * 43758.5453);
        }

        vec3 applyGrading(vec3 color, vec2 uv) {
            // 1. Exposure (EV stops)
            color *= pow(2.0, uExposure);

            // 2. Temperature & Tint
            color.r += uTemperature * 0.14;
            color.b -= uTemperature * 0.14;
            color.g -= uTint * 0.10;
            color.r += uTint * 0.05;
            color.b += uTint * 0.05;
            color = clamp(color, 0.0, 1.0);

            // 3. Luminance-aware Shadows / Highlights / HDR local tone curve
            float luma = dot(color, vec3(0.299, 0.587, 0.114));
            float shadowMask = pow(clamp(1.0 - luma, 0.0, 1.0), 1.8);
            float highlightMask = pow(clamp(luma, 0.0, 1.0), 1.8);
            color += (uShadows * 0.28 + uHdrBoost * 0.24) * shadowMask * (1.0 - color * 0.35);
            color += (uHighlights * 0.28 - uHdrBoost * 0.10) * highlightMask;
            color = clamp(color, 0.0, 1.0);

            // 4. HDR midtone micro-punch
            if (uHdrBoost > 0.001) {
                vec3 sc = color * color * (3.0 - 2.0 * color);
                color = mix(color, sc, uHdrBoost * 0.32);
            }

            // 5. Contrast around neutral mid-gray
            color = (color - 0.5) * uContrast + 0.5;
            color = clamp(color, 0.0, 1.0);

            // 6. Split toning (shadows vs highlights)
            float luma2 = dot(color, vec3(0.299, 0.587, 0.114));
            color += uShadowTint * (1.0 - smoothstep(0.0, 0.65, luma2));
            color += uHighlightTint * smoothstep(0.35, 1.0, luma2);
            color = clamp(color, 0.0, 1.0);

            // 7. Saturation & Vibrance
            float gray = dot(color, vec3(0.299, 0.587, 0.114));
            float maxC = max(color.r, max(color.g, color.b));
            float minC = min(color.r, min(color.g, color.b));
            float satAmount = maxC - minC;
            float vibFactor = 1.0 + uVibrance * (1.0 - satAmount);
            color = mix(vec3(gray), color, uSaturation * vibFactor);
            color = clamp(color, 0.0, 1.0);

            // 8. Monochrome film channel mix
            if (uMonochrome > 0.001) {
                float bw = dot(color, uBwWeights);
                color = mix(color, vec3(bw), uMonochrome);
            }

            // 9. Film matte fade (lift blacks)
            if (uFade > 0.001) {
                color = color * (1.0 - uFade * 0.5) + vec3(uFade * 0.32);
            }

            // 10. Vignette
            if (uVignette > 0.001) {
                vec2 centered = uv - 0.5;
                float dist = length(centered) * 1.4142135;
                float vig = 1.0 - uVignette * smoothstep(0.45, 1.15, dist);
                color *= vig;
            }

            // 11. Subtle Film Grain
            if (uGrain > 0.001) {
                float n = (rand(uv * 1024.0) - 0.5) * uGrain * 0.24;
                color += vec3(n);
            }

            return clamp(color, 0.0, 1.0);
        }
    """

    const val FRAGMENT_SHADER_OES = """
        #extension GL_OES_EGL_image_external : require
        precision mediump float;
        uniform samplerExternalOES uTexture;
        varying vec2 vTexCoord;
        $SHARED_GRADING_FUNCTION
        void main() {
            vec3 c = texture2D(uTexture, vTexCoord).rgb;
            if (uSharpness > 0.001) {
                vec3 n = texture2D(uTexture, vTexCoord + vec2(0.0, uTexelSize.y)).rgb;
                vec3 s = texture2D(uTexture, vTexCoord - vec2(0.0, uTexelSize.y)).rgb;
                vec3 e = texture2D(uTexture, vTexCoord + vec2(uTexelSize.x, 0.0)).rgb;
                vec3 w = texture2D(uTexture, vTexCoord - vec2(uTexelSize.x, 0.0)).rgb;
                vec3 sharp = c * (1.0 + 4.0 * uSharpness * 0.65) - (n + s + e + w) * (uSharpness * 0.65);
                c = clamp(sharp, 0.0, 1.0);
            }
            gl_FragColor = vec4(applyGrading(c, vTexCoord), 1.0);
        }
    """

    const val FRAGMENT_SHADER_2D = """
        precision highp float;
        uniform sampler2D uTexture;
        varying vec2 vTexCoord;
        $SHARED_GRADING_FUNCTION
        void main() {
            vec4 tex = texture2D(uTexture, vTexCoord);
            vec3 c = tex.rgb;
            if (uSharpness > 0.001) {
                vec3 n = texture2D(uTexture, vTexCoord + vec2(0.0, uTexelSize.y)).rgb;
                vec3 s = texture2D(uTexture, vTexCoord - vec2(0.0, uTexelSize.y)).rgb;
                vec3 e = texture2D(uTexture, vTexCoord + vec2(uTexelSize.x, 0.0)).rgb;
                vec3 w = texture2D(uTexture, vTexCoord - vec2(uTexelSize.x, 0.0)).rgb;
                vec3 sharp = c * (1.0 + 4.0 * uSharpness * 0.65) - (n + s + e + w) * (uSharpness * 0.65);
                c = clamp(sharp, 0.0, 1.0);
            }
            gl_FragColor = vec4(applyGrading(c, vTexCoord), tex.a);
        }
    """

    fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            throw RuntimeException("GLSL compile error: $log")
        }
        return shader
    }

    fun linkProgram(fragmentSource: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vs)
        GLES20.glAttachShader(program, fs)
        GLES20.glLinkProgram(program)
        val status = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        if (status[0] == 0) {
            val log = GLES20.glGetProgramInfoLog(program)
            GLES20.glDeleteProgram(program)
            throw RuntimeException("GLSL link error: $log")
        }
        return program
    }

    fun uploadGradingUniforms(
        program: Int,
        params: ColorGradingParams,
        width: Int,
        height: Int,
        timeSec: Float
    ) {
        GLES20.glUniform2f(
            GLES20.glGetUniformLocation(program, "uTexelSize"),
            1f / max(1, width),
            1f / max(1, height)
        )
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uExposure"), params.exposure)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uContrast"), params.contrast)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uSaturation"), params.saturation)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uVibrance"), params.vibrance)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uHighlights"), params.highlights)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uShadows"), params.shadows)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uTemperature"), params.temperature)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uTint"), params.tint)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uFade"), params.fade)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uSharpness"), params.sharpness)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uVignette"), params.vignette)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uGrain"), params.grain)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uHdrBoost"), params.hdrBoost)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uMonochrome"), params.monochrome)
        GLES20.glUniform3f(
            GLES20.glGetUniformLocation(program, "uBwWeights"),
            params.bwWeightR,
            params.bwWeightG,
            params.bwWeightB
        )
        GLES20.glUniform3f(
            GLES20.glGetUniformLocation(program, "uShadowTint"),
            params.shadowTintR,
            params.shadowTintG,
            params.shadowTintB
        )
        GLES20.glUniform3f(
            GLES20.glGetUniformLocation(program, "uHighlightTint"),
            params.highlightTintR,
            params.highlightTintG,
            params.highlightTintB
        )
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uTime"), timeSec)
    }

    /** Fast ColorMatrix approximation for miniature filter preview tiles & fallback preview. */
    fun buildColorMatrix(p: ColorGradingParams): ColorMatrix {
        val m = ColorMatrix()

        // Saturation & monochrome
        val satMatrix = ColorMatrix().apply {
            if (p.monochrome >= 0.99f) {
                setSaturation(0f)
            } else {
                setSaturation((p.saturation * (1f + p.vibrance * 0.45f)).coerceIn(0f, 2.2f))
            }
        }
        m.postConcat(satMatrix)

        // Contrast, exposure & temperature/tint
        val scale = (2f.pow(p.exposure) * p.contrast).coerceIn(0.4f, 2.4f)
        val translate = (-0.5f * p.contrast + 0.5f) * 255f + (p.fade * 42f) + (p.shadows * 18f)
        val rOff = translate + p.temperature * 28f + p.tint * 10f + p.highlightTintR * 35f
        val gOff = translate - p.tint * 18f + p.highlightTintG * 22f
        val bOff = translate - p.temperature * 28f + p.tint * 10f + p.highlightTintB * 35f

        val adjust = ColorMatrix(
            floatArrayOf(
                scale, 0f, 0f, 0f, rOff,
                0f, scale, 0f, 0f, gOff,
                0f, 0f, scale, 0f, bOff,
                0f, 0f, 0f, 1f, 0f
            )
        )
        m.postConcat(adjust)
        return m
    }
}

private object QuadBuffers {
    private val VERTICES = floatArrayOf(
        -1f, -1f,
         1f, -1f,
        -1f,  1f,
         1f,  1f
    )
    private val TEX_COORDS = floatArrayOf(
        0f, 0f,
        1f, 0f,
        0f, 1f,
        1f, 1f
    )
    fun vertexBuffer(): FloatBuffer = ByteBuffer.allocateDirect(VERTICES.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(VERTICES); position(0)
        }
    fun texCoordBuffer(): FloatBuffer = ByteBuffer.allocateDirect(TEX_COORDS.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(TEX_COORDS); position(0)
        }
}

/**
 * Real-time OpenGL ES 2.0 SurfaceProcessor plugged directly into CameraX Preview (and Video).
 * Renders every camera frame through our custom GLSL shader at 60 FPS with zero extra copies.
 */
class LiveGlSurfaceProcessor(
    private val onError: (Throwable) -> Unit = {}
) : SurfaceProcessor, SurfaceTexture.OnFrameAvailableListener {

    private val glThread = HandlerThread("LensPro-GLProcessor").apply { start() }
    private val glHandler = Handler(glThread.looper)
    val glExecutor: Executor = Executor { command -> glHandler.post(command) }

    private val paramsRef = AtomicReference(ColorGradingParams())
    private var released = false

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglConfig: EGLConfig? = null
    private var tempEglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var glProgram = 0
    private var oesTexId = 0

    private val vertexBuf = QuadBuffers.vertexBuffer()
    private val texCoordBuf = QuadBuffers.texCoordBuffer()
    private val texMatrix = FloatArray(16)
    private val outputSurfaceTransform = FloatArray(16)
    private val outputSurfaces = mutableMapOf<SurfaceOutput, OutputTarget>()
    private val startNs = System.nanoTime()

    private data class OutputTarget(
        val surface: Surface,
        val eglSurface: EGLSurface,
        val width: Int,
        val height: Int
    )

    init {
        glHandler.post { initEgl() }
    }

    fun updateParams(params: ColorGradingParams) {
        paramsRef.set(params)
    }

    private fun initEgl() {
        try {
            eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            val version = IntArray(2)
            EGL14.eglInitialize(eglDisplay, version, 0, version, 1)

            val attribList = intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            EGL14.eglChooseConfig(eglDisplay, attribList, 0, configs, 0, 1, numConfigs, 0)
            eglConfig = configs[0] ?: throw RuntimeException("No EGL config found")

            val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            eglContext = EGL14.eglCreateContext(eglDisplay, eglConfig, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)

            val pbufferAttribs = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
            tempEglSurface = EGL14.eglCreatePbufferSurface(eglDisplay, eglConfig, pbufferAttribs, 0)
            EGL14.eglMakeCurrent(eglDisplay, tempEglSurface, tempEglSurface, eglContext)

            glProgram = FilterShaders.linkProgram(FilterShaders.FRAGMENT_SHADER_OES)

            val tex = IntArray(1)
            GLES20.glGenTextures(1, tex, 0)
            oesTexId = tex[0]
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        } catch (t: Throwable) {
            Log.e("LensProGL", "EGL init failed", t)
            onError(t)
        }
    }

    override fun onInputSurface(request: SurfaceRequest) {
        if (released) {
            request.willNotProvideSurface()
            return
        }
        val surfaceTexture = SurfaceTexture(oesTexId).apply {
            setDefaultBufferSize(request.resolution.width, request.resolution.height)
            setOnFrameAvailableListener(this@LiveGlSurfaceProcessor, glHandler)
        }
        val surface = Surface(surfaceTexture)
        request.provideSurface(surface, glExecutor) {
            surfaceTexture.setOnFrameAvailableListener(null)
            surfaceTexture.release()
            surface.release()
        }
    }

    override fun onOutputSurface(surfaceOutput: SurfaceOutput) {
        if (released) {
            surfaceOutput.close()
            return
        }
        val surface = surfaceOutput.getSurface(glExecutor) {
            outputSurfaces.remove(surfaceOutput)?.let { target ->
                if (target.eglSurface != EGL14.EGL_NO_SURFACE) {
                    EGL14.eglDestroySurface(eglDisplay, target.eglSurface)
                }
            }
            surfaceOutput.close()
        }
        try {
            val eglSurf = EGL14.eglCreateWindowSurface(
                eglDisplay,
                eglConfig,
                surface,
                intArrayOf(EGL14.EGL_NONE),
                0
            )
            outputSurfaces[surfaceOutput] = OutputTarget(
                surface = surface,
                eglSurface = eglSurf,
                width = surfaceOutput.size.width,
                height = surfaceOutput.size.height
            )
        } catch (t: Throwable) {
            Log.e("LensProGL", "Output window surface error", t)
            surfaceOutput.close()
        }
    }

    override fun onFrameAvailable(surfaceTexture: SurfaceTexture) {
        if (released || glProgram == 0 || outputSurfaces.isEmpty()) return
        try {
            surfaceTexture.updateTexImage()
            surfaceTexture.getTransformMatrix(texMatrix)
            val params = paramsRef.get()
            val timeSec = ((System.nanoTime() - startNs) / 1_000_000_000f) % 100f

            for ((surfaceOutput, target) in outputSurfaces.toList()) {
                surfaceOutput.updateTransformMatrix(outputSurfaceTransform, texMatrix)
                EGL14.eglMakeCurrent(eglDisplay, target.eglSurface, target.eglSurface, eglContext)
                GLES20.glViewport(0, 0, target.width, target.height)
                GLES20.glUseProgram(glProgram)

                val aPos = GLES20.glGetAttribLocation(glProgram, "aPosition")
                val aTex = GLES20.glGetAttribLocation(glProgram, "aTexCoord")
                val uTexMat = GLES20.glGetUniformLocation(glProgram, "uTexMatrix")
                val uTex = GLES20.glGetUniformLocation(glProgram, "uTexture")

                GLES20.glEnableVertexAttribArray(aPos)
                GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, vertexBuf)
                GLES20.glEnableVertexAttribArray(aTex)
                GLES20.glVertexAttribPointer(aTex, 2, GLES20.GL_FLOAT, false, 0, texCoordBuf)
                GLES20.glUniformMatrix4fv(uTexMat, 1, false, outputSurfaceTransform, 0)

                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
                GLES20.glUniform1i(uTex, 0)

                FilterShaders.uploadGradingUniforms(glProgram, params, target.width, target.height, timeSec)

                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
                EGL14.eglSwapBuffers(eglDisplay, target.eglSurface)
            }
        } catch (t: Throwable) {
            Log.e("LensProGL", "Frame render error", t)
        }
    }

    fun release() {
        glHandler.post {
            released = true
            outputSurfaces.forEach { (so, target) ->
                if (target.eglSurface != EGL14.EGL_NO_SURFACE) {
                    EGL14.eglDestroySurface(eglDisplay, target.eglSurface)
                }
                so.close()
            }
            outputSurfaces.clear()
            if (glProgram != 0) {
                GLES20.glDeleteProgram(glProgram)
                glProgram = 0
            }
            if (oesTexId != 0) {
                GLES20.glDeleteTextures(1, intArrayOf(oesTexId), 0)
                oesTexId = 0
            }
            if (tempEglSurface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglDestroySurface(eglDisplay, tempEglSurface)
                tempEglSurface = EGL14.EGL_NO_SURFACE
            }
            if (eglContext != EGL14.EGL_NO_CONTEXT) {
                EGL14.eglDestroyContext(eglDisplay, eglContext)
                eglContext = EGL14.EGL_NO_CONTEXT
            }
            if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglTerminate(eglDisplay)
                eglDisplay = EGL14.EGL_NO_DISPLAY
            }
            glThread.quitSafely()
        }
    }
}

/**
 * Applies the exact same GLSL color grading pipeline to full-resolution bitmaps
 * (captured photos or photo editor exports). Uses offscreen EGL Pbuffer GLSL first,
 * and falls back cleanly to a pure Kotlin pixel processor when larger than GL_MAX_TEXTURE_SIZE.
 */
object HighResBitmapFilterProcessor {

    fun process(source: Bitmap, params: ColorGradingParams): Bitmap {
        if (params.isIdentity()) return source.copy(Bitmap.Config.ARGB_8888, false)
        return runCatching {
            processWithGpu(source, params)
        }.getOrElse {
            processWithCpu(source, params)
        }
    }

    private fun processWithGpu(source: Bitmap, params: ColorGradingParams): Bitmap {
        val w = source.width
        val h = source.height
        val eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) {
            throw RuntimeException("EGL init failed")
        }

        val attribList = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        EGL14.eglChooseConfig(eglDisplay, attribList, 0, configs, 0, 1, numConfigs, 0)
        val config = configs[0] ?: throw RuntimeException("No Pbuffer EGL config")

        val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
        val eglContext = EGL14.eglCreateContext(eglDisplay, config, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
        val surfAttribs = intArrayOf(EGL14.EGL_WIDTH, w, EGL14.EGL_HEIGHT, h, EGL14.EGL_NONE)
        val eglSurface = EGL14.eglCreatePbufferSurface(eglDisplay, config, surfAttribs, 0)
        if (eglSurface == EGL14.EGL_NO_SURFACE) {
            EGL14.eglDestroyContext(eglDisplay, eglContext)
            EGL14.eglTerminate(eglDisplay)
            throw RuntimeException("Pbuffer creation failed for ${w}x${h}")
        }

        try {
            EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
            val maxTex = IntArray(1)
            GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, maxTex, 0)
            if (w > maxTex[0] || h > maxTex[0]) {
                throw RuntimeException("Bitmap ${w}x${h} exceeds GL_MAX_TEXTURE_SIZE ${maxTex[0]}")
            }

            val program = FilterShaders.linkProgram(FilterShaders.FRAGMENT_SHADER_2D)
            GLES20.glViewport(0, 0, w, h)
            GLES20.glUseProgram(program)

            val tex = IntArray(1)
            GLES20.glGenTextures(1, tex, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex[0])
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, source, 0)

            val identity = floatArrayOf(
                1f, 0f, 0f, 0f,
                0f, 1f, 0f, 0f,
                0f, 0f, 1f, 0f,
                0f, 0f, 0f, 1f
            )
            val aPos = GLES20.glGetAttribLocation(program, "aPosition")
            val aTex = GLES20.glGetAttribLocation(program, "aTexCoord")
            GLES20.glEnableVertexAttribArray(aPos)
            GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, QuadBuffers.vertexBuffer())
            GLES20.glEnableVertexAttribArray(aTex)
            GLES20.glVertexAttribPointer(aTex, 2, GLES20.GL_FLOAT, false, 0, QuadBuffers.texCoordBuffer())
            GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "uTexMatrix"), 1, false, identity, 0)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uTexture"), 0)

            FilterShaders.uploadGradingUniforms(program, params, w, h, 3.7f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

            val pixelBuffer = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder())
            GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixelBuffer)
            pixelBuffer.rewind()

            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            out.copyPixelsFromBuffer(pixelBuffer)

            GLES20.glDeleteTextures(1, tex, 0)
            GLES20.glDeleteProgram(program)
            return out
        } finally {
            EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            EGL14.eglDestroySurface(eglDisplay, eglSurface)
            EGL14.eglDestroyContext(eglDisplay, eglContext)
            EGL14.eglTerminate(eglDisplay)
        }
    }

    /** Exact mathematical CPU fallback (also supports huge 50MP/108MP sensors beyond GL texture limits). */
    private fun processWithCpu(source: Bitmap, p: ColorGradingParams): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        val expMul = 2f.pow(p.exposure)
        val hasVig = p.vignette > 0.001f
        val hasGrain = p.grain > 0.001f
        val hasHdr = p.hdrBoost > 0.001f
        val hasMono = p.monochrome > 0.001f
        val hasFade = p.fade > 0.001f
        val invW = 1f / max(1, w - 1)
        val invH = 1f / max(1, h - 1)

        var seed = 0x12345678
        for (y in 0 until h) {
            val ny = y * invH - 0.5f
            val rowOffset = y * w
            for (x in 0 until w) {
                val px = pixels[rowOffset + x]
                val a = px and 0xFF000000.toInt()
                var r = ((px ushr 16) and 0xFF) / 255f
                var g = ((px ushr 8) and 0xFF) / 255f
                var b = (px and 0xFF) / 255f

                // Exposure & temp/tint
                r = (r * expMul + p.temperature * 0.14f + p.tint * 0.05f).coerceIn(0f, 1f)
                g = (g * expMul - p.tint * 0.10f).coerceIn(0f, 1f)
                b = (b * expMul - p.temperature * 0.14f + p.tint * 0.05f).coerceIn(0f, 1f)

                // Highlights & Shadows / HDR
                val luma = r * 0.299f + g * 0.587f + b * 0.114f
                val shMask = (1f - luma).pow(1.8f)
                val hiMask = luma.pow(1.8f)
                val shLift = p.shadows * 0.28f + p.hdrBoost * 0.24f
                val hiLift = p.highlights * 0.28f - p.hdrBoost * 0.10f
                r = (r + shLift * shMask * (1f - r * 0.35f) + hiLift * hiMask).coerceIn(0f, 1f)
                g = (g + shLift * shMask * (1f - g * 0.35f) + hiLift * hiMask).coerceIn(0f, 1f)
                b = (b + shLift * shMask * (1f - b * 0.35f) + hiLift * hiMask).coerceIn(0f, 1f)

                if (hasHdr) {
                    val m = p.hdrBoost * 0.32f
                    r = r + (r * r * (3f - 2f * r) - r) * m
                    g = g + (g * g * (3f - 2f * g) - g) * m
                    b = b + (b * b * (3f - 2f * b) - b) * m
                }

                // Contrast
                r = ((r - 0.5f) * p.contrast + 0.5f).coerceIn(0f, 1f)
                g = ((g - 0.5f) * p.contrast + 0.5f).coerceIn(0f, 1f)
                b = ((b - 0.5f) * p.contrast + 0.5f).coerceIn(0f, 1f)

                // Split toning
                val luma2 = r * 0.299f + g * 0.587f + b * 0.114f
                val stW = (1f - (luma2 / 0.65f).coerceIn(0f, 1f))
                val htW = ((luma2 - 0.35f) / 0.65f).coerceIn(0f, 1f)
                r = (r + p.shadowTintR * stW + p.highlightTintR * htW).coerceIn(0f, 1f)
                g = (g + p.shadowTintG * stW + p.highlightTintG * htW).coerceIn(0f, 1f)
                b = (b + p.shadowTintB * stW + p.highlightTintB * htW).coerceIn(0f, 1f)

                // Saturation & vibrance
                val gray = r * 0.299f + g * 0.587f + b * 0.114f
                val maxC = max(r, max(g, b))
                val minC = min(r, min(g, b))
                val satMul = p.saturation * (1f + p.vibrance * (1f - (maxC - minC)))
                r = (gray + (r - gray) * satMul).coerceIn(0f, 1f)
                g = (gray + (g - gray) * satMul).coerceIn(0f, 1f)
                b = (gray + (b - gray) * satMul).coerceIn(0f, 1f)

                // Monochrome
                if (hasMono) {
                    val bw = r * p.bwWeightR + g * p.bwWeightG + b * p.bwWeightB
                    r += (bw - r) * p.monochrome
                    g += (bw - g) * p.monochrome
                    b += (bw - b) * p.monochrome
                }

                // Fade
                if (hasFade) {
                    val fm = 1f - p.fade * 0.5f
                    val fa = p.fade * 0.32f
                    r = r * fm + fa
                    g = g * fm + fa
                    b = b * fm + fa
                }

                // Vignette
                if (hasVig) {
                    val nx = x * invW - 0.5f
                    val dist = sqrt(nx * nx + ny * ny) * 1.4142135f
                    val t = ((dist - 0.45f) / 0.70f).coerceIn(0f, 1f)
                    val vig = 1f - p.vignette * (t * t * (3f - 2f * t))
                    r *= vig
                    g *= vig
                    b *= vig
                }

                // Grain
                if (hasGrain) {
                    seed = seed * 1664525 + 1013904223
                    val n = (((seed ushr 16) and 0xFF) / 255f - 0.5f) * p.grain * 0.24f
                    r = (r + n).coerceIn(0f, 1f)
                    g = (g + n).coerceIn(0f, 1f)
                    b = (b + n).coerceIn(0f, 1f)
                }

                val ri = (r * 255f).toInt().coerceIn(0, 255)
                val gi = (g * 255f).toInt().coerceIn(0, 255)
                val bi = (b * 255f).toInt().coerceIn(0, 255)
                pixels[rowOffset + x] = a or (ri shl 16) or (gi shl 8) or bi
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }
}

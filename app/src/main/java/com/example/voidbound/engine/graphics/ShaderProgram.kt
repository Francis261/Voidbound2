package com.example.voidbound.engine.graphics

import android.opengl.GLES20
import android.util.Log

/** Compiles and manages an OpenGL ES 2.0 shader program with cached uniform locations. */
class ShaderProgram(
    vertexSource: String,
    fragmentSource: String,
    private val tag: String = "ShaderProgram",
) {
    val programId: Int
    private val uniformCache = HashMap<String, Int>()
    private val attribCache = HashMap<String, Int>()

    init {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        val prog = GLES20.glCreateProgram()
        if (prog == 0) throw IllegalStateException("Failed to create GL program ($tag)")
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        val status = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetProgramInfoLog(prog)
            GLES20.glDeleteProgram(prog)
            GLES20.glDeleteShader(vs)
            GLES20.glDeleteShader(fs)
            Log.e(tag, "Program link error: $log")
            throw IllegalStateException("Shader link error ($tag): $log")
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        programId = prog
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            val kind = if (type == GLES20.GL_VERTEX_SHADER) "VERTEX" else "FRAGMENT"
            Log.e(tag, "$kind compile error: $log")
            throw IllegalStateException("$kind shader compile error ($tag): $log")
        }
        return shader
    }

    fun use() = GLES20.glUseProgram(programId)

    fun uniform(name: String): Int = uniformCache.getOrPut(name) {
        GLES20.glGetUniformLocation(programId, name)
    }

    fun attrib(name: String): Int = attribCache.getOrPut(name) {
        GLES20.glGetAttribLocation(programId, name)
    }

    fun dispose() {
        GLES20.glDeleteProgram(programId)
        uniformCache.clear()
        attribCache.clear()
    }
}

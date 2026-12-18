package com.example.courier

import android.opengl.GLES30

class ShaderProgram(vertexSource: String, fragmentSource: String) {

    val programId: Int

    init {
        val vs = compile(GLES30.GL_VERTEX_SHADER, vertexSource)
        val fs = compile(GLES30.GL_FRAGMENT_SHADER, fragmentSource)
        val p = GLES30.glCreateProgram()
        GLES30.glAttachShader(p, vs)
        GLES30.glAttachShader(p, fs)
        GLES30.glLinkProgram(p)

        val status = IntArray(1)
        GLES30.glGetProgramiv(p, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES30.glGetProgramInfoLog(p)
            GLES30.glDeleteProgram(p)
            GLES30.glDeleteShader(vs)
            GLES30.glDeleteShader(fs)
            throw RuntimeException("Ошибка линковки шейдера: $log")
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        programId = p
    }

    private fun compile(type: Int, source: String): Int {
        val s = GLES30.glCreateShader(type)
        GLES30.glShaderSource(s, source)
        GLES30.glCompileShader(s)
        val status = IntArray(1)
        GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES30.glGetShaderInfoLog(s)
            GLES30.glDeleteShader(s)
            throw RuntimeException("Ошибка компиляции шейдера: $log")
        }
        return s
    }

    fun use() {
        GLES30.glUseProgram(programId)
    }

    fun uniform(name: String): Int = GLES30.glGetUniformLocation(programId, name)
}

object Shaders {

    const val VERTEX = """#version 300 es
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec3 aColor;

uniform mat4 uMVP;
uniform mat4 uModel;
uniform mat4 uView;
uniform vec3 uLightDir;

out vec3 vColor;
out float vLight;
out float vFogDepth;

void main() {
    gl_Position = uMVP * vec4(aPos, 1.0);

    vec3 worldN = normalize(mat3(uModel) * aNormal);
    float d = max(dot(worldN, normalize(uLightDir)), 0.0);
    vLight = 0.35 + 0.65 * d;

    vec4 viewPos = uView * uModel * vec4(aPos, 1.0);
    vFogDepth = length(viewPos.xyz);

    vColor = aColor;
}
"""

    const val FRAGMENT = """#version 300 es
precision mediump float;

in vec3 vColor;
in float vLight;
in float vFogDepth;

uniform vec3 uTint;
uniform float uEmission;
uniform vec3 uFogColor;
uniform float uFogDensity;

out vec4 fragColor;

void main() {
    vec3 c = vColor * uTint * vLight + vColor * uEmission;
    float fog = 1.0 - exp(-uFogDensity * uFogDensity * vFogDepth * vFogDepth);
    fog = clamp(fog, 0.0, 1.0);
    c = mix(c, uFogColor, fog);
    fragColor = vec4(c, 1.0);
}
"""

    const val RAIN_VERTEX = """#version 300 es
layout(location = 0) in vec2 aOffset;
layout(location = 1) in float aSeed;

uniform mat4 uVP;
uniform vec3 uPlayerPos;
uniform float uTime;
uniform float uRainHeight;
uniform float uRainSpeed;

out float vAlpha;

void main() {
    float fall = mod(uTime * uRainSpeed + aSeed * uRainHeight, uRainHeight);
    float y = uRainHeight - fall;
    vec3 pos = vec3(uPlayerPos.x + aOffset.x, y, uPlayerPos.z + aOffset.y);
    gl_Position = uVP * vec4(pos, 1.0);
    gl_PointSize = 2.5;
    vAlpha = 0.55;
}
"""

    const val RAIN_FRAGMENT = """#version 300 es
precision mediump float;
in float vAlpha;
uniform vec3 uColor;
out vec4 fragColor;
void main() {
    fragColor = vec4(uColor, vAlpha);
}
"""
}

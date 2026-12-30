package com.nexvr.app.vr.render

object VrShaders {

    const val VIDEO_VERTEX_SHADER = """#version 300 es
precision highp float;

layout(location = 0) in vec3 aPosition;
layout(location = 1) in vec2 aTexCoord;

uniform mat4 uMvpMatrix;
uniform mat4 uTexMatrix;
uniform vec2 uUvScale;
uniform vec2 uUvOffset;

out vec2 vTexCoord;

void main() {
    gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
    vec2 stereoUv = aTexCoord * uUvScale + uUvOffset;
    vTexCoord = (uTexMatrix * vec4(stereoUv, 0.0, 1.0)).xy;
}
"""

    const val VIDEO_FRAGMENT_SHADER = """#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision highp float;

in vec2 vTexCoord;
uniform samplerExternalOES uVideoTexture;
uniform float uBrightness;
uniform float uSharpening;
uniform vec2 uTexelSize;

out vec4 fragColor;

void main() {
    vec3 center = texture(uVideoTexture, vTexCoord).rgb;

    if (uSharpening > 0.01) {
        vec3 up = texture(uVideoTexture, vTexCoord + vec2(0.0, uTexelSize.y)).rgb;
        vec3 down = texture(uVideoTexture, vTexCoord - vec2(0.0, uTexelSize.y)).rgb;
        vec3 left = texture(uVideoTexture, vTexCoord - vec2(uTexelSize.x, 0.0)).rgb;
        vec3 right = texture(uVideoTexture, vTexCoord + vec2(uTexelSize.x, 0.0)).rgb;

        vec3 blur = (up + down + left + right) * 0.25;
        vec3 detail = center - blur;
        center = clamp(center + detail * (uSharpening * 0.55), 0.0, 1.0);
    }

    vec3 adjusted = clamp(center * uBrightness, 0.0, 1.0);
    fragColor = vec4(adjusted, 1.0);
}
"""

    const val THEATER_VERTEX_SHADER = """#version 300 es
precision highp float;

layout(location = 0) in vec3 aPosition;
layout(location = 1) in vec2 aTexCoord;

uniform mat4 uMvpMatrix;
out vec2 vUv;
out vec3 vWorldPos;

void main() {
    gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
    vUv = aTexCoord;
    vWorldPos = aPosition;
}
"""

    /**
     * Renders an atmospheric dark futuristic NEXVR theater space around flat/curved cinema screens.
     */
    const val THEATER_FRAGMENT_SHADER = """#version 300 es
precision mediump float;

in vec2 vUv;
in vec3 vWorldPos;
out vec4 fragColor;

void main() {
    float horizon = 1.0 - smoothstep(0.0, 0.55, abs(vWorldPos.y) / 14.0);
    vec3 topColor = vec3(0.015, 0.018, 0.042);
    vec3 horizonGlow = vec3(0.03, 0.055, 0.14) * horizon;

    // Subtle spatial floor grid below eye level
    float gridMask = 0.0;
    if (vWorldPos.y < -1.2) {
        vec2 grid = abs(fract(vWorldPos.xz * 0.45 - 0.5) - 0.5) / 0.045;
        float line = 1.0 - min(min(grid.x, grid.y), 1.0);
        float distFade = 1.0 - smoothstep(3.0, 16.0, length(vWorldPos.xz));
        gridMask = line * distFade * 0.28;
    }

    vec3 neonGrid = vec3(0.0, 0.65, 0.95) * gridMask;
    fragColor = vec4(topColor + horizonGlow + neonGrid, 1.0);
}
"""

    const val EYE_QUAD_VERTEX_SHADER = """#version 300 es
precision highp float;

layout(location = 0) in vec3 aPosition;
layout(location = 1) in vec2 aTexCoord;

out vec2 vUv;

void main() {
    gl_Position = vec4(aPosition, 1.0);
    vUv = aTexCoord;
}
"""

    /**
     * Post-process eye quad supporting optical barrel pre-distortion + subtle lens mask.
     */
    const val EYE_QUAD_FRAGMENT_SHADER = """#version 300 es
precision highp float;

in vec2 vUv;
uniform sampler2D uEyeTexture;
uniform float uDistortionEnabled;
uniform float uLensCenterShiftX;

out vec4 fragColor;

vec2 applyBarrelDistortion(vec2 uv, float shiftX) {
    vec2 center = vec2(0.5 + shiftX, 0.5);
    vec2 delta = (uv - center) * 2.0;
    float r2 = dot(delta, delta);
    float k1 = 0.20;
    float k2 = 0.07;
    float scale = 1.0 + k1 * r2 + k2 * r2 * r2;
    return center + (delta * scale) * 0.455;
}

void main() {
    vec2 sampleUv = vUv;
    float vignette = 1.0;

    if (uDistortionEnabled > 0.5) {
        sampleUv = applyBarrelDistortion(vUv, uLensCenterShiftX);
        if (sampleUv.x < 0.0 || sampleUv.x > 1.0 || sampleUv.y < 0.0 || sampleUv.y > 1.0) {
            fragColor = vec4(0.015, 0.018, 0.028, 1.0);
            return;
        }
        vec2 edge = abs(sampleUv - 0.5) * 2.0;
        vignette = 1.0 - smoothstep(0.86, 1.02, max(edge.x, edge.y));
    }

    vec3 color = texture(uEyeTexture, sampleUv).rgb * vignette;
    fragColor = vec4(color, 1.0);
}
"""
}

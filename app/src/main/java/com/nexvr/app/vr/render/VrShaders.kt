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
     * Renders an atmospheric dark 3D movie theater with domed ceiling ribs and aisle glow
     * (mode 0) or crimson velvet cinema seats & risers (mode 1).
     */
    const val THEATER_FRAGMENT_SHADER = """#version 300 es
precision mediump float;

in vec2 vUv;
in vec3 vWorldPos;
uniform float uSeatPass;
uniform float uTheaterLight;
out vec4 fragColor;

void main() {
    if (uSeatPass > 0.5) {
        if (vUv.x < 0.5) {
            // Red velvet cinema seat with subtle shoulder highlight
            float rim = vUv.y;
            vec3 velvet = mix(vec3(0.22, 0.02, 0.04), vec3(0.68, 0.07, 0.11), rim);
            fragColor = vec4(velvet * (0.45 + uTheaterLight), 1.0);
        } else {
            // Dark theater riser + warm aisle strip near center
            float aisleGlow = exp(-abs(abs(vWorldPos.x) - 0.85) * 14.0) * 0.55;
            vec3 col = vec3(0.035, 0.032, 0.048) + vec3(0.95, 0.45, 0.18) * aisleGlow;
            fragColor = vec4(col, 1.0);
        }
        return;
    }

    // Domed ceiling ribs & dark auditorium walls
    vec3 ceiling = vec3(0.022, 0.024, 0.048);
    if (vWorldPos.y > 0.5) {
        float azim = atan(vWorldPos.x, vWorldPos.z);
        float ribs = pow(abs(cos(azim * 8.0)), 14.0) * 0.09;
        float sconce = exp(-abs(vWorldPos.y - 2.2) * 0.8) * (0.4 + uTheaterLight * 0.8);
        ceiling += vec3(0.18, 0.14, 0.30) * ribs + vec3(0.26, 0.14, 0.10) * sconce * 0.16;
    }

    // Warm dim theater carpet aisle lighting below horizon
    float gridMask = 0.0;
    if (vWorldPos.y < -1.0) {
        float aisle = exp(-abs(abs(vWorldPos.x) - 0.9) * 3.5) * 0.18;
        vec2 tile = abs(fract(vWorldPos.xz * 0.5 - 0.5) - 0.5) / 0.06;
        float line = 1.0 - min(min(tile.x, tile.y), 1.0);
        float distFade = 1.0 - smoothstep(3.0, 18.0, length(vWorldPos.xz));
        gridMask = (line * distFade * 0.12) + aisle * distFade;
    }

    vec3 glow = vec3(0.85, 0.32, 0.18) * gridMask;
    fragColor = vec4(ceiling + glow, 1.0);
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
    float k1 = 0.14;
    float k2 = 0.04;
    float edgeScale = 1.0 + k1 * 0.95 + k2 * 0.90;
    float scale = (1.0 + k1 * r2 + k2 * r2 * r2) / edgeScale;
    return center + (delta * scale) * 0.5;
}

void main() {
    vec2 sampleUv = vUv;
    float vignette = 1.0;

    if (uDistortionEnabled > 0.5) {
        sampleUv = applyBarrelDistortion(vUv, uLensCenterShiftX);
        vec2 edge = abs(sampleUv - 0.5) * 2.0;
        vignette = 1.0 - smoothstep(0.95, 1.08, max(edge.x, edge.y));
        sampleUv = clamp(sampleUv, 0.0, 1.0);
    }

    vec3 color = texture(uEyeTexture, sampleUv).rgb * vignette;
    fragColor = vec4(color, 1.0);
}
"""
}

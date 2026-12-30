package com.example.voidbound.engine.graphics

/**
 * Custom GLSL ES 2.0 shaders powering Voidbound's Darkness & Dynamic Lighting Engine.
 *
 * Key technical features:
 * - Real-time player lamp with inverse-square falloff, subtle directional forward throw,
 *   natural flicker, and warm-to-amber color temperature shift.
 * - Real-time analytic ray-vs-AABB soft shadows in fragment shader from the nearest
 *   12 solid occluders (buildings, walls, pillars, boulders, tree trunks).
 *   Zero shadow-map acne, zero FBO quirks on mobile/emulated GPUs, works on ES 2.0+.
 * - Up to 6 secondary dynamic point lights (portals, runes, relics, bioluminescent flora, creatures).
 * - Distance exponential fog tuned per planet/interior for deep oppressive darkness.
 * - Emissive rune/eye boost that brightens further when hit by the player's lamp!
 */
object VoidShaders {

    const val MAX_OCCLUDERS = 12
    const val MAX_EXTRA_LIGHTS = 6

    const val WORLD_VERTEX = """
        uniform mat4 uMVPMatrix;
        uniform mat4 uModelMatrix;

        attribute vec3 aPosition;
        attribute vec3 aNormal;
        attribute vec2 aTexCoord;
        attribute vec3 aColor;

        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec2 vTexCoord;
        varying vec3 vColor;

        void main() {
            vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
            vWorldPos = worldPos.xyz;
            // GLSL ES 1.00 safe 3x3 normal transform (mat3(mat4) is ES 3.0 only)
            mat3 rotScale = mat3(
                uModelMatrix[0].xyz,
                uModelMatrix[1].xyz,
                uModelMatrix[2].xyz
            );
            vNormal = normalize(rotScale * aNormal);
            vTexCoord = aTexCoord;
            vColor = aColor;
            gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
        }
    """

    const val WORLD_FRAGMENT = """
        precision highp float;

        uniform sampler2D uTexture;
        uniform vec3 uCameraPos;

        // Player Lamp
        uniform vec3 uLampPos;
        uniform vec3 uLampColor;
        uniform vec3 uLampDir;
        uniform float uLampRange;
        uniform float uLampIntensity;
        uniform float uLampConeMix;

        // Atmosphere
        uniform vec3 uAmbientColor;
        uniform vec3 uFogColor;
        uniform float uFogDensity;
        uniform vec3 uEmissiveTint;
        uniform float uEmissiveStrength;
        uniform float uSelfLit;
        uniform float uShadowEnabled;
        uniform float uQuality; // 0=low, 1=med, 2=high

        // Real-time occluders (AABB min/max packed: center+extents in two arrays)
        uniform int uOccluderCount;
        uniform vec3 uOccMin[$MAX_OCCLUDERS];
        uniform vec3 uOccMax[$MAX_OCCLUDERS];

        // Dynamic secondary lights (portal, shrines, crystals, embers)
        uniform int uExtraLightCount;
        uniform vec4 uExtraLightPos[$MAX_EXTRA_LIGHTS]; // xyz = pos, w = radius
        uniform vec3 uExtraLightColor[$MAX_EXTRA_LIGHTS];

        // Reactive rune mode: glows vividly when revealed by the player lamp
        uniform float uRuneReveal;
        uniform float uTexScale;
        uniform float uPulseRadius; // expanding light pulse wave
        uniform float uPulseIntensity;
        uniform vec3 uPulseCenter;
        uniform float uHitFlash;

        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec2 vTexCoord;
        varying vec3 vColor;

        // Fast ray-AABB occlusion test from fragment worldPos to lampPos (t in [0.03, 0.96])
        float rayOccluded(vec3 p, vec3 lightPos) {
            vec3 dir = lightPos - p;
            float dist = length(dir);
            if (dist < 0.15) return 1.0;
            vec3 invDir = 1.0 / (dir + vec3(0.00001));
            float shadow = 1.0;
            for (int i = 0; i < $MAX_OCCLUDERS; i++) {
                if (i >= uOccluderCount) break;
                vec3 t0 = (uOccMin[i] - p) * invDir;
                vec3 t1 = (uOccMax[i] - p) * invDir;
                vec3 tminV = min(t0, t1);
                vec3 tmaxV = max(t0, t1);
                float tmin = max(max(tminV.x, tminV.y), tminV.z);
                float tmax = min(min(tmaxV.x, tmaxV.y), tmaxV.z);
                if (tmax >= max(tmin, 0.0) && tmin > 0.03 && tmin < 0.96) {
                    float span = clamp((tmax - tmin) * 3.5, 0.0, 1.0);
                    float blockFactor = mix(0.28, 0.06, span);
                    shadow = min(shadow, blockFactor);
                }
            }
            return shadow;
        }

        void main() {
            vec3 N = normalize(vNormal);
            vec3 V = normalize(uCameraPos - vWorldPos);
            vec4 tex = texture2D(uTexture, vTexCoord * uTexScale);
            vec3 albedo = tex.rgb * vColor;

            float hemi = N.y * 0.5 + 0.5;
            vec3 lit = albedo * uAmbientColor * mix(0.45, 1.05, hemi);

            vec3 Lvec = uLampPos - vWorldPos;
            float Ldist = length(Lvec);
            float lampReveal = 0.0;
            if (Ldist < uLampRange * 1.45 && uLampIntensity > 0.01) {
                vec3 L = Lvec / max(Ldist, 0.0001);
                float att = clamp(1.0 - Ldist / uLampRange, 0.0, 1.0);
                att = att * att * (1.25 / (1.0 + 0.045 * Ldist * Ldist));

                float spot = dot(normalize(-Lvec), normalize(uLampDir));
                float beam = smoothstep(-0.35, 0.72, spot);
                float dirFactor = mix(1.0, 0.42 + 0.92 * beam, uLampConeMix);

                float vis = 1.0;
                if (uShadowEnabled > 0.5 && uSelfLit < 0.5) {
                    vis = rayOccluded(vWorldPos + N * 0.08, uLampPos);
                }

                float NdotL = max(dot(N, L), 0.0);
                float wrapDiff = max((dot(N, L) + 0.22) / 1.22, 0.0);
                float diff = mix(NdotL, wrapDiff, 0.35);

                vec3 H = normalize(L + V);
                float spec = pow(max(dot(N, H), 0.0001), 22.0) * 0.25 * (uQuality > 0.5 ? 1.0 : 0.0);

                float rim = pow(max(1.0 - max(dot(N, V), 0.0), 0.0001), 3.0) * 0.24 * step(0.1, diff);

                vec3 lampContrib = uLampColor * uLampIntensity * att * dirFactor * vis;
                lit += albedo * lampContrib * diff * 2.15;
                lit += lampContrib * (spec + rim);
                lampReveal = clamp(att * dirFactor * vis * uLampIntensity, 0.0, 1.0);
            }

            if (uPulseIntensity > 0.01) {
                float pd = abs(length(vWorldPos.xz - uPulseCenter.xz) - uPulseRadius);
                float ring = exp(-pd * pd * 0.55) * uPulseIntensity;
                lit += albedo * vec3(1.0, 0.85, 0.45) * ring * 2.4;
                lampReveal = max(lampReveal, ring);
            }

            for (int i = 0; i < $MAX_EXTRA_LIGHTS; i++) {
                if (i >= uExtraLightCount) break;
                vec3 elPos = uExtraLightPos[i].xyz;
                float elRad = uExtraLightPos[i].w;
                vec3 elVec = elPos - vWorldPos;
                float elDist = length(elVec);
                if (elDist < elRad) {
                    vec3 eL = elVec / max(elDist, 0.0001);
                    float eAtt = clamp(1.0 - elDist / elRad, 0.0, 1.0);
                    eAtt = eAtt * eAtt;
                    float eDiff = max((dot(N, eL) + 0.35) / 1.35, 0.0);
                    lit += albedo * uExtraLightColor[i] * eAtt * eDiff * 1.85;
                }
            }

            lit += albedo * uSelfLit;
            lit += uEmissiveTint * uEmissiveStrength;

            if (uRuneReveal > 0.01) {
                lit += uEmissiveTint * (lampReveal * 2.2 * uRuneReveal);
            }

            lit = mix(lit, vec3(1.0, 0.25, 0.2), uHitFlash);

            float camDist = length(uCameraPos - vWorldPos);
            float fBase = max(camDist * uFogDensity, 0.0001);
            float fogFactor = exp(-pow(fBase, 1.85));
            fogFactor = clamp(fogFactor, 0.0, 1.0);

            float fogResist = clamp(uSelfLit * 0.55 + uEmissiveStrength * 0.35, 0.0, 0.65);
            vec3 finalColor = mix(uFogColor, lit, mix(fogFactor, 1.0, fogResist));

            finalColor = finalColor / (finalColor + vec3(0.75)) * 1.45;

            gl_FragColor = vec4(finalColor, 1.0);
        }
    """

    const val UNLIT_VERTEX = """
        uniform mat4 uMVPMatrix;
        attribute vec3 aPosition;
        attribute vec2 aTexCoord;
        attribute vec3 aColor;
        varying vec2 vTexCoord;
        varying vec3 vColor;
        void main() {
            vTexCoord = aTexCoord;
            vColor = aColor;
            gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
        }
    """

    const val UNLIT_FRAGMENT = """
        precision mediump float;
        uniform sampler2D uTexture;
        uniform vec4 uTint;
        uniform float uUseTex;
        varying vec2 vTexCoord;
        varying vec3 vColor;
        void main() {
            vec4 tex = mix(vec4(1.0), texture2D(uTexture, vTexCoord), uUseTex);
            vec4 c = tex * vec4(vColor, 1.0) * uTint;
            if (c.a < 0.01) discard;
            gl_FragColor = c;
        }
    """

    const val PARTICLE_VERTEX = """
        uniform mat4 uMVPMatrix;
        uniform float uPointScale;
        attribute vec3 aPosition;
        attribute float aSize;
        attribute vec4 aColor;
        varying vec4 vColor;
        void main() {
            vec4 pos = uMVPMatrix * vec4(aPosition, 1.0);
            gl_Position = pos;
            gl_PointSize = clamp((aSize * uPointScale) / max(pos.w, 0.25), 2.0, 64.0);
            vColor = aColor;
        }
    """

    const val PARTICLE_FRAGMENT = """
        precision mediump float;
        varying vec4 vColor;
        void main() {
            vec2 d = gl_PointCoord - vec2(0.5);
            float r = dot(d, d) * 4.0;
            if (r > 1.0) discard;
            float glow = pow(1.0 - r, 2.0);
            gl_FragColor = vec4(vColor.rgb, vColor.a * glow);
        }
    """
}

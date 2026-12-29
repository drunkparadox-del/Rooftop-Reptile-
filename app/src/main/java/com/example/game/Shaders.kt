package com.example.game

import android.opengl.GLES20
import android.util.Log

object ShaderCompiler {
    private const val TAG = "CroakShaders"

    fun createProgram(vertexSource: String, fragmentSource: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vs)
        GLES20.glAttachShader(program, fs)
        GLES20.glLinkProgram(program)
        val status = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Program link error: ${GLES20.glGetProgramInfoLog(program)}")
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        return program
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Shader compile error: ${GLES20.glGetShaderInfoLog(shader)}")
        }
        return shader
    }
}

/**
 * Atmospheric twilight sky shader with layered scrolling volumetric clouds (lit below by
 * city light pollution and above by cool moonlight), detailed lunar halo, twinkling starfield,
 * overcast storm shifts, lightning cloud-sheet illumination, and ACES filmic tone mapping.
 */
class SkyShader {
    val program = ShaderCompiler.createProgram(VERTEX, FRAGMENT)
    val aPos = GLES20.glGetAttribLocation(program, "aPos")
    val aUv = GLES20.glGetAttribLocation(program, "aUv")
    val uTime = GLES20.glGetUniformLocation(program, "uTime")
    val uCamYaw = GLES20.glGetUniformLocation(program, "uCamYaw")
    val uCamPitch = GLES20.glGetUniformLocation(program, "uCamPitch")
    val uOvercast = GLES20.glGetUniformLocation(program, "uOvercast")
    val uLightning = GLES20.glGetUniformLocation(program, "uLightning")
    val uWorldTheme = GLES20.glGetUniformLocation(program, "uWorldTheme")

    companion object {
        private const val VERTEX = """
            attribute vec3 aPos;
            attribute vec2 aUv;
            varying vec2 vUv;
            void main() {
                vUv = aUv;
                gl_Position = vec4(aPos.xy, 0.9999, 1.0);
            }
        """

        private const val FRAGMENT = """
            precision mediump float;
            varying vec2 vUv;
            uniform float uTime;
            uniform float uCamYaw;
            uniform float uCamPitch;
            uniform float uOvercast;
            uniform float uLightning;
            uniform float uWorldTheme; // 0 Japan, 1 Moon, 2 Hollywood, 3 Valhalla

            float hash(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
            }

            float vnoise(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                vec2 u = f * f * (3.0 - 2.0 * f);
                float a = hash(i);
                float b = hash(i + vec2(1.0, 0.0));
                float c = hash(i + vec2(0.0, 1.0));
                float d = hash(i + vec2(1.0, 1.0));
                return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
            }

            float fbm3(vec2 p) {
                float v = 0.0;
                float a = 0.52;
                v += vnoise(p) * a;
                p = p * 2.03 + vec2(13.1, 7.7);
                a *= 0.5;
                v += vnoise(p) * a;
                p = p * 2.07 + vec2(-5.2, 19.3);
                a *= 0.5;
                v += vnoise(p) * a;
                return v;
            }

            vec3 aces(vec3 x) {
                return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
            }

            void main() {
                float h = clamp(vUv.y + uCamPitch * 0.0085, 0.0, 1.0);
                float skyX = fract(vUv.x * 0.35 + uCamYaw * 0.0018);

                vec3 col;
                if (uWorldTheme > 0.5 && uWorldTheme < 1.5) {
                    // 1: LUNAR CITY — deep space starfield + giant glowing blue Earth!
                    vec3 lowHaze = vec3(0.05, 0.07, 0.12);
                    vec3 spaceMid = vec3(0.015, 0.022, 0.052);
                    vec3 zenith = vec3(0.004, 0.007, 0.020);
                    col = mix(lowHaze, spaceMid, smoothstep(0.0, 0.30, h));
                    col = mix(col, zenith, smoothstep(0.28, 0.88, h));

                    // Crisp dense Milky Way starfield
                    vec2 starUv = vec2(vUv.x * 58.0 + uCamYaw * 0.09, vUv.y * 34.0);
                    vec2 cell = floor(starUv);
                    float rnd = hash(cell);
                    if (rnd > 0.945 && h > 0.14) {
                        vec2 f = fract(starUv) - 0.5;
                        float tw = 0.70 + 0.30 * sin(uTime * 2.4 + rnd * 90.0);
                        float st = smoothstep(0.16, 0.0, length(f)) * tw * smoothstep(0.14, 0.36, h);
                        vec3 sTint = rnd > 0.985 ? vec3(0.85, 0.96, 1.2) : vec3(0.95, 0.95, 1.0);
                        col += sTint * st * 1.25;
                    }

                    // Giant Earth rising above the lunar skyline!
                    vec2 earthPos = vec2(0.68, 0.62);
                    vec2 eOff = vec2(skyX - earthPos.x, (vUv.y - earthPos.y) * 0.64);
                    float dEarth = length(eOff);
                    float earthRad = 0.11;
                    if (dEarth < earthRad) {
                        vec2 eUv = eOff / earthRad;
                        float z = sqrt(max(1.0 - dot(eUv, eUv), 0.0001));
                        float cont = fbm3(eUv * 3.1 + vec2(uTime * 0.015, 1.4));
                        float clouds = smoothstep(0.56, 0.82, fbm3(eUv * 4.5 + vec2(-uTime * 0.032, 3.8)));
                        vec3 ocean = vec3(0.05, 0.24, 0.68);
                        vec3 land = vec3(0.18, 0.54, 0.30);
                        vec3 eCol = mix(ocean, land, smoothstep(0.49, 0.56, cont));
                        eCol = mix(eCol, vec3(0.95, 0.97, 1.0), clouds * 0.82);
                        // Sunlit crescent terminator + bright atmospheric cyan limb
                        float sunDot = clamp(dot(normalize(vec3(eUv, z)), normalize(vec3(0.65, 0.45, 0.55))), 0.08, 1.0);
                        float limb = pow(max(1.0 - z, 0.0001), 2.8);
                        col = eCol * sunDot * 1.15 + vec3(0.28, 0.72, 1.25) * limb * 0.85;
                    } else {
                        col += vec3(0.22, 0.60, 1.15) * exp(-(dEarth - earthRad) * 20.0) * 0.55;
                    }
                    // Subtle lunar horizon stardust shimmer
                    col += vec3(0.25, 0.46, 0.65) * exp(-abs(h - 0.18) * 14.0) * 0.26;
                } else {
                    // Palette selection for Japan (0), Hollywood (2), Valhalla (3)
                    vec3 lowerFog;
                    vec3 horizon;
                    vec3 midSky;
                    vec3 zenith;
                    vec3 glowTint;
                    vec3 cloudWarmCol;
                    vec3 cloudTopCol;

                    if (uWorldTheme > 2.5) {
                        // 3: VALHALLA — Nordic indigo + emerald/cyan Aurora Borealis!
                        lowerFog = vec3(0.05, 0.11, 0.16);
                        horizon = vec3(0.14, 0.38, 0.42);
                        midSky = vec3(0.04, 0.10, 0.24);
                        zenith = vec3(0.012, 0.025, 0.08);
                        glowTint = vec3(0.18, 0.75, 0.62);
                        cloudWarmCol = vec3(0.20, 0.55, 0.52);
                        cloudTopCol = vec3(0.42, 0.88, 0.72);
                    } else if (uWorldTheme > 1.5) {
                        // 2: HOLLYWOOD — Golden California sunset!
                        lowerFog = vec3(0.24, 0.12, 0.16);
                        horizon = vec3(0.95, 0.44, 0.22);
                        midSky = vec3(0.44, 0.18, 0.40);
                        zenith = vec3(0.09, 0.06, 0.24);
                        glowTint = vec3(1.10, 0.55, 0.18);
                        cloudWarmCol = vec3(1.02, 0.52, 0.26);
                        cloudTopCol = vec3(0.96, 0.78, 0.55);
                    } else {
                        // 0: NEO TOKYO — Deep indigo-violet + neon sakura magenta!
                        lowerFog = mix(vec3(0.08, 0.06, 0.18), vec3(0.06, 0.08, 0.14), uOvercast);
                        horizon = mix(vec3(0.66, 0.22, 0.48), vec3(0.16, 0.17, 0.28), uOvercast);
                        midSky = mix(vec3(0.10, 0.11, 0.34), vec3(0.05, 0.07, 0.15), uOvercast);
                        zenith = mix(vec3(0.015, 0.020, 0.085), vec3(0.015, 0.025, 0.065), uOvercast);
                        glowTint = vec3(0.62, 0.18, 0.46);
                        cloudWarmCol = mix(vec3(0.70, 0.26, 0.48), vec3(0.18, 0.20, 0.28), uOvercast);
                        cloudTopCol = mix(vec3(0.44, 0.62, 0.94), vec3(0.28, 0.35, 0.48), uOvercast);
                    }

                    col = mix(lowerFog, horizon, smoothstep(0.02, 0.27, h));
                    col = mix(col, midSky, smoothstep(0.24, 0.56, h));
                    col = mix(col, zenith, smoothstep(0.52, 0.98, h));

                    float bandDist = (h - 0.23) * 7.8;
                    col += glowTint * exp(-(bandDist * bandDist)) * 0.56 * (1.0 - uOvercast * 0.38);

                    float skyVis = uWorldTheme > 1.5 && uWorldTheme < 2.5 ? 0.45 : (1.0 - uOvercast * 0.85);
                    vec2 orbPos = uWorldTheme > 1.5 && uWorldTheme < 2.5 ? vec2(0.52, 0.34) : vec2(0.72, 0.68);
                    vec2 orbOff = vec2(skyX - orbPos.x, (vUv.y - orbPos.y) * 0.72);
                    float dOrb = length(orbOff);
                    if (uWorldTheme > 1.5 && uWorldTheme < 2.5) {
                        // Warm giant Hollywood setting sun!
                        float sunDisc = smoothstep(0.060, 0.046, dOrb);
                        col += vec3(1.40, 0.92, 0.42) * sunDisc;
                        col += vec3(1.10, 0.48, 0.20) * exp(-dOrb * 5.2) * 0.65;
                    } else {
                        float moonDisc = smoothstep(0.036, 0.029, dOrb);
                        float craters = 0.82 + 0.18 * vnoise(orbOff * 160.0 + vec2(3.1, 7.2));
                        col += vec3(1.18, 1.12, 0.96) * moonDisc * craters * skyVis;
                        col += vec3(0.46, 0.58, 0.92) * exp(-dOrb * 7.5) * 0.42 * (1.0 - uOvercast * 0.45);
                    }

                    // Stars in clear twilight skies
                    if (skyVis > 0.1 && h > 0.38) {
                        vec2 starUv = vec2(vUv.x * 46.0 + uCamYaw * 0.09, vUv.y * 26.0);
                        vec2 cell = floor(starUv);
                        float rnd = hash(cell);
                        if (rnd > 0.966) {
                            vec2 f = fract(starUv) - 0.5;
                            float twinkle = 0.58 + 0.42 * sin(uTime * 2.8 + rnd * 110.0);
                            float star = smoothstep(0.16, 0.0, length(f)) * twinkle * smoothstep(0.38, 0.74, h);
                            col += vec3(0.88, 0.94, 1.0) * star * skyVis * 1.1;
                        }
                    }

                    // Sweeping animated Aurora Borealis ribbons in Valhalla!
                    if (uWorldTheme > 2.5 && h > 0.28) {
                        float wave = sin(vUv.x * 5.2 + uCamYaw * 0.045 + uTime * 0.32) * 0.11 +
                                     sin(vUv.x * 11.0 - uTime * 0.22) * 0.04;
                        float bandA = exp(-abs(h - (0.58 + wave)) * 12.0);
                        float bandB = exp(-abs(h - (0.70 - wave * 0.8)) * 14.0);
                        float shimmer = 0.55 + 0.45 * fbm3(vec2(vUv.x * 9.0 + uCamYaw * 0.06, uTime * 0.16));
                        vec3 auroraA = vec3(0.14, 1.15, 0.68) * bandA * shimmer;
                        vec3 auroraB = vec3(0.38, 0.56, 1.15) * bandB * shimmer * 0.85;
                        col += (auroraA + auroraB) * (0.85 - uOvercast * 0.35);
                    }

                    // Layered drifting volumetric clouds
                    float cloudMask = smoothstep(0.16, 0.44, h) * smoothstep(1.04, 0.72, h);
                    if (cloudMask > 0.01) {
                        float wind = uTime * mix(0.012, 0.048, uOvercast);
                        float projY = 1.0 / max(h - 0.12, 0.14);
                        vec2 cUv = vec2((vUv.x - 0.5) * 1.85 * (0.45 + projY * 0.24) + uCamYaw * 0.011 + wind, projY * 0.85 - wind * 0.35);
                        float n1 = fbm3(cUv * 1.25);
                        float n2 = fbm3(cUv * 1.25 + vec2(0.0, -0.14));
                        float density = smoothstep(mix(0.56, 0.30, uOvercast), mix(0.86, 0.68, uOvercast), n1);
                        float underLit = clamp((n1 - n2) * 3.5 + 0.5, 0.0, 1.0);
                        vec3 cloudBase = mix(vec3(0.06, 0.08, 0.14), vec3(0.04, 0.06, 0.11), uOvercast);
                        vec3 cCol = mix(cloudBase, cloudWarmCol, smoothstep(0.58, 0.22, h) * 0.74);
                        cCol = mix(cCol, cloudTopCol, underLit * 0.48);
                        cCol += vec3(0.68, 0.86, 1.35) * uLightning * (0.35 + density * 0.95);
                        col = mix(col, cCol, density * cloudMask * mix(0.60, 0.90, uOvercast));
                    }

                    col += vec3(0.50, 0.68, 1.15) * uLightning * 0.28 * smoothstep(0.12, 0.92, h);
                }

                col = aces(col * 1.12);
                float vig = 1.0 - smoothstep(0.62, 1.25, length((vUv - 0.5) * vec2(1.2, 1.0)));
                col *= mix(0.86, 1.0, vig);

                gl_FragColor = vec4(col, 1.0);
            }
        """
    }
}

/**
 * Wet city asphalt street-canyon shader with lane dividers, crosswalk stripes,
 * curb sidewalks, sodium lamp pools, and specular rain reflections.
 */
class StreetShader {
    val program = ShaderCompiler.createProgram(VERTEX, FRAGMENT)
    val aPos = GLES20.glGetAttribLocation(program, "aPos")
    val uMvp = GLES20.glGetUniformLocation(program, "uMvp")
    val uModel = GLES20.glGetUniformLocation(program, "uModel")
    val uCamPos = GLES20.glGetUniformLocation(program, "uCamPos")
    val uCitySpread = GLES20.glGetUniformLocation(program, "uCitySpread")
    val uCellSpacing = GLES20.glGetUniformLocation(program, "uCellSpacing")
    val uWetness = GLES20.glGetUniformLocation(program, "uWetness")
    val uFogDensity = GLES20.glGetUniformLocation(program, "uFogDensity")
    val uFogColor = GLES20.glGetUniformLocation(program, "uFogColor")
    val uLightning = GLES20.glGetUniformLocation(program, "uLightning")
    val uWorldTheme = GLES20.glGetUniformLocation(program, "uWorldTheme")
    val uSnow = GLES20.glGetUniformLocation(program, "uSnow")

    companion object {
        private const val VERTEX = """
            attribute vec3 aPos;
            uniform mat4 uMvp;
            uniform mat4 uModel;
            varying vec3 vWorldPos;
            void main() {
                vec4 wp = uModel * vec4(aPos, 1.0);
                vWorldPos = wp.xyz;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val FRAGMENT = """
            precision mediump float;
            varying vec3 vWorldPos;
            uniform vec3 uCamPos;
            uniform float uCitySpread;
            uniform float uCellSpacing;
            uniform float uWetness;
            uniform float uFogDensity;
            uniform vec3 uFogColor;
            uniform float uLightning;
            uniform float uWorldTheme;
            uniform float uSnow;

            float hash(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
            }

            float vnoise(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                vec2 u = f * f * (3.0 - 2.0 * f);
                return mix(
                    mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x),
                    mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x),
                    u.y
                );
            }

            vec3 aces(vec3 x) {
                return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
            }

            void main() {
                float cellSize = max(uCellSpacing, 12.0) * max(uCitySpread, 0.5);
                vec2 p = vWorldPos.xz + vec2(cellSize * 0.5);
                vec2 f = mod(p, cellSize) - cellSize * 0.5;
                float ax = abs(f.x);
                float az = abs(f.y);
                float grain = hash(floor(vWorldPos.xz * 2.4)) * 0.14 + hash(floor(vWorldPos.xz * 0.35)) * 0.09;

                vec3 col;
                if (uWorldTheme > 0.5 && uWorldTheme < 1.5) {
                    // Lunar regolith dust & craters with dark basalt shadows & rover tracks!
                    float dust = vnoise(vWorldPos.xz * 0.22);
                    float crater = smoothstep(0.64, 0.78, vnoise(vWorldPos.xz * 0.12));
                    float pebble = smoothstep(0.76, 0.88, hash(floor(vWorldPos.xz * 1.4)));
                    col = mix(vec3(0.22, 0.24, 0.26), vec3(0.42, 0.44, 0.40), dust) * (0.86 + grain * 0.55);
                    col *= mix(1.0, 0.64, crater);
                    col = mix(col, vec3(0.14, 0.18, 0.22), pebble * 0.45);
                    float trackX = step(abs(ax - 1.3), 0.14) + step(abs(az - 1.3), 0.14);
                    col = mix(col, vec3(0.24, 0.78, 0.92), min(trackX, 1.0) * 0.35);
                } else if (uWorldTheme > 2.5) {
                    // Valhalla Nordic cobblestone village paths & mossy meadow ground!
                    float cobble = vnoise(vWorldPos.xz * 2.2);
                    float meadow = vnoise(vWorldPos.xz * 0.28);
                    float isPath = step(ax, 3.8) + step(az, 3.8);
                    vec3 cobbleCol = mix(vec3(0.14, 0.15, 0.18), vec3(0.26, 0.27, 0.30), cobble) + vec3(grain * 0.08);
                    vec3 grassCol = mix(vec3(0.10, 0.16, 0.08), vec3(0.20, 0.28, 0.11), meadow) + vec3(grain * 0.05);
                    col = isPath > 0.5 ? cobbleCol : grassCol;
                    float curb = step(3.5, ax) * step(ax, 4.1) + step(3.5, az) * step(az, 4.1);
                    col = mix(col, vec3(0.32, 0.33, 0.36), min(curb, 1.0) * 0.45);
                    float hearthGlow = exp(-(ax * ax * 0.10 + az * az * 0.10));
                    col += vec3(0.72, 0.44, 0.16) * hearthGlow * 0.32;
                } else {
                    vec3 asphalt = uWorldTheme > 1.5 ? vec3(0.06, 0.05, 0.07) : vec3(0.035, 0.042, 0.068);
                    asphalt += vec3(grain * 0.12);
                    float isRoad = step(ax, 4.6) + step(az, 4.6);
                    col = isRoad > 0.5 ? asphalt : vec3(0.075, 0.082, 0.11) + vec3(grain * 0.08);
                    float yLineX = step(abs(ax - 0.16), 0.09) * step(4.8, az);
                    float yLineZ = step(abs(az - 0.16), 0.09) * step(4.8, ax);
                    col = mix(col, vec3(0.88, 0.66, 0.16), min(yLineX + yLineZ, 1.0) * 0.85);
                    float dashZ = step(0.45, fract(vWorldPos.z * 0.22));
                    float dashX = step(0.45, fract(vWorldPos.x * 0.22));
                    float wLine = max(step(abs(ax - 2.3), 0.07) * dashZ * step(5.2, az), step(abs(az - 2.3), 0.07) * dashX * step(5.2, ax));
                    col = mix(col, vec3(0.75, 0.80, 0.90), wLine * 0.62);
                    float cwX = step(az, 3.8) * step(4.2, ax) * step(ax, 5.6) * step(0.5, fract(f.y * 1.45));
                    float cwZ = step(ax, 3.8) * step(4.2, az) * step(az, 5.6) * step(0.5, fract(f.x * 1.45));
                    col = mix(col, vec3(0.72, 0.76, 0.85), max(cwX, cwZ) * 0.68);
                    float lampGridX = abs(fract(vWorldPos.z / 18.0) - 0.5) * 18.0;
                    float lampGridZ = abs(fract(vWorldPos.x / 18.0) - 0.5) * 18.0;
                    float pool = max(exp(-(ax * ax * 0.08 + lampGridX * lampGridX * 0.05)), exp(-(az * az * 0.08 + lampGridZ * lampGridZ * 0.05)));
                    vec3 lampTint = uWorldTheme > 1.5 ? vec3(1.05, 0.62, 0.28) : vec3(0.95, 0.44, 0.72);
                    col += lampTint * pool * (0.28 + uWetness * 0.34);
                    if (uWetness > 0.01 && isRoad > 0.5) {
                        vec3 vDir = normalize(uCamPos - vWorldPos);
                        float fresnel = pow(max(1.0 - max(vDir.y, 0.0), 0.0001), 3.0);
                        float puddle = smoothstep(0.32, 0.72, hash(floor(vWorldPos.xz * 0.22)));
                        vec3 refl = mix(vec3(0.14, 0.20, 0.34), vec3(0.52, 0.16, 0.42), puddle);
                        col += refl * fresnel * uWetness * 0.55;
                    }
                }

                // Gentle snow dusting during SNOW weather (non-lunar worlds)
                if (uSnow > 0.01 && (uWorldTheme < 0.5 || uWorldTheme > 1.5)) {
                    float drift = smoothstep(0.28, 0.72, vnoise(vWorldPos.xz * 0.18));
                    col = mix(col, vec3(0.84, 0.89, 0.96), uSnow * drift * 0.65);
                }

                col += vec3(0.35, 0.50, 0.82) * uLightning * 0.28;

                float dist = length(vWorldPos - uCamPos);
                float fogStart = mix(58.0, 18.0, clamp(uFogDensity, 0.0, 1.0));
                float fogSpan = mix(155.0, 82.0, clamp(uFogDensity, 0.0, 1.0));
                float fog = clamp((dist - fogStart) / fogSpan, 0.0, 0.94);
                col = mix(aces(col), uFogColor, fog);

                gl_FragColor = vec4(col, 1.0);
            }
        """
    }
}

/**
 * PS3-style architectural building shader:
 * - Wet rooftop tar/gravel grain with animated rain puddles & ripple rings
 * - Edge contact ambient occlusion beneath parapets
 * - Ribbed concrete pilasters, floor cornices, recessed window frames
 * - Deep parallax lit interiors with blinds, ceiling strips, silhouettes, & rain streaks on dark glass
 * - Weather fog, storm lightning facade gleam, and ACES filmic tone mapping
 */
class BuildingShader {
    val program = ShaderCompiler.createProgram(VERTEX, FRAGMENT)
    val aPos = GLES20.glGetAttribLocation(program, "aPos")
    val aNormal = GLES20.glGetAttribLocation(program, "aNormal")
    val uMvp = GLES20.glGetUniformLocation(program, "uMvp")
    val uModel = GLES20.glGetUniformLocation(program, "uModel")
    val uBaseColor = GLES20.glGetUniformLocation(program, "uBaseColor")
    val uRoofColor = GLES20.glGetUniformLocation(program, "uRoofColor")
    val uSeed = GLES20.glGetUniformLocation(program, "uSeed")
    val uCamPos = GLES20.glGetUniformLocation(program, "uCamPos")
    val uTime = GLES20.glGetUniformLocation(program, "uTime")
    val uWindowScale = GLES20.glGetUniformLocation(program, "uWindowScale")
    val uHeight = GLES20.glGetUniformLocation(program, "uHeight")
    val uFogDensity = GLES20.glGetUniformLocation(program, "uFogDensity")
    val uFogColor = GLES20.glGetUniformLocation(program, "uFogColor")
    val uLightning = GLES20.glGetUniformLocation(program, "uLightning")
    val uWetness = GLES20.glGetUniformLocation(program, "uWetness")
    val uWorldTheme = GLES20.glGetUniformLocation(program, "uWorldTheme")
    val uSnow = GLES20.glGetUniformLocation(program, "uSnow")

    companion object {
        private const val VERTEX = """
            attribute vec3 aPos;
            attribute vec3 aNormal;
            uniform mat4 uMvp;
            uniform mat4 uModel;
            varying vec3 vWorldPos;
            varying vec3 vLocalPos;
            varying vec3 vNormal;
            void main() {
                vec4 wp = uModel * vec4(aPos, 1.0);
                vWorldPos = wp.xyz;
                vLocalPos = aPos;
                vNormal = normalize((uModel * vec4(aNormal, 0.0)).xyz);
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val FRAGMENT = """
            precision mediump float;
            varying vec3 vWorldPos;
            varying vec3 vLocalPos;
            varying vec3 vNormal;
            uniform vec3 uBaseColor;
            uniform vec3 uRoofColor;
            uniform float uSeed;
            uniform vec3 uCamPos;
            uniform float uTime;
            uniform float uWindowScale;
            uniform float uHeight;
            uniform float uFogDensity;
            uniform vec3 uFogColor;
            uniform float uLightning;
            uniform float uWetness;
            uniform float uWorldTheme;
            uniform float uSnow;

            float hash(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
            }

            float vnoise(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                vec2 u = f * f * (3.0 - 2.0 * f);
                return mix(
                    mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x),
                    mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x),
                    u.y
                );
            }

            vec3 aces(vec3 x) {
                return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
            }

            void main() {
                vec3 n = normalize(vNormal);
                vec3 viewDir = normalize(uCamPos - vWorldPos);
                vec3 lightDir = normalize(vec3(0.46, 0.74, 0.48));
                vec3 fillDir = normalize(vec3(-0.62, 0.22, -0.52));
                float diff = max(dot(n, lightDir), 0.0);
                float fill = max(dot(n, fillDir), 0.0) * 0.34;

                vec3 col;
                float emissive = 0.0;

                if (n.y > 0.65) {
                    // Detailed wet rooftop concrete/tar surface with puddles & rain ripples!
                    vec2 roofUv = vWorldPos.xz;
                    float fineGrit = vnoise(roofUv * 4.5);
                    float blotch = vnoise(roofUv * 0.42 + uSeed * 0.13);
                    vec2 rf = fract(roofUv * 0.36);
                    float seam = step(0.955, rf.x) + step(0.955, rf.y);

                    // Contact ambient occlusion near building perimeter parapet!
                    float edgeDist = max(abs(vLocalPos.x), abs(vLocalPos.z));
                    float edgeAo = mix(1.0, 0.64, smoothstep(0.36, 0.50, edgeDist));

                    vec3 roofBase = uRoofColor * mix(0.84, 1.12, fineGrit) * mix(0.82, 1.06, blotch);
                    roofBase *= (1.0 - min(seam, 1.0) * 0.18) * edgeAo;
                    // Darken wet concrete realistically
                    roofBase *= mix(1.0, 0.68, uWetness * 0.75);

                    col = roofBase * (0.58 + diff * 0.58 + fill * 0.35);

                    // Specular wet sheen + animated rain puddle mirror patches!
                    float puddleMask = smoothstep(0.50 - uWetness * 0.18, 0.68 - uWetness * 0.14, vnoise(roofUv * 0.28 + vec2(uSeed * 0.2, 1.7)));
                    float wetSurf = clamp(uWetness * (0.35 + puddleMask * 0.65), 0.0, 1.0);
                    if (wetSurf > 0.05) {
                        vec3 rn = n;
                        if (puddleMask > 0.2 && uWetness > 0.15) {
                            // Animated expanding concentric raindrop ripples inside puddles!
                            vec2 rGrid = roofUv * 0.95;
                            vec2 rCell = floor(rGrid);
                            vec2 rLocal = fract(rGrid) - 0.5;
                            float seedR = hash(rCell);
                            float phase = fract(uTime * 1.4 + seedR);
                            float d = length(rLocal);
                            float ring = sin((d - phase * 0.55) * 42.0) * exp(-abs(d - phase * 0.55) * 18.0) * (1.0 - phase);
                            rn = normalize(n + vec3(rLocal.x, 0.0, rLocal.y) * ring * 0.42 * uWetness);
                        }
                        vec3 halfVec = normalize(lightDir + viewDir);
                        float specPow = mix(18.0, 64.0, puddleMask);
                        float spec = pow(max(dot(rn, halfVec), 0.0001), specPow) * wetSurf * (0.65 + puddleMask * 0.95);
                        float fresnel = pow(max(1.0 - max(dot(rn, viewDir), 0.0), 0.0001), 3.2);
                        vec3 skyRefl = mix(vec3(0.28, 0.26, 0.46), vec3(0.18, 0.28, 0.42), uWetness);
                        col = mix(col, skyRefl + col * 0.35, puddleMask * fresnel * wetSurf * 0.68);
                        col += vec3(0.95, 0.96, 1.0) * spec;
                    }
                    // Crisp snow layer blanketing rooftops during SNOW weather!
                    if (uSnow > 0.01 && (uWorldTheme < 0.5 || uWorldTheme > 1.5)) {
                        float sn = smoothstep(0.22, 0.68, vnoise(roofUv * 0.34 + uSeed * 0.1));
                        col = mix(col, vec3(0.88, 0.92, 0.98) * (0.72 + diff * 0.38), uSnow * (0.48 + sn * 0.42));
                    }
                    col += vec3(0.45, 0.58, 0.92) * uLightning * (0.32 + diff * 0.48);
                } else {
                    // Facade wall with ribbed masonry, recessed parallax windows, and dark glass rain streaks
                    float uCoord = abs(n.x) > 0.5 ? vWorldPos.z : vWorldPos.x;
                    float grime = vnoise(vec2(uCoord * 0.45, vWorldPos.y * 0.09 + uSeed));
                    float fineBrick = vnoise(vec2(uCoord * 2.8, vWorldPos.y * 2.2));
                    vec2 gridUv = vec2(uCoord * 0.34, vWorldPos.y * 0.27) * uWindowScale;
                    vec2 cell = floor(gridUv);
                    vec2 f = fract(gridUv);

                    // Window cutout with deep architectural frame & sill bevel
                    float inX = step(0.15, f.x) * step(f.x, 0.85);
                    float inY = step(0.20, f.y) * step(f.y, 0.83);
                    float isWin = inX * inY;
                    float isSill = step(0.12, f.x) * step(f.x, 0.88) * step(0.16, f.y) * step(f.y, 0.21);

                    // Keep bottom lobby & upper parapet solid
                    float bandMask = step(1.85, vWorldPos.y) * step(vWorldPos.y, uHeight - 0.85);
                    isWin *= bandMask;

                    // Vertical pilasters & horizontal cornice ledges for strong PS3 normal relief
                    float ledge = step(0.92, fract(vWorldPos.y * 0.068));
                    float pilaster = smoothstep(0.11, 0.0, abs(f.x - 0.06)) + smoothstep(0.11, 0.0, abs(f.x - 0.94));
                    float topParapetAO = mix(1.0, 0.68, smoothstep(uHeight - 3.2, uHeight, vWorldPos.y));

                    // Base wall material with moisture darkening & street uplight
                    float upShade = mix(0.56, 1.08, clamp(vWorldPos.y / max(uHeight, 1.0), 0.0, 1.0));
                    vec3 wallCol = uBaseColor * mix(0.84, 1.12, fineBrick) * mix(0.80, 1.04, grime);
                    wallCol *= mix(1.0, 0.78, uWetness * 0.5);
                    vec3 wall = wallCol * (0.45 + diff * 0.58 + fill) * upShade * topParapetAO;
                    wall += vec3(0.11, 0.12, 0.18) * (ledge * 0.9 + min(pilaster, 1.0) * 0.35 + isSill * 0.55);

                    // Subtle warm sodium street-canyon bounce on lower stories
                    float streetGlow = exp(-vWorldPos.y * 0.075);
                    wall += vec3(0.32, 0.16, 0.10) * streetGlow * 0.55;

                    // Subtle wet facade rim gleam
                    float wallSpec = pow(max(dot(n, normalize(lightDir + viewDir)), 0.0001), 22.0) * uWetness * 0.22;
                    wall += vec3(0.75, 0.85, 1.0) * wallSpec;

                    if (uWorldTheme > 2.5) {
                        // VALHALLA: Icelandic Viking stave-hall facade — dry-stone cobble base, charcoal vertical planks, crisp white-framed paned windows!
                        float plankGroove = smoothstep(0.08, 0.0, abs(fract(uCoord * 1.65) - 0.5));
                        float woodGrain = vnoise(vec2(uCoord * 4.0, vWorldPos.y * 0.6 + uSeed));
                        vec3 timber = mix(vec3(0.08, 0.09, 0.11), vec3(0.16, 0.17, 0.20), woodGrain);
                        timber *= (1.0 - plankGroove * 0.42);
                        col = timber * (0.58 + diff * 0.65 + fill * 0.45);

                        // Dry-stone gray cobblestone foundation wall along lower 1.65m
                        if (vWorldPos.y < 1.65) {
                            float stoneCell = vnoise(vec2(uCoord * 2.4, vWorldPos.y * 3.0 + uSeed));
                            float mortar = step(0.86, fract(uCoord * 1.4 + floor(vWorldPos.y * 2.2) * 0.45)) + step(0.86, fract(vWorldPos.y * 2.2));
                            vec3 stoneCol = mix(vec3(0.28, 0.30, 0.32), vec3(0.46, 0.48, 0.48), stoneCell);
                            stoneCol *= (1.0 - min(mortar, 1.0) * 0.48);
                            col = stoneCol * (0.58 + diff * 0.62 + fill * 0.42);
                        } else {
                            // Crisp white-framed Nordic cottage windows with cross mullions!
                            vec2 vg = vec2(uCoord * 0.30, (vWorldPos.y - 1.65) * 0.34);
                            vec2 vf = fract(vg);
                            vec2 vCell = floor(vg);
                            float inFrame = step(0.20, vf.x) * step(vf.x, 0.80) * step(0.18, vf.y) * step(vf.y, 0.82) * step(vWorldPos.y, uHeight - 0.95);
                            float inPane = step(0.27, vf.x) * step(vf.x, 0.73) * step(0.25, vf.y) * step(vf.y, 0.75) * step(vWorldPos.y, uHeight - 0.95);
                            float crossBar = step(abs(vf.x - 0.50), 0.032) + step(abs(vf.y - 0.50), 0.036);
                            if (inFrame > 0.5) {
                                if (inPane > 0.5 && crossBar < 0.5) {
                                    float vrnd = hash(vCell + vec2(uSeed * 9.3, uSeed * 21.1));
                                    if (vrnd > 0.48) {
                                        // Warm candle/hearth amber glow inside Viking hall windows
                                        col = vec3(1.06, 0.74, 0.36) * mix(0.75, 1.12, vf.y);
                                        emissive = 1.0;
                                    } else {
                                        col = vec3(0.06, 0.08, 0.12) + vec3(0.10, 0.14, 0.22) * vf.y;
                                    }
                                } else {
                                    // Crisp painted white window casing & cross mullions!
                                    col = vec3(0.90, 0.90, 0.86) * (0.68 + diff * 0.45);
                                }
                            }
                        }
                    } else if (uWorldTheme > 0.5 && uWorldTheme < 1.5) {
                        // LUNAR CITY: Retro-futuristic moon outpost & geodesic colony hull panels!
                        float hFrac = vWorldPos.y / max(uHeight, 1.0);
                        float panelSeamV = step(0.95, fract(uCoord * 0.32));
                        float panelSeamH = step(0.94, fract(vWorldPos.y * 0.35));
                        if (hFrac > 0.44 && vWorldPos.y < uHeight - 0.65) {
                            // Wide panoramic segmented observation window band on upper deck!
                            float panF = fract(uCoord * 0.28);
                            float mullion = step(0.90, panF) + step(panF, 0.08);
                            float midBar = step(abs(hFrac - 0.72), 0.025);
                            if (mullion > 0.5 || midBar > 0.5) {
                                col = uBaseColor * (0.68 + diff * 0.48 + fill * 0.35);
                            } else {
                                float bayRnd = hash(vec2(floor(uCoord * 0.28), floor(uSeed * 7.0)));
                                if (bayRnd > 0.38) {
                                    // Warm sunlit cream-amber retro outpost interior glass (Ref Image 1)
                                    col = mix(vec3(0.86, 0.84, 0.64), vec3(1.05, 0.98, 0.78), hFrac);
                                    emissive = 1.0;
                                } else {
                                    // Deep space-teal panoramic observatory glass (Ref Image 2)
                                    col = mix(vec3(0.06, 0.16, 0.22), vec3(0.14, 0.36, 0.44), hFrac);
                                    col += vec3(0.32, 0.76, 0.88) * pow(max(1.0 - max(dot(n, viewDir), 0.0), 0.0001), 2.2) * 0.45;
                                }
                            }
                        } else {
                            // Recessed teal-slate lower colony base & white upper cornice with occasional crimson-trimmed window!
                            vec3 hullBase = hFrac <= 0.44 ? mix(uBaseColor * 0.62, vec3(0.24, 0.46, 0.54), 0.45) : uBaseColor;
                            hullBase *= (1.0 - min(panelSeamV + panelSeamH, 1.0) * 0.22);
                            col = hullBase * (0.62 + diff * 0.52 + fill * 0.38);
                            // Crimson-framed lower viewport window inspired by Ref Image 1
                            vec2 lg = vec2(uCoord * 0.22, vWorldPos.y * 0.36);
                            vec2 lf = fract(lg);
                            float inLowFrame = step(0.18, lf.x) * step(lf.x, 0.82) * step(0.18, lf.y) * step(lf.y, 0.82) * step(0.8, vWorldPos.y) * step(hFrac, 0.40);
                            float inLowGlass = step(0.25, lf.x) * step(lf.x, 0.75) * step(0.26, lf.y) * step(lf.y, 0.74) * step(0.8, vWorldPos.y) * step(hFrac, 0.40);
                            if (inLowFrame > 0.5) {
                                col = inLowGlass > 0.5 ? vec3(0.08, 0.16, 0.22) : vec3(0.68, 0.16, 0.22) * (0.65 + diff * 0.45);
                            }
                        }
                    } else if (isWin > 0.5) {
                        float rnd = hash(cell + vec2(uSeed * 17.3, uSeed * 43.7));
                        float floorLitBias = hash(vec2(cell.y, uSeed * 7.1));
                        float lit = step(0.54 - floorLitBias * 0.18, rnd);

                        // Subtle screen flicker on a few active rooms
                        float flick = 1.0;
                        if (rnd > 0.91) {
                            flick = 0.82 + 0.18 * sin(uTime * 3.8 + rnd * 40.0);
                        }

                        // Fake interior depth bevel along edges of window pane
                        float frameAO = smoothstep(0.15, 0.22, f.x) * smoothstep(0.85, 0.78, f.x) *
                                        smoothstep(0.20, 0.28, f.y) * smoothstep(0.83, 0.74, f.y);

                        if (lit > 0.5) {
                            vec3 wCol = vec3(1.05, 0.80, 0.42);
                            if (uWorldTheme > 1.5) {
                                // Hollywood: warm golden sunset amber & cream condo glow
                                wCol = rnd > 0.84 ? vec3(1.12, 0.96, 0.72) : vec3(1.10, 0.68, 0.30);
                            } else {
                                // Neo Tokyo: vibrant neon pink, cyan, warm gold & lantern white
                                if (rnd > 0.88) wCol = vec3(0.32, 0.94, 1.18);
                                else if (rnd > 0.78) wCol = vec3(1.15, 0.36, 0.76);
                                else if (rnd > 0.68) wCol = vec3(1.08, 0.95, 0.76);
                                else wCol = vec3(1.05, 0.62, 0.28);
                            }
                            // Interior parallax: glowing ceiling fixture + half-drawn blinds + desk silhouette!
                            float ceilLight = smoothstep(0.66, 0.80, f.y) * 0.35;
                            float blinds = rnd > 0.64 && rnd < 0.76 ? (step(0.58, f.y) * 0.45 * (0.6 + 0.4 * sin(f.y * 55.0))) : 0.0;
                            float silhouette = (rnd > 0.60 && rnd < 0.68 && abs(f.x - 0.52) < 0.16 && f.y < 0.46) ? 0.55 : 0.0;
                            float mullion = 1.0 - step(abs(f.x - 0.5), 0.025) * 0.58;
                            float grad = mix(0.62, 1.18, f.y) + ceilLight;
                            col = wCol * grad * mullion * flick * mix(0.55, 1.0, frameAO) * (1.0 - blinds) * (1.0 - silhouette);
                            emissive = 1.0;
                        } else {
                            // Reflective dark curtain-wall glass catching twilight sky gradient & wet rain streaks
                            float fresnel = pow(max(1.0 - max(dot(n, viewDir), 0.0), 0.0001), 2.8);
                            vec3 reflSky = mix(vec3(0.06, 0.10, 0.20), vec3(0.24, 0.20, 0.36), f.y);
                            float streak = 0.0;
                            if (uWetness > 0.12) {
                                float sr = hash(vec2(floor(uCoord * 4.5), floor(vWorldPos.y * 0.6)));
                                float sy = fract(vWorldPos.y * 0.35 + uTime * (1.6 + sr) + sr * 10.0);
                                streak = smoothstep(0.85, 0.98, sy) * smoothstep(0.85, 0.99, sin(uCoord * 22.0 + sr * 12.0)) * uWetness * 0.42;
                            }
                            col = mix(reflSky * (0.55 + fresnel * 0.9), vec3(0.55, 0.72, 0.95), streak);
                            col += vec3(0.35, 0.48, 0.85) * uLightning * 0.45 * fresnel;
                        }
                    } else {
                        col = wall;
                    }

                    // Hollywood bright golden marquee light bands!
                    if (uWorldTheme > 1.5 && uWorldTheme < 2.5) {
                        float marquee = smoothstep(0.08, 0.0, abs(vWorldPos.y - (uHeight - 1.6)));
                        float bulb = 0.55 + 0.45 * sin((abs(n.x) > 0.5 ? vWorldPos.z : vWorldPos.x) * 4.5 + uTime * 5.0);
                        col += vec3(1.18, 0.82, 0.28) * marquee * bulb * 0.78;
                    }
                }

                // Subtle cool lightning flash across building masonry during storms
                if (emissive < 0.5 && n.y <= 0.65) {
                    col += vec3(0.45, 0.58, 0.88) * uLightning * (0.28 + diff * 0.44);
                }

                // ACES tone-maplit scene before blending into atmospheric horizon fog
                col = emissive > 0.5 ? col : aces(col * 1.15);

                float dist = length(vWorldPos - uCamPos);
                float fogStart = mix(55.0, 14.0, clamp(uFogDensity, 0.0, 1.0));
                float fogSpan = mix(145.0, 72.0, clamp(uFogDensity, 0.0, 1.0));
                float maxFog = mix(0.90, 0.96, clamp(uFogDensity, 0.0, 1.0));
                float fog = clamp((dist - fogStart) / fogSpan, 0.0, maxFog);
                float effFog = emissive > 0.5 ? fog * (0.52 - clamp(uFogDensity, 0.0, 1.0) * 0.08) : fog;
                col = mix(col, uFogColor, effFog);

                gl_FragColor = vec4(col, 1.0);
            }
        """
    }
}

/**
 * Multi-material PBR-inspired lit shader for hero frog, rooftop props, birds, and tongue:
 * uPatternMode:
 *   0 = satin painted/default
 *   1 = woven black-and-white geometric surf board shorts
 *   2 = organic iridescent tree-frog skin (moist clearcoat + subtle mottling + warm subsurface rim)
 *   3 = weathered industrial concrete/brushed metal/aged cedar
 *   4 = feathered hawk plumage
 *   5 = ripstop nylon vest weave
 */
class LitShader {
    val program = ShaderCompiler.createProgram(VERTEX, FRAGMENT)
    val aPos = GLES20.glGetAttribLocation(program, "aPos")
    val aNormal = GLES20.glGetAttribLocation(program, "aNormal")
    val uMvp = GLES20.glGetUniformLocation(program, "uMvp")
    val uModel = GLES20.glGetUniformLocation(program, "uModel")
    val uColor = GLES20.glGetUniformLocation(program, "uColor")
    val uCamPos = GLES20.glGetUniformLocation(program, "uCamPos")
    val uSpecStrength = GLES20.glGetUniformLocation(program, "uSpecStrength")
    val uRimStrength = GLES20.glGetUniformLocation(program, "uRimStrength")
    val uRimColor = GLES20.glGetUniformLocation(program, "uRimColor")
    val uAlpha = GLES20.glGetUniformLocation(program, "uAlpha")
    val uPatternMode = GLES20.glGetUniformLocation(program, "uPatternMode")
    val uFogDensity = GLES20.glGetUniformLocation(program, "uFogDensity")
    val uFogColor = GLES20.glGetUniformLocation(program, "uFogColor")
    val uLightning = GLES20.glGetUniformLocation(program, "uLightning")
    val uWetness = GLES20.glGetUniformLocation(program, "uWetness")

    companion object {
        private const val VERTEX = """
            attribute vec3 aPos;
            attribute vec3 aNormal;
            uniform mat4 uMvp;
            uniform mat4 uModel;
            varying vec3 vWorldPos;
            varying vec3 vLocalPos;
            varying vec3 vNormal;
            void main() {
                vec4 wp = uModel * vec4(aPos, 1.0);
                vWorldPos = wp.xyz;
                vLocalPos = aPos;
                vNormal = normalize((uModel * vec4(aNormal, 0.0)).xyz);
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val FRAGMENT = """
            precision mediump float;
            varying vec3 vWorldPos;
            varying vec3 vLocalPos;
            varying vec3 vNormal;
            uniform vec3 uColor;
            uniform vec3 uCamPos;
            uniform float uSpecStrength;
            uniform float uRimStrength;
            uniform vec3 uRimColor;
            uniform float uAlpha;
            uniform float uPatternMode;
            uniform float uFogDensity;
            uniform vec3 uFogColor;
            uniform float uLightning;
            uniform float uWetness;

            float hash(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
            }

            float vnoise(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                vec2 u = f * f * (3.0 - 2.0 * f);
                return mix(
                    mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x),
                    mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x),
                    u.y
                );
            }

            vec3 aces(vec3 x) {
                return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
            }

            void main() {
                vec3 n = normalize(vNormal);
                vec3 viewDir = normalize(uCamPos - vWorldPos);
                vec3 keyDir = normalize(vec3(0.42, 0.78, 0.45));
                vec3 fillDir = normalize(vec3(-0.55, 0.18, -0.60));
                vec3 bounceDir = vec3(0.0, -1.0, 0.0);

                float keyDiff = max(dot(n, keyDir), 0.0);
                float fillDiff = max(dot(n, fillDir), 0.0) * 0.36;
                float bounce = max(dot(n, bounceDir), 0.0) * 0.22;
                float hemi = mix(0.42, 0.90, n.y * 0.5 + 0.5);

                vec3 baseCol = uColor;
                float specMul = uSpecStrength;
                float specExp = 32.0;
                float sss = 0.0;

                if (uPatternMode > 0.5 && uPatternMode < 1.5) {
                    // 1: Woven black-and-white geometric dazzle surf board shorts
                    float ang = atan(vLocalPos.z, vLocalPos.x + 0.0001);
                    vec2 p = vec2(ang * 2.2, vLocalPos.y * 6.5);
                    float diagA = sin(p.x * 2.7 + p.y * 2.1 + floor(p.x * 1.1) * 1.7);
                    float diagB = cos(p.x * 1.9 - p.y * 3.1 + floor(p.y * 1.3) * 2.3);
                    float stripe = step(0.05, diagA * diagB);
                    float weave = 0.94 + 0.06 * sin(p.x * 38.0) * sin(p.y * 38.0);
                    baseCol = mix(vec3(0.09, 0.12, 0.18), vec3(0.90, 0.92, 0.96), stripe) * weave;
                    specExp = 18.0;
                } else if (uPatternMode > 1.5 && uPatternMode < 2.5) {
                    // 2: Moist organic tree-frog skin with delicate mottling + subsurface glow
                    float mottle = vnoise(vLocalPos.xz * 7.5 + vLocalPos.y * 6.2);
                    float pores = vnoise(vLocalPos.xy * 26.0 + vLocalPos.z * 24.0);
                    baseCol *= mix(0.90, 1.09, mottle) * mix(0.95, 1.04, pores);
                    specMul = max(specMul, 0.52) + uWetness * 0.42;
                    specExp = mix(42.0, 74.0, uWetness);
                    sss = pow(max(1.0 - max(dot(n, viewDir), 0.0), 0.0001), 2.2) * 0.28;
                } else if (uPatternMode > 2.5 && uPatternMode < 3.5) {
                    // 3: Weathered industrial metal / concrete / aged cedar grain
                    float grit = vnoise(vWorldPos.xz * 1.9 + vWorldPos.y * 2.4);
                    float streak = vnoise(vec2(vWorldPos.x * 2.8 + vWorldPos.z * 2.8, vWorldPos.y * 0.45));
                    baseCol *= mix(0.76, 1.12, grit) * mix(0.84, 1.04, streak);
                    specMul += uWetness * 0.32;
                    specExp = mix(22.0, 46.0, uWetness);
                } else if (uPatternMode > 3.5 && uPatternMode < 4.5) {
                    // 4: Layered raptor feather sheen
                    float barbs = 0.88 + 0.12 * sin((vLocalPos.x + vLocalPos.z) * 42.0);
                    float mott = vnoise(vLocalPos.xz * 9.0 + vLocalPos.y * 6.0);
                    baseCol *= barbs * mix(0.86, 1.12, mott);
                    specMul = 0.28 + uWetness * 0.22;
                    specExp = 24.0;
                } else if (uPatternMode > 4.5) {
                    // 5: Ripstop nylon puffer vest micro-grid weave
                    float rx = abs(fract(vLocalPos.x * 24.0) - 0.5);
                    float ry = abs(fract(vLocalPos.y * 24.0) - 0.5);
                    float rip = 0.94 + 0.06 * step(0.42, max(rx, ry));
                    baseCol *= rip;
                    specMul = 0.34 + uWetness * 0.38;
                    specExp = mix(28.0, 56.0, uWetness);
                }

                // Wetness slightly enriches albedo
                baseCol *= mix(1.0, 0.86, uWetness * 0.55);

                // Three-point lighting + subtle warm street-canyon bounce underneath
                vec3 litCol = baseCol * (hemi * 0.56 + keyDiff * 0.72 + fillDiff);
                litCol += baseCol * vec3(0.95, 0.62, 0.38) * bounce * 0.65;

                // Subsurface warm scattering on frog skin
                if (sss > 0.0) {
                    litCol += baseCol * vec3(1.1, 0.95, 0.55) * sss;
                }

                // Glossy Blinn-Phong + wet clearcoat specular highlight
                vec3 halfVec = normalize(keyDir + viewDir);
                float spec = pow(max(dot(n, halfVec), 0.0001), specExp) * specMul;
                litCol += vec3(0.98, 0.97, 1.0) * spec;

                // Crisp twilight rim backlight
                float rim = pow(max(1.0 - max(dot(n, viewDir), 0.0), 0.0001), 2.5) * (uRimStrength + uWetness * 0.16);
                litCol += uRimColor * rim;

                // Storm lightning sheen
                litCol += vec3(0.38, 0.52, 0.85) * uLightning * (0.36 + keyDiff * 0.25);

                // Filmic tone map & dynamic weather distance fog
                vec3 col = aces(litCol * 1.12);
                float dist = length(vWorldPos - uCamPos);
                float fogStart = mix(70.0, 18.0, clamp(uFogDensity, 0.0, 1.0));
                float fogSpan = mix(140.0, 78.0, clamp(uFogDensity, 0.0, 1.0));
                float fog = clamp((dist - fogStart) / fogSpan, 0.0, 0.86);
                col = mix(col, uFogColor, fog);

                gl_FragColor = vec4(col, uAlpha);
            }
        """
    }
}

/**
 * Unlit emissive shader for glowing rings, beacon beams, neon signage, lens halos,
 * traffic lights, rain streaks, volumetric canyon mist, and burst particles.
 * uFadeV: 0 = flat alpha, 1 = vertical beam fade, 2 = soft radial glow disc.
 */
class EmissiveShader {
    val program = ShaderCompiler.createProgram(VERTEX, FRAGMENT)
    val aPos = GLES20.glGetAttribLocation(program, "aPos")
    val aUv = GLES20.glGetAttribLocation(program, "aUv")
    val uMvp = GLES20.glGetUniformLocation(program, "uMvp")
    val uColor = GLES20.glGetUniformLocation(program, "uColor")
    val uAlpha = GLES20.glGetUniformLocation(program, "uAlpha")
    val uFadeV = GLES20.glGetUniformLocation(program, "uFadeV")

    companion object {
        private const val VERTEX = """
            attribute vec3 aPos;
            attribute vec2 aUv;
            uniform mat4 uMvp;
            varying vec2 vUv;
            void main() {
                vUv = aUv;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val FRAGMENT = """
            precision mediump float;
            varying vec2 vUv;
            uniform vec3 uColor;
            uniform float uAlpha;
            uniform float uFadeV;
            void main() {
                float a = uAlpha;
                if (uFadeV > 1.5) {
                    // Soft radial volumetric mist / lens halo disc
                    float d = length(vUv - vec2(0.5)) * 2.0;
                    float falloff = clamp(1.0 - d, 0.0001, 1.0);
                    a *= falloff * falloff;
                } else if (uFadeV > 0.5) {
                    // Vertical beam fade from base to sky
                    a *= pow(clamp(1.0 - vUv.y, 0.0001, 1.0), 1.65);
                }
                gl_FragColor = vec4(uColor, a);
            }
        """
    }
}

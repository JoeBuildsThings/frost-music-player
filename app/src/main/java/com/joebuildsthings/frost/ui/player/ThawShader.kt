package com.joebuildsthings.frost.ui.player

import android.graphics.BitmapShader
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.util.Log
import androidx.annotation.RequiresApi
import org.intellij.lang.annotations.Language

const val MAX_GLASS = 6

/**
 * Draws the frozen cover and the glass on it in one pass. Each piece of glass is a rounded
 * lens: near its rim it reads the picture from further in, a little differently for red, green
 * and blue, which is what makes it look like glass and not like a tinted circle.
 */
@Language("AGSL")
private const val THAW_AGSL = """
uniform shader art;
uniform shader soft;
uniform shader noise;
uniform float dp;
uniform float edge;
uniform float top;
uniform float bottom;
uniform float mirrorLine;
uniform float frostVeil;
uniform float textVeil;
uniform float3 milk;
uniform float4 box[$MAX_GLASS];
uniform float3 look[$MAX_GLASS];

float3 scene(float2 p) {
    float3 n = noise.eval(p).rgb;
    float inside = min(min(edge - p.x, bottom - p.y), p.y - top) + (n.r - 0.5) * 16.0 * dp;

    float3 clear = art.eval(p).rgb;
    clear = mix(clear, float3(0.03, 0.09, 0.13), 0.34 * clamp((p.y - mirrorLine) / max(bottom - mirrorLine, dp), 0.0, 1.0));

    float veil = mix(frostVeil, textVeil, smoothstep(6.0 * dp, 26.0 * dp, p.y - bottom));
    float3 frost = mix(soft.eval(p).rgb, milk, veil) + (n.g - 0.5) * 0.06;

    float3 c = mix(frost, clear, smoothstep(-0.7 * dp, 0.7 * dp, inside));
    float near = 1.0 - clamp(abs(inside) / (13.0 * dp), 0.0, 1.0);
    float crystal = smoothstep(0.0, 0.07, n.b + near * 0.62 - 1.02);
    float rim = 1.0 - smoothstep(0.5 * dp, 1.6 * dp, abs(inside));
    return mix(c, float3(0.97, 0.99, 1.0), max(crystal * 0.88, rim * 0.95));
}

float pill(float2 p, float2 half_, float r) {
    float2 q = abs(p) - half_ + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 p) {
    float shade = 0.0;
    float dist = 1e6;
    float4 lens = float4(0.0);
    float3 tint = float3(0.0);
    for (int i = 0; i < $MAX_GLASS; i++) {
        float4 b = box[i];
        if (b.z > 0.0) {
            float r = min(b.z, b.w);
            float d = pill(p - b.xy, b.zw, r);
            float s = max(0.0, pill(p - b.xy - float2(0.0, 5.0 * dp), b.zw, r)) / (9.0 * dp);
            shade = max(shade, 0.24 * exp(-s * s));
            if (d < dist) {
                dist = d;
                lens = b;
                tint = look[i];
            }
        }
    }
    float3 c = mix(scene(p), float3(0.04, 0.13, 0.19), shade);
    float cover = clamp(0.5 - dist, 0.0, 1.0);
    if (cover > 0.0) {
        float r = min(lens.z, lens.w);
        float2 q = p - lens.xy;
        float2 spine = float2(clamp(q.x, r - lens.z, lens.z - r), clamp(q.y, r - lens.w, lens.w - r));
        float2 away = q - spine;
        float2 n = away / max(length(away), 0.001);
        float t = clamp(-dist / (r * 0.5), 0.0, 1.0);
        float bend = r * 0.8 * (1.0 - sqrt(max(0.0, 1.0 - (1.0 - t) * (1.0 - t))));
        float3 g = scene(p - n * bend);
        if (t < 1.0) {
            g.r = scene(p - n * bend * 0.93).r;
            g.b = scene(p - n * bend * 1.07).b;
        }
        g = mix(g, mix(float3(0.043, 0.133, 0.188), float3(1.0), tint.y), tint.x);
        float light = dot(n, float2(-0.6, -0.8));
        float ring = (dist + 1.1 * dp) / (0.85 * dp);
        float shine = exp(-ring * ring) * (0.30 + 0.70 * pow(abs(light), 2.2));
        shine += pow(1.0 - t, 3.0) * 0.18 * max(0.0, light);
        g *= 1.0 - pow(1.0 - t, 2.0) * 0.14 * max(0.0, -light);
        g = mix(g, float3(1.0), min(1.0, shine));
        c = mix(c, g, cover);
    }
    return half4(half3(clamp(c, 0.0, 1.0)), 1.0);
}
"""

@RequiresApi(33)
class ThawShader private constructor(cover: CoverArt) {

    val shader = RuntimeShader(THAW_AGSL)

    private val art = tile(cover.sharp)
    private val soft = tile(cover.soft)
    private val noise = BitmapShader(FrostNoise.bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        .apply { filterMode = BitmapShader.FILTER_MODE_LINEAR }
    private val box = FloatArray(MAX_GLASS * 4)
    private val look = FloatArray(MAX_GLASS * 3)

    private fun tile(bitmap: android.graphics.Bitmap) =
        BitmapShader(bitmap, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR)
            .apply { filterMode = BitmapShader.FILTER_MODE_LINEAR }

    fun update(frame: ThawFrame, cover: CoverArt) {
        art.setLocalMatrix(frame.coverMatrix(cover.sharp))
        soft.setLocalMatrix(frame.coverMatrix(cover.soft))
        noise.setLocalMatrix(frame.noiseMatrix())
        // Child shaders are copied when set, so they go in again after their matrices change.
        shader.setInputShader("art", art)
        shader.setInputShader("soft", soft)
        shader.setInputShader("noise", noise)
        shader.setFloatUniform("dp", frame.dp)
        shader.setFloatUniform("edge", frame.edge)
        shader.setFloatUniform("top", frame.top)
        shader.setFloatUniform("bottom", frame.bottom)
        shader.setFloatUniform("mirrorLine", frame.top + frame.coverSide)
        shader.setFloatUniform("frostVeil", frame.frostVeil)
        shader.setFloatUniform("textVeil", ThawMath.TEXT_VEIL)
        shader.setFloatUniform("milk", frame.milk.red, frame.milk.green, frame.milk.blue)
        box.fill(0f)
        look.fill(0f)
        frame.glass.take(MAX_GLASS).forEachIndexed { i, g ->
            box[i * 4] = g.rect.center.x
            box[i * 4 + 1] = g.rect.center.y
            box[i * 4 + 2] = g.rect.width / 2f
            box[i * 4 + 3] = g.rect.height / 2f
            look[i * 3] = g.veil
            look[i * 3 + 1] = g.whiteness
        }
        shader.setFloatUniform("box", box)
        shader.setFloatUniform("look", look)
    }

    companion object {
        /** Null when the phone cannot compile the shader; the flat version is drawn instead. */
        fun create(cover: CoverArt): ThawShader? = try {
            ThawShader(cover)
        } catch (e: IllegalArgumentException) {
            Log.w("Frost", "Glass shader refused, drawing flat glass", e)
            null
        }
    }
}

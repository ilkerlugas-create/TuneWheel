#version 150

// The iPod's smoked-glass panel in one pass: the blurred picture (Sampler0) seen through smoke (the vertex
// colour, Smoke = how much of it), worked out at full precision and then dithered: a dark, nearly even surface
// otherwise falls into a few 8-bit brightness steps, whose edges show as contour lines and square patches.
// The dither is a faint fixed pattern (interleaved gradient noise, triangular, +-1.5/255), too fine to see.
// The panel's edge is exact and smooth, worked out per pixel like rendertype_ipod_shape's.

uniform sampler2D Sampler0;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform float Smoke;

in float vertexDistance;
in vec4 vertexColor;
in vec4 lightColor;
in vec2 texCoord0;
in vec4 shape;
in vec4 params;
in vec4 clipDist;

out vec4 fragColor;

// vanilla's linear_fog (include/fog.glsl), here so the shader needs no import
vec4 ipod_linear_fog(vec4 inColor, float distance, float fogStart, float fogEnd, vec4 fogColor) {
    if (distance <= fogStart) {
        return inColor;
    }
    float fogValue = distance < fogEnd ? smoothstep(fogStart, fogEnd, distance) : 1.0;
    return vec4(mix(inColor.rgb, fogColor.rgb, fogValue * fogColor.a), inColor.a);
}

float ipod_noise(vec2 p) {
    return fract(52.9829189 * fract(dot(p, vec2(0.06711056, 0.00583715))));
}

// (the same as in rendertype_ipod_shape.fsh)
float ipod_inside(float d, float w) {
    return clamp(0.5 - d / max(w, 1e-6), 0.0, 1.0);
}

float ipod_coverage(vec4 shape, vec4 params, vec4 clipDist) {
    vec4 sx = dFdx(shape), sy = dFdy(shape);
    vec4 cx = dFdx(clipDist), cy = dFdy(clipDist);
    vec4 cw = sqrt(cx * cx + cy * cy);
    float clip = ipod_inside(-clipDist.x, cw.x) * ipod_inside(-clipDist.y, cw.y)
            * ipod_inside(-clipDist.z, cw.z) * ipod_inside(-clipDist.w, cw.w);
    float kind = params.z;
    if (kind > 1.5 && kind < 2.5) {
        return clip;
    }
    if (kind > 0.5 && kind < 1.5) {
        vec4 sw = sqrt(sx * sx + sy * sy);
        return clip * ipod_inside(-shape.x, sw.x) * ipod_inside(-shape.y, sw.y)
                * ipod_inside(-shape.z, sw.z) * ipod_inside(-shape.w, sw.w);
    }
    vec2 p = shape.xy, b = shape.zw;
    float r = min(params.x, min(b.x, b.y));
    vec2 q = abs(p) - b + r;
    vec2 qo = max(q, 0.0);
    float lo = length(qo);
    float d = min(max(q.x, q.y), 0.0) + lo - r;
    vec2 g = lo > 0.0 ? qo / lo : (q.x > q.y ? vec2(1.0, 0.0) : vec2(0.0, 1.0));
    g *= vec2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
    float w = length(g.x * vec2(sx.x, sy.x) + g.y * vec2(sx.y, sy.y));
    float a = ipod_inside(d, w);
    if (params.y > 0.0) {
        a -= ipod_inside(d + params.y, w);
    }
    if (kind > 2.5) {
        a = 1.0 - a;
    }
    return clip * a;
}

void main() {
    vec2 size = vec2(textureSize(Sampler0, 0));
    vec3 behind = texture(Sampler0, clamp(texCoord0, 0.5 / size, 1.0 - 0.5 / size)).rgb;
    vec4 color = vec4(mix(behind, vertexColor.rgb, Smoke) * lightColor.rgb, vertexColor.a) * ColorModulator;
    color.a *= ipod_coverage(shape, params, clipDist);
    if (color.a < 0.002) {
        discard;
    }
    color = ipod_linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
    float n = ipod_noise(gl_FragCoord.xy) + ipod_noise(gl_FragCoord.xy + vec2(5.588238, 5.588238)) - 1.0;
    fragColor = vec4(color.rgb + n * (1.5 / 255.0), color.a);
}

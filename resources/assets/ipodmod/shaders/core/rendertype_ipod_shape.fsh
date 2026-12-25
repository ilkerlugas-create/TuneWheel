#version 150

// The iPod's display shapes with exact, smooth edges. Triangles only ever cover a pixel or miss it, so a curve
// built from them is a polygon with stair-stepped sides, and a hairline breaks into dashes. Here every pixel
// works out how much of it lies inside the shape itself (a rounded box, a rim, a polygon), from the shape's
// signed distance and how fast that changes from pixel to pixel: curves are true circles, edges and thin
// lines are evenly soft at any size and angle. The rectangle a shape is cut to gets the same soft edge.

uniform sampler2D Sampler0;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;

in float vertexDistance;
in vec4 vertexColor;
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

// How much of the pixel lies inside an edge, d the signed distance to it (negative inside), w how much d
// changes from one pixel to the next.
float ipod_inside(float d, float w) {
    return clamp(0.5 - d / max(w, 1e-6), 0.0, 1.0);
}

// How much of the pixel the shape covers (kinds: 0 rounded box, 1 polygon, 2 plain, 3 outside a rounded box;
// params.w is the depth factor of a picture in perspective, see main).
float ipod_coverage(vec4 shape, vec4 params, vec4 clipDist) {
    // the changes from pixel to pixel, taken before any branch (they need the whole 2x2 block of pixels)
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
        // a convex polygon: shape holds the distances to its edges (positive inside)
        vec4 sw = sqrt(sx * sx + sy * sy);
        return clip * ipod_inside(-shape.x, sw.x) * ipod_inside(-shape.y, sw.y)
                * ipod_inside(-shape.z, sw.z) * ipod_inside(-shape.w, sw.w);
    }
    // a rounded box: shape = (the position from its centre, its half size), params = (corner radius, rim width)
    vec2 p = shape.xy, b = shape.zw;
    float r = min(params.x, min(b.x, b.y));
    vec2 q = abs(p) - b + r;
    vec2 qo = max(q, 0.0);
    float lo = length(qo);
    float d = min(max(q.x, q.y), 0.0) + lo - r;
    // which way the distance grows, and from that how much it changes per pixel
    vec2 g = lo > 0.0 ? qo / lo : (q.x > q.y ? vec2(1.0, 0.0) : vec2(0.0, 1.0));
    g *= vec2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
    float w = length(g.x * vec2(sx.x, sy.x) + g.y * vec2(sx.y, sy.y));
    float a = ipod_inside(d, w);
    if (params.y > 0.0) {
        a -= ipod_inside(d + params.y, w); // a rim: the box less the box inset by the rim's width
    }
    if (kind > 2.5) {
        a = 1.0 - a;
    }
    return clip * a;
}

void main() {
    // a picture in perspective (Cover Flow) has its texture coordinates multiplied by its depth factor, given in
    // params.w: divided back here per pixel, the picture is foreshortened exactly (0 = a flat picture)
    float q = params.w > 0.0 ? params.w : 1.0;
    // (never past the outermost texels, where a repeating texture would bring in the opposite edge)
    vec2 size = vec2(textureSize(Sampler0, 0));
    vec2 uv = clamp(texCoord0 / q, 0.5 / size, 1.0 - 0.5 / size);
    vec4 color = texture(Sampler0, uv) * vertexColor * ColorModulator;
    color.a *= ipod_coverage(shape, params, clipDist);
    if (color.a < 0.002) {
        discard;
    }
    fragColor = ipod_linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
}

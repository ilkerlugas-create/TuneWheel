#version 150

// The iPod's smoked-glass panel: like vanilla's text shader, but the light is kept apart from the colour
// (the colour is the smoke, mixed with the picture in the fragment shader), and with the panel's exact shape
// handed on like rendertype_ipod_shape's.

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;
in vec4 Shape;
in vec4 Params;
in vec4 Clip;

uniform sampler2D Sampler2;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform mat3 IViewRotMat;
uniform int FogShape;

out float vertexDistance;
out vec4 vertexColor;
out vec4 lightColor;
out vec2 texCoord0;
out vec4 shape;
out vec4 params;
out vec4 clipDist;

// vanilla's fog_distance (include/fog.glsl), here so the shader needs no import
float ipod_fog_distance(mat4 modelViewMat, vec3 pos, int shape) {
    if (shape == 0) {
        return length((modelViewMat * vec4(pos, 1.0)).xyz);
    }
    float distXZ = length((modelViewMat * vec4(pos.x, 0.0, pos.z, 1.0)).xyz);
    float distY = length((modelViewMat * vec4(0.0, pos.y, 0.0, 1.0)).xyz);
    return max(distXZ, distY);
}

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    vertexDistance = ipod_fog_distance(ModelViewMat, IViewRotMat * Position, FogShape);
    vertexColor = Color;
    lightColor = texelFetch(Sampler2, UV2 / 16, 0);
    texCoord0 = UV0;
    shape = Shape;
    params = Params;
    clipDist = Clip;
}

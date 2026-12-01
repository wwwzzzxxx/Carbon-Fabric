#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec2 Corner;
layout(location = 1) in vec4 OriginAlpha;
layout(location = 2) in vec3 EdgeX;
layout(location = 3) in vec3 EdgeZ;
layout(location = 4) in vec4 UvBounds;

layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
layout(location = 2) out vec4 vertexColor;
layout(location = 3) out vec2 texCoord0;

void main() {
    vec3 position = OriginAlpha.xyz + Corner.x * EdgeX + Corner.y * EdgeZ;
    gl_Position = ProjMat * ModelViewMat * vec4(position, 1.0);
    sphericalVertexDistance = fog_spherical_distance(position);
    cylindricalVertexDistance = fog_cylindrical_distance(position);
    vertexColor = vec4(1.0, 1.0, 1.0, OriginAlpha.w);
    texCoord0 = mix(UvBounds.xy, UvBounds.zw, Corner);
}

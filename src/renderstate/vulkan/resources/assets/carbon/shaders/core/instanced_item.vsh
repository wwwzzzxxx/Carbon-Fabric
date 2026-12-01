#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:light.glsl>
#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:sample_lightmap.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec3 Normal;
layout(location = 3) in vec2 Material;
layout(location = 4) in vec4 Pose0;
layout(location = 5) in vec4 Pose1;
layout(location = 6) in vec4 Pose2;
layout(location = 7) in vec3 Normal0;
layout(location = 8) in vec3 Normal1;
layout(location = 9) in vec3 Normal2;
layout(location = 10) in vec4 Tint;
layout(location = 11) in uvec4 LightOverlay;

uniform sampler2D Sampler1;
uniform sampler2D Sampler2;

layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
layout(location = 2) out vec4 vertexColor;
layout(location = 3) out vec4 lightMapColor;
layout(location = 4) out vec4 overlayColor;
layout(location = 5) out vec2 texCoord0;

void main() {
    vec4 local = vec4(Position, 1.0);
    vec3 position = vec3(dot(Pose0, local), dot(Pose1, local), dot(Pose2, local));
    vec3 normal = normalize(vec3(dot(Normal0, Normal), dot(Normal1, Normal), dot(Normal2, Normal)));
    normal = trunc(clamp(normal, -1.0, 1.0) * 127.0) / 127.0;
    gl_Position = ProjMat * ModelViewMat * vec4(position, 1.0);
    sphericalVertexDistance = fog_spherical_distance(position);
    cylindricalVertexDistance = fog_cylindrical_distance(position);
    vertexColor = minecraft_mix_light(Light0_Direction, Light1_Direction, normal, mix(vec4(1.0), Tint, Material.x));
    lightMapColor = sample_lightmap(Sampler2, max(ivec2(LightOverlay.xy), ivec2(Material.y)));
    overlayColor = texelFetch(Sampler1, ivec2(LightOverlay.zw), 0);
    texCoord0 = UV0;
}

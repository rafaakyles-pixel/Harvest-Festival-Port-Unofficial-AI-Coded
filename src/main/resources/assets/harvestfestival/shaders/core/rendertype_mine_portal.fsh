#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:matrix.glsl>
#moj_import <minecraft:globals.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

in vec4 texProj0;
in float sphericalVertexDistance;
in float cylindricalVertexDistance;

#if MINE_PORTAL_MODE == 0
// Overworld entrance: ultra-dark charcoal/abyssal fissure
const vec3 BASE_TINT = vec3(0.005, 0.006, 0.008);
const vec3[] COLORS = vec3[](
    vec3(0.005, 0.009, 0.012),
    vec3(0.004, 0.008, 0.010),
    vec3(0.006, 0.010, 0.012),
    vec3(0.009, 0.012, 0.015),
    vec3(0.012, 0.014, 0.016),
    vec3(0.012, 0.013, 0.019),
    vec3(0.016, 0.018, 0.025),
    vec3(0.018, 0.022, 0.020),
    vec3(0.020, 0.022, 0.030),
    vec3(0.018, 0.019, 0.028),
    vec3(0.024, 0.025, 0.028),
    vec3(0.016, 0.032, 0.034),
    vec3(0.028, 0.026, 0.035),
    vec3(0.012, 0.040, 0.044),
    vec3(0.032, 0.048, 0.042),
    vec3(0.020, 0.042, 0.072)
);
#elif MINE_PORTAL_MODE == 1
// Internal floor-block portal: deeper slate/abyssal cave tones
const vec3 BASE_TINT = vec3(0.012, 0.028, 0.036);
const vec3[] COLORS = vec3[](
    vec3(0.012, 0.048, 0.056),
    vec3(0.008, 0.046, 0.044),
    vec3(0.014, 0.050, 0.052),
    vec3(0.024, 0.054, 0.060),
    vec3(0.032, 0.058, 0.050),
    vec3(0.032, 0.044, 0.062),
    vec3(0.042, 0.056, 0.084),
    vec3(0.048, 0.076, 0.046),
    vec3(0.052, 0.066, 0.098),
    vec3(0.048, 0.054, 0.092),
    vec3(0.066, 0.068, 0.074),
    vec3(0.036, 0.120, 0.118),
    vec3(0.096, 0.072, 0.106),
    vec3(0.026, 0.154, 0.160),
    vec3(0.098, 0.188, 0.148),
    vec3(0.042, 0.156, 0.320)
);
#else
// Floor 1 exit portal: bright white End-portal parallax evoking daylight
const vec3 BASE_TINT = vec3(0.76, 0.80, 0.86);
const vec3[] COLORS = vec3[](
    vec3(0.080, 0.084, 0.092),
    vec3(0.072, 0.076, 0.084),
    vec3(0.090, 0.094, 0.100),
    vec3(0.098, 0.102, 0.108),
    vec3(0.110, 0.110, 0.104),
    vec3(0.105, 0.108, 0.116),
    vec3(0.125, 0.128, 0.136),
    vec3(0.138, 0.140, 0.132),
    vec3(0.145, 0.148, 0.156),
    vec3(0.132, 0.134, 0.145),
    vec3(0.155, 0.155, 0.158),
    vec3(0.175, 0.180, 0.186),
    vec3(0.195, 0.192, 0.200),
    vec3(0.220, 0.225, 0.232),
    vec3(0.245, 0.245, 0.238),
    vec3(0.270, 0.275, 0.290)
);
#endif

const mat4 SCALE_TRANSLATE = mat4(
    0.5, 0.0, 0.0, 0.25,
    0.0, 0.5, 0.0, 0.25,
    0.0, 0.0, 1.0, 0.0,
    0.0, 0.0, 0.0, 1.0
);

mat4 end_portal_layer(float layer) {
    mat4 translate = mat4(
        1.0, 0.0, 0.0, 17.0 / layer,
        0.0, 1.0, 0.0, (2.0 + layer / 1.5) * (GameTime * 1.5),
        0.0, 0.0, 1.0, 0.0,
        0.0, 0.0, 0.0, 1.0
    );

    mat2 rotate = mat2_rotate_z(radians((layer * layer * 4321.0 + layer * 9.0) * 2.0));

    mat2 scale = mat2((4.5 - layer / 4.0) * 2.0);

    return mat4(scale * rotate) * translate * SCALE_TRANSLATE;
}

out vec4 fragColor;

void main() {
#if MINE_PORTAL_MODE == 2
    vec3 skySample = textureProj(Sampler0, texProj0).rgb;
    vec3 color = mix(BASE_TINT, vec3(0.95, 0.96, 0.99), dot(skySample, vec3(0.3333)));
    for (int i = 0; i < PORTAL_LAYERS; i++) {
        vec3 layerSample = textureProj(Sampler1, texProj0 * end_portal_layer(float(i + 1))).rgb;
        float lum = dot(layerSample, vec3(0.299, 0.587, 0.114));
        color += vec3(lum) * COLORS[i] * 0.65;
    }
    color = clamp(color, 0.0, 1.0);
#else
    vec3 color = textureProj(Sampler0, texProj0).rgb * BASE_TINT;
    for (int i = 0; i < PORTAL_LAYERS; i++) {
        color += textureProj(Sampler1, texProj0 * end_portal_layer(float(i + 1))).rgb * COLORS[i];
    }
#endif
    fragColor = apply_fog(vec4(color, 1.0), sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}

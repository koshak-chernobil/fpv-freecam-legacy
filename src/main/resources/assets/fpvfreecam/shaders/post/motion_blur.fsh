#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec2 center = vec2(0.5, 0.5);
    vec2 dir = texCoord - center;
    float dist = length(dir);

    // Центр экрана остаётся кристально чётким, размытие нарастает к краям объектива FPV-камеры
    float edgeFactor = smoothstep(0.18, 0.72, dist);
    if (edgeFactor < 0.01) {
        fragColor = texture(InSampler, texCoord);
        return;
    }

    vec2 blurStep = dir * (0.014 * edgeFactor);
    vec3 acc = texture(InSampler, texCoord).rgb;

    for (int i = 1; i <= 7; i++) {
        vec2 offset = blurStep * (float(i) / 7.0);
        acc += texture(InSampler, clamp(texCoord - offset, 0.001, 0.999)).rgb;
    }

    fragColor = vec4(acc / 8.0, 1.0);
}

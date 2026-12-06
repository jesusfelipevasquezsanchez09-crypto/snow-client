#version 150

uniform sampler2D DiffuseSampler;
uniform sampler2D PrevSampler;
uniform float BlurAmount;

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec4 cur = texture(DiffuseSampler, texCoord);
    vec4 prev = texture(PrevSampler, texCoord);
    float a = prev.a < 0.5 ? 0.0 : BlurAmount;
    fragColor = vec4(mix(cur.rgb, prev.rgb, a), 1.0);
}

#version 150

uniform sampler2D DiffuseSampler;
uniform vec2 InSize;
uniform float Strength;
uniform float Radius;
uniform float Aberration;

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 c = vec2(0.5, 0.5);
    vec2 d = texCoord - c;
    float dist = length(d);
    // expanding ripple ring (shockwave)
    float ring = exp(-pow((dist - Radius) * 14.0, 2.0)) * Strength;
    vec2 off = normalize(d + vec2(0.00001)) * ring * 0.035;
    vec2 uv = texCoord - off;
    // slight chromatic aberration towards the edges
    float ab = Aberration * dist * 0.02;
    float r = texture(DiffuseSampler, uv + normalize(d + vec2(0.00001)) * ab).r;
    float g = texture(DiffuseSampler, uv).g;
    float b = texture(DiffuseSampler, uv - normalize(d + vec2(0.00001)) * ab).b;
    fragColor = vec4(r, g, b, 1.0);
}

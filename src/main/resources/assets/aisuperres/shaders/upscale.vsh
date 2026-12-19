// AI Super Resolution - fullscreen quad vertex shader (GLSL 1.20)
// Vertices are supplied directly in clip space, matrices are ignored.
varying vec2 vUV;

void main() {
    gl_Position = gl_Vertex;
    vUV = gl_MultiTexCoord0.xy;
}

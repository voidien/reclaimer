#version 150

// The AR display's kept layers drawn with instancing (client/render/ar/ArInstances, the ar-instancing PR).
// Per vertex: every unit mesh's vertex at this index, its place and its triangle's shade (below 0: padding past that mesh's end).
in vec4 BoxVertex;
in vec4 SphereVertex;
in vec4 CylinderVertex;
in vec4 ConeVertex;
// Per instance: the unit mesh's rows to the layer, the tint, and which unit mesh.
in vec4 Row0;
in vec4 Row1;
in vec4 Row2;
in vec4 Tint;
in float Kind;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec4 vertexColor;

void main() {
    int kind = int(Kind + 0.5);
    vec4 unit = kind == 0 ? BoxVertex : kind == 1 ? SphereVertex : kind == 2 ? CylinderVertex : ConeVertex;
    if (unit.w < 0.0) {
        // Past this mesh's end: outside the view, so the whole padding triangle is clipped away.
        gl_Position = vec4(0.0, 0.0, 2.0, 1.0);
        vertexColor = vec4(0.0);
        return;
    }
    vec4 place = vec4(unit.xyz, 1.0);
    gl_Position = ProjMat * ModelViewMat * vec4(dot(Row0, place), dot(Row1, place), dot(Row2, place), 1.0);
    // The kept mesh's colour bytes: each channel times the shade times 255, cut.
    vertexColor = vec4(floor(Tint.rgb * unit.w * 255.0) / 255.0, Tint.a);
}

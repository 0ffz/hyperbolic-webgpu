

/* Computes normalized UV [0,1]x[0,1] from a vertex id, assuming two triangles forming a quad, i.e. 6 vertex inputs. */
float2 getQuadVertexUV(uint vertexId) {
    // Triangle 1: (0, 1, 2) -> Bottom-Left, Bottom-Right, Top-Left
    // Triangle 2: (3, 2, 1) -> Top-Right,   Top-Left,     Bottom-Right
    float x = float((0b101010 >> vertexId) & 1);
    float y = float((0b011100 >> vertexId) & 1);
    return float2(x, y);
}

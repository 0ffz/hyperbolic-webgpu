struct VertexOutput
{
    float4 position : SV_Position;
    float3 color    : COLOR;
};

[shader("vertex")]
VertexOutput vertexMain(uint vertexID : SV_VertexID)
{
    VertexOutput output;

    // Hardcode positions for the 3 points of the triangle
    float2 positions[3] = {
        float2( 0.0,  0.5), // Top
        float2( 0.5, -0.5), // Bottom right
        float2(-0.5, -0.5)  // Bottom left
    };

    // Hardcode RGB colors for each vertex
    float3 colors[3] = {
        float3(1.0, 0.0, 0.0), // Red
        float3(0.0, 1.0, 0.0), // Green
        float3(0.0, 0.0, 1.0)  // Blue
    };

    // Construct the final clip-space position
    output.position = float4(positions[vertexID], 0.0, 1.0);
    output.color = colors[vertexID];

    return output;
}

[shader("fragment")]
float4 fragmentMain(VertexOutput input) : SV_Target
{
    // Output the interpolated color with full alpha
    return float4(input.color, 1.0);
}
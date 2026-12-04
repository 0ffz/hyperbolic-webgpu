#import "/lib/template.typ": *

= Profile shader performance

== With Radeon GPU Profiler

For users with an AMD GPU on Linux:

- Install #link("https://gpuopen.com/rgp/#downloads")[Radeon GPU Profiler]
- Collect profile data by running the app with the following environment variables:
  ```shell
  HYPERBOLIC_CONTINUOUS=1 MESA_VK_TRACE=rgp MESA_VK_TRACE_TRIGGER=/tmp/rgp_trigger ./gradlew :application:runJvm
  ```
- Set up the scene as needed then collect the current frame's data with the following in another shell:
  ```shell
  touch /tmp/rgp_trigger
  ```
  - Note: Make sure your application is fullscreen to get a more accurate representation of render times
- Back in the main tab, you should get a message like `RGP capture saved to '/tmp/java_2026.12.03_13.50.47_frame3190.rgp'`
- Open this file in Radeon GPU Profiler, the _Events > Wavefront occupancy_ tab gives you a visual overview of which commands take up the most time, clicking on the longest one shows it's the hyperbolic geometry draw command, a right click lets us navigate to instruction timings.
- Normalizing by wavefronts in the top left can give a better view of which commands take up the most time, you can also _Ctrl + A, Ctrl + C_ to copy the entries as a table to clipboard.
  - As far as I'm aware there isn't a good way to tie these exactly to lines in a slang shader since it gets compiled to WGSL, then something like SPIR-V on desktop, though the opcode can provide good insight. LLMs are also fairly good at tracking these to individual lines from the copied output.

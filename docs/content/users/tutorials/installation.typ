#import "/lib/template.typ": *

= Installation <howto:install>

== In browser

This app can run on any browser that #link("https://caniuse.com/webgpu")[supports WebGPU].
Currently this is best supported on Chromium-based browsers, with Firefox and Safari recently adding support.

- Install a Chromium based browser _(ex. Google Chrome, Edge, Brave, etc...)_
- On Linux, you may need to enable the #link("chrome://flags/#force-enable-webgpu-interop")[Force enable WebGPU interop] flag
- Open the #link("https://hyp.dvyy.me/app")[online demo]

We hope to provide a dedicated desktop release soon.
// == On Desktop
//
// - Download the #link("https://github.com/0ffz/hyperbolic-webgpu/releases/latest")[latest release]
// - Install Java 25 or above (ex. from #link("https://adoptium.net/")[here])
// - Run in a terminal with the following command:
//   - Windows/Linux: `java -jar path/to/app.jar`
//   - MacOS: `java -jar path/to/app.jar -XstartOnFirstThread`
//

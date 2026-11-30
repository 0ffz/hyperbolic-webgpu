#import "lib/template.typ": *

// Shown at the top of the website's title page (site.typ), above the home page (index.typ).
// What the project is, who each part is for, and where to start.
This application allows creating geometric constructions on the hyperbolic plane.
We split our documentation into three sections: *Usage* information for navigating the app itself,
a *Guide* for learning about hyperbolic geometry and things to try,
and finally *Notes* about how we designed the application and how we render things on the GPU.
The app is written in Kotlin with WebGPU shaders in shader-slang.
It runs on most modern browsers, with a desktop app available for download.

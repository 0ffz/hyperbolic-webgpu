#import "../../../lib/template.typ": *
#import "../../../figures/diagrams.typ"

= Antialiasing

== Further reading

- #link("https://blog.pkh.me/p/44-perfecting-anti-aliasing-on-signed-distance-functions.html")[Perfecting anti-aliasing on signed distance functions] explains the main goal with antialiasing, stepping functions, and why taking a derivative of the distance function gives a good approximation of pixel size.
- #link("https://www.redblobgames.com/articles/sdf-fonts/")[Guide to SDF+MSDF Fonts] for more info on SDFs in font rendering and tricks used there. We use this method for the UI too.

# Hyperbolic rendering

A hyperbolic construction application supporting Poincare disk, upper-half plane, and hyperboloid models built on
WebGPU.
Read our documentation and launch the app in-browser at [hyp.dvyy.me](https://hyp.dvyy.me).

NOTE: This project is currently very WIP.

## Prior-work and thanks

- [NonEuclid](https://www.chilcoatstudios.com/NonEuclid/NonEuclid.html), another hyperbolic construction project which inspired some design for this application
- [GeoGebra](https://www.geogebra.org/calculator) and [Desmos](https://www.desmos.com/) for their work on geometric construction tools
- [Kool](https://github.com/kool-engine/kool), a Kotlin Multiplatform graphics engine which I've previously used and whose implementation I've referenced here when building the graphics engine for this project
- [wgpu4k](https://github.com/wgpu4k/wgpu4k), the Kotlin Multiplatform WebGPU bindings that made the above possible
- The UI framework used for this project was custom-built based on ideas from [ImGUI](https://github.com/ocornut/imgui/) for its immediate-mode tricks, [Clay](https://github.com/nicbarker/clay) for some multi-pass layout logic, and [Compose](https://developer.android.com/compose) which inspired the constraints and parents-place-children rules come from.
- [Crafting interpreters](https://craftinginterpreters.com/), for its fantastic introduction to interpreters. Our algebra system is basically just `jlox` in disguise ;)
- Lastly all the papers, blog posts, and websites cited in the guides

# License

Copyright (C) 2026 Danielle Voznyy

This program is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or (at your option) any later version.

This program is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
GNU General Public License for more details.

You should have received a copy of the GNU General Public License
along with this program. If not, see <https://www.gnu.org/licenses/>.
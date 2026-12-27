package io.github.karlagathon.signumpdf.scan

/**
 * 27.12.2026: Leo scans on a crocheted table cloth. 1.4.8 found his papers, everything after 1.5.9 sometimes took the cloth with them. With [ON]
 * a paper is found and cut out the way 1.4.8 did it: LEAN decides whenever it sees a paper, a picture is taken only while the outline rests, and
 * the crop is not moved again after the photo (no mended corner, no added stripe, no turning to the lines). Cards and passports are not touched.
 */
object Outline148 { const val ON = true }

package com.orbitcast.app.ui.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * OrbitCast's own line icons: SVG path data on a 24 x 24 grid with a rounded 1.8 stroke.
 * design/screenshots/render.py reads these same strings, so keep one `line(...)` per icon.
 */
object OrbitIcons {
    val Home = line("Home", "M3.5 10.8 12 3.8l8.5 7 M5.5 9.6V18a2 2 0 0 0 2 2h9a2 2 0 0 0 2-2V9.6 M10 20v-4.5a2 2 0 0 1 4 0V20")

    /** Host: a beacon broadcasting in both directions. */
    val Host = line("Host", "M12 9.2a2.8 2.8 0 1 0 0 5.6 2.8 2.8 0 1 0 0-5.6z M7.8 7.8a6 6 0 0 0 0 8.4 M16.2 7.8a6 6 0 0 1 0 8.4 M5 5a10 10 0 0 0 0 14 M19 5a10 10 0 0 1 0 14")

    /** Client: a satellite picking up the Host's signal. */
    val Client = line("Client", "M8.6 11.4l2.8-2.8 4 4-2.8 2.8z M10 10 7.6 7.6 M14 14l2.4 2.4 M3.2 6.2l3-3 3.2 3.2-3 3z M14.6 17.6l3-3 3.2 3.2-3 3z M4 15a5 5 0 0 0 5 5 M4 19h.01")

    val Download = line("Download", "M12 3.5v11 M7.5 10.5 12 15l4.5-4.5 M4.5 16.5V18a2.5 2.5 0 0 0 2.5 2.5h10a2.5 2.5 0 0 0 2.5-2.5v-1.5")
    val Info = line("Info", "M12 3a9 9 0 1 0 0 18 9 9 0 1 0 0-18z M12 11v5 M12 7.8h.01")
    val Refresh = line("Refresh", "M19.5 12a7.5 7.5 0 1 1-2.2-5.3 M19.5 3.5v4h-4")
    val Disconnect = line("Disconnect", "M10 4H6.5A2.5 2.5 0 0 0 4 6.5v11A2.5 2.5 0 0 0 6.5 20H10 M15 8l4 4-4 4 M19 12H9.5")
    val FolderPlus = line("FolderPlus", "M3.5 7a2 2 0 0 1 2-2H9l2 2.5h7.500a2 2 0 0 1 2 2V17a2 2 0 0 1-2 2h-13a2 2 0 0 1-2-2z M12 10.500v5 M9.500 13h5")
    val FilePlus = line("FilePlus", "M13.500 3.500h-6a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2h9a2 2 0 0 0 2-2v-10z M13.500 3.500v5h5 M12 11.500v5 M9.500 14h5")
    val Qr = line("Qr", "M4 4h6v6H4z M14 4h6v6h-6z M4 14h6v6H4z M14 14h2.500v2.500H14z M20 14v.01 M17.500 17.500H20V20 M14 20h.01")
    val Wifi = line("Wifi", "M3 9.500a13 13 0 0 1 18 0 M6 13a8.500 8.500 0 0 1 12 0 M9 16.500a4.200 4.200 0 0 1 6 0 M12 20h.01")
    val Video = line("Video", "M5.500 5h13a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2h-13a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z M10 9l5 3-5 3z")
    val Music = line("Music", "M9 17.500V6l10-2v11.500 M6.500 15a2.500 2.500 0 1 0 0 5 2.500 2.500 0 1 0 0-5z M16.500 13a2.500 2.500 0 1 0 0 5 2.500 2.500 0 1 0 0-5z")
    val Photo = line("Photo", "M5.500 4h13a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-13a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z M9 8a1.500 1.500 0 1 0 0 3 1.500 1.500 0 1 0 0-3z M20.500 15.500 15.500 11 6 20")
    val Document = line("Document", "M13.500 3.500h-6a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2h9a2 2 0 0 0 2-2v-10z M13.500 3.500v5h5 M9 13h6 M9 16.500h4")
    val File = line("File", "M13.500 3.500h-6a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2h9a2 2 0 0 0 2-2v-10z M13.500 3.500v5h5")
    val Close = line("Close", "M6 6l12 12 M18 6 6 18")
    val Pause = line("Pause", "M9 5.500v13 M15 5.500v13")
    val Play = line("Play", "M8 5.500l11 6.500-11 6.500z")
    val Back = line("Back", "M19 12H5.500 M11 6l-6 6 6 6")
    val Sun = line("Sun", "M12 8a4 4 0 1 0 0 8 4 4 0 1 0 0-8z M12 2.500v2 M12 19.500v2 M2.500 12h2 M19.500 12h2 M5.300 5.300l1.400 1.400 M17.300 17.300l1.400 1.400 M5.300 18.700l1.400-1.400 M17.300 6.700l1.400-1.400")
    val Moon = line("Moon", "M20 14.500A8.500 8.500 0 0 1 9.500 4a8.500 8.500 0 1 0 10.500 10.500z")

    val Tune = line("Tune", "M4 7h9 M17 7h3 M15 5v4 M4 17h3 M11 17h9 M9 15v4")
    val Ratio = line("Ratio", "M5 5h14a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z M7 11V9h3 M17 13v2h-3")
    val Speaker = line("Speaker", "M4 9.5h3.500L12 5.500v13l-4.500-4H4z M15.500 9a4 4 0 0 1 0 6 M18 6.500a8 8 0 0 1 0 11")
    val Gauge = line("Gauge", "M4 18a9 9 0 1 1 16 0 M12 14l4-4")
    val Lock = line("Lock", "M7 11h10a2 2 0 0 1 2 2v5a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-5a2 2 0 0 1 2-2z M8 11V8a4 4 0 0 1 8 0v3")
    val Rotate = line("Rotate", "M8 4h8a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1H8a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z M3 9v6 M21 9v6")

    private fun line(name: String, data: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = addPathNodes(data),
                stroke = SolidColor(Color.Black), // replaced by the Icon tint
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            .build()
}

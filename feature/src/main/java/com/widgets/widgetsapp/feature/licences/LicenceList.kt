package com.widgets.widgetsapp.feature.licences

/** One notice on the Licences screen. [files] lists shipped asset files it covers, if any. */
data class LicenceEntry(
    val name: String,
    val author: String,
    val licence: String,
    val files: List<String> = emptyList()
)

/**
 * Notices shown on the Licences screen, built by hand from docs/licences/LICENCE_LEDGER.md (rows
 * with "In release: Yes") and the AGENTS.md tools table. `LicenceListTest` fails when a shipped
 * tile or font has no entry. Update both files together.
 */
object LicenceList {
    val ASSETS = listOf(
        LicenceEntry(
            "Rough Linen texture (Poly Haven)",
            "colormass (photography), Rico Cilliers (processing)",
            "CC0 1.0",
            listOf("linen.webp", "linen-bright.webp")
        ),
        LicenceEntry(
            "Denim Fabric 03 texture (Poly Haven)",
            "colormass (photography), Rico Cilliers (processing)",
            "CC0 1.0",
            listOf("denim-raw.webp")
        ),
        LicenceEntry(
            "Denim Fabric 04 texture (Poly Haven)",
            "colormass (photography), Rico Cilliers (processing)",
            "CC0 1.0",
            listOf("denim-wash.webp")
        ),
        LicenceEntry(
            "Fold and warp maps",
            "Fabric Widgets (generated)",
            "Own work",
            listOf("fold.webp", "warp.webp")
        )
    )

    /** Bundled fonts (core-design `res/font`, D11); OFL texts in `core-design/licences`. */
    val FONTS = listOf(
        LicenceEntry(
            "DM Sans",
            "Colophon Foundry (The DM Sans Project Authors)",
            "SIL Open Font License 1.1",
            listOf("dm_sans.ttf")
        ),
        LicenceEntry(
            "Fraunces",
            "Undercase Type, Phaedra Charles, Flavia Zimbardi (The Fraunces Project Authors)",
            "SIL Open Font License 1.1",
            listOf("fraunces.ttf")
        )
    )

    val LIBRARIES = listOf(
        LicenceEntry(
            "AndroidX (Compose, Glance, Navigation, Lifecycle, Room, WorkManager, DataStore)",
            "The Android Open Source Project",
            "Apache License 2.0"
        ),
        LicenceEntry("Dagger Hilt", "Google LLC", "Apache License 2.0"),
        LicenceEntry(
            "Kotlin, kotlinx.coroutines, kotlinx.serialization",
            "JetBrains s.r.o. and contributors",
            "Apache License 2.0"
        ),
        LicenceEntry("Timber", "Jake Wharton", "Apache License 2.0")
    )

    /** Data the app shows from others; MET Norway asks for credit (#154, WEATHER_SOURCE.md). */
    val DATA = listOf(
        LicenceEntry(
            "Weather data from MET Norway (Locationforecast)",
            "The Norwegian Meteorological Institute",
            "CC BY 4.0 and NLOD 2.0"
        ),
        LicenceEntry("City names and places from GeoNames (geonames.org)", "GeoNames", "CC BY 4.0")
    )
}

package kz.cartuning.launcher

internal object DashboardProfiles {
    const val CITY = "city"
    const val HIGHWAY = "highway"
    const val MEDIA = "media"

    val ALL = listOf(CITY, HIGHWAY, MEDIA)

    fun normalize(profileId: String?): String =
        profileId?.takeIf { it in ALL } ?: CITY

    fun tilesKey(profileId: String): String = "home_tiles_${normalize(profileId)}"
    fun panelsKey(profileId: String): String = "tile_panels_${normalize(profileId)}"
    fun playerKey(profileId: String): String = "preferred_music_package_${normalize(profileId)}"
    fun mediaWidgetKey(profileId: String): String = "show_media_widget_${normalize(profileId)}"

    fun defaultMediaWidgetVisible(profileId: String): Boolean = true
}

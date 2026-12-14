package kz.cartuning.launcher

internal data class HomeTile(
    val id: String,
    var title: String,
    var packageName: String = "",
    var className: String = "",
    var appLabel: String = "",
    var icon: String = "▦",
    var customIconUri: String = ""
)

internal object HomeTileRules {
    const val MAX_TILES = 24

    fun normalize(input: List<HomeTile>, fallback: List<HomeTile>): MutableList<HomeTile> {
        val result = mutableListOf<HomeTile>()
        val usedIds = mutableSetOf<String>()
        input.take(MAX_TILES).forEachIndexed { index, original ->
            var id = original.id.trim()
            if (id.isBlank() || id in usedIds) {
                id = "tile_$index"
                var suffix = 1
                while (id in usedIds) id = "tile_${index}_${suffix++}"
            }
            usedIds.add(id)
            val packageName = original.packageName.trim()
            result.add(original.copy(
                id = id,
                title = original.title.trim().ifBlank { fallback.firstOrNull()?.title ?: "Applications" },
                packageName = packageName,
                className = if (packageName.isBlank()) "" else original.className.trim(),
                appLabel = if (packageName.isBlank()) "" else original.appLabel.trim(),
                icon = original.icon.ifBlank { "▦" },
                customIconUri = original.customIconUri.trim()
            ))
        }
        return if (result.isEmpty()) fallback.take(MAX_TILES).toMutableList() else result
    }

    fun nextCustomId(existingIds: Set<String>, timestamp: Long): String {
        val base = "custom_$timestamp"
        if (base !in existingIds) return base
        var suffix = 1
        while ("${base}_$suffix" in existingIds) suffix++
        return "${base}_$suffix"
    }

    fun move(input: List<HomeTile>, id: String, delta: Int): MutableList<HomeTile> {
        val result = input.toMutableList()
        val index = result.indexOfFirst { it.id == id }
        val target = index + delta
        if (index < 0 || target !in result.indices) return result
        val item = result.removeAt(index)
        result.add(target, item)
        return result
    }
}
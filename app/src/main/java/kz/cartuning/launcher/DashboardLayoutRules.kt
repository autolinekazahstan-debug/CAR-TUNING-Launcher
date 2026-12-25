package kz.cartuning.launcher

internal object DashboardLayoutRules {
    fun isCompact(widthDp: Int, heightDp: Int): Boolean =
        widthDp <= 1050 || heightDp <= 540
}

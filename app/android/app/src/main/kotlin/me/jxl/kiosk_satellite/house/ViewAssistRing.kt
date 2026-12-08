package me.jxl.kiosk_satellite.house

/** View Assist dashboard ring: clock -> music -> camera (never cold-load camera). */
object ViewAssistRing {
    data class View(val path: String, val title: String)

    fun rootFor(dashboard: String): String {
        val first = dashboard.trim('/').substringBefore('/')
        return if (first.isEmpty()) "" else "/$first"
    }

    fun parentPath(path: String): String {
        val trimmed = path.trimEnd('/')
        val cut = trimmed.lastIndexOf('/')
        return if (cut <= 0) "" else trimmed.substring(0, cut)
    }

    fun leafPath(path: String): String {
        val trimmed = path.trimEnd('/')
        return trimmed.substring(trimmed.lastIndexOf('/') + 1)
    }

    fun indexFor(currentPath: String, dashboardRoot: String, views: List<View>): Int {
        val root = rootFor(dashboardRoot)
        val path = currentPath.trimEnd('/')
        if (path.isEmpty()) return -1
        if (root.isNotEmpty() && parentPath(path) != root) return -1
        val leaf = leafPath(path)
        if (leaf.isEmpty()) return -1
        return views.indexOfFirst { it.path.substringBefore('?') == leaf }
    }

    fun step(index: Int, step: Int, views: List<View>): Int {
        if (views.isEmpty()) return -1
        return ((index + step) % views.size + views.size) % views.size
    }
}

package com.techpalle.rythm.ui.library

/**
 * Pure folder-tree math used by the Library Folders tab and folder detail.
 * MediaStore paths are normalised to '/'-separated relative paths; this object
 * never touches the filesystem, so it is fully unit-testable.
 */
object FolderNavigation {

    data class Crumb(val label: String, val path: String)

    /** Breadcrumbs from the storage root to [path], inclusive. */
    fun breadcrumbs(path: String, rootLabel: String = "Internal storage"): List<Crumb> {
        val parts = path.trim().trim('/').split('/').filter { it.isNotEmpty() }
        val crumbs = mutableListOf(Crumb(rootLabel, ""))
        var current = ""
        parts.forEach { part ->
            current = if (current.isEmpty()) part else "$current/$part"
            crumbs += Crumb(part, current)
        }
        return crumbs
    }

    /** Immediate parent path, or null at the root. */
    fun parent(path: String): String? {
        val normalized = path.trim().trim('/')
        val idx = normalized.lastIndexOf('/')
        return if (idx <= 0 || normalized.isEmpty()) null else normalized.substring(0, idx)
    }

    /** Last path segment as the folder display name. */
    fun displayName(path: String, fallback: String = "Unknown folder"): String =
        path.trim().trim('/').substringAfterLast('/').takeIf { it.isNotEmpty() } ?: fallback

    /** Hidden / .nomedia folders are skipped so they never appear in the UI. */
    fun isHidden(path: String): Boolean =
        path.trim().trim('/').split('/').any { segment ->
            segment.startsWith(".") || segment.equals("nomedia", ignoreCase = true)
        }

    /** Direct child paths of [path] from a flat list of folder paths. */
    fun children(path: String, allPaths: List<String>): List<String> {
        val prefix = path.trim().trim('/')
        return allPaths.filter { candidate ->
            val normalized = candidate.trim().trim('/')
            if (prefix.isEmpty()) {
                normalized.isNotEmpty() && !normalized.contains('/')
            } else {
                normalized.startsWith("$prefix/") &&
                    normalized.substringAfter("$prefix/").let { it.isNotEmpty() && !it.contains('/') }
            }
        }.distinct().sortedWith(LibraryText.naturalComparator())
    }

    /** True when [path] has no indexed songs itself but has subfolders with songs. */
    fun isContainerOnly(path: String, songCounts: Map<String, Int>): Boolean {
        val self = songCounts[path.trim().trim('/')] ?: 0
        val prefix = path.trim().trim('/').let { if (it.isEmpty()) "" else "$it/" }
        val descendants = songCounts.keys.count { it.startsWith(prefix) && it != path.trim().trim('/') }
        return self == 0 && descendants > 0
    }
}

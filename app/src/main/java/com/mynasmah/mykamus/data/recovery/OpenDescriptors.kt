package com.mynasmah.mykamus.data.recovery

import android.system.Os
import java.io.File

/**
 * Which files this process holds open right now, read from `/proc/self/fd`. The recovery checks it just before it
 * replaces the dictionary, so that a connection or a stream left open is a refusal and not a silent defect
 * (docs/architecture/SPRINT_4_PLAN.md, 6.1.4).
 */
object OpenDescriptors {

    /** The files among [paths] that a descriptor of this process points at (paths compared in canonical form). */
    fun pointingAt(paths: Collection<File>): List<File> {

        val wanted = paths.associateBy { canonical(it) }
        val found = LinkedHashSet<File>()

        val descriptors = File("/proc/self/fd").listFiles() ?: return emptyList()

        for (descriptor in descriptors) {
            val target = try {
                Os.readlink(descriptor.path)
            } catch (ignored: Exception) {
                continue   // the descriptor was closed meanwhile, or is not a file
            }
            if (!target.startsWith("/")) continue
            wanted[canonical(File(target))]?.let { found.add(it) }
        }

        return found.toList()
    }

    private fun canonical(file: File): String = try {
        file.canonicalPath
    } catch (ignored: java.io.IOException) {
        file.absolutePath
    }
}

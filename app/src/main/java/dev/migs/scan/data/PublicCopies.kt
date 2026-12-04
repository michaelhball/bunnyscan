package dev.migs.scan.data

import java.io.File

/**
 * Keeps a copy of each scan's PDF in a folder that file managers and other apps can open, so a scan can be
 * picked from another app's upload screen.
 */
interface PublicCopies {

    /**
     * Writes [pdf] as the copy named [name]. [existing] is what an earlier call returned for the same scan, or
     * null for a scan with no copy yet. Returns the copy's locator to store with the scan, or null when no copy
     * could be written.
     */
    fun save(existing: String?, name: String, pdf: File): String?

    /** Removes the copy that [locator] names. */
    fun delete(locator: String)

    companion object {
        /** Writes no copies. */
        val None: PublicCopies = object : PublicCopies {
            override fun save(existing: String?, name: String, pdf: File): String? = null
            override fun delete(locator: String) = Unit
        }
    }
}

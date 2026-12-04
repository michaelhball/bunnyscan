package dev.migs.scan.data

import android.content.Context
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import dev.migs.scan.Fixtures
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ScanStorePublicCopyTest {

    /** Records every save and delete, and hands out locators "copy-1", "copy-2" and so on. */
    private class RecordingCopies(var failSaves: Boolean = false) : PublicCopies {
        data class Save(val existing: String?, val name: String, val pdfBytes: ByteArray)

        val saves = mutableListOf<Save>()
        val deletes = mutableListOf<String>()

        override fun save(existing: String?, name: String, pdf: File): String? {
            saves += Save(existing, name, pdf.readBytes())
            if (failSaves) return null
            return existing ?: "copy-${saves.size}"
        }

        override fun delete(locator: String) {
            deletes += locator
        }
    }

    private lateinit var context: Context
    private lateinit var copies: RecordingCopies
    private lateinit var store: ScanStore
    private lateinit var sourceDir: File

    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        copies = RecordingCopies()
        store = ScanStore(
            context,
            textExtractor = TextExtractor.Empty,
            pdfBuilder = { pages, out -> out.writeText("pdf of ${pages.size} pages") },
            publicCopies = copies,
        )
        sourceDir = File(context.cacheDir, "fixtures").apply { deleteRecursively(); mkdirs() }
        File(context.filesDir, "scans").deleteRecursively()
    }

    @After fun tearDown() {
        sourceDir.deleteRecursively()
        File(context.filesDir, "scans").deleteRecursively()
    }

    private fun payload(pages: Int = 2) = ScanPayload(
        pdf = Fixtures.fileUri(sourceDir, "src.pdf", Fixtures.pdfBytes()),
        pages = (1..pages).map { Fixtures.fileUri(sourceDir, "p$it.jpg", Fixtures.jpegBytes(Color.WHITE)) },
    )

    @Test fun `persist saves a copy named after the scan`() = runTest {
        val scan = store.persist(payload())

        assertThat(copies.saves).hasSize(1)
        assertThat(copies.saves[0].existing).isNull()
        assertThat(copies.saves[0].name).isEqualTo(scan.name)
        assertThat(copies.saves[0].pdfBytes).isEqualTo(Fixtures.pdfBytes())
    }

    @Test fun `rename saves the same copy under the new name`() = runTest {
        val scan = store.persist(payload())

        store.rename(scan, "Lease signed")

        assertThat(copies.saves.last().existing).isEqualTo("copy-1")
        assertThat(copies.saves.last().name).isEqualTo("Lease signed")
    }

    @Test fun `page edits save the rebuilt pdf over the same copy`() = runTest {
        val scan = store.persist(payload(pages = 2))

        val reordered = store.reorderPages(scan, listOf(1, 0))
        store.deletePage(reordered, 0)

        assertThat(copies.saves.drop(1).map { it.existing }).containsExactly("copy-1", "copy-1")
        assertThat(String(copies.saves.last().pdfBytes)).isEqualTo("pdf of 1 pages")
    }

    @Test fun `delete removes the copy`() = runTest {
        val scan = store.persist(payload())

        store.delete(scan)

        assertThat(copies.deletes).containsExactly("copy-1")
    }

    @Test fun `publishMissing saves only scans without a copy`() = runTest {
        copies.failSaves = true
        val withoutCopy = store.persist(payload())
        copies.failSaves = false
        store.persist(payload())
        copies.saves.clear()

        store.publishMissing(store.loadAll())

        assertThat(copies.saves.map { it.name }).containsExactly(withoutCopy.name)
    }

    @Test fun `a failed save still keeps the scan`() = runTest {
        copies.failSaves = true

        val scan = store.persist(payload())

        assertThat(store.loadAll().map { it.id }).containsExactly(scan.id)
    }

    @Test fun `file names replace characters that file systems reject`() {
        assertThat(DocumentsFolder.fileNameFor("Scan 2026-11-30 1106")).isEqualTo("Scan 2026-11-30 1106.pdf")
        assertThat(DocumentsFolder.fileNameFor("Rent 12/2026: paid?")).isEqualTo("Rent 12-2026- paid-.pdf")
        assertThat(DocumentsFolder.fileNameFor("  .hidden ")).isEqualTo("hidden.pdf")
        assertThat(DocumentsFolder.fileNameFor("///")).isEqualTo("---.pdf")
        assertThat(DocumentsFolder.fileNameFor("")).isEqualTo("Scan.pdf")
    }

    @Test fun `candidate names count up from 2`() {
        assertThat(DocumentsFolder.candidateNames("Lease.pdf").take(3))
            .containsExactly("Lease.pdf", "Lease (2).pdf", "Lease (3).pdf").inOrder()
    }
}

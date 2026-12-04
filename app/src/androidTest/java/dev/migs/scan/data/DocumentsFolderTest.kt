package dev.migs.scan.data

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 29)
class DocumentsFolderTest {

    private lateinit var context: Context
    private lateinit var folder: DocumentsFolder
    private val created = mutableListOf<String>()

    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        folder = DocumentsFolder(context, "bunnyscan test")
    }

    @After fun tearDown() {
        created.forEach(folder::delete)
    }

    private fun pdf(text: String): File =
        File(context.cacheDir, "doc-${System.nanoTime()}.pdf").apply { writeText(text) }

    private fun save(existing: String?, name: String, text: String): String {
        val locator = folder.save(existing, name, pdf(text))
        assertThat(locator).isNotNull()
        if (locator !in created) created += locator!!
        return locator!!
    }

    private fun nameOf(locator: String): String? = context.contentResolver.query(
        Uri.parse(locator),
        arrayOf(MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.RELATIVE_PATH),
        null, null, null,
    )?.use { if (it.moveToFirst()) it.getString(1) + it.getString(0) else null }

    private fun textOf(locator: String): String =
        context.contentResolver.openInputStream(Uri.parse(locator))!!.use { it.readBytes().decodeToString() }

    @Test fun saveWritesThePdfIntoTheDocumentsFolder() {
        val locator = save(null, "Lease signed", "first")

        assertThat(nameOf(locator)).isEqualTo("Documents/bunnyscan test/Lease signed.pdf")
        assertThat(textOf(locator)).isEqualTo("first")
    }

    @Test fun saveAgainOverwritesAndRenamesTheSameFile() {
        val locator = save(null, "Lease", "first")

        val again = save(locator, "Lease signed", "second")

        assertThat(again).isEqualTo(locator)
        assertThat(nameOf(locator)).isEqualTo("Documents/bunnyscan test/Lease signed.pdf")
        assertThat(textOf(locator)).isEqualTo("second")
    }

    @Test fun renameToATakenNameAddsANumber() {
        save(null, "Receipt", "one")
        val other = save(null, "Other", "two")

        save(other, "Receipt", "two")

        assertThat(nameOf(other)).isEqualTo("Documents/bunnyscan test/Receipt (2).pdf")
    }

    @Test fun aDeletedCopyIsWrittenAgain() {
        val locator = save(null, "Gone", "first")
        folder.delete(locator)
        created -= locator

        val replacement = save(locator, "Gone", "second")

        assertThat(replacement).isNotEqualTo(locator)
        assertThat(nameOf(replacement)).isEqualTo("Documents/bunnyscan test/Gone.pdf")
        assertThat(textOf(replacement)).isEqualTo("second")
    }

    @Test fun deleteRemovesTheFile() {
        val locator = save(null, "Temporary", "first")

        folder.delete(locator)
        created -= locator

        assertThat(nameOf(locator)).isNull()
    }
}

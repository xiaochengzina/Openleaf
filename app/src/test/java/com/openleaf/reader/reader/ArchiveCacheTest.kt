package com.openleaf.reader.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ArchiveCacheTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun file(name: String, size: Int, mtime: Long): File {
        val f = File(tmp.root, name)
        f.writeBytes(ByteArray(size))
        assertTrue(f.setLastModified(mtime))
        return f
    }

    @Test
    fun keepsNewestUntilBudget() {
        val old = file("old.zip", 100, 1_000)
        val mid = file("mid.zip", 100, 2_000)
        val newest = file("new.zip", 100, 3_000)

        ArchiveCache.trim(tmp.root, 250L)

        assertTrue(newest.isFile)
        assertTrue(mid.isFile)
        assertFalse("超预算的最久文件应被删除", old.isFile)
    }

    @Test
    fun zeroBudgetClearsEverything() {
        file("a.zip", 10, 1_000)
        file("b.zip", 10, 2_000)

        ArchiveCache.trim(tmp.root, 0L)

        assertEquals(0, tmp.root.listFiles()!!.size)
    }

    @Test
    fun missingDirIsNotAnError() {
        ArchiveCache.trim(File(tmp.root, "nope"), 10L)
        assertFalse(File(tmp.root, "nope").exists())
    }
}

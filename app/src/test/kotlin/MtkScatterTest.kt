import io.github.theoar201.liontool.backend.ScatterException
import io.github.theoar201.liontool.backend.flashable
import io.github.theoar201.liontool.backend.parseScatter
import org.junit.Assert.*
import org.junit.Test

class MtkScatterTest {
    private val sample = """
        - partition_index: SYS1
          partition_name: preloader
          file_name:
          is_download: false
          type: NORMAL_ROM
          linear_start_addr: 0x0
          physical_start_addr: 0x0
          partition_size: 0x60000
        - partition_index: SYS8
          partition_name: boot
          file_name: boot.img
          is_download: true
          type: NORMAL_ROM
          linear_start_addr: 0x4A0000
          physical_start_addr: 0x4A0000
          partition_size: 0x4000000
    """.trimIndent()

    @Test fun parsesEntries() {
        val entries = parseScatter(sample)
        assertEquals(2, entries.size)
        assertEquals("boot", entries[1].name)
        assertEquals("boot.img", entries[1].file)
        assertEquals(0x4A0000L, entries[1].linearStart)
        assertEquals(0x4000000L, entries[1].sizeHint)
        assertTrue(entries[1].isDownload)
    }

    @Test fun onlyDownloadableWithFileAreFlashable() {
        val flash = flashable(parseScatter(sample))
        assertEquals(listOf("boot"), flash.map { it.name })
    }

    @Test fun emptyTextIsRejected() {
        assertThrows(ScatterException::class.java) { parseScatter("not a scatter file") }
    }

    @Test fun generalBlockIsSkipped() =
        assertEquals(2, parseScatter("- general: MTK_PLATFORM_CFG\n  info:\n    - config_version: V1.1.2\n" + sample).size)

    @Test fun blankFileNameStaysBlank() = assertEquals("", parseScatter(sample)[0].file)
}

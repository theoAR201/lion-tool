import io.github.theoar201.liontool.backend.*
import org.junit.Assert.*
import org.junit.Test

class BackendTest {
    @Test fun badPartition() { assertThrows(IllegalArgumentException::class.java) {
        fastbootArgs("Erase partition") { "boot; reboot" } } }
    @Test fun quoting() = assertEquals("'a'\\''b'", quote("a'b"))
    @Test fun mtkConnectWithNoDaOmitsIt() = assertEquals(listOf("connect"), mtkArgs("Connect") { "" })
    @Test fun mtkConnectWithDaIncludesPath() = assertEquals(listOf("connect", "--da", "/sdcard/DA.bin"),
        mtkArgs("Connect") { if (it == "Download Agent") "/sdcard/DA.bin" else "" })
    @Test fun mtkConnectWithAllLoaders() = assertEquals(
        listOf("connect", "--da", "da.bin", "--pl", "pl.bin", "--auth", "auth.bin"),
        mtkArgs("Connect") { mapOf("Download Agent" to "da.bin", "Preloader" to "pl.bin", "Auth file" to "auth.bin")[it].orEmpty() })
    @Test fun mtkEnterDaAndPartitions() {
        assertEquals(listOf("enter-da"), mtkArgs("Enter DA mode") { "" })
        assertEquals(listOf("partitions"), mtkArgs("List partitions") { "" })
        assertEquals(listOf("read", "boot_a"), mtkArgs("Read partition") { "boot_a" })
    }
    @Test fun mtkFlashTakesFolder() = assertEquals(listOf("flash", "content://tree/1"),
        mtkArgs("Flash firmware") { "content://tree/1" })
    @Test fun mtkRestartArgv() {
        assertEquals(listOf("reboot", "0"), mtkArgs("Reboot to system") { "" })
        assertEquals(listOf("reboot", "1"), mtkArgs("Reboot to fastboot") { "" })
        assertEquals(listOf("reboot", "4"), mtkArgs("Reboot to home screen") { "" })
        assertEquals(listOf("shutdown"), mtkArgs("Shutdown") { "" })
    }
    @Test fun mtkBadPartitionName() { assertThrows(IllegalArgumentException::class.java) {
        mtkArgs("Erase partition") { "boot; reboot" } } }
}

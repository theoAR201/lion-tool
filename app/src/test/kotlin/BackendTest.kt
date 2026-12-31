import io.github.theoar201.liontool.backend.*
import org.junit.Assert.*
import org.junit.Test

class BackendTest {
    @Test fun badPartition() { assertThrows(IllegalArgumentException::class.java) {
        fastbootArgs("Erase partition") { "boot; reboot" } } }
    @Test fun quoting() = assertEquals("'a'\\''b'", quote("a'b"))
}

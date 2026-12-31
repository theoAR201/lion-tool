import io.github.theoar201.liontool.backend.classify
import org.junit.Assert.assertEquals
import org.junit.Test

class ModesTest {
    @Test fun interfaceWinsOverIds() = assertEquals("Fastboot", classify(0x0E8D, 0x2000, false, true).label)
    @Test fun edl() = assertEquals(5, classify(0x05C6, 0x9008, false, false).section)
    @Test fun unknown() = assertEquals(null, classify(0x1234, 0x5678, false, false).section)
    @Test fun mtkBrom() = assertEquals(4, classify(0x0E8D, 0x0003, false, false).section)
    @Test fun mtkPreloader() = assertEquals("MediaTek Preloader", classify(0x0E8D, 0x2000, false, false).label)
}

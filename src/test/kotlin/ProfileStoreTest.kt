import eu.tricht.gamesense.panel.ProfileStore
import java.util.prefs.AbstractPreferences
import kotlin.test.*

class ProfileStoreTest {
    private class Memory(parent: Memory? = null, name: String = "") : AbstractPreferences(parent, name) {
        private val values = mutableMapOf<String, String>()
        private val children = mutableMapOf<String, Memory>()
        override fun putSpi(key: String, value: String) { values[key] = value }
        override fun getSpi(key: String) = values[key]
        override fun removeSpi(key: String) { values.remove(key) }
        override fun removeNodeSpi() { (parent() as? Memory)?.children?.remove(name()) }
        override fun keysSpi() = values.keys.toTypedArray()
        override fun childrenNamesSpi() = children.keys.toTypedArray()
        override fun childSpi(name: String): Memory = children.getOrPut(name) { Memory(this, name) }
        override fun syncSpi() {}
        override fun flushSpi() {}
    }

    @Test fun profilesAreIndependentOfConnections() {
        val prefs = Memory()
        val store = ProfileStore(prefs)
        prefs.put("playerView", "LYRICS")
        prefs.put("layout", "Test")
        prefs.putBoolean("matchText",false)
        prefs.put("voiceWidget", "one")
        store.save("Music / Desk")
        prefs.put("playerView", "COMPACT")
        prefs.put("voiceWidget", "two")
        prefs.putBoolean("matchText",true)
        prefs.putBoolean("pin", false)
        prefs.putBoolean("reconnect", false)
        store.save("Games")
        store.load("Music / Desk")
        assertFalse(prefs.getBoolean("matchText",true))
        assertEquals("LYRICS", prefs.get("playerView", ""))
        assertEquals("Test", prefs.get("layout", ""))
        assertEquals("two", prefs.get("voiceWidget", ""))
        assertTrue(prefs.getBoolean("pin", true))
        assertFalse(prefs.getBoolean("reconnect", true))
        store.load("Games")
        assertTrue(prefs.getBoolean("matchText",false))
        assertEquals("COMPACT", prefs.get("playerView", ""))
        assertFalse(prefs.getBoolean("pin", true))
        store.delete("Games")
        assertEquals(listOf("Music / Desk"), store.names())
    }
}

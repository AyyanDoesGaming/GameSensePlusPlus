import eu.tricht.gamesense.panel.*
import kotlin.test.*

class ReleaseTest {
    @Test fun simpleNotes(){
        assertEquals("New release\nPlay music",Release.plainNotes("![Banner](https://example.com)\n[![Download](img)](file)\n## New release\n**Play** [music](https://example.com)"))
    }
    @Test fun wizardCancelNeverCommits(){
        val key=eu.tricht.gamesense.preferences
        val before=key.get("deck","")
        javax.swing.SwingUtilities.invokeAndWait {
            val expected=listOf(0,1,0,1,2)
            var i=0
            Welcome.runSetup { panel,page,buttons ->
                assertEquals(expected[i],page)
                assertTrue(panel.preferredSize.width>=250)
                if(i==0)panel.components.filterIsInstance<javax.swing.JComboBox<*>>().first().selectedIndex=1
                if(i==2)assertEquals(1,panel.components.filterIsInstance<javax.swing.JComboBox<*>>().first().selectedIndex)
                buttons.indexOf(listOf("Next","Back","Next","Next","Cancel")[i++])
            }
            assertEquals(expected.size,i)
        }
        assertEquals(before,key.get("deck",""))
    }
    private fun manifest(tag:String="v2.2.0",sha:String="a".repeat(64))="""{"tag_name":"$tag","assets":[{"name":"${Release.installer}","size":1200,"digest":"sha256:$sha","browser_download_url":"https://github.com/${Release.repo}/releases/download/$tag/${Release.installer}"}]}"""
    @Test fun acceptsOnlyNewStableSetup(){
        assertNotNull(Release.parse(manifest()))
        assertNull(Release.parse(manifest("v${Release.version}")))
        assertNull(Release.parse(manifest("v1.9.2")))
        assertNull(Release.parse(manifest("v9.0.0-beta")))
        assertNull(Release.parse(manifest().replace("{\"tag_name\"","{\"draft\":true,\"tag_name\"")))
        assertFails { Release.parse(manifest(sha="bad")) }
        assertFails { Release.parse(manifest().replace("github.com","example.com")) }
    }
    @Test fun reportsOmitExceptionMessages(){
        assertFalse(Reports.summary(IllegalStateException("secret token")).contains("secret token"))
    }
}

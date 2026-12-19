import eu.tricht.gamesense.panel.*
import kotlin.test.*

class ReleaseTest {
    private fun manifest(tag:String="v2.1.0",sha:String="a".repeat(64))="""{"tag_name":"$tag","assets":[{"name":"${Release.installer}","size":1200,"digest":"sha256:$sha","browser_download_url":"https://github.com/${Release.repo}/releases/download/$tag/${Release.installer}"}]}"""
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

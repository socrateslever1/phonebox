package net.oxog.phonebox.deskpanel

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class UpdateAlertsTest {
    private fun release(tag: String = "v0.9.34", draft: Boolean = false, preview: Boolean = false): JSONObject {
        val version = tag.removePrefix("v")
        val assets = JSONArray()
        for (name in listOf("PhoneBox-$version.apk", "SHA256SUMS-$version.txt", "signature.txt")) {
            assets.put(JSONObject().put("name", name).put("state", "uploaded").put("size", 1)
                .put("browser_download_url", "https://github.com/socrateslever1/phonebox/releases/download/$tag/$name"))
        }
        return JSONObject().put("tag_name", tag).put("draft", draft).put("prerelease", preview).put("assets", assets)
    }

    @Test fun semanticVersionsAreComparedNumerically() {
        assertTrue(UpdateAlerts.isNewer("0.10.0", "0.9.99"))
        assertFalse(UpdateAlerts.isNewer("0.9.33", "0.9.33"))
        assertFalse(UpdateAlerts.isNewer("0.9.9", "0.9.33"))
        assertFalse(UpdateAlerts.isNewer("0.9.34-beta", "0.9.33"))
    }

    @Test fun onlyNewStableOwnReleaseWithAllAssetsNotifies() {
        assertEquals("0.9.34", UpdateAlerts.candidate(release(), "0.9.33"))
        assertNull(UpdateAlerts.candidate(release(draft=true), "0.9.33"))
        assertNull(UpdateAlerts.candidate(release(preview=true), "0.9.33"))
        assertNull(UpdateAlerts.candidate(release("android-test-v0.9.34"), "0.9.33"))
        assertNull(UpdateAlerts.candidate(release(), "0.9.34"))
        val invalid=release()
        invalid.getJSONArray("assets").getJSONObject(0).put("browser_download_url", "https://example.com/app.apk")
        assertNull(UpdateAlerts.candidate(invalid, "0.9.33"))
        val incomplete=release()
        incomplete.getJSONArray("assets").remove(2)
        assertNull(UpdateAlerts.candidate(incomplete, "0.9.33"))
    }
}

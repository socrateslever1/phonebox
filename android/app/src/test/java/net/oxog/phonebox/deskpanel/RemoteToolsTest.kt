package net.oxog.phonebox.deskpanel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteToolsTest {
    @Test fun fixedTargetsHaveUniquePackagesAndHttpsInstallPages() {
        val targets = RemoteTools.entries
        assertEquals(3, targets.size)
        assertEquals(setOf("com.carriez.flutter_hbb", "me.zhanghai.android.files", "com.tailscale.ipn"), targets.map { it.packageId }.toSet())
        assertTrue(targets.all { it.website.startsWith("https://") && it.pt.isNotBlank() && it.en.isNotBlank() })
    }
}

package com.junkfood.seal

import com.junkfood.seal.util.UpdateUtil
import com.junkfood.seal.util.UpdateUtil.toVersion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 4.5.1: Update-Suche über die Weiterleitung von github.com/…/releases/latest. */
class Nj451Test {
    @Test
    fun releaseFromRedirect() {
        val r = UpdateUtil.releaseFromTagUrl("https://github.com/NawrasJessri/NJ-Video/releases/tag/v4.5.1")!!
        assertEquals("v4.5.1", r.name)
        assertEquals(UpdateUtil.DIRECT_APK, r.assets!!.single().browserDownloadUrl)
        assertEquals("NJ-Video.apk", r.assets!!.single().name)
        assertTrue(r.name.toVersion() > "4.5.0".toVersion())
        assertTrue("1.10.0".toVersion() < "4.5.0".toVersion())
        assertNull(UpdateUtil.releaseFromTagUrl("https://github.com/NawrasJessri/NJ-Video/releases"))
        assertNull(UpdateUtil.releaseFromTagUrl(null))
    }
}

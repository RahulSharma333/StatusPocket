package com.rahulsharma.statuspocket

import com.rahulsharma.statuspocket.data.StatusRepository
import com.rahulsharma.statuspocket.models.StatusType
import com.rahulsharma.statuspocket.ui.screens.cleanPhoneNumber
import com.rahulsharma.statuspocket.utils.ImageEditorUtils
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StatusLogicTest {

    @Test
    fun statusType_usesMimeTypeFirst() {
        assertEquals(StatusType.IMAGE, StatusRepository.statusTypeOf("image/webp", "abc"))
        assertEquals(StatusType.VIDEO, StatusRepository.statusTypeOf("video/mp4", "abc"))
    }

    @Test
    fun statusType_fallsBackToExtension_caseInsensitive() {
        assertEquals(StatusType.IMAGE, StatusRepository.statusTypeOf("", "A1B2.JPEG"))
        assertEquals(StatusType.VIDEO, StatusRepository.statusTypeOf("application/octet-stream", "clip.Mp4"))
    }

    @Test
    fun statusType_ignoresHiddenAndOtherFiles() {
        assertNull(StatusRepository.statusTypeOf("", ".nomedia"))
        assertNull(StatusRepository.statusTypeOf("text/plain", "notes.txt"))
    }

    @Test
    fun savedName_keepsOriginalNameAndExtension() {
        assertEquals("StatusPocket_ABC123.mp4", StatusRepository.savedNameFor("ABC123.mp4"))
    }

    @Test
    fun fitWithin_scalesLongestSideDown() {
        assertEquals(2048 to 1536, ImageEditorUtils.fitWithin(4000, 3000, 2048))
        assertEquals(800 to 600, ImageEditorUtils.fitWithin(800, 600, 2048))
    }

    @Test
    fun statusCrop_wideImage_cropsSides() {
        // 1920x1080 -> 607x1080 centered
        assertArrayEquals(intArrayOf(656, 0, 607, 1080), ImageEditorUtils.statusCropRect(1920, 1080))
    }

    @Test
    fun statusCrop_tallImage_cropsTopAndBottom() {
        // 1080x2400 -> 1080x1920 centered
        assertArrayEquals(intArrayOf(0, 240, 1080, 1920), ImageEditorUtils.statusCropRect(1080, 2400))
    }

    @Test
    fun phoneNumber_keepsDigitsOnly() {
        assertEquals("919876543210", cleanPhoneNumber("+91 98765-43210"))
    }
}

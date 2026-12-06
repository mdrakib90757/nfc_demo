package com.cardify.hcedemo

import android.content.Context
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
class CardifyHceServiceTest {

    private lateinit var context: Context
    private lateinit var service: CardifyHceService

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(CardifyPrefs.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        service = Robolectric.setupService(CardifyHceService::class.java)
    }

    @Test
    fun fullHandshake_modeA_url_returnsValidNdefInChunks() {
        val prefs = CardifyPrefs(context)
        prefs.saveAndActivate(NfcMode.URL, "https://cardify.app/u/rakib-sordar", VCardProfile())

        val ndefBytes = executeFullNdefHandshake(chunkSize = 16)
        val message = NdefMessage(ndefBytes)
        assertEquals(1, message.records.size)

        val record = message.records[0]
        assertEquals(NdefRecord.TNF_WELL_KNOWN, record.tnf)
        assertArrayEquals(NdefRecord.RTD_URI, record.type)
        assertEquals("https://cardify.app/u/rakib-sordar", record.toUri().toString())
    }

    @Test
    fun fullHandshake_modeB_vcard_returnsValidVCard30InChunks() {
        val prefs = CardifyPrefs(context)
        prefs.saveAndActivate(NfcMode.VCARD, CardifyPrefs.DEFAULT_URL, VCardProfile())

        val ndefBytes = executeFullNdefHandshake(chunkSize = 24)
        val message = NdefMessage(ndefBytes)
        assertEquals(1, message.records.size)

        val record = message.records[0]
        assertEquals(NdefRecord.TNF_MIME_MEDIA, record.tnf)
        assertEquals("text/vcard", record.toMimeType())

        val vcardText = String(record.payload, StandardCharsets.UTF_8)
        assertTrue(vcardText.contains("BEGIN:VCARD"))
        assertTrue(vcardText.contains("VERSION:3.0"))
        assertTrue(vcardText.contains("FN:Md Rakib Sordar"))
        assertTrue(vcardText.contains("ORG:iXora Solution Ltd"))
        assertTrue(vcardText.contains("TEL;TYPE=CELL:+8801700000000"))
        assertTrue(vcardText.contains("EMAIL;TYPE=INTERNET:rakib@ixorasolution.com"))
        assertTrue(vcardText.contains("URL:https://ixorasolution.com"))
        assertTrue(vcardText.contains("END:VCARD"))
    }

    @Test
    fun unsupportedCommand_returnsErrorStatusWord() {
        val unknownApdu = byteArrayOf(0x00, 0xCA.toByte(), 0x00, 0x00, 0x00)
        val response = service.processCommandApdu(unknownApdu, null)
        assertArrayEquals(CardifyHceService.SW_FILE_NOT_FOUND, response)

        val shortApdu = byteArrayOf(0x00, 0x01)
        val shortResponse = service.processCommandApdu(shortApdu, null)
        assertArrayEquals(CardifyHceService.SW_UNKNOWN, shortResponse)
    }

    private fun executeFullNdefHandshake(chunkSize: Int): ByteArray {
        // 1. SELECT NDEF App
        val selectAppResp = service.processCommandApdu(CardifyHceService.SELECT_NDEF_APP, null)
        assertArrayEquals(CardifyHceService.SW_OK, selectAppResp)

        // 2. SELECT CC
        val selectCcResp = service.processCommandApdu(CardifyHceService.SELECT_CC_FILE, null)
        assertArrayEquals(CardifyHceService.SW_OK, selectCcResp)

        // 3. READ BINARY CC (15 bytes)
        val readCcApdu = byteArrayOf(0x00, 0xB0.toByte(), 0x00, 0x00, 0x0F)
        val readCcResp = service.processCommandApdu(readCcApdu, null)
        assertEquals(15 + 2, readCcResp.size)
        assertArrayEquals(CardifyHceService.SW_OK, readCcResp.copyOfRange(15, 17))
        // Verify max NDEF size 0x0400 (bytes 11..12)
        assertEquals(0x04.toByte(), readCcResp[11])
        assertEquals(0x00.toByte(), readCcResp[12])

        // 4. SELECT NDEF File
        val selectNdefResp = service.processCommandApdu(CardifyHceService.SELECT_NDEF_FILE, null)
        assertArrayEquals(CardifyHceService.SW_OK, selectNdefResp)

        // 5. READ BINARY NDEF Length (2 bytes at offset 0)
        val readLenApdu = byteArrayOf(0x00, 0xB0.toByte(), 0x00, 0x00, 0x02)
        val readLenResp = service.processCommandApdu(readLenApdu, null)
        assertEquals(4, readLenResp.size)
        assertArrayEquals(CardifyHceService.SW_OK, readLenResp.copyOfRange(2, 4))

        val totalNdefLength = ((readLenResp[0].toInt() and 0xFF) shl 8) or (readLenResp[1].toInt() and 0xFF)
        assertTrue(totalNdefLength > 0)

        // 6. READ BINARY NDEF Payload in chunks starting at offset 2
        val out = ByteArrayOutputStream()
        var offset = 2
        val endOffset = 2 + totalNdefLength
        while (offset < endOffset) {
            val le = minOf(chunkSize, endOffset - offset)
            val readChunkApdu = byteArrayOf(
                0x00,
                0xB0.toByte(),
                ((offset shr 8) and 0xFF).toByte(),
                (offset and 0xFF).toByte(),
                (le and 0xFF).toByte()
            )
            val chunkResp = service.processCommandApdu(readChunkApdu, null)
            assertTrue(chunkResp.size >= 2)
            val sw = chunkResp.copyOfRange(chunkResp.size - 2, chunkResp.size)
            assertArrayEquals(CardifyHceService.SW_OK, sw)

            val data = chunkResp.copyOfRange(0, chunkResp.size - 2)
            out.write(data)
            offset += data.size
        }

        return out.toByteArray()
    }
}

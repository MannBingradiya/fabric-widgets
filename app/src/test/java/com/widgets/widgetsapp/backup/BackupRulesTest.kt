package com.widgets.widgetsapp.backup

import com.widgets.widgetsapp.core.data.billing.EntitlementStore
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element

/**
 * The cached Pro state is never backed up or moved to a new phone (DATABASE_DESIGN §3.6, #160):
 * the store decides Pro on each install. Every backup section excludes the entitlement file.
 */
class BackupRulesTest {
    private val path = "datastore/${EntitlementStore.FILE}.preferences_pb"

    private fun excludes(file: String, section: String): List<String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/res/xml/$file"))
        val parent = doc.getElementsByTagName(section).item(0) as Element
        val nodes = parent.getElementsByTagName("exclude")
        return (0 until nodes.length).map { (nodes.item(it) as Element).getAttribute("path") }
    }

    @Test
    fun cloudBackupAndDeviceTransferLeaveOutTheEntitlement() {
        assertEquals(listOf(path), excludes("data_extraction_rules.xml", "cloud-backup"))
        assertEquals(listOf(path), excludes("data_extraction_rules.xml", "device-transfer"))
    }

    @Test
    fun theOlderBackupRulesMatch() {
        assertEquals(listOf(path), excludes("backup_rules.xml", "full-backup-content"))
    }
}

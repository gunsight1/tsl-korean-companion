package kr.tsl.companion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ModuleActionCatalogTest {
    @Test
    fun moduleActivationAndRebootCommandsAreNotExposed() {
        val forbiddenCodes = setOf(250, 251, 252, 253)

        assertFalse(ModuleActionCatalog.items.any { it.code in forbiddenCodes })
        assertFalse(ModuleActionCatalog.groups
            .first { it.label == "모듈 제어" }
            .actions
            .any { it.contains("활성화") || it.contains("재부팅") })
    }

    @Test
    fun everyActionGroupStaysAlignedWithItsCommandCodes() {
        assertEquals(ModuleActionCatalog.groups.size, ModuleCodes.actionCodes.size)
        ModuleActionCatalog.groups.forEachIndexed { index, group ->
            assertEquals(group.label, group.actions.size, ModuleCodes.actionCodes[index].size)
        }
    }
}

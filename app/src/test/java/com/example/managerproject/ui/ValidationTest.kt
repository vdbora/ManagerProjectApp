package com.example.managerproject.ui

import com.example.managerproject.ui.boards.MAX_BOARD_NAME
import com.example.managerproject.ui.boards.validateBoardName
import com.example.managerproject.ui.cardedit.MAX_CARD_TITLE
import com.example.managerproject.ui.cardedit.validateCardTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Input validation used by the board dialog and the card form. */
class ValidationTest {

    @Test
    fun boardName_blank_isRejected() {
        assertEquals("Name is required", validateBoardName("   "))
    }

    @Test
    fun boardName_tooLong_isRejected() {
        assertNotNull(validateBoardName("a".repeat(MAX_BOARD_NAME + 1)))
    }

    @Test
    fun boardName_maxLengthWithSpaces_isAccepted() {
        // Spaces around the name are trimmed before counting
        assertNull(validateBoardName("  " + "a".repeat(MAX_BOARD_NAME) + "  "))
    }

    @Test
    fun cardTitle_blank_isRejected() {
        assertEquals("Title is required", validateCardTitle(""))
    }

    @Test
    fun cardTitle_tooLong_isRejected() {
        assertNotNull(validateCardTitle("x".repeat(MAX_CARD_TITLE + 1)))
    }

    @Test
    fun cardTitle_normal_isAccepted() {
        assertNull(validateCardTitle("Write the report"))
    }
}

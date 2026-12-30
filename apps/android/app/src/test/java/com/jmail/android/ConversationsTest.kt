package com.jmail.android

import com.jmail.android.mail.Participant
import com.jmail.android.mail.ThreadRow
import com.jmail.android.mail.participantNames
import com.jmail.android.mail.replyRecipients
import com.jmail.android.mail.without
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConversationsTest {
    @Test fun namesTheSignedInUserMe() {
        val people = listOf(Participant("Alice", "alice@x"), Participant("Jo", "Jo@x"), Participant(null, "bob@x"))
        assertEquals("Alice, me, bob@x", participantNames(people, "jo@x"))
    }

    @Test fun namesEveryoneWhileTheUserIsUnknown() {
        assertEquals("Alice", participantNames(listOf(Participant("Alice", ""), Participant(" ", "")), ""))
    }

    @Test fun keepsAConversationUntilItsLastMessageIsRemoved() {
        val row = ThreadRow(listOf(1, 3, 5), count = 4)
        assertEquals(ThreadRow(listOf(1, 3), count = 3), row.without(setOf(5)))
        assertEquals(row, row.without(setOf(77)))
        assertNull(row.without(setOf(1, 3, 5)))
    }

    @Test fun repliesToTheSender() {
        assertEquals("alice@x", replyRecipients("alice@x", listOf("jo@x"), "jo@x"))
        assertEquals("alice@x", replyRecipients("alice@x", listOf("jo@x"), ""))
    }

    @Test fun repliesToYourOwnMessageGoToItsRecipients() {
        assertEquals("alice@x, bob@x", replyRecipients("Jo@x", listOf("alice@x", "bob@x"), "jo@x"))
        assertEquals("jo@x", replyRecipients("jo@x", emptyList(), "jo@x"))
    }
}

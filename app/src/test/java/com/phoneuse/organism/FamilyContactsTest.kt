package com.phoneuse.organism

import com.phoneuse.phone.Recipient
import com.phoneuse.phone.RecipientResolver
import org.junit.Assert.*
import org.junit.Test

class FamilyContactsTest {
    @Test fun multilingualAliases() {
        for (alias in listOf("Mom","my mother","mum","\u043c\u0430\u043c\u0435","\uc5c4\ub9c8")) assertEquals("mom",FamilyContacts.key(alias))
        for (alias in listOf("Dad","father","\u043f\u0430\u043f\u0430","\uc544\ube60")) assertEquals("dad",FamilyContacts.key(alias))
        assertNull(FamilyContacts.key("Mom's friend"))
    }
    @Test fun explicitBindingWinsAndRequiresConfirmation() {
        val chosen=Recipient.Found("+12025550123","Example",requiresConfirmation=true)
        val resolver=RecipientResolver(null) { if(FamilyContacts.key(it)=="mom")chosen else null }
        assertEquals(chosen,resolver.resolve("mom"))
        assertTrue((resolver.resolve("mother") as Recipient.Found).requiresConfirmation)
        assertTrue(resolver.resolve("Dad") is Recipient.Unclear)
    }
    @Test fun brokenBindingNeverFallsBackToAnotherContact() {
        val blocked=Recipient.Unclear("Choose again")
        val resolver=RecipientResolver(null) { blocked }
        assertEquals(blocked,resolver.resolve("mom"))
    }
}

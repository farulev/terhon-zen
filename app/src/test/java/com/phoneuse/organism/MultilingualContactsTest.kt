package com.phoneuse.organism

import com.phoneuse.phone.*
import org.junit.Assert.*
import org.junit.Test

class MultilingualContactsTest {
    private val n = "+12025550123"
    private val other = "+12025550124"
    private fun resolver(vararg contacts:Contact) = RecipientResolver(object:ContactsSource {
        override fun hasPermission()=true
        override fun search(name:String,limit:Int)=contacts.filter { it.name.contains(name,true) }.take(limit)
        override fun searchFamily(role:String)=contacts.filter { ContactRoles.displayKey(it.name)==role }
    })
    private fun contact(name:String, vararg numbers:String)=Contact(name,numbers.toList(),emptyList())

    @Test fun exactAndCompositeTranslations() {
        for(name in listOf("Mom","Mother","Мама","엄마","어머니","엄머니","妈妈","媽媽",
            "Мама / Mother / 엄머니","Мама (Mother)","엄마 ❤️","MOTHER мама","Mother, 妈妈, 어머니")) {
            assertEquals(name,"mom",ContactRoles.displayKey(name))
            val found=resolver(contact(name,n)).resolve("mom") as Recipient.Found
            assertEquals(n,found.number)
            assertTrue(found.requiresConfirmation)
        }
    }

    @Test fun differentNamesSameNumberAreOneRecipient() {
        val found=resolver(contact("Мама",n),contact("엄머니",n),contact("Mother","+1 202 555 0123"))
            .resolve("mother") as Recipient.Found
        assertEquals(n,found.number)
        assertTrue(found.requiresConfirmation)
    }

    @Test fun multipleNumbersAndDifferentPeopleAreAmbiguous() {
        assertTrue(resolver(contact("Мама",n),contact("Mother",other)).resolve("mom") is Recipient.Unclear)
        assertTrue(resolver(contact("妈妈",n,other)).resolve("mom") is Recipient.Unclear)
    }

    @Test fun noGuessingFromUnrelatedOrMixedNames() {
        for(name in listOf("Mother-in-law","Mother of Alex","Mother Dad","Grandmother","Mom's friend")) {
            assertNotEquals(name,"mom",ContactRoles.displayKey(name))
            assertTrue(resolver(contact(name,n)).resolve("mom") is Recipient.Unclear)
        }
        assertEquals("sister",ContactRoles.displayKey("Sister / Сестра"))
        assertEquals("older_brother",ContactRoles.displayKey("哥哥 / 형 / Older brother"))
    }
}

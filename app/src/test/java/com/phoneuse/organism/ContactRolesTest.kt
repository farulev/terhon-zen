package com.phoneuse.organism

import com.phoneuse.phone.*
import org.junit.Assert.*
import org.junit.Test

class ContactRolesTest {
    @Test fun allRequestedRoles() {
        for ((alias,key) in listOf("mother" to "mom","my brother" to "brother","sister" to "sister",
            "daughter" to "daughter","grandmother" to "grandma","papa" to "dad","wife" to "wife",
            "son" to "son","grandfather" to "grandpa","husband" to "husband"))
            assertEquals(key,ContactRoles.key(alias))
        assertEquals("sister",ContactRoles.key("\u0441\u0435\u0441\u0442\u0440\u0435"))
        assertEquals("grandma",ContactRoles.key("\ud560\uba38\ub2c8"))
    }
    @Test fun customRolesCannotOverwriteReservedRoles() {
        assertEquals("custom:my teacher".replace("my ",""), ContactRoles.customKey("My Teacher"))
        assertNull(ContactRoles.customKey("mother"))
        assertNull(ContactRoles.customKey("12345"))
        assertTrue(ContactRoles.valid("custom:teacher"))
        assertFalse(ContactRoles.valid("custom:mother"))
    }
    @Test fun ambiguousKinshipIsNotGuessed() {
        val source=object:ContactsSource{
            override fun hasPermission()=true
            override fun search(name:String,limit:Int)=listOf(
                Contact("Sister",listOf("+12025550123"),emptyList()),
                Contact("Sis",listOf("+12025550124"),emptyList())
            ).filter{it.name.equals(name,true)}
        }
        assertTrue(RecipientResolver(source).resolve("sister") is Recipient.Unclear)
        val chosen=Recipient.Found("+12025550124","Sis",requiresConfirmation=true)
        assertEquals(chosen,RecipientResolver(source){if(ContactRoles.key(it)=="sister")chosen else null}.resolve("sister"))
    }
}

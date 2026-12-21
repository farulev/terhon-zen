package com.phoneuse.organism

import com.phoneuse.phone.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class FamilySelectionTest {
    private val n = "+12025550123"
    private val other = "+12025550124"
    private val entries = listOf(Contact("Mother Example", listOf(n), emptyList()),
        Contact("Мама (Example)",listOf(other),emptyList()))
    private val resolver = RecipientResolver(object:ContactsSource {
        override fun hasPermission()=true
        override fun search(name:String,limit:Int)=emptyList<Contact>()
        override fun suggestFamily(role:String)=entries.filter { ContactRoles.suggestsRole(it.name,role) }
    })
    @Test fun longerNamesAreOfferedButNotGuessed() {
        val result=resolver.resolve("mom") as Recipient.Unclear
        assertEquals(setOf(n,other),result.candidates.map{it.number}.toSet())
        assertTrue(result.candidates.all{it.requiresConfirmation})
        assertFalse(ContactRoles.suggestsRole("Grandmother","mom"))
        assertTrue(ContactRoles.suggestsRole("엄머니 Example","mom"))
        assertTrue(ContactRoles.suggestsRole("Example 妈妈","mom"))
    }
    @Test fun onlySelectedAndConfirmedNumberIsDialled()=runBlocking {
        val dialled=mutableListOf<String>()
        val tool=CallTool(object:CallSource {
            override fun canCall()=true
            override fun call(number:String):Boolean {dialled.add(number);return true}
            override fun inCall()=dialled.isNotEmpty()
        },resolver) {}
        assertEquals(PhoneReply.Cancelled,tool.call("mom",choose={null}){_,_->true})
        assertEquals(PhoneReply.Cancelled,tool.call("mom",choose={Recipient.Found("+12025550999")}){_,_->true})
        assertEquals(PhoneReply.Cancelled,tool.call("mom",choose={it.last()}){_,_->false})
        assertTrue(dialled.isEmpty())
        val result=tool.call("mom",choose={it.last()}){who,_->assertTrue(who.requiresConfirmation);true}
        assertTrue(result is PhoneReply.Ok)
        assertEquals(listOf(other),dialled)
    }
}

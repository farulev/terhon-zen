package com.phoneuse.organism

import org.junit.Assert.*
import org.junit.Test

class EastAsianCallTest {
    @Test fun koreanAndChineseCommands() {
        for ((text, role) in listOf(
            "엄마한테 전화해 줘" to "mom",
            "아빠에게 전화 걸어 주세요" to "dad",
            "누나한테 전화해" to "older_sister",
            "给妈妈打电话" to "mom",
            "請打電話給媽媽" to "mom",
            "帮我给爸爸打电话" to "dad",
            "打给哥哥" to "older_brother",
            "給外婆打電話" to "maternal_grandma",
            "给女儿打电话" to "daughter",
            "打电话给老婆" to "wife"
        )) assertEquals(text,role,DirectCallClient.recipient(text))
    }
    @Test fun noGuessingOrNegation() {
        assertNull(DirectCallClient.recipient("不要给妈妈打电话"))
        assertNull(DirectCallClient.recipient("엄마한테 전화하지 마"))
        assertNull(DirectCallClient.recipient("给妈妈和爸爸打电话"))
        assertNull(DirectCallClient.recipient("给陌生人打电话"))
        assertEquals("older_brother",ContactRoles.key("哥哥"))
        assertEquals("younger_brother",ContactRoles.key("弟弟"))
        assertEquals("older_sister",ContactRoles.key("姐姐"))
        assertEquals("younger_sister",ContactRoles.key("妹妹"))
        assertEquals("paternal_grandma",ContactRoles.key("奶奶"))
        assertEquals("maternal_grandma",ContactRoles.key("外婆"))
        assertEquals("wife",ContactRoles.key("妻子"))
    }
}

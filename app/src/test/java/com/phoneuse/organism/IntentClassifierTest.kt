package com.phoneuse.organism

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class IntentClassifierTest {
    @Test fun explicitMail() {
        for(s in listOf("Check email","Hello, please check my email","Check my inbox","Проверь email","Провери email","Посмотри почту"))
            assertTrue(s,IntentClassifier.mailRequest(s))
        for(s in listOf("How do I check email?","Open Gmail","Don't check email","Write an email"))
            assertFalse(s,IntentClassifier.mailRequest(s))
    }
    @Test fun strictRouteOnly(){
        assertEquals(IntentClassifier.Route.DEVICE,IntentClassifier.decode("""{"route":"DEVICE"}"""))
        assertNull(IntentClassifier.decode("""{"route":"DEVICE","tool":"tap"}"""))
        assertNull(IntentClassifier.decode("""{"route":"SEND"}"""))
        assertEquals(IntentClassifier.Route.EMAIL,IntentClassifier.decode(IntentClassifier.serverDecode("""{"tool":"finish","args":{"summary":"EMAIL"}}""")))
    }
    @Test fun semanticClassifierInvokedForNovelWording()=runBlocking{
        var called=false
        val route=IntentClassifier.classify("Anything waiting for me in my mailbox?"){p->
            called=true;assertTrue(p.contains("Anything waiting"));"""{"route":"EMAIL"}"""
        }
        assertTrue(called)
        assertEquals(IntentClassifier.Route.EMAIL,route)
        assertEquals(IntentClassifier.Route.UNCERTAIN,IntentClassifier.classify("A task"){"invalid"})
    }
    @Test fun visibleInboxReadbackOnly(){
        val screen="""app: com.google.android.gm | screen 720x1600
[1] TextView "Inbox" (5,5)
[2] View "Example sender, Sample appointment" clickable (5,30)
[3] TextView "Verification code 123456" (5,60)
[4] EditText "Secret text here" editable (5,90)
"""
        assertEquals(listOf("Example sender, Sample appointment"),EmailInspectClient.visibleRows(screen,"com.google.android.gm"))
        assertTrue(EmailInspectClient.visibleRows(screen.replace("com.google.android.gm","com.other"),"com.google.android.gm").isEmpty())
        assertTrue(EmailInspectClient.visibleRows(screen.replace("Inbox","Settings"),"com.google.android.gm").isEmpty())
    }
}

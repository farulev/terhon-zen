package com.phoneuse.organism

import com.phoneuse.model.InputItem
import com.phoneuse.model.ToolSpec
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.*
import org.junit.Test

class SearchPhoneClientTest {
    private val tools=listOf("open_uri","get_screen","finish").map{ToolSpec(it,it,buildJsonObject{})}
    @Test fun explicitSearchRequests() {
        val expected=SearchPhoneClient.Search(SearchPhoneClient.Target.GOOGLE,"SpaceX")
        assertEquals(expected,SearchPhoneClient.parse("Open Google find SpaceX"))
        assertEquals(expected,SearchPhoneClient.parse("Could you open Google and search for SpaceX?"))
        assertEquals(expected,SearchPhoneClient.parse("Find SpaceX in Google"))
        assertEquals(expected,SearchPhoneClient.parse("\u041d\u0430\u0439\u0434\u0438 SpaceX \u0432 Google"))
        assertEquals(SearchPhoneClient.Search(SearchPhoneClient.Target.KIWIX,"Cell aging"),SearchPhoneClient.parse("Search for Cell aging in Kiwix"))
        assertNull(SearchPhoneClient.parse("How does Google search work?"))
    }
    @Test fun spokenGreetingsUseTheDeviceSearchRoute() {
        val expected = SearchPhoneClient.Search(SearchPhoneClient.Target.GOOGLE,"SpaceX")
        assertEquals(expected, SearchPhoneClient.parse("hello open Google and find SpaceX"))
        assertEquals(expected, SearchPhoneClient.parse("Hi, please open Google and search for SpaceX?"))
        assertEquals(expected, SearchPhoneClient.parse("Hello. Could you open Google and find SpaceX?"))
        assertEquals(expected, SearchPhoneClient.parse("\u041f\u0440\u0438\u0432\u0435\u0442, \u043e\u0442\u043a\u0440\u043e\u0439 Google \u0438 \u043d\u0430\u0439\u0434\u0438 SpaceX"))
        assertNull(SearchPhoneClient.parse("Hello, don't open Google and find SpaceX"))
        assertNull(SearchPhoneClient.parse("Hello, how does Google search work?"))
        assertNull(SearchPhoneClient.parse("Hello, what does open Google and find SpaceX mean?"))
        assertEquals(LocalPhoneCommand.Command.Open("Google"),LocalPhoneCommand.parse("Hello, open Google"))
        assertNull(LocalPhoneCommand.parse("Hello, don't open Google"))
    }
    @Test fun urlsCannotInjectOtherIntentFields() {
        assertEquals("https://www.google.com/search?q=A%26B%20C",SearchPhoneClient.googleUri("A&B C"))
        val uri=SearchPhoneClient.kiwixUri("org.kiwix.kiwixmobile","a;package=evil;end")!!
        assertTrue(uri.contains("a%3Bpackage%3Devil%3Bend"))
        assertNull(SearchPhoneClient.kiwixUri("com.other","test"))
    }
    @Test fun googleSearchDoesNotNeedInference()=runBlocking {
        val c=SearchPhoneClient(SearchPhoneClient.Search(SearchPhoneClient.Target.GOOGLE,"SpaceX"),browserPackages=setOf("org.mozilla.firefox"))
        val first=c.next("",emptyList(),tools).calls.single()
        assertEquals("open_uri",first.name)
        assertTrue(first.argumentsJson.contains("https://www.google.com/search?q=SpaceX"))
        val end=c.next("",listOf(InputItem.FunctionOutput(first.callId,"OK\n# Screen\napp: org.mozilla.firefox | screen 720x1600\n[1] EditText \"SpaceX\" editable")),tools).calls.single()
        assertEquals("finish",end.name)
        assertTrue(end.argumentsJson.contains("\"success\":true"))
    }
    @Test fun unknownDestinationNeverClaimsSuccess()=runBlocking {
        val c=SearchPhoneClient(SearchPhoneClient.Search(SearchPhoneClient.Target.GOOGLE,"SpaceX"),browserPackages=setOf("org.mozilla.firefox"))
        var call=c.next("",emptyList(),tools).calls.single()
        repeat(4){
            call=c.next("",listOf(InputItem.FunctionOutput(call.callId,"app: com.terhon.phoneuse | screen 1x1\n[1] TextView SpaceX")),tools).calls.single()
            assertEquals("get_screen",call.name)
        }
        val end=c.next("",listOf(InputItem.FunctionOutput(call.callId,"app: com.terhon.phoneuse | screen 1x1")),tools).calls.single()
        assertEquals("finish",end.name)
        assertTrue(end.argumentsJson.contains("\"success\":false"))
    }
    @Test fun laptopEndpointIsSeparateAndConstrained() {
        assertEquals("https://laptop.example.ts.net/v1/chat/completions",LaptopPlanner.endpoint("https://laptop.example.ts.net/v1"))
        assertNull(LaptopPlanner.endpoint("https://terhon.com/v1"))
        assertNull(LaptopPlanner.endpoint("http://laptop.example.ts.net/v1"))
        assertNull(LaptopPlanner.endpoint("https://laptop.example.ts.net/v1?token=abc"))
        assertNull(LaptopPlanner.endpoint("https://laptop.example.ts.net.evil.example/v1"))
    }
}
